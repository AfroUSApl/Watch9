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
