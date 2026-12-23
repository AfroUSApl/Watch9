package com.afrousapl.watch9;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class ProtoTest {
    @Test public void frames() {
        assertEquals("BC 3E 01 01 00 00", Proto.hex(Proto.read(Proto.FIRMWARE)));
        assertEquals("BC 00 02 02 01 01 02", Proto.hex(Proto.write(Proto.FIND, 1, 1)));
        assertEquals("BC 43 02 04 C0 B7 2B 6B 0D", Proto.hex(Proto.time(1798027200000L, 0)));
    }
    @Test public void notification() {
        assertEquals("BC 0B 02 0B 0B 03 03 54 6F 6D 3A 20 48 65 79 " + String.format("%02X", (11 + 3 + 3 + 0x54 + 0x6F + 0x6D + 0x3A + 0x20 + 0x48 + 0x65 + 0x79) & 255),
                Proto.hex(Proto.notification(Proto.T_WHATSAPP, "Tom", "Hey")));
        assertEquals("zażó", Proto.cut("zażółć", 6));
        assertEquals("a", Proto.cut("a😀", 4));
    }
    @Test public void settings() {
        int[][] a = {{1, 3, 0x3E, 7, 30}, {0, 1, 0, 9, 5}, new int[5], new int[5]};
        byte[] f = Proto.alarms(a);
        assertEquals("BC 5A 02 15 FF 01 03 3E 07 1E 00 01 00 09 05 00 00 00 00 00 00 00 00 00 00 75", Proto.hex(f));
        assertTrue(java.util.Arrays.deepEquals(a, Proto.parseAlarms(java.util.Arrays.copyOfRange(f, 4, f.length - 1))));
        assertEquals("BC 5A 01 01 FF FF", Proto.hex(Proto.readAlarms()));
        assertEquals("BC 49 02 04 10 27 00 00 37", Proto.hex(Proto.goal(10000)));
        assertEquals("BC 52 02 10 03 07 09 FD F5 03 01 50 05 04 10 27 02 00 00 00 9B", Proto.hex(Proto.forecast(new int[][]{{3, 7, 9, -3, 1013, 1, 80, 5, 4, 10000, 2}})));
        assertEquals(7, Proto.windDirection(0)); assertEquals(1, Proto.windDirection(90)); assertEquals(5, Proto.windDirection(270)); assertEquals(8, Proto.windDirection(45));
        assertEquals(4, Proto.beaufort(25));
    }
    @Test public void photoFace() {
        int[] big = new int[240 * 294], small = new int[160 * 189];
        big[0] = 0xFFFF0000; big[1] = 0xFF00FF00; small[0] = 0xFF0000FF;
        byte[] f = Proto.photoFace(1, 0xFFD9F23C, 240, 294, 160, 189, big, small);
        assertEquals(201617, f.length); assertEquals(877, Proto.facePackets(f));
        assertEquals("01 00 00 D9 F2 3C 00 00 26 01 F0 00 BD 00 A0 00 F8 00 07 E0", Proto.hex(java.util.Arrays.copyOf(f, 20)));
        assertEquals("00 1F", Proto.hex(java.util.Arrays.copyOfRange(f, 16 + 141120, 18 + 141120)));
        assertEquals("BC C8 02 07 01 91 13 03 00 6D 03 18", Proto.hex(Proto.faceStart(f)));
        assertEquals(237, Proto.facePacket(f, 0).length); assertEquals(144, Proto.facePacket(f, 876).length);
        Proto.Reader r = new Proto.Reader(); int n = 0;
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        for (int i = 0; i < 877; i++) for (Proto.Frame x : r.add(Proto.facePacket(f, i))) { assertEquals(n++, Proto.u16(x.data, 0)); o.write(x.data, 2, x.data.length - 2); }
        assertTrue(java.util.Arrays.equals(f, o.toByteArray()));
    }
    /** A face built by the app is read back exactly. */
    @Test public void ownFace() {
        int w = 240, h = 294;
        int[][] f = new int[3][w * h];
        for (int k = 0; k < 3; k++) for (int i = 0; i < w * h; i++) f[k][i] = 0xFF000000 | (i % w > 200 + k * 10 ? 0xF80000 : (i / w % 32) << 3);
        NativeMaker.Glyph[] d = new NativeMaker.Glyph[10];
        for (int i = 0; i < 10; i++) { d[i] = new NativeMaker.Glyph(14, 20, new byte[280]); java.util.Arrays.fill(d[i].a, (byte) 255); }
        byte[] b = new NativeMaker(w, h, 0xFFFFFFFF).pictures(f, 20).number(NativeMaker.STEPS, 100, 200, 70, NativeMaker.CENTRE, d, null, null, null).build(new int[160 * 196], 160, 196);
        NativeFace n = NativeFace.read(b);
        assertTrue(!n.newer);
        assertEquals(3, n.frames.length); assertEquals(w, n.width); assertEquals(h, n.height);
        for (int k = 0; k < 3; k++) for (int i = 0; i < w * 190; i++) assertEquals(NativeMaker.rgb565(f[k][i]), NativeMaker.rgb565(n.frames[k][i]));
        assertEquals(0xFFFFFFFF, n.frames[0][210 * w + 130]);
        assertTrue(NativeFace.read(java.util.Arrays.copyOf(b, b.length - 1)) == null);
    }
    @Test public void movingFace() {
        int[] a = new int[240 * 294], b = new int[240 * 294], small = new int[160 * 189];
        b[0] = 0xFFFFFFFF;
        byte[] f = Proto.photoFace(0, 0xFFFFFFFF, 240, 294, 160, 189, new int[][]{a, b}, small);
        assertEquals(17 + 2 * (2 * a.length + small.length), f.length); assertEquals(2, f[6]);
        assertEquals(0, f[16]); assertEquals(-1, f[16 + 2 * a.length]); assertEquals(-1, f[17 + 2 * a.length]); assertEquals(0, f[18 + 2 * a.length]);
    }
    @Test public void faceFile() {
        byte[] b = Demo.face(0x000000, 0xFFFFFF);
        FaceFile f = FaceFile.read(b);
        assertEquals(240, f.width); assertEquals(280, f.height);
        assertEquals(0xFF000000, f.frames[0][0]); assertEquals(0xFFFFFFFF, f.preview[70 * 240 + 113]);
        assertTrue(FaceFile.read(java.util.Arrays.copyOf(b, b.length - 1)) == null);
        assertTrue(FaceFile.read(new byte[1000]) == null);
        f = FaceFile.read(Demo.moving(b));
        assertEquals(2, f.frames.length); assertEquals(140, f.height);
        int flag = b[5]; b[5] = (byte) 0x8B; assertTrue(FaceFile.read(b) == null); b[5] = (byte) flag;
        b[4] = 1; assertTrue(FaceFile.read(b) == null);
    }
    /** A face without one big background: a coloured box, a small picture and an empty part. */
    @Test public void faceFromPieces() {
        byte[] b = new byte[4 + 60 + 4 + 900];
        b[0] = 3;
        int[][] r = {{0x19, 0, 20, 30, 100, 50, 0xF800, 0}, {9, 1, 40, 40, 30, 30, 64, 68}, {0x17, 10, 0, 0, 0, 0, 0, 0}};
        for (int i = 0; i < 3; i++) {
            int o = 4 + 20 * i; b[o] = (byte) r[i][0]; b[o + 1] = (byte) r[i][1];
            for (int k = 0; k < 4; k++) { b[o + 4 + 2 * k] = (byte) r[i][2 + k]; b[o + 5 + 2 * k] = (byte) (r[i][2 + k] >> 8); }
            for (int k = 0; k < 2; k++) for (int q = 0; q < 4; q++) b[o + 12 + 4 * k + q] = (byte) (r[i][6 + k] >> 8 * q);
        }
        b[66] = (byte) 0xE0; b[67] = 7;                       // colour 1 is green
        b[68] = 1;
        FaceFile f = FaceFile.read(b);
        assertEquals(240, f.width); assertEquals(280, f.height); assertEquals(1, f.frames.length);
        assertEquals(0xFF000000, f.frames[0][0]); assertEquals(0xFFFF0000, f.frames[0][30 * 240 + 20]);
        assertEquals(0xFF00FF00, f.frames[0][40 * 240 + 40]); assertEquals(0xFFFF0000, f.frames[0][40 * 240 + 41]);
        b[44] = 0x1E; b[45] = 12; b[48] = 120; b[50] = 100; b[52] = 10; b[54] = 50;      // an hour hand
        f = FaceFile.read(b);
        assertEquals(0xFFFFFFFF, f.preview[100 * 240 + 120]); assertEquals(0xFF000000, f.frames[0][100 * 240 + 120]);
        b[4] = 0x22; b[24] = 0x22; assertTrue(FaceFile.read(b) == null);
    }
    @Test public void photoFaceCheck() {
        int[] s = {240, 294, 160, 189};
        for (int n = 1; n <= 5; n += 2) {
            byte[] f = Proto.photoFace(1, 0x12FF34, 240, 294, 160, 189, new int[n][240 * 294], new int[160 * 189]);
            assertTrue(Proto.isPhotoFace(f, s)); assertTrue(Proto.isPhotoFace(f, null));
            assertTrue(!Proto.isPhotoFace(java.util.Arrays.copyOf(f, f.length - 1), s)); assertTrue(!Proto.isPhotoFace(f, new int[]{240, 280, 160, 189}));
        }
        assertTrue(!Proto.isPhotoFace(new byte[500], null));
    }
    @Test public void handsAndMidnight() {
        int w = 240, h = 294;
        int[][] hand = new int[16][60 * 60];
        for (int[] a : hand) java.util.Arrays.fill(a, 0xFFFF0000);
        byte[] b = new NativeMaker(w, h, -1).pictures(new int[][]{new int[w * h]}, 6).hand(NativeMaker.MINUTE_HAND, 119, 87, 60, 60, hand).build(new int[160 * 196], 160, 196);
        NativeFace n = NativeFace.read(b);
        assertTrue(!n.newer);
        assertEquals(0xFFFF0000, n.frames[0][100 * w + 150]); assertEquals(0xFF000000, n.frames[0][100 * w + 90]); assertEquals(0xFF000000, n.frames[0][200 * w + 150]);
        int[] m = {1, 127, 8, 0, 0, 0, 0, 0};
        assertTrue(Proto.fillMedicine(m)); assertEquals("[1, 127, 8, 0, 8, 0, 8, 0]", java.util.Arrays.toString(m)); assertTrue(!Proto.fillMedicine(m)); assertTrue(!Proto.fillMedicine(new int[8]));
    }
    @Test public void medicineAndCycle() {
        assertEquals("BC 7B 02 08 01 7F 08 00 14 1E 00 00 BA", Proto.hex(Proto.medicine(new int[]{1, 127, 8, 0, 20, 30, 0, 0})));
        byte[] f = Proto.women(new int[]{1, 2, 5, 28, 9, 30}, 20800);
        assertEquals(19, f.length); assertEquals("BC 6E 02 0E 01 01 02 01 05 1C", Proto.hex(java.util.Arrays.copyOf(f, 10)));
        assertEquals(20800L * 86400, Proto.u32(f, 10)); assertEquals(9 * 3600 + 1800, Proto.u32(f, 14));
        assertEquals(128, Proto.nextPeriod(100, 28, 101)); assertEquals(128, Proto.nextPeriod(100, 28, 128)); assertEquals(156, Proto.nextPeriod(100, 28, 129)); assertEquals(100, Proto.nextPeriod(100, 28, 100));
    }
    @Test public void sleep() {
        byte[] p = new byte[26];
        int a = 1798000000, b = a + 5400;
        for (int i = 0; i < 4; i++) { p[12 + i] = (byte) (a >> 8 * i); p[16 + i] = (byte) (b >> 8 * i); }
        p[20] = 1; p[21] = 60; p[22] = 2; p[23] = 30;
        assertEquals("[" + a + ", " + b + ", 1, 60, 2, 30]", java.util.Arrays.toString(Proto.sleep(p)));
        assertTrue(Proto.sleep(new byte[]{0}) == null);
    }
    @Test public void splitPacketsAndNoise() {
        byte[] f = Proto.frame(Proto.FIRMWARE, 3, "NJY-N4Q-1.1.7".getBytes());
        Proto.Reader r = new Proto.Reader();
        assertTrue(r.add(new byte[]{1, 2, f[0], f[1], f[2]}).isEmpty());
        byte[] rest = java.util.Arrays.copyOfRange(f, 3, f.length);
        assertEquals("NJY-N4Q-1.1.7", Proto.text(r.add(rest).get(0).data));
        assertTrue(!r.pending());
        byte[] bad = f.clone(); bad[5]++;
        assertTrue(r.add(bad).isEmpty());
        assertEquals(1, r.add(f).size());
    }
}
