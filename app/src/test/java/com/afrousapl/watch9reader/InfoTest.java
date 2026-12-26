package com.afrousapl.watch9reader;

import static org.junit.Assert.*;
import org.junit.Test;

public class InfoTest {
    private static Info read(int... p) { byte[] b = new byte[p.length]; for (int i = 0; i < b.length; i++) b[i] = (byte) p[i]; return Info.read(b); }
    @Test public void twoBanks() {
        Info i = read(9, 1, 0, 1, 0, 16, 0, 0, 0x57, 0x05, 0, 0); assertEquals(Info.Banks.YES, i.banks); assertEquals(0, i.active);        // 01 01 01 11, 01 01
        i = read(9, 1, 0, 1, 0, 16, 0, 0, 0xAB, 0, 0, 0); assertEquals(Info.Banks.YES, i.banks); assertEquals(1, i.active);
        i = read(9, 1, 0, 1, 0, 16, 0, 0, 0, 0, 0, 0x80); assertEquals(Info.Banks.YES, i.banks); assertEquals(1, i.active);
        i = read(9, 1, 0, 1, 0, 16, 0, 0, 0x09, 0, 0, 0); assertEquals(Info.Banks.YES, i.banks); assertEquals("mixed", -1, i.active);
        i = read(5, 0, 0xF1); assertEquals(Info.Banks.YES, i.banks); assertEquals(0, i.active);
        i = read(5, 0, 0xF0); assertEquals(Info.Banks.YES, i.banks); assertEquals(1, i.active);
    }
    @Test public void oneBank() {
        assertEquals(Info.Banks.NO, read(9, 1, 0, 1, 0, 16, 0, 0, 0xFF, 0x0F, 0, 0).banks); assertEquals(Info.Banks.NO, read(5, 0, 0xFF, 1).banks);
    }
    @Test public void neverGuesses() {
        for (Info i : new Info[]{Info.read(null), read(), read(9), read(9, 1, 0), read(9, 1, 0, 1, 0, 16, 0, 0, 0, 0, 0, 0), read(9, 2, 0, 1, 0, 16, 0, 0, 1, 1, 1, 1), read(9, 1, 0, 1, 0, 16, 0, 0, 1)}) { assertEquals(Info.Banks.UNKNOWN, i.banks); assertTrue(i.verdict().startsWith("Not clear")); }
    }
    @Test public void letters() { assertEquals("Watch 9", Info.text("Watch 9\0".getBytes())); assertEquals("", Info.text(new byte[]{1, 65})); assertEquals("0A FF", Info.hex(new byte[]{10, -1})); }
}
