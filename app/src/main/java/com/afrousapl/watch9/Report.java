package com.afrousapl.watch9;

import java.util.*;
import java.util.regex.*;

/** Makes a log safe to send to the developer. Bluetooth messages are hidden unless they are known to hold nothing personal,
 * because the others can hold heart rate, sleep, steps, weather, the text of a message or the watch's own number. */
final class Report {
    /** The developer's form. The address can only add an answer, it cannot read any. Empty = no form yet, and the button is not shown. */
    static final String FORM = "https://docs.google.com/forms/d/e/1FAIpQLSfXqTmBqBPKzA5fDmExfy663_ikZi6CZtF7f4rqhz4hjE2TSA/formResponse", FIELD = "entry.237377528";
    /** 45,000 characters were refused as too large, 20,000 were accepted (26 December 2026). */
    static final int MOST = 20_000;
    /** If the form refuses a report, a shorter one is tried, with the newest part of the log. */
    static final int[] SIZES = {MOST, 9_000, 4_000};
    private static final Set<Integer> SAFE = new HashSet<>(Arrays.asList(Proto.FIRMWARE, Proto.UI, Proto.FEATURES, Proto.BATTERY, Proto.FACE_START, Proto.FACE_DATA, Proto.FACE_END, Proto.CAMERA));
    private static final Pattern HEX = Pattern.compile("(?:[0-9A-F]{2} )*[0-9A-F]{2}"), SENT = Pattern.compile("> (.*?)  ((?:[0-9A-F]{2} )*[0-9A-F]{2})");
    private static final String[][] RULES = {
            {"^(> notification) from .*", "$1"}, {"^(Not sent \\(watch not connected\\)).*", "$1"}, {"^Chosen: .*", "Watch chosen"},
            {"(?i)^[<>] .*(medic|cycle|period|women).*", "(a private reminder)"}, {"^Weather updated.*", "Weather updated"},
            {"^(! (?:Weather|Town)[^:]*: [\\w.$]*).*", "$1"},
            {"^(Watch's own face added|Face added): .*, (\\d+ x \\d+, pictures.*)", "$1: $2"}, {"^(! (?:Watch's own face not understood|Face file not recognised)): .*, (\\d+ bytes, reason.*)", "$1: $2"},
            {"^(Kept in Sent faces|Oldest sent face removed): .*", "$1"}, {"^! Could not read .*: ([\\w.$]+Exception).*", "! Could not read a file: $1"}, {"^! Backup: .* is damaged.*", "! Backup: a face is damaged"},
            {"(?i)\\b(?:[0-9a-f]{2}:){5}[0-9a-f]{2}\\b", "(address)"}, {"\\b(?:content|file|https?)://\\S+", "(link)"}, {"/(?:data|storage|sdcard|mnt)/\\S+", "(file)"}, {"-?\\d{1,3}\\.\\d+,\\s?-?\\d{1,3}\\.\\d+", "(place)"}};
    private static final Pattern[] FIND = new Pattern[RULES.length];
    static { for (int i = 0; i < FIND.length; i++) FIND[i] = Pattern.compile(RULES[i][0]); }

    /** @param names things to take out wherever they appear: the town, face names, the phone's and the watch's own names */
    static String clean(List<String> log, Collection<String> names) {
        List<String> hide = new ArrayList<>(names); hide.removeIf(n -> n == null || n.trim().length() < 3); hide.sort((a, b) -> b.length() - a.length());
        StringBuilder out = new StringBuilder(); int[] left = {0};
        String first = null, same = null, last = ""; int times = 0;
        for (String l : log) {
            boolean timed = l.matches("\\d\\d/\\d\\d \\d\\d:\\d\\d:\\d\\d  .*");
            String m = line(timed ? l.substring(16) : l, hide, left), at = timed ? l.substring(0, 14) : "";
            if (m.matches("Today -?\\d+° to -?\\d+°.*")) continue;      // second line of the forecast
            String key = m.startsWith(BATTERY) ? BATTERY : m;
            if (timed && key.equals(same)) { times++; last = at; continue; }
            add(out, first, times, last);
            first = (timed ? at + "  " : "") + m; same = timed ? key : null; times = 1;
        }
        add(out, first, times, last);
        return out.toString();
    }
    /** The same line many times in a row is written once. The watch tells its battery level all the time. */
    private static final String BATTERY = "< BC " + String.format("%02X", Proto.BATTERY) + " ";
    private static void add(StringBuilder out, String line, int times, String last) {
        if (line != null) out.append(line).append(times > 1 ? "  (" + times + " times, last " + last + ")" : "").append('\n');
    }
    private static String line(String m, List<String> hide, int[] left) {
        if (m.startsWith("< ") && HEX.matcher(m.substring(2)).matches()) return received(bytes(m.substring(2)), m, left);
        Matcher s = SENT.matcher(m);
        if (s.matches() && !safe(bytes(s.group(2)))) m = "> " + s.group(1);
        for (int i = 0; i < FIND.length; i++) m = FIND[i].matcher(m).replaceAll(RULES[i][1]);
        if (!m.startsWith("! \tat ")) for (String n : hide) m = m.replace(n, "(name)");
        return m;
    }
    /** A long answer comes in pieces, and only the first says what it is. */
    private static String received(int[] b, String m, int[] left) {
        if (left[0] > 0) { left[0] -= b.length; return "< more, " + b.length + " bytes"; }
        if (b.length < 4 || b[0] != 0xBC) return "< " + b.length + " bytes";
        left[0] = Math.max(0, b[3] + 5 - b.length);
        return safe(b) ? m : "< message " + b[1] + ", " + b.length + " bytes";
    }
    /** One whole message, with the right check byte, of a kind that is not personal. */
    private static boolean safe(int[] b) {
        if (b.length < 5 || b[0] != 0xBC || b.length != b[3] + 5 || !SAFE.contains(b[1])) return false;
        int sum = 0; for (int i = 4; i < b.length - 1; i++) sum += b[i];
        return (sum & 255) == b[b.length - 1];
    }
    private static int[] bytes(String hex) { String[] p = hex.split(" "); int[] b = new int[p.length]; for (int i = 0; i < b.length; i++) b[i] = Integer.parseInt(p[i], 16); return b; }
    /** The beginning, and as much of the end of the log as fits. */
    static String fit(String head, String log, int most) {
        String h = plain(head), l = plain(log);
        int room = Math.max(0, most - h.length() - 4);
        if (l.length() > room) { int from = l.indexOf('\n', l.length() - room); l = "…\n" + (from < 0 ? "" : l.substring(from + 1)); }
        return h + "\n\n" + l;
    }
    /** Without control characters and halves of a symbol, which a form does not take. */
    private static String plain(String s) { return s.replaceAll("[\\p{Cntrl}&&[^\n\t]]|\\p{Cs}|[\\uFFFE\\uFFFF]", ""); }
    private Report() {}
}
