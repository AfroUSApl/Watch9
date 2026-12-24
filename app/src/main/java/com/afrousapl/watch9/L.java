package com.afrousapl.watch9;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** Languages. The English text in the code is the key; assets/lang holds one plain file for each other language. A text without a translation stays English.
 * The files write # for a number and $ for a name. A text made of several known parts ("On: water, period") is translated part by part. */
final class L {
    /** "" follows the phone. */
    static final String[] CODES = {"", "en", "es", "pt", "fr", "de", "it", "pl", "ru", "uk", "tr", "ar"}, NAMES = {"Same as phone", "English", "Español", "Português (BR)", "Français", "Deutsch", "Italiano", "Polski", "Русский", "Українська", "Türkçe", "العربية"};
    private static volatile Map<String, String> words = Collections.emptyMap();
    private static volatile String code = "en";
    private static volatile Locale locale = Locale.UK;
    private static final Map<String, String> known = Collections.synchronizedMap(new LinkedHashMap<String, String>(256, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, String> e) { return size() > 800; } });
    static Set<String> missing;              // filled by the language test only

    static String chosen(Context c) { return WatchService.prefs(c).getString("lang", ""); }
    static Locale locale() { return locale; }
    /** A date in the order of the language: "9 January", "9. Januar". The skeleton is of the kind "dMMMM". */
    static java.time.format.DateTimeFormatter date(String skeleton) { return java.time.format.DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale); }
    /** For a sentence that starts with a counted thing. */
    static String first(String s) { return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(locale) + s.substring(1); }
    static String comma() { return code.equals("ar") ? "، " : ", "; }
    /** For numbers. Arabic uses the digits 0 to 9 here, like the watch. */
    static Locale numbers() { return code.equals("ar") || code.equals("en") ? Locale.UK : locale; }
    static synchronized void load(Context c) {
        String want = chosen(c); Locale at = null;
        android.os.LocaleList phone = android.content.res.Resources.getSystem().getConfiguration().getLocales();
        if (!Arrays.asList(CODES).contains(want)) want = "";
        for (int i = 0; i < phone.size() && at == null; i++) {
            String l = phone.get(i).getLanguage();
            if (want.isEmpty() ? Arrays.asList(CODES).contains(l) : l.equals(want)) at = phone.get(i);
        }
        String l = !want.isEmpty() ? want : at == null ? "en" : at.getLanguage();
        if (at == null) at = l.equals("en") ? Locale.UK : new Locale(l);
        if (l.equals("ar")) at = Locale.forLanguageTag("ar-u-nu-latn");
        locale = at;
        if (l.equals(code)) return;
        Map<String, String> m = new HashMap<>();
        if (!l.equals("en")) try (InputStream in = c.getAssets().open("lang/" + l + ".txt")) { m = read(new InputStreamReader(in, StandardCharsets.UTF_8)); }
        catch (IOException e) { WatchService.log("! Language " + l + ": " + e); }
        words = m; code = l; known.clear();
    }
    static Map<String, String> read(Reader r) throws IOException {
        Map<String, String> m = new HashMap<>();
        BufferedReader b = new BufferedReader(r);
        for (String s; (s = b.readLine()) != null; ) { int i = s.indexOf(" => "); if (i > 0 && !s.startsWith("//")) m.put(s.substring(0, i), s.substring(i + 4).trim()); }
        return m;
    }

    static String t(CharSequence text) {
        if (text == null) return null;
        String s = text.toString();
        Map<String, String> w = words;
        if (w.isEmpty() || s.isEmpty()) return plain(s);
        String r = known.get(s);
        if (r == null) { r = translate(w, s); if (words == w) known.put(s, r); }
        return r;
    }
    /** A text with a name in it, which is never translated itself. */
    static String t(String text, String name) { return t(text).replace("$", name); }
    static String[] all(String... s) { String[] r = new String[s.length]; for (int i = 0; i < r.length; i++) r[i] = t(s[i]); return r; }
    /** Without the word that only says where the text is used, as in "Light|sleep". */
    private static String plain(String s) { int i = s.lastIndexOf('|'); return i < 1 || i + 1 >= s.length() || !Character.isLetter(s.charAt(i + 1)) ? s : s.substring(0, i); }

    private static final Pattern NUMBER = Pattern.compile("(?:(?<![\\p{L}\\p{N}.,:-])-?|(?<=\\bv))\\d+(?:[.,:\\u00a0\\u202f’]\\d+)*");
    private static final String[] SPLIT = {"\n", "  ·  ", " · ", ". ", ": ", ", "};
    static String translate(Map<String, String> w, String s) {
        String r = whole(w, s);
        if (r != null) return r;
        for (String by : SPLIT) {
            if (!s.contains(by)) continue;
            StringBuilder b = new StringBuilder();
            for (int from = 0; from <= s.length(); ) {
                int to = -1; String found = null;
                for (int end = s.length(); end > from && found == null; end = s.lastIndexOf(by, end - 1)) { found = whole(w, s.substring(from, end)); if (found != null) to = end; }   // as many parts at once as are known
                if (found == null) { to = s.indexOf(by, from); if (to < 0) to = s.length(); found = translate(w, s.substring(from, to)); }
                if (from > 0) b.append(by.equals(". ") && b.charAt(b.length() - 1) == '.' ? " " : by.equals(", ") ? comma() : by.equals(": ") && code.equals("fr") ? "\u00a0: " : by);
                b.append(found); from = to + by.length();
            }
            return b.toString();
        }
        if (missing != null && s.matches("(?s).*[A-Za-z]{2}.*") && !w.containsValue(s) && missing.add(s)) WatchService.log("Untranslated: " + s);
        return plain(s);
    }
    private static String whole(Map<String, String> w, String s) {
        String r = dotted(w, s);
        if (r != null) return r;
        Matcher m = NUMBER.matcher(s);
        StringBuilder key = new StringBuilder(); List<String> n = new ArrayList<>(); int at = 0;
        while (m.find()) { key.append(s, at, m.start()).append('#'); n.add(m.group()); at = m.end(); }
        if (n.isEmpty()) return null;
        r = dotted(w, key.append(s.substring(at)).toString());
        if (r == null) return null;
        StringBuilder b = new StringBuilder(); int i = 0;
        for (char c : r.toCharArray()) if (c == '#' && i < n.size()) b.append(n.get(i++)); else b.append(c);
        return b.toString();
    }
    /** Parts of a longer text have lost their full stop, or have one too many. */
    private static String dotted(Map<String, String> w, String s) {
        String r = w.get(s);
        if (r != null) return r;
        if (s.endsWith(".")) { r = w.get(s.substring(0, s.length() - 1)); return r == null ? null : r + "."; }
        r = w.get(s + ".");
        return r == null ? null : r.endsWith(".") ? r.substring(0, r.length() - 1) : r;
    }
    private L() {}
}
