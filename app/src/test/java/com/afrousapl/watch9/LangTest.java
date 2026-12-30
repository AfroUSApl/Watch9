package com.afrousapl.watch9;

import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.junit.Test;

/** Every language must know every text, keep its numbers and names, and translate the texts that the app puts together. */
public class LangTest {
    private static Map<String, String> words(String l) throws IOException {
        Path p = Paths.get("src/main/assets/lang/" + l + ".txt"); if (!Files.exists(p)) p = Paths.get("app/src/main/assets/lang/" + l + ".txt");
        try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) { return L.read(r); }
    }
    private static long count(String s, char c) { return s.chars().filter(x -> x == c).count(); }
    private static final String KEEP = "Keep the watch next to the phone and leave both alone until it is done.";
    private static final String[] BUILT = {"Needs attention: 2", "Watch battery 73%", "78% of 8,000", "4.31 km", "2.68 mi", "212 kcal", "78 bpm", "8 h 20 min", "45 min", "8°C, Light rain\nToday -4° to 9°", "6,240 steps", "62 to 118 bpm, average 78", "95 to 99%, average 97", "98%", "78 bpm",
        "8 h 20 min asleep: 2 h 10 min deep, 6 h 10 min light, 20 min awake", "55 min asleep: 5 min deep, 50 min light", "Average 5,120 a day", "Average 71 bpm", "Average 97%", "Average 7 h 3 min a night", "Average 45 min a night", "6.2k", "8.3h",
        "All day. Tap to change", "From 08:00 to 22:00. Tap to change", "Every 60 min, 09:00 to 18:00. Tap to change", "Up to 3 times a day. Tap to set", "Reminds before the next period. Tap to set", "reminder 1 day before. Tap to change", "reminder 2 days before. Tap to change",
        "Sitting, water, medication and period. All off", "On: sedentary, water, medication, period", "Step goal: 8,000", "Raise to wake on, goal 8,000, 24-hour, km", "Raise to wake off, goal 10,000, 12-hour, miles", "On, 6 apps", "On, 1 app", "Shown on the watch, can be rejected",
        "Blue, chosen", "Clock: 24-hour", "Distance: as set on the watch", "Temperature: Celsius", "Time 1 of 3", "Remind at 09:00", "Opening 5 faces…", "Added 3 moving faces", "Scan failed, code 2", "Copied: 4E3451",
        "Saved: settings, 3 faces, 1 sent face", "Restored: settings, 1 face, 0 sent faces", "Restored: 12 faces, 4 sent faces", "v0.30, up to date", "v0.30, an update is ready", "Hands: classic", "Dial marks: numbers", "Moving speed: very fast. Tap to change", "Time size: medium. Tap to change",
        "Part used: 0.0 to 1.0 of 3.5 seconds", "Length: 1.0 s. Tap to change", "Taking 12 pictures…", "The watch gets 5 pictures of this part, or up to 12 with My own layout. Drag to move, pinch to zoom.", "Moving face: picture 2 of 12. Tap for the next",
        "This face is 240 x 240, but this watch needs 240 x 294. It was not sent.", "This face is of a newer kind, which this watch may show as coloured noise. This is a complete face made for this watch (766 KB). " + KEEP,
        "If the face looks wrong, hold the watch screen and pick another face. Moving faces take several minutes to send. " + KEEP + " It replaces the watch's current photo face.", "It is 5 pictures, so it takes about 5 times as long as a normal face. " + KEEP + " It replaces the watch's current photo face.",
        "It takes about a minute. " + KEEP + " It replaces the watch's current photo face.", "Sending 45%", "The watch refused the face (code 9) It is kept in Sent faces, so you can send it again from there.".replace(") It", "). It"),
        "The watch did not confirm the face. Look at the watch: it may be there already. If not, try again. It is kept in Sent faces, so you can send it again from there.", "This phone's Bluetooth packets are too small (23)", "Charge the watch to at least 30% first",
        "1 face. The newest 40 are kept.", "17 faces. The newest 40 are kept.", "This face is for another screen size. It was not sent.", "It goes to the watch exactly as before (208 KB). " + KEEP, "1 face restored", "4 faces restored", "4 faces saved",
        "199 faces from fbiego's collection. You get the picture or animation, and add the live clock and numbers yourself.", "No answer from GitHub. Check the internet connection. This is the list from last time.", "1.4 MB", "208 KB", "X8 Ultra (best fit)", "950 lines, showing the last 500",
        "This phone has no front camera", "The camera did not start (4)", "Watch9 v0.30 is up to date.", "Watch9 v0.30 is available", "Installed: v0.29  ·  Download: 1.4 MB\n\nWhat's new", "Downloading Watch9 v0.30…", "0.7 MB of 1.4 MB  ·  50%", "300 KB of 1.4 MB  ·  20%", "✓  Downloaded, 1.4 MB\nChecking the file…",
        "✓  Downloaded, 1.4 MB\n✓  File checked\nInstalling Watch9 v0.30…", "Updated to v0.30", "Watch9 updated to v0.30", "7 days", "1½ hours", "The watch cannot use 00:00. Choose 00:01 or 23:59.", "Enter a number from 500 to 100,000", "The form did not accept it (code 400). Please write on GitHub instead."};

    @Test public void filesAreComplete() throws IOException {
        Set<String> all = words("ru").keySet(); assertTrue("only " + all.size(), all.size() > 550);
        for (String l : L.CODES) {
            if (l.isEmpty() || l.equals("en")) continue;
            Map<String, String> w = words(l); assertEquals(l, all, w.keySet());
            for (Map.Entry<String, String> e : w.entrySet()) for (char c : new char[]{'#', '$'}) assertEquals(l + ": " + e.getKey(), count(e.getKey(), c), count(e.getValue(), c));
            for (Map.Entry<String, String> e : w.entrySet()) assertFalse(l + ": " + e.getKey(), e.getValue().isEmpty());
        }
    }
    @Test public void builtTexts() throws IOException {
        for (String l : L.CODES) {
            if (l.isEmpty() || l.equals("en")) continue;
            Map<String, String> w = words(l); L.missing = new TreeSet<>();
            for (String s : BUILT) { String r = L.translate(w, s); if (l.equals("ru") || l.equals("ar") || l.equals("uk")) assertTrue(l + ": " + s + " > " + r, r.equals(s) ? !s.matches("(?s).*[a-z]{3}.*") : !r.isEmpty()); }
            assertEquals(l, "[]", L.missing.toString()); L.missing = null;
        }
    }
    @Test public void examples() throws IOException {
        Map<String, String> ru = words("ru"), de = words("de");
        assertEquals("8°C, Небольшой дождь\nСегодня от -4° до 9°", L.translate(ru, "8°C, Light rain\nToday -4° to 9°"));
        assertEquals("Вкл.: движение, вода", L.translate(ru, "On: sedentary, water"));
        assertEquals("Watch9 v0.30 ist verfügbar", L.translate(de, "Watch9 v0.30 is available"));
        assertEquals("Sunrise: konnte nicht gelesen werden.", L.translate(de, "Sunrise: could not be read."));
        assertEquals("Bugün -4° ile 9° arası", L.translate(words("tr"), "Today -4° to 9°")); assertEquals("%78 / 8.000", L.translate(words("tr"), "78% of 8.000"));
        assertEquals("Leicht", L.translate(de, "Light|sleep")); assertEquals("Hell", L.translate(de, "Light"));
    }
}
