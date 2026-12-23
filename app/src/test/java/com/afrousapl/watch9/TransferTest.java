package com.afrousapl.watch9;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

/** Sends faces to a pretend watch with the rules of firmware 1.1.7, over a bad connection. */
public class TransferTest {
    private static final class Watch {
        final int count; int expected, good, complained = 0xFFFF; boolean on = true; long last; final List<byte[]> got = new ArrayList<>();
        final ArrayDeque<Object[]> out = new ArrayDeque<>();
        Watch(int n, long now) { count = n; last = now; }
        void say(long now, int... b) { byte[] p = new byte[3]; for (int i = 0; i < b.length; i++) p[i] = (byte) b[i]; out.add(new Object[]{now, p}); }
        void packet(byte[] f, long now) {
            int i = Proto.u16(f, 4);
            if (!on) { say(now, 3); return; }
            if (i != expected) { if (complained != expected) { say(now, 1, good & 255, good >> 8); complained = expected; } return; }
            if (complained == i) say(now, 6, complained & 255, complained >> 8);
            got.add(Arrays.copyOfRange(f, 6, f.length - 1)); good = expected++; last = now;
            if (expected == count) { on = false; say(now, 0); }
        }
        void tick(long now) { if (on && now - last > 3000) { on = false; say(now, 4); } }
    }
    /** Returns the outcome; the pretend phone writes one packet every 'pace' ms and holds up to 'backlog' packets. */
    private static int run(Random r, int size, double loss, double refuse, int pace, int backlog, boolean check) {
        byte[] face = new byte[size]; r.nextBytes(face);
        long now = 0; Transfer t = new Transfer(face, now); Watch w = new Watch(t.packets, now);
        t.reply(Proto.FACE_START, new byte[]{0}, now);
        ArrayDeque<byte[]> air = new ArrayDeque<>(); long free = 0, arrive = 0;
        for (; now < 3_600_000; now += 10) {
            if (now >= free && air.size() < backlog) { byte[] p = t.next(now); if (p != null) { free = now + 20; if (r.nextDouble() < refuse) { t.refused(); free = now + 500; } else air.add(p); } }
            if (now >= arrive && !air.isEmpty()) { arrive = now + pace; byte[] p = air.poll(); if (r.nextDouble() >= loss) w.packet(p, now); }
            w.tick(now);
            while (!w.out.isEmpty() && (long) w.out.peek()[0] + 60 <= now) {
                int s = t.reply(Proto.FACE_END, (byte[]) w.out.poll()[1], now);
                if (s != Transfer.RUN) {
                    if (s == Transfer.DONE && check) { int n = 0; for (byte[] b : w.got) { assertArrayEquals(Arrays.copyOfRange(face, n, n + b.length), b); n += b.length; } assertEquals(size, n); }
                    return s;
                }
            }
            if (now % 500 == 0 && t.tick(now) != Transfer.RUN) return Transfer.FAILED;
        }
        return Transfer.FAILED;
    }
    @Test public void goodConnection() { Random r = new Random(1); for (int k = 0; k < 20; k++) assertEquals(Transfer.DONE, run(r, 1000 + r.nextInt(300_000), 0, 0, 10, 4, true)); }
    @Test public void lostPackets() {
        Random r = new Random(2); int done = 0, all = 300;
        for (int k = 0; k < all; k++) if (run(r, 20_000 + r.nextInt(280_000), .01 * r.nextInt(4), .003, 10 + r.nextInt(50), 1 + r.nextInt(8), true) == Transfer.DONE) done++;
        System.out.println("lost packets: " + done + " of " + all + " arrived");
        assertTrue("arrived " + done, done >= all * 97 / 100);
    }
    @Test public void slowPhone() { Random r = new Random(3); for (int k = 0; k < 10; k++) assertEquals(Transfer.DONE, run(r, 600_000, 0, .001, 120, 30, true)); }
    @Test public void silentWatch() {
        Transfer t = new Transfer(new byte[1000], 0);
        assertEquals(Transfer.RUN, t.tick(9_000)); assertEquals(Transfer.FAILED, t.tick(11_000));
        t = new Transfer(new byte[1000], 0); t.reply(Proto.FACE_START, new byte[]{0}, 0);
        while (t.next(0) != null) { }
        assertEquals(Transfer.RUN, t.tick(50_000)); assertEquals(Transfer.FAILED, t.tick(61_000));
    }
}
