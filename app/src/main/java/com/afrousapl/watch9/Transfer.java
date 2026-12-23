package com.afrousapl.watch9;

/** Decides which packet of a face goes next. No Android code here, so it is tested against a pretend watch.
 * Read from firmware 1.1.7: the watch expects packets in order. When another one comes it answers {1, last good} ONCE and then stays silent until the right one arrives,
 * which it answers with {6, number}: go on. After about 3 seconds without a packet it gives up with {4}. {0} is success, {3} means that it is not receiving, {7} at the start that the face is too big.
 * A phone may take packets much faster than it sends them: a Galaxy S5 took 419 in 15 s and needed 53 s to send them, 8 a second, so the wait at the end grows with the face. */
final class Transfer {
    static final int RUN = 0, DONE = 1, AGAIN = 2, FAILED = 3;
    private static final int RESEND = 1200, LAST = 2500, SILENCE = 60_000, SLOWEST = 250;   // ms; SLOWEST is for one packet
    final byte[] face; final int packets;
    String why = "";
    private int at = -1, wanted, lost;
    private boolean waiting, one, complete;           // waiting for {6}; one packet may go out all the same
    private long moved, sent;
    private final long patience;
    Transfer(byte[] face, long now) { this.face = face; packets = Proto.facePackets(face); moved = sent = now; patience = 30_000; }

    boolean started() { return at >= 0; }
    boolean allSent() { return complete; }
    int lost() { return lost; }
    int percent() { return at < 0 ? 0 : Math.min(99, at * 100 / packets); }
    /** The next packet to write, or null when there is nothing to do now. */
    byte[] next(long now) {
        if (at < 0 || at >= packets || waiting && !one) return null;
        one = false; sent = now;
        if (!waiting && !complete) moved = now;   // sending the last packet again is no progress
        if (at + 1 >= packets) complete = true;
        return Proto.facePacket(face, at++);
    }
    /** The phone did not take the packet that next() gave, so it must go again. */
    void refused() { at--; if (waiting) one = true; }

    int reply(int cmd, byte[] p, long now) {
        if (cmd == Proto.FACE_START) { if (at < 0) { at = 0; moved = sent = now; } return RUN; }
        if (cmd != Proto.FACE_END || p.length == 0) return RUN;
        int code = p[0] & 255, n = p.length >= 3 ? Proto.u16(p, 1) : -1;
        if (code == 0 && !complete || at < 0 && (code == 1 || code == 3 || code == 4 || code == 6)) return RUN;   // a late answer about the face before this one
        moved = now;
        if (code == 0) return DONE;
        if (code == 7) { why = "This face is too big for the watch."; return FAILED; }
        if (at < 0) { why = "The watch refused the face (code " + code + ")"; return FAILED; }
        if (code == 1 && n >= 0) {
            if (++lost > 200 + packets / 5) { why = "Too many packets were lost. Move the watch closer and try again."; return FAILED; }
            wanted = Math.min(packets - 1, n + 1); at = wanted; waiting = one = true;
            return RUN;
        }
        if (code == 6) { if (waiting) { waiting = one = false; at = n >= 0 && n < packets ? n + 1 : wanted + 1; } return RUN; }
        why = code == 4 ? "The watch stopped waiting for the phone." : code == 3 ? "The watch stopped receiving. Look at the watch: the face may be there already." : "The watch refused the face (code " + code + ")";
        return code == 4 || code == 3 && !complete ? AGAIN : FAILED;
    }
    /** To be called about twice a second. */
    int tick(long now) {
        if (at < 0) { if (now - moved < patience) return RUN; why = "The watch did not answer. Nothing was changed."; return FAILED; }
        if (now - moved > (complete ? SILENCE + (long) packets * SLOWEST : SILENCE)) { why = "The watch did not confirm the face. Look at the watch: it may be there already. If not, try again."; return FAILED; }
        if (waiting && !one && now - sent > RESEND) {
            // {1, 0} can mean that packet 0 arrived or that nothing did, so both are tried in turn.
            if (wanted <= 1) wanted = 1 - wanted;
            at = wanted; one = true;
        } else if (!waiting && at >= packets && now - sent > LAST) at = packets - 1;
        return RUN;
    }
}
