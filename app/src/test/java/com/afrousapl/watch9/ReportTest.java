package com.afrousapl.watch9;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

/** Nothing personal may be left in a report, and what helps to find a fault must be. */
public class ReportTest {
    private static final String T = "24/12 10:00:00  ";
    private static String clean(String... l) { List<String> a = new ArrayList<>(); for (String s : l) a.add(T + s); return Report.clean(a, Arrays.asList("Anna's phone", "Ealing", "My daughter", "no", null)); }
    private static String hex(int cmd, int... p) { byte[] b = new byte[p.length]; for (int i = 0; i < b.length; i++) b[i] = (byte) p[i]; return Proto.hex(Proto.frame(cmd, 1, b)); }

    @Test public void readingsAreHidden() {
        for (int cmd = 0; cmd < 256; cmd++) {
            String h = hex(cmd, 77, 78, 79); boolean kept = clean("< " + h).contains("4D 4E 4F");
            boolean fine = Arrays.asList(Proto.FIRMWARE, Proto.UI, Proto.FEATURES, Proto.BATTERY, Proto.FACE_START, Proto.FACE_DATA, Proto.FACE_END, Proto.CAMERA).contains(cmd);
            assertEquals("message " + cmd, fine, kept);
            assertEquals("sent " + cmd, fine, clean("> something  " + h).contains("4D 4E 4F"));
        }
    }
    @Test public void piecesAreHidden() {
        String whole = hex(Proto.HR_DAY, new int[60]), battery = hex(Proto.BATTERY, 55);
        String r = clean("< " + whole.substring(0, 59), "< " + battery, "< " + whole.substring(0, 20), "< 4D 4E 4F");
        assertFalse(r, r.contains(battery)); assertFalse(r, r.contains("4D 4E"));
        assertTrue("battery", clean("< " + battery).contains(battery));
    }
    @Test public void namesAreHidden() {
        String r = clean("> notification from WhatsApp (60 bytes)", "Not sent (watch not connected): Tinder", "Chosen: Watch 9 AA:BB:CC:DD:EE:FF", "Connecting to AA:BB:CC:DD:EE:FF (waiting mode)", "> medicine reminder  " + hex(100, 1, 8),
                "< cycle reminder answer", "Weather updated: 8 C, Light rain", "! Weather failed: java.io.FileNotFoundException: https://api.open-meteo.com/v1/forecast?latitude=51.51&longitude=-0.30",
                "! Town search failed: java.net.UnknownHostException: Ealing", "Face added: Private picture, 2.bin, 240 x 240, pictures: 5", "Kept in Sent faces: Private picture", "! Could not read Private picture.bin: java.io.FileNotFoundException: Private picture",
                "! Face file not recognised: Private picture, 1.bin, 500 bytes, reason: size, starts 01", "! Oops content://media/external/77 /storage/emulated/0/Private/x.jpg Anna's phone 51.51,-0.30", "! Backup: My daughter is damaged and was left out");
        for (String bad : new String[]{"WhatsApp", "Tinder", "AA:BB", "medicine", "cycle", "rain", "latitude", "51.51", "Ealing", "Private", "Anna", "daughter", "media/ext"}) assertFalse(bad + " in\n" + r, r.contains(bad));
        for (String good : new String[]{"FileNotFoundException", "UnknownHostException", "240 x 240, pictures: 5", "500 bytes, reason: size", "waiting mode"}) assertTrue(good + " not in\n" + r, r.contains(good));
    }
    @Test public void usefulLinesStay() {
        for (String s : new String[]{"MTU 247", "! write status 133", "! APP CRASH", "! \tat com.afrousapl.watch9.MainActivity.draw(MainActivity.java:123)", "Watch face took 40 s, 3 packets asked again", "service 000001ff-3c17-d293-8e48-14fe2e4da212 : ff02/0x4 ff03/0x10", "Bluetooth status=8 state=0"})
            assertEquals(T + s + "\n", clean(s));
    }
    @Test public void repeatedLinesAreJoined() {
        String battery = "< " + hex(Proto.BATTERY, 100, 7, 16, 0, 0), later = "< " + hex(Proto.BATTERY, 100, 32, 16, 0, 0);
        assertEquals(T + battery + "  (3 times, last 24/12 10:00:00)\n" + T + "Ready\n" + T + battery + "\n", clean(battery, later, battery, "Ready", battery));
        assertEquals(T + "Not sent (watch not connected)  (2 times, last 24/12 10:00:00)\n", clean("Not sent (watch not connected): A", "Not sent (watch not connected): B"));
        assertEquals(T + "Weather updated\n" + T + "Ready\n", clean("Weather updated: 8°C, Light rain", "Today -4° to 12°", "Ready"));
        assertEquals("", clean());
    }
    @Test public void fits() {
        StringBuilder b = new StringBuilder(); for (int i = 0; i < 9000; i++) b.append("line ").append(i).append('\n');
        for (int most : Report.SIZES) { String s = Report.fit("head", b.toString(), most); assertTrue(most + ": " + s.length(), s.length() <= most && s.length() > most - 50); assertTrue("start", s.startsWith("head\n\n…\nline ")); }
        assertEquals("a long message leaves no room", "0123456789\n\n…\n", Report.fit("0123456789", b.toString(), 5));
        assertEquals("ab\tc\n\nd\ne", Report.fit("a\u0000b\tc", "d\n\u0007e\ud83d", 1000));
        String r = Report.fit("head", b.toString(), Report.MOST);
        assertTrue(r.length() + " long", r.length() <= Report.MOST && r.length() > Report.MOST - 50); assertTrue("end", r.startsWith("head") && r.endsWith("line 8999\n"));
        assertEquals("head\n\nshort", Report.fit("head", "short", Report.MOST));
    }
}
