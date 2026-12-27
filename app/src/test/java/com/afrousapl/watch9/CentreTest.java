package com.afrousapl.watch9;

import static org.junit.Assert.*;
import org.junit.Test;

public class CentreTest {
    /** The chosen spot ends in the middle, and no edge of the picture comes into view. */
    @Test public void spotGoesToTheMiddle() {
        java.util.Random r = new java.util.Random(9); int done = 0;
        for (int i = 0; i < 20000; i++) {
            float w = 200 + r.nextInt(900), h = w * (1 + r.nextFloat() / 2), pw = 100 + r.nextInt(2000), ph = 100 + r.nextInt(2000), min = Math.max(w / pw, h / ph), s = min * (1 + r.nextFloat() * 2);
            float x = (w - pw * s) * r.nextFloat(), y = (h - ph * s) * r.nextFloat(), ax = w * r.nextFloat(), ay = h * r.nextFloat(), px = (ax - x) / s, py = (ay - y) / s;
            float[] a = Centre.on(w, h, pw, ph, x, y, s, min * 6, ax, ay);
            if (a == null) continue;
            done++;
            assertTrue(a[0] >= s && a[0] <= min * 6);
            assertEquals(w / 2, a[1] + px * a[0], .1); assertEquals(h / 2, a[2] + py * a[0], .1);
            assertTrue(a[1] < .1 && a[2] < .1 && a[1] + pw * a[0] > w - .1 && a[2] + ph * a[0] > h - .1);
        }
        assertTrue("only " + done, done > 10000);
    }
    @Test public void middleStaysAndEdgeIsRefused() {
        assertArrayEquals(new float[]{1, 0, 0}, Centre.on(240, 294, 240, 294, 0, 0, 1, 6, 120, 147), .001f);
        assertNull(Centre.on(240, 294, 240, 294, 0, 0, 1, 6, 2, 147));
        assertNull(Centre.on(240, 294, 240, 294, 0, 0, 1, 6, 0, 0));
    }
}
