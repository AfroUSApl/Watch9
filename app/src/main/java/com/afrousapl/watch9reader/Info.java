package com.afrousapl.watch9reader;

import java.util.*;

/** Explains entry fff1 of Realtek's update service: which chip it is, and whether it keeps two copies ("banks") of its firmware. */
final class Info {
    /** YES: two banks. NO: one. UNKNOWN: not understood, look at the raw bytes. */
    enum Banks { YES, NO, UNKNOWN }
    Banks banks = Banks.UNKNOWN;
    int active = -1;                                // the bank in use, 0 or 1
    final List<String> lines = new ArrayList<>();

    static Info read(byte[] b) {
        Info i = new Info();
        if (b == null || b.length < 3) { i.lines.add("Too short to understand"); return i; }
        int spec = b[1] & 15;
        i.lines.add("Chip type code: " + u8(b, 0)); i.lines.add("Format: " + spec);
        if (spec == 0) i.old(b); else if (spec == 1) i.bits(b); else i.lines.add("This format is not known, please send the raw bytes");
        return i;
    }
    private void old(byte[] b) {
        int app = b[2] & 15, patch = b[2] >> 4 & 15;                    // the free bank of each, 15 = there is none
        lines.add("Free bank: app " + none(app) + ", system patch " + none(patch));
        if (b.length > 3) mode(b[3] & 255);
        if (app == 15 && patch == 15) banks = Banks.NO;
        else if (app <= 1 || patch <= 1) { banks = Banks.YES; active = app == 1 || patch == 1 ? 0 : 1; }
    }
    private static String none(int n) { return n == 15 ? "none" : "" + n; }
    private void bits(byte[] b) {
        lines.add("Security version: " + u8(b, 2));
        if (b.length > 3) mode(b[3] & 255);
        if (b.length > 5) lines.add("Transfer check size: " + (u8(b, 4) | u8(b, 5) << 8) + " bytes");
        if (b.length > 6) lines.add("Spare space for an update: " + (u8(b, 6) == 0 ? "none reported" : u8(b, 6) + " x 4 KB"));
        if (b.length < 12) { lines.add("The part about the banks is missing"); return; }
        long bits = u8(b, 8) | u8(b, 9) << 8 | u8(b, 10) << 16 | (long) u8(b, 11) << 24;
        int one = 0, first = 0, second = 0; StringBuilder s = new StringBuilder();
        for (int k = 0; k < 16; k++) {
            int v = (int) (bits >> 2 * k & 3);
            if (v == 0) continue;
            if (v == 1) first++; else if (v == 2) second++; else one++;
            s.append(s.length() == 0 ? "" : ", ").append("part ").append(k).append(v == 1 ? ": bank 0" : v == 2 ? ": bank 1" : ": single");
        }
        lines.add("Firmware parts: " + (s.length() == 0 ? "none reported" : s));
        if (first + second > 0) { banks = Banks.YES; if (first == 0 || second == 0) active = first > 0 ? 0 : 1; }
        else if (one > 0) banks = Banks.NO;
    }
    private void mode(int m) { lines.add("Checks each block: " + yes(m & 1) + ", encrypted transfer: " + yes(m & 2) + " (mode byte " + String.format(Locale.ROOT, "%02X", m) + ")"); }
    private static String yes(int n) { return n == 0 ? "no" : "yes"; }
    private static int u8(byte[] b, int i) { return b[i] & 255; }

    String verdict() {
        return banks == Banks.YES ? "Two firmware banks" + (active < 0 ? "" : ", bank " + active + " is in use") + "\n\nThe watch seems to keep a second place for a new firmware. That is a good sign, but only a test on a spare watch can prove that an interrupted update is safe."
                : banks == Banks.NO ? "One firmware bank\n\nThere is no second copy. An interrupted update could leave the watch unable to start."
                : "Not clear yet\n\nThe watch answered, but the answer is not understood. Please copy the result and send it.";
    }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); if (b != null) for (byte x : b) s.append(s.length() == 0 ? "" : " ").append(String.format(Locale.ROOT, "%02X", x & 255)); return s.toString(); }
    /** The same bytes as letters, if they are letters. */
    static String text(byte[] b) { if (b == null || b.length == 0) return ""; StringBuilder s = new StringBuilder(); for (byte x : b) { int c = x & 255; if (c == 0) continue; if (c < 32 || c > 126) return ""; s.append((char) c); } return s.toString(); }
    private Info() {}
}
