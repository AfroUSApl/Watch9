package com.afrousapl.watch9;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.Locale;

/** Makes a watch face from a photo and sends it. Only pictures are sent, never program code. */
public class FaceActivity extends Base {
    private static final int[] COLORS = {0xFFFFFFFF, 0xFF000000, 0xFFD9F23C, 0xFFF3CDC9, 0xFFFF5FA2, 0xFFFF9F1C, 0xFF2EC4F1, 0xFF3DDC84, 0xFFE53935};
    private static final String[] PLACES = {"Top right", "Bottom left", "No clock"};
    private int w = 240, h = 294, sw = 160, sh = 189, color = COLORS[0], place;
    private Preview preview;
    private boolean saved;
    private Button nextFrame;
    private int frameNo;
    private Bitmap[] moving = {};      // every picture of a moving face, at most five
    private CheckBox move;
    // ---- own layout: the parts can be put anywhere, and the face is built in the watch's own format
    private CheckBox free;
    private LinearLayout partList;
    private Button timeSize;
    private int bigness = 1;
    private RadioGroup places; private TextView placesHint;
    private static final int[] SIZES = {38, 50, 64};
    private static final int SMALL = 21, LABEL = 13, MOST = 12;
    private static final String[] DAYS = {"SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT"};
    /** One movable part, measured in the pixels of the watch. */
    private static final class Part {
        final String name, label, sample; final int code; float x, y; int w, h; boolean on;
        Part(String name, int code, String label, String sample, boolean on) { this.name = name; this.code = code; this.label = label.isEmpty() ? "" : L.t(label + "|face"); this.sample = sample; this.on = on; }
    }
    private final Part time = new Part("Time (digital)", NativeMaker.TIME, "", "10:09", true), date = new Part("Date", NativeMaker.DAY, "", "23", true),
            sky = new Part("Weather", 0, "", "", false), distance = new Part("Distance", NativeMaker.DISTANCE, "KM", "4.36", false);
    private final Part[] parts = {time, date, new Part("Steps", NativeMaker.STEPS, "STEPS", "6825", true), new Part("Battery", NativeMaker.BATTERY, "BATTERY", "80", true),
            new Part("Heart rate", NativeMaker.HEART, "HEART", "72", false), new Part("Calories", NativeMaker.KCAL, "KCAL", "236", false), distance, new Part("Seconds", NativeMaker.SECONDS, "", "52", false),
            new Part("Temperature", NativeMaker.TEMPERATURE, "", "12", false), sky};
    private static final int[] SPEEDS = {3, 6, 12, 20};     // pictures a second
    private static final String[] SPEED_NAMES = {"slow", "normal", "fast", "very fast"};
    private int speed = 1;
    private Button speedButton;

    // ---- clock hands
    private CheckBox analog, timeBox, secondBox;
    private LinearLayout handBox;
    private int handColor = COLORS[0], secondColor = 0xFFE53935, handStyle, marks = 1;
    private static final String[] HANDS = {"classic", "bold", "thin"}, MARKS = {"none", "lines", "numbers"};
    private boolean hands() { return analog != null && analog.isChecked() && own(); }
    private static int edge(int c) { return Color.red(c) * 3 + Color.green(c) * 6 + Color.blue(c) > 1100 ? 0xB0000000 : 0xB0FFFFFF; }
    /** How far a hand reaches from the middle, in watch pixels. */
    private int reach(int kind) { return Math.round(w * (kind == NativeMaker.HOUR_HAND ? .25f : kind == NativeMaker.MINUTE_HAND ? .39f : .43f)); }
    private static final int TAIL = 24, SKY = 40;
    /** Draws a hand pointing up from 0, 0, with a thin edge so that it can be seen on any picture. */
    private void drawHand(Canvas c, int kind) {
        int r = reach(kind), col = kind == NativeMaker.SECOND_HAND ? secondColor : handColor;
        Path p = new Path();
        float t = kind == NativeMaker.SECOND_HAND ? 1.2f : (kind == NativeMaker.HOUR_HAND ? 1.25f : 1) * (handStyle == 0 ? 3.6f : handStyle == 1 ? 4.6f : 1.8f);
        if (kind == NativeMaker.SECOND_HAND) { p.addRect(-t, -r, t, 18, Path.Direction.CW); p.addCircle(0, 0, 4.5f, Path.Direction.CW); }
        else {
            if (handStyle == 0) { p.moveTo(-t, 8); p.lineTo(-t, -r * .7f); p.lineTo(0, -r); p.lineTo(t, -r * .7f); p.lineTo(t, 8); p.close(); }
            else p.addRoundRect(-t, -r, t, 8, t, t, Path.Direction.CW);
            Path hub = new Path(); hub.addCircle(0, 0, 6.5f, Path.Direction.CW); p.op(hub, Path.Op.UNION);
        }
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(2); q.setStrokeJoin(Paint.Join.ROUND); q.setColor(edge(col)); c.drawPath(p, q);
        q.setStyle(Paint.Style.FILL); q.setColor(col); c.drawPath(p, q);
    }
    private static int[] picture(int w, int h, java.util.function.Consumer<Canvas> draw) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        draw.accept(new Canvas(b));
        int[] px = new int[w * h]; b.getPixels(px, 0, w, 0, 0, w, h); b.recycle();
        return px;
    }
    /** The watch's 13 kinds of weather: 1 clear, 2 partly cloudy, 3 overcast, 4 showers, 5 thunder, 6 light rain, 7 rain, 8 sleet, 9 snow, 11 dust, 12 fog. 0 and 10 are not known. */
    private static void drawSky(Canvas c, int kind) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (kind == 11 || kind == 12) {
            p.setColor(kind == 12 ? 0xFFD5DDE3 : 0xFFE0B870); p.setStrokeWidth(3.5f);
            float[][] l = {{9, 10, 31}, {5, 18, 27}, {12, 26, 35}, {7, 34, 28}};
            for (float[] q : l) c.drawLine(q[0], q[1], q[2], q[1], p);
            return;
        }
        if (kind == 1 || kind == 2 || kind == 4) {
            float x = kind == 1 ? 20 : 26, y = kind == 1 ? 20 : 13, r = kind == 1 ? 8.5f : 6.5f;
            p.setColor(0xFFFFC52E); c.drawCircle(x, y, r, p); p.setStrokeWidth(2.5f);
            for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; float s = (float) Math.sin(a), k = (float) Math.cos(a); c.drawLine(x + s * (r + 3.5f), y + k * (r + 3.5f), x + s * (r + 6), y + k * (r + 6), p); }
            if (kind == 1) return;
        }
        float d = kind == 2 ? 6 : kind == 0 || kind == 3 || kind == 10 ? 4 : 0;
        p.setColor(kind == 2 || kind == 4 ? 0xFFF1F5F8 : kind == 5 || kind == 7 ? 0xFFAFBDC9 : 0xFFD5DDE3);
        c.drawCircle(12, 19 + d, 7, p); c.drawCircle(20, 15 + d, 8.5f, p); c.drawCircle(28.5f, 19.5f + d, 6.5f, p); c.drawRoundRect(5, 17 + d, 35, 26 + d, 6, 6, p);
        p.setStrokeWidth(2.6f); p.setColor(0xFF45B4F5);
        if (kind == 4 || kind == 6) { c.drawLine(14, 30, 12, 35, p); c.drawLine(26, 30, 24, 35, p); }
        if (kind == 7) for (int i = 0; i < 4; i++) c.drawLine(10 + 7 * i, 30, 8 + 7 * i, 37, p);
        if (kind == 8) { c.drawLine(12, 30, 10, 36, p); c.drawLine(28, 30, 26, 36, p); p.setColor(Color.WHITE); c.drawCircle(19.5f, 34, 2.4f, p); }
        if (kind == 9) { p.setColor(Color.WHITE); c.drawCircle(11, 31.5f, 2.4f, p); c.drawCircle(20, 35.5f, 2.4f, p); c.drawCircle(29, 31.5f, 2.4f, p); }
        if (kind == 5) { p.setColor(0xFFFFC52E); Path q = new Path(); q.moveTo(22, 23); q.lineTo(14, 32); q.lineTo(19.5f, 32); q.lineTo(17, 39); q.lineTo(26, 29); q.lineTo(20.5f, 29); q.close(); c.drawPath(q, p); }
    }
    private int[] allHands() { return secondBox.isChecked() ? new int[]{NativeMaker.HOUR_HAND, NativeMaker.MINUTE_HAND, NativeMaker.SECOND_HAND} : new int[]{NativeMaker.HOUR_HAND, NativeMaker.MINUTE_HAND}; }
    /** The marks around the dial, for pictures that have none. */
    private void drawMarks(Canvas c) {
        if (marks == 0) return;
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG), n = letters(24);
        q.setStrokeCap(Paint.Cap.ROUND);
        float r = w * .47f, cx = w / 2f, cy = h / 2f;
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 60; i++) {
            boolean hour = i % 5 == 0;
            double a = i * Math.PI / 30; float sx = (float) Math.sin(a), sy = -(float) Math.cos(a);
            if (hour && marks == 2) {
                float x = cx + sx * (r - 12), y = cy + sy * (r - 12) + 8.5f; String s = "" + (i == 0 ? 12 : i / 5);
                n.setStyle(pass == 0 ? Paint.Style.STROKE : Paint.Style.FILL); n.setStrokeWidth(2.5f); n.setColor(pass == 0 ? edge(handColor) : handColor); c.drawText(s, x, y, n);
            } else {
                float in = r - (hour ? 13 : 5); q.setStrokeWidth((hour ? 4 : 1.4f) + (pass == 0 ? 2 : 0)); q.setColor(pass == 0 ? edge(handColor) : handColor);
                if (hour || marks == 1) c.drawLine(cx + sx * in, cy + sy * in, cx + sx * r, cy + sy * r, q);
            }
        }
    }
    /** A row of colours to choose from. */
    private void colours(LinearLayout to, String title, int ink, java.util.function.IntSupplier get, java.util.function.IntConsumer set) {
        TextView t = new TextView(this); t.setText(L.t(title)); t.setTextColor(ink); t.setPadding(0, dp(8), 0, 0); to.addView(t, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout row = new LinearLayout(this); to.addView(row, new LinearLayout.LayoutParams(-1, dp(52)));
        for (int c : COLORS) {
            View s = new View(this); s.setTag(c); s.setContentDescription(L.t(title) + String.format(" #%06X", c & 0xFFFFFF));
            s.setOnClickListener(x -> { set.accept(c); paint(row, c); preview.invalidate(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1); p.setMargins(dp(3), dp(6), dp(3), dp(6)); row.addView(s, p);
        }
        paint(row, get.getAsInt());
    }

    private static Paint letters(int size) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); p.setTextSize(size); p.setTextAlign(Paint.Align.CENTER); p.setColor(Color.WHITE); return p; }
    private static int digit(int size) { Paint p = letters(size); float m = 0; for (char c = '0'; c <= '9'; c++) m = Math.max(m, p.measureText("" + c)); return (int) Math.ceil(m) + 1; }
    private static int tall(int size) { return Math.round(size * .82f); }
    private static int wide(char c, int size) { int d = digit(size); return c == ':' || c == '.' || c == '°' ? d / 2 : c == '-' ? d * 2 / 3 : d; }
    private int size(Part p) { return p == time ? SIZES[bigness] : SMALL; }
    private int daysWide() { Paint p = letters(SMALL); float m = 0; for (String d : DAYS) m = Math.max(m, p.measureText(L.t(d + "|face"))); return (int) Math.ceil(m) + 2; }
    private void arrange() {
        int s = digit(SMALL);
        for (Part p : parts) {
            p.h = tall(size(p)) + (p.label.isEmpty() ? 0 : LABEL + 1);
            p.w = p == time ? 4 * digit(SIZES[bigness]) + digit(SIZES[bigness]) / 2 : p == date ? 2 * s + 6 + daysWide()
                    : p.code == NativeMaker.SECONDS ? 2 * s : p.code == NativeMaker.TEMPERATURE ? 3 * s + s / 2 : p.code == NativeMaker.HEART ? 3 * s : p.code == NativeMaker.KCAL ? 4 * s : p.code == NativeMaker.STEPS ? 5 * s : 4 * s + s / 2;
            if (p == sky) p.w = p.h = SKY;
            if (!p.label.isEmpty()) p.w = Math.max(p.w, (int) Math.ceil(letters(LABEL).measureText(p.label)) + 2);
            p.x = Math.max(0, Math.min(w - p.w, p.x)); p.y = Math.max(0, Math.min(h - p.h, p.y));
        }
    }
    private void startLayout() {
        arrange();
        time.x = w - time.w - 16; time.y = 22; date.x = w - date.w - 18; date.y = 28 + time.h;
        for (int i = 2; i < parts.length; i++) { Part p = parts[i]; p.x = i % 2 == 0 ? 24 : w - p.w - 24; p.y = h - 58 - (i / 2 - 1) * (i < 8 ? 38 : 34); }
        arrange();
    }
    private static NativeMaker.Glyph glyph(String s, int w, int size) {
        int h = tall(size);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(b).drawText(s, w / 2f, h - size * .05f, letters(size));
        int[] px = new int[w * h]; b.getPixels(px, 0, w, 0, 0, w, h); b.recycle();
        byte[] a = new byte[px.length];
        for (int i = 0; i < a.length; i++) a[i] = (byte) (px[i] >>> 24);
        return new NativeMaker.Glyph(w, h, a);
    }
    private static NativeMaker.Glyph[] digits(int size) { NativeMaker.Glyph[] g = new NativeMaker.Glyph[10]; for (int i = 0; i < 10; i++) g[i] = glyph("" + i, digit(size), size); return g; }
    /** Draws the parts in watch pixels: with sample values for the preview, or only the small words that never change. */
    private void drawParts(Canvas c, boolean numbers) {
        if (hands()) drawMarks(c);
        Paint word = letters(LABEL); word.setColor(color);
        for (Part p : parts) {
            if (!p.on) continue;
            if (p == sky) { if (numbers) { c.save(); c.translate(p.x, p.y); drawSky(c, 2); c.restore(); } continue; }
            if (!p.label.isEmpty() && (numbers || p != distance)) c.drawText(p.label, p.x + p.w / 2f, p.y + LABEL - 2, word);
            int z = size(p), all = 0;
            Paint q = letters(z); q.setColor(color);
            float base = p.y + p.h - z * .05f, x = p.x;
            if (p.code == NativeMaker.BATTERY) c.drawText("%", p.x + 3 * digit(z) + digit(z) * .75f, base, q);     // never changes, so it is part of the picture
            if (p.code == NativeMaker.TEMPERATURE) c.drawText("°", p.x + 3 * digit(z) + digit(z) * .25f, base, q);
            if (!numbers) continue;
            for (char k : p.sample.toCharArray()) all += wide(k, z);
            if (p.code == NativeMaker.BATTERY || p.code == NativeMaker.TEMPERATURE) x += 3 * digit(z) - all; else if (!p.label.isEmpty()) x += (p.w - all) / 2f;
            for (char k : p.sample.toCharArray()) { int cw = wide(k, z); c.drawText("" + k, x + cw / 2f, base, q); x += cw; }
            if (p == date) c.drawText(L.t("WED|face"), x + 6 + daysWide() / 2f, base, q);
        }
        if (numbers && hands()) for (int kind : allHands()) {      // ten past ten
            c.save(); c.translate(w / 2f, h / 2f); c.rotate(kind == NativeMaker.HOUR_HAND ? 304.5f : kind == NativeMaker.MINUTE_HAND ? 54 : 210); drawHand(c, kind); c.restore();
        }
    }
    /** The pictures to use when only so many fit. */
    private static int[][] fewer(int[][] all, int n) { int[][] a = new int[n][]; for (int i = 0; i < n; i++) a[i] = all[i * all.length / n]; return a; }
    private byte[] ownFace(int[][] given) {
        int[][] pictures = new int[given.length][];
        for (int k = 0; k < given.length; k++) {
            Bitmap b = Bitmap.createBitmap(given[k], w, h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true);
            drawParts(new Canvas(b), false); pictures[k] = new int[w * h]; b.getPixels(pictures[k], 0, w, 0, 0, w, h); b.recycle();
        }
        NativeMaker m = new NativeMaker(w, h, color).pictures(pictures, SPEEDS[speed]);
        int s = digit(SMALL);
        for (Part p : parts) {
            if (!p.on) continue;
            if (p == sky) {
                int[][] all = new int[13][];
                for (int i = 0; i < 13; i++) { int k = i; all[i] = picture(SKY, SKY, c -> drawSky(c, k)); }
                m.choice(NativeMaker.WEATHER, (int) p.x, (int) p.y, SKY, SKY, all); continue;
            }
            int z = size(p), x = (int) p.x, y = (int) p.y + p.h - tall(z);
            boolean warm = p.code == NativeMaker.TEMPERATURE, battery = warm || p.code == NativeMaker.BATTERY;     // both end at a fixed sign
            m.number(p.code, x, y, p == date ? 2 * s : battery ? 3 * s : p.w, battery ? NativeMaker.RIGHT : p.label.isEmpty() ? NativeMaker.LEFT : NativeMaker.CENTRE, digits(z), warm ? glyph("-", wide('-', z), z) : null,
                    p == distance ? glyph(".", wide('.', z), z) : null, p == time ? glyph(":", wide(':', z), z) : null);
            if (p == date) { NativeMaker.Glyph[] g = new NativeMaker.Glyph[7]; for (int i = 0; i < 7; i++) g[i] = glyph(L.t(DAYS[i] + "|face"), daysWide(), SMALL); m.weekday(x + 2 * s + 6, y, g); }
            if (p == distance) { NativeMaker.Glyph km = glyph(L.t("KM|face"), p.w, LABEL), mi = glyph(L.t("MI|face"), p.w, LABEL); m.choice(NativeMaker.DISTANCE_UNIT, x, (int) p.y + LABEL - 2 - tall(LABEL), km, km, mi, mi); }
        }
        if (hands()) for (int kind : allHands()) {
            // The middle of the dial is at (w - 1) / 2 and h / 2: that is where the watch's own mirroring puts it.
            int up = reach(kind) + 3, hw = TAIL + up, hh = up + TAIL;
            int[][] all = new int[NativeMaker.HAND_PICTURES][];
            for (int i = 0; i < all.length; i++) { int k = i; all[i] = picture(hw, hh, c -> { c.translate(TAIL + .5f, up); c.rotate(6 * k); drawHand(c, kind); }); }
            m.hand(kind, w / 2 - 1 - TAIL, h / 2 - up, hw, hh, all);
        }
        Bitmap b = Bitmap.createBitmap(given[0], w, h, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true);
        drawParts(new Canvas(b), true);
        int pw = w * 2 / 3, ph = h * 2 / 3;
        Bitmap q = Bitmap.createScaledBitmap(b, pw, ph, true);
        int[] px = new int[pw * ph]; q.getPixels(px, 0, pw, 0, 0, pw, ph);
        return m.build(px, pw, ph);
    }
    /** Builds the face with as many pictures as fit in the size of the largest known face. */
    private byte[] biggest(int[][] pictures) {
        byte[] f = null;
        for (int n = pictures.length; n >= 1; n = n > 8 ? n - 2 : n - 1) { f = ownFace(fewer(pictures, n)); if (f.length <= NativeMaker.MAX_BYTES) { WatchService.log("Own face built: " + f.length + " bytes, pictures: " + n + " of " + pictures.length); return f; } }
        return f;
    }
    private void speedText() { speedButton.setText(L.t("Moving speed: " + SPEED_NAMES[speed] + ". Tap to change")); }
    /** The hands turn around the middle of the screen. This lets the user point at the middle of the dial in the picture. */
    private void aim(boolean on) {
        if (on == preview.aiming) return;
        preview.aiming = on; preview.ax = preview.getWidth() / 2f; preview.ay = preview.getHeight() / 2f; preview.invalidate();
        aimDone.setVisibility(on ? View.VISIBLE : View.GONE);
        state.setText(L.t(on ? "Drag the cross to the middle of the dial in the picture." : "Drag to move, pinch to zoom."));
        if (on) page.smoothScrollTo(0, 0);
    }
    private boolean own() { return free != null && free.isChecked(); }
    private void layoutMode() {
        boolean on = own();
        partList.setVisibility(on ? View.VISIBLE : View.GONE); places.setVisibility(on ? View.GONE : View.VISIBLE);
        placesHint.setText(L.t(on ? "Drag each part to where you want it. To move the picture, drag an empty spot or pinch." : "The watch draws the clock itself and only knows these places. If it covers something, move or flip the picture."));
        preview.invalidate();
        if (on && preview.photo != null && (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) try {   // test builds only: keep the file to check it
            int[][] many = new int[Math.max(1, moving.length)][];
            for (int k = 0; k < many.length; k++) { if (moving.length > 1) show(k); many[k] = pixels(w, h, false); }
            boolean[] was = new boolean[parts.length];
            for (int k = 0; k < was.length; k++) { was[k] = parts[k].on; parts[k].on = true; }
            byte[] b = biggest(many);
            for (int k = 0; k < was.length; k++) parts[k].on = was[k];
            java.nio.file.Files.write(new java.io.File(getFilesDir(), "built.bin").toPath(), b);
            WatchService.log("Test: built " + b.length + " bytes, read back: " + (NativeFace.read(b) != null) + " " + NativeFace.why);
        } catch (Exception e) { WatchService.log("! Test: " + e); }
    }

    /** Everything that was set here, to open the face again later. */
    private org.json.JSONObject settings(boolean isMoving) {
        org.json.JSONObject o = new org.json.JSONObject(), p = new org.json.JSONObject();
        History.put(o, "own", own()); History.put(o, "analog", hands()); History.put(o, "second", secondBox.isChecked()); History.put(o, "color", color); History.put(o, "handColor", handColor); History.put(o, "secondColor", secondColor);
        History.put(o, "handStyle", handStyle); History.put(o, "marks", marks); History.put(o, "size", bigness); History.put(o, "speed", speed); History.put(o, "place", place); History.put(o, "moving", isMoving);
        for (Part q : parts) { org.json.JSONObject x = new org.json.JSONObject(); History.put(x, "on", q.on); History.put(x, "x", (double) q.x); History.put(x, "y", (double) q.y); History.put(p, q.name, x); }
        History.put(o, "parts", p);
        return o;
    }
    private static int in(org.json.JSONObject o, String k, int most, int other) { int v = o.optInt(k, other); return v < 0 || v > most ? other : v; }
    /** The settings that the buttons show, read before the buttons are made. */
    private void early(org.json.JSONObject o) {
        color = o.optInt("color", color); handColor = o.optInt("handColor", handColor); secondColor = o.optInt("secondColor", secondColor);
        handStyle = in(o, "handStyle", 2, 0); marks = in(o, "marks", 2, 1); bigness = in(o, "size", 2, 1); speed = in(o, "speed", SPEEDS.length - 1, 1); place = in(o, "place", 2, 0);
    }
    private void late(org.json.JSONObject o) {
        secondBox.setChecked(o.optBoolean("second", true));
        if (o.optBoolean("analog")) analog.setChecked(true); else if (o.optBoolean("own")) free.setChecked(true);
        org.json.JSONObject p = o.optJSONObject("parts");
        if (p != null) for (int i = 0; i < parts.length; i++) {
            org.json.JSONObject x = p.optJSONObject(parts[i].name);
            if (x == null) continue;
            boxes[i].setChecked(x.optBoolean("on")); parts[i].x = (float) x.optDouble("x", parts[i].x); parts[i].y = (float) x.optDouble("y", parts[i].y);
        }
        arrange(); preview.invalidate();
    }
    private final CheckBox[] boxes = new CheckBox[10];
    private String title = "Photo";
    private WatchService.FaceProgress mine;
    private History.Draft draft(byte[] f, Bitmap look) { return new History.Draft(title, f, look, w, h); }

    private java.io.File whole;        // a complete face made for this watch: sent as it is, nothing to adjust
    private Clip clip;                 // the GIF or video the pictures come from
    private int clipLength, grabbing;
    private LinearLayout part;
    private SeekBar from;
    private TextView partText;
    private Button longer;
    private static final int[] LENGTHS = {500, 1000, 2000, 5000, 10000};
    private final Runnable play = new Runnable() { @Override public void run() {
        if (moving.length < 2 || whole == null && !move.isChecked()) return;
        show(frameNo + 1); preview.postDelayed(this, whole != null ? 80 : clip != null ? Math.max(60, clipLength / moving.length) : 1000 / moving.length);
    } };
    private TextView state;
    private ProgressBar bar;
    private Button send, choose, aimDone;
    private ScrollView page;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(L.t("Watch face"));
        boolean dark = Ui.dark(this);
        int ink = dark ? 0xFFE8EDEA : 0xFF1C2320;
        if (WatchService.screen != null) { int[] s = WatchService.screen; w = s[0]; h = s[1]; sw = s[2]; sh = s[3]; }
        History.Item sent = getIntent().hasExtra("sent") ? History.find(this, getIntent().getStringExtra("sent")) : null;
        org.json.JSONObject was = sent == null ? null : sent.settings();
        if (was != null) early(was);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(24));
        ScrollView sv = page = new ScrollView(this); sv.setFillViewport(true); sv.setBackgroundColor(Ui.back(this)); sv.addView(root);
        preview = new Preview(this);
        root.addView(preview, new LinearLayout.LayoutParams(dp(240), dp(240) * h / w));
        state = new TextView(this); state.setTextColor(ink); state.setTextSize(15); state.setGravity(Gravity.CENTER); state.setPadding(0, dp(10), 0, dp(6));
        state.setText(L.t("Choose a photo, GIF or video, then drag and pinch to fit it. The clock shows about where the watch will draw its own."));
        root.addView(state, new LinearLayout.LayoutParams(-1, -2));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); bar.setMax(100); bar.setVisibility(View.INVISIBLE);
        root.addView(bar, new LinearLayout.LayoutParams(-1, dp(16)));
        aimDone = Ui.button(this, "Put this spot in the middle", true, v -> { if (preview.centre()) aim(false); else toast("That spot is too close to the edge of the picture"); });
        aimDone.setVisibility(View.GONE); LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, dp(52)); ap.bottomMargin = dp(8); root.addView(aimDone, ap);
        choose = Ui.button(this, "Choose photo, GIF or video", false, v -> {
            try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"}).addCategory(Intent.CATEGORY_OPENABLE), 1); }
            catch (ActivityNotFoundException e) { toast("No photo app found"); }
        });
        root.addView(choose, new LinearLayout.LayoutParams(-1, dp(52)));
        Button frame = Ui.button(this, "", false, null);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, dp(52)); fp.topMargin = dp(8); root.addView(frame, fp); frame.setVisibility(View.GONE);
        nextFrame = frame;
        move = new CheckBox(this); move.setText(L.t("Moving on the watch")); move.setTextColor(ink); move.setTextSize(16); move.setVisibility(View.GONE);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, dp(48)); cp.topMargin = dp(4); root.addView(move, cp);
        move.setOnCheckedChangeListener((v, on) -> { nextFrame.setVisibility(on ? View.GONE : View.VISIBLE); preview.removeCallbacks(play); if (on) preview.post(play); });
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, dp(52)); mp.topMargin = dp(8);
        root.addView(Ui.button(this, "Flip picture left to right", false, v -> { if (preview.photo == null) toast("Choose a photo first"); else preview.flip(); }), mp);
        part = new LinearLayout(this); part.setOrientation(LinearLayout.VERTICAL); part.setVisibility(View.GONE); part.setPadding(0, dp(10), 0, 0);
        partText = new TextView(this); partText.setTextColor(ink); partText.setTextSize(15); part.addView(partText);
        from = new SeekBar(this); from.setContentDescription(L.t("Where to start")); part.addView(from, new LinearLayout.LayoutParams(-1, dp(44)));
        from.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int v, boolean user) { partText(); }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) { grab(false); }
        });
        longer = Ui.button(this, "", false, v -> {
            int next = LENGTHS[0];
            for (int n : LENGTHS) if (n > clipLength) { next = n; break; }
            clipLength = clipLength >= clip.duration ? Math.min(LENGTHS[0], clip.duration) : Math.min(next, clip.duration);
            span(); grab(false);
        });
        part.addView(longer, new LinearLayout.LayoutParams(-1, dp(52)));
        root.addView(part, new LinearLayout.LayoutParams(-1, -2));
        TextView t = new TextView(this); t.setText(L.t("Clock")); t.setTextColor(ink); t.setPadding(0, dp(12), 0, 0); root.addView(t, new LinearLayout.LayoutParams(-1, -2));
        free = new CheckBox(this); free.setText(L.t("My own layout, with live steps and more")); free.setTextColor(ink); free.setTextSize(16); root.addView(free, new LinearLayout.LayoutParams(-1, dp(48)));
        partList = new LinearLayout(this); partList.setOrientation(LinearLayout.VERTICAL); partList.setVisibility(View.GONE); root.addView(partList, new LinearLayout.LayoutParams(-1, -2));
        for (int i = 0; i < parts.length; i += 2) {
            LinearLayout line = new LinearLayout(this); partList.addView(line, new LinearLayout.LayoutParams(-1, dp(44)));
            for (int k = i; k < i + 2; k++) { Part q = parts[k]; CheckBox b1 = new CheckBox(this); b1.setText(L.t(q.name)); b1.setTextColor(ink); b1.setChecked(q.on); boxes[k] = b1; if (q == time) timeBox = b1; b1.setOnCheckedChangeListener((v, on) -> { q.on = on; preview.invalidate(); }); line.addView(b1, new LinearLayout.LayoutParams(0, -1, 1)); }
        }
        analog = new CheckBox(this); analog.setText(L.t("Analog clock hands")); analog.setTextColor(ink); analog.setTextSize(16); root.addView(analog, root.indexOfChild(partList), new LinearLayout.LayoutParams(-1, dp(48)));
        handBox = new LinearLayout(this); handBox.setOrientation(LinearLayout.VERTICAL); handBox.setVisibility(View.GONE); root.addView(handBox, root.indexOfChild(partList), new LinearLayout.LayoutParams(-1, -2));
        secondBox = new CheckBox(this); secondBox.setText(L.t("Second hand")); secondBox.setTextColor(ink); secondBox.setChecked(true); secondBox.setOnCheckedChangeListener((v, on) -> preview.invalidate()); handBox.addView(secondBox, new LinearLayout.LayoutParams(-1, dp(44)));
        LinearLayout two = new LinearLayout(this); handBox.addView(two, new LinearLayout.LayoutParams(-1, dp(52)));
        Button[] hb = new Button[2];
        hb[0] = Ui.button(this, "Hands: " + HANDS[handStyle], false, v -> { handStyle = (handStyle + 1) % 3; hb[0].setText(L.t("Hands: " + HANDS[handStyle])); preview.invalidate(); });
        hb[1] = Ui.button(this, "Dial marks: " + MARKS[marks], false, v -> { marks = (marks + 1) % 3; hb[1].setText(L.t("Dial marks: " + MARKS[marks])); preview.invalidate(); });
        for (int i = 0; i < 2; i++) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1); p.setMarginStart(i == 0 ? 0 : dp(4)); p.setMarginEnd(i == 0 ? dp(4) : 0); two.addView(hb[i], p); }
        LinearLayout.LayoutParams cb = new LinearLayout.LayoutParams(-1, dp(52)); cb.topMargin = dp(8);
        handBox.addView(Ui.button(this, "Centre the dial", false, v -> { if (preview.photo == null) toast("Choose a photo first"); else aim(true); }), cb);
        // Right under the colours of the hands, and above the list of parts, so that it is not missed.
        LinearLayout textBox = new LinearLayout(this); textBox.setOrientation(LinearLayout.VERTICAL); root.addView(textBox, root.indexOfChild(partList), new LinearLayout.LayoutParams(-1, -2));
        colours(textBox, "Colour of text and numbers", ink, () -> color, c -> color = c);
        colours(handBox, "Colour of hands and marks", ink, () -> handColor, c -> handColor = c);
        colours(handBox, "Colour of the second hand", ink, () -> secondColor, c -> secondColor = c);
        analog.setOnCheckedChangeListener((v, on) -> {
            handBox.setVisibility(on ? View.VISIBLE : View.GONE);
            if (!on) aim(false);
            timeBox.setChecked(!on);
            if (on) {      // out of the way of the dial
                date.x = (w - date.w) / 2f; date.y = h * .67f;
                for (int i = 2; i < 4; i++) { parts[i].x = i == 2 ? 22 : w - parts[i].w - 22; parts[i].y = h - 40; }
                arrange();
            }
            if (on && !free.isChecked()) free.setChecked(true); else layoutMode();
        });
        String[] names = {"small", "medium", "large"};
        timeSize = Ui.button(this, "Time size: " + names[bigness] + ". Tap to change", false, v -> { bigness = (bigness + 1) % 3; arrange(); timeSize.setText(L.t("Time size: " + names[bigness] + ". Tap to change")); preview.invalidate(); });
        partList.addView(timeSize, new LinearLayout.LayoutParams(-1, dp(52)));
        speedButton = Ui.button(this, "", false, v -> { speed = (speed + 1) % SPEEDS.length; speedText(); });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(52)); sp.topMargin = dp(8); partList.addView(speedButton, sp); speedText();
        startLayout();
        RadioGroup g = new RadioGroup(this); g.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 3; i++) { RadioButton r = new RadioButton(this); r.setText(L.t(PLACES[i])); r.setId(100 + i); r.setTextColor(ink); g.addView(r, new RadioGroup.LayoutParams(0, dp(48), 1)); }
        g.check(100 + place); g.setOnCheckedChangeListener((x, id) -> { place = id - 100; preview.invalidate(); });
        root.addView(g, new LinearLayout.LayoutParams(-1, -2));
        places = g;
        g.getChildAt(2).setVisibility("Yes".equals(WatchService.features.get("Face without clock")) ? View.VISIBLE : View.GONE);
        t = new TextView(this); t.setText(L.t("The watch draws the clock itself and only knows these places. If it covers something, move or flip the picture.")); t.setTextColor(dark ? 0xFFA9B5AF : 0xFF5C6661); t.setTextSize(13); t.setPadding(0, 0, 0, dp(10)); root.addView(t, new LinearLayout.LayoutParams(-1, -2)); placesHint = t;
        free.setOnCheckedChangeListener((v, on) -> { if (!on && analog.isChecked()) analog.setChecked(false); else layoutMode(); });
        send = Ui.button(this, "Send to watch", true, v -> { aim(false); ask(); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(56)); p.topMargin = dp(12); root.addView(send, p);
        setContentView(sv);
        WatchService.faceListener = mine = (percent, text) -> {
            state.setText(L.t(text)); bar.setProgress(Math.max(0, percent)); bar.setVisibility(percent < 0 ? View.INVISIBLE : View.VISIBLE); send.setEnabled(percent < 0 || percent == 100);
        };
        send.setEnabled(!WatchService.sendingFace());
        String face = getIntent().getStringExtra("face"), test = getIntent().getStringExtra("clip");
        if (test != null && (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) preview.post(() -> onActivityResult(1, RESULT_OK, new Intent().setData(Uri.parse(test))));
        if (was != null) {
            title = sent.name(); saved = true;
            Bitmap[] all = new Bitmap[Math.min(MOST, sent.pictures())];
            for (int k = 0; k < all.length; k++) if ((all[k] = BitmapFactory.decodeFile(sent.picture(k).getPath())) == null) { toast("This face could not be opened"); finish(); return; }
            if (all.length > 1) {
                moving = all; move.setVisibility(View.VISIBLE); nextFrame.setText(frameText()); nextFrame.setOnClickListener(v -> show(frameNo + 1));
            }
            preview.post(() -> { preview.load(all[0]); late(was); if (all.length > 1) move.setChecked(true); state.setText(L.t("Opened with the settings it was sent with. Change what you like and send it.")); });
            return;
        }
        if (face != null) {
            title = Faces.name(new java.io.File(face));
            Bitmap m = BitmapFactory.decodeFile(face);
            java.io.File file = new java.io.File(face);
            int count = Faces.frames(file);
            if (m != null && Faces.original(file).exists()) {
                whole = Faces.original(file);
                for (int i = 0; i < root.getChildCount(); i++) { View v = root.getChildAt(i); if (v != preview && v != state && v != bar && v != send) v.setVisibility(View.GONE); }
                moving = new Bitmap[count];
                for (int k = 0; k < count; k++) { moving[k] = BitmapFactory.decodeFile(Faces.frame(file, k).getPath()); if (moving[k] == null) moving[k] = m; }
                state.setText(L.t("A complete face made for this watch. The time here is only an example."));
                preview.post(() -> { preview.load(m); preview.post(play); });
                return;
            }
            if (m != null && count > 1) {
                int n = Math.min(count, MOST);
                Bitmap[] all = new Bitmap[n];
                boolean ok = true;
                for (int k = 0; k < n; k++) { all[k] = BitmapFactory.decodeFile(Faces.frame(file, k * count / n).getPath()); ok &= all[k] != null && all[k].getWidth() == m.getWidth() && all[k].getHeight() == m.getHeight(); }
                if (ok) {
                    moving = all;
                    nextFrame.setVisibility(View.VISIBLE); nextFrame.setText(frameText());
                    nextFrame.setOnClickListener(v -> show(frameNo + 1));
                    if ("Yes".equals(WatchService.features.get("Video watch face"))) { move.setVisibility(View.VISIBLE); preview.post(() -> move.setChecked(true)); }
                }
            }
            if (m != null) { saved = true; preview.post(() -> { preview.load(m); state.setText(L.t("Drag to move, pinch to zoom. The watch draws its own clock on this picture.")); }); }
        }
    }
    private void span() { from.setMax(Math.max(0, clip.duration - clipLength)); from.setEnabled(clip.duration > clipLength); partText(); }
    private void partText() {
        if (clip == null) return;
        partText.setText(L.t(String.format(L.numbers(), "Part used: %.1f to %.1f of %.1f seconds", from.getProgress() / 1000f, (from.getProgress() + clipLength) / 1000f, clip.duration / 1000f)));
        longer.setText(L.t(String.format(L.numbers(), "Length: %.1f s. Tap to change", clipLength / 1000f)));
    }
    /** Takes five pictures from the chosen part. */
    private void grab(boolean fresh) {
        Clip c = clip;
        if (c == null) return;
        int turn = ++grabbing, at = from.getProgress(), len = clipLength;
        state.setText(L.t("Taking " + MOST + " pictures…")); send.setEnabled(false);
        new Thread(() -> {
            Bitmap[] got = null;
            try { synchronized (c) { got = c.pictures(at, len, MOST); } } catch (Exception | OutOfMemoryError e) { WatchService.log("! Clip: " + e); }
            Bitmap[] all = got;
            runOnUiThread(() -> {
                if (turn != grabbing || isFinishing() || isDestroyed()) return;
                send.setEnabled(!WatchService.sendingFace());
                if (all == null) { state.setText(L.t("Could not read this clip. Try another part or another file.")); return; }
                moving = all; saved = false; frameNo = 0;
                if (fresh) preview.load(all[0]); else show(0);
                boolean can = "Yes".equals(WatchService.features.get("Video watch face"));
                nextFrame.setText(frameText()); nextFrame.setOnClickListener(v -> show(frameNo + 1));
                if (fresh) { move.setVisibility(can ? View.VISIBLE : View.GONE); nextFrame.setVisibility(View.VISIBLE); if (can) move.setChecked(true); }
                state.setText(L.t(can ? "The watch gets " + Proto.MAX_MOVING + " pictures of this part, or up to " + all.length + " with My own layout. Drag to move, pinch to zoom." : "Connect the watch to send a moving face. Now one picture is used."));
            });
        }).start();
    }
    private void noClip() { grabbing++; if (clip != null) { Clip c = clip; clip = null; new Thread(() -> { synchronized (c) { c.close(); } }).start(); } part.setVisibility(View.GONE); }
    private String frameText() { return "Moving face: picture " + (frameNo + 1) + " of " + moving.length + ". Tap for the next"; }
    private void show(int n) {
        if (preview.photo == null || moving.length == 0) return;
        frameNo = n % moving.length;
        preview.photo = preview.flipped ? preview.mirror(moving[frameNo]) : moving[frameNo]; preview.invalidate();
        nextFrame.setText(frameText());
    }
    @Override protected void onDestroy() { super.onDestroy(); preview.removeCallbacks(play); noClip(); if (WatchService.faceListener == mine) WatchService.faceListener = null; }
    private void paint(LinearLayout row, int color) {
        for (int i = 0; i < row.getChildCount(); i++) {
            View s = row.getChildAt(i); int c = (int) s.getTag();
            GradientDrawable d = new GradientDrawable(); d.setColor(c); d.setCornerRadius(dp(10)); d.setStroke(dp(c == color ? 4 : 1), c == color ? Ui.accent(this) : 0xFF8A9690); s.setBackground(d); s.setSelected(c == color);
        }
    }
    private void ask() {
        if (preview.photo == null) { toast("Choose a picture first"); return; }
        if (!WatchService.ready) { toast("Connect the watch first"); return; }
        if (whole != null) {
            if (preview.photo.getWidth() != w || preview.photo.getHeight() != h) { new AlertDialog.Builder(this).setMessage(L.t("This face is " + preview.photo.getWidth() + " x " + preview.photo.getHeight() + ", but this watch needs " + w + " x " + h + ". It was not sent.")).setPositiveButton(L.t("OK"), null).show(); return; }
            boolean newer = false;
            try { NativeFace n = NativeFace.read(java.nio.file.Files.readAllBytes(whole.toPath())); newer = n != null && n.newer; } catch (java.io.IOException ignored) {}
            new AlertDialog.Builder(this).setTitle(L.t("Send this face?")).setMessage(L.t((newer ? "This face is of a newer kind, which this watch may show as coloured noise. " : "") + "This is a complete face made for this watch (" + whole.length() / 1024 + " KB). Keep the watch next to the phone and leave both alone until it is done."))
                    .setPositiveButton(L.t("Send"), (d, i) -> {
                        try { byte[] f = java.nio.file.Files.readAllBytes(whole.toPath()); if (NativeFace.read(f) == null) toast("The file is damaged"); else WatchService.sendFace(f, draft(f, moving.length > 0 ? moving[0] : preview.photo)); }
                        catch (java.io.IOException e) { WatchService.log("! Could not read the face: " + e); toast("Could not read the file"); }
                    }).setNegativeButton(L.t("Cancel"), null).show();
            return;
        }
        boolean all = move.isChecked() && moving.length > 1;
        String care = own() ? "If the face looks wrong, hold the watch screen and pick another face. " : "";
        new AlertDialog.Builder(this).setTitle(L.t(all ? "Send this moving face?" : "Send this face?")).setMessage(L.t(care + (all ? own() ? "Moving faces take several minutes to send. " : "It is " + Math.min(moving.length, Proto.MAX_MOVING) + " pictures, so it takes about " + Math.min(moving.length, Proto.MAX_MOVING) + " times as long as a normal face. "
                : "It takes about a minute. ") + "Keep the watch next to the phone and leave both alone until it is done. It replaces the watch's current photo face."))
                .setPositiveButton(L.t("Send"), (d, i) -> {
                    preview.removeCallbacks(play);
                    int[][] many = new int[all ? own() ? moving.length : Math.min(moving.length, Proto.MAX_MOVING) : 1][];
                    for (int k = 0; k < many.length; k++) { if (all) show(k * moving.length / many.length); many[k] = pixels(w, h, false); }
                    if (all) show(0);
                    int[] big = many[0], small = pixels(sw, sh, true);
                    if (!saved) try {
                        Bitmap[] keep = new Bitmap[many.length];
                        for (int k = 0; k < keep.length; k++) keep[k] = Bitmap.createBitmap(many[k], w, h, Bitmap.Config.ARGB_8888);
                        title = Faces.name(Faces.save(this, all ? "Moving" : "Photo", keep)); saved = true;
                    } catch (Exception e) { WatchService.log("! Could not keep the face: " + e); }
                    int[] look = pixels(w, h, true);
                    Bitmap seen = Bitmap.createBitmap(look, w, h, Bitmap.Config.ARGB_8888);
                    Bitmap[] base = new Bitmap[many.length];
                    for (int k = 0; k < base.length; k++) base[k] = Bitmap.createBitmap(many[k], w, h, Bitmap.Config.ARGB_8888);
                    java.util.function.Function<byte[], History.Draft> pack = f -> { History.Draft x = draft(f, seen); x.pictures = base; History.put(x.info, "settings", settings(all)); return x; };
                    if (own()) {
                        byte[] f = null;
                        try {
                            f = biggest(many);
                            NativeFace back = f.length > NativeMaker.MAX_BYTES ? null : NativeFace.read(f);
                            if (back == null) { WatchService.log("! Own face: " + f.length + " bytes, " + NativeFace.why); toast(f.length > NativeMaker.MAX_BYTES ? "This moving picture is too big. Untick Moving on the watch, or use a shorter part." : "The face could not be built, see the log"); f = null; }
                        } catch (RuntimeException e) { WatchService.log("! Own face: " + e); toast("The face could not be built, see the log"); }
                        if (f != null) { WatchService.sendFace(f, pack.apply(f)); }
                        if (all) preview.post(play);
                        return;
                    }
                    byte[] f = Proto.photoFace(place, color, w, h, sw, sh, many, small);
                    WatchService.sendFace(f, pack.apply(f));
                    if (all) preview.post(play);
                }).setNegativeButton(L.t("Cancel"), null).show();
    }
    private int[] pixels(int pw, int ph, boolean clock) {
        Bitmap b = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b); c.scale(pw / (float) preview.getWidth(), ph / (float) preview.getHeight());
        preview.paintFace(c, clock);
        int[] px = new int[pw * ph]; b.getPixels(px, 0, pw, 0, 0, pw, ph); b.recycle();
        return px;
    }
    @Override protected void onActivityResult(int q, int r, Intent i) {
        if (q != 1 || r != RESULT_OK || i == null || i.getData() == null) return;
        Uri u = i.getData();
        aim(false); noClip(); moving = new Bitmap[0]; frameNo = 0; move.setChecked(false); move.setVisibility(View.GONE); nextFrame.setVisibility(View.GONE);
        try {
            clip = Clip.open(this, u);
            if (clip != null) {
                clipLength = Math.min(clip.duration, clip.duration <= 3000 ? clip.duration : 1000);
                preview.flipped = false; from.setProgress(0); span(); part.setVisibility(View.VISIBLE); grab(true); return;
            }
            preview.flipped = false; preview.load(ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), u), (d, inf, s) -> {
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                int m = Math.min(inf.getSize().getWidth(), inf.getSize().getHeight()) / 900; if (m > 1) d.setTargetSampleSize(m);
            }));
            saved = false; state.setText(L.t("Drag to move, pinch to zoom."));
        } catch (Exception e) { WatchService.log("! Could not open the file: " + e); toast("Could not open this file"); }
    }
    private int dp(int v) { return Ui.dp(this, v); }
    private void toast(String s) { Toast.makeText(this, L.t(s), Toast.LENGTH_LONG).show(); }

    private class Preview extends View {
        Bitmap photo;
        private Part held; private float hx, hy;
        private float scale = 1, min = 1, x, y, lx, ly;
        boolean aiming; float ax, ay;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final ScaleGestureDetector pinch;
        Preview(Context c) {
            super(c);
            pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector g) {
                    float n = Math.max(min, Math.min(min * 6, scale * g.getScaleFactor())), k = n / scale;
                    x = g.getFocusX() - (g.getFocusX() - x) * k; y = g.getFocusY() - (g.getFocusY() - y) * k; scale = n; fit(); return true;
                }
            });
            setContentDescription(L.t("Watch face preview"));
        }
        void load(Bitmap b) {
            photo = b; scale = min = Math.max(getWidth() / (float) b.getWidth(), getHeight() / (float) b.getHeight());
            x = (getWidth() - b.getWidth() * scale) / 2; y = (getHeight() - b.getHeight() * scale) / 2; fit();
        }
        boolean flipped;
        Bitmap mirror(Bitmap b) { Matrix m = new Matrix(); m.setScale(-1, 1); return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true); }
        void flip() { x = getWidth() - x - photo.getWidth() * scale; photo = mirror(photo); flipped = !flipped; fit(); }
        boolean centre() {
            float[] a = photo == null ? null : Centre.on(getWidth(), getHeight(), photo.getWidth(), photo.getHeight(), x, y, scale, min * 6, ax, ay);
            if (a == null) return false;
            scale = a[0]; x = a[1]; y = a[2]; fit(); return true;
        }
        private void fit() { x = Math.min(0, Math.max(getWidth() - photo.getWidth() * scale, x)); y = Math.min(0, Math.max(getHeight() - photo.getHeight() * scale, y)); invalidate(); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (photo == null || whole != null) return false;
            getParent().requestDisallowInterceptTouchEvent(true);
            if (aiming) {      // the cross follows the finger from where it is, so the finger does not cover it
                if (e.getActionMasked() == MotionEvent.ACTION_MOVE) { ax = Math.max(0, Math.min(getWidth(), ax + e.getX() - lx)); ay = Math.max(0, Math.min(getHeight(), ay + e.getY() - ly)); invalidate(); }
                int gone = e.getActionMasked() == MotionEvent.ACTION_POINTER_UP && e.getActionIndex() == 0 ? 1 : 0;
                if (e.getPointerCount() > gone) { lx = e.getX(gone); ly = e.getY(gone); }
                return true;
            }
            if (own()) {
                float k = w / (float) getWidth(), tx = e.getX() * k, ty = e.getY() * k;
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    held = null;
                    for (Part q : parts) if (q.on && tx > q.x - 6 && tx < q.x + q.w + 6 && ty > q.y - 6 && ty < q.y + q.h + 6) { held = q; hx = tx - q.x; hy = ty - q.y; }
                }
                if (held != null) {
                    if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                        held.x = tx - hx; held.y = ty - hy;
                        if (Math.abs(held.x + held.w / 2f - w / 2f) < 5) held.x = (w - held.w) / 2;      // snaps to the middle
                        arrange(); invalidate();
                    }
                    if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) held = null;
                    return true;
                }
            }
            pinch.onTouchEvent(e);
            if (e.getActionMasked() == MotionEvent.ACTION_MOVE && e.getPointerCount() == 1 && !pinch.isInProgress()) { x += e.getX() - lx; y += e.getY() - ly; fit(); }
            int up = e.getActionMasked() == MotionEvent.ACTION_POINTER_UP && e.getActionIndex() == 0 ? 1 : 0;
            if (e.getPointerCount() > up) { lx = e.getX(up); ly = e.getY(up); }
            return true;
        }
        void paintFace(Canvas c, boolean clock) {
            c.drawColor(0xFF000000);
            if (photo != null) { Matrix m = new Matrix(); m.setScale(scale, scale); m.postTranslate(x, y); c.drawBitmap(photo, m, p); }
            if (!clock || whole != null) return;
            if (own()) { c.save(); c.scale(getWidth() / (float) w, getHeight() / (float) h); drawParts(c, true); c.restore(); return; }
            if (place == 2) return;
            // Both places are measured from photos of the real watch.
            float W = getWidth(), H = getHeight(), left = W * (place == 1 ? .105f : .45f), base = H * (place == 1 ? .915f : .32f), day = H * (place == 1 ? .71f : .145f);
            p.setColor(color); p.setTextAlign(Paint.Align.LEFT); p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            text(c, "10:09", left, base, W * .48f);
            text(c, "23 WED", left + W * .025f, day, W * .355f);
        }
        private void text(Canvas c, String s, float left, float base, float width) { p.setTextSize(100); p.setTextSize(100 * width / p.measureText(s)); c.drawText(s, left, base, p); }
        @Override protected void onDraw(Canvas c) {
            Path q = new Path(); float r = getWidth() * .18f; q.addRoundRect(0, 0, getWidth(), getHeight(), r, r, Path.Direction.CW);
            c.clipPath(q); paintFace(c, !aiming);
            if (!aiming) return;
            float n = dp(26), gap = dp(4);
            for (int i = 0; i < 2; i++) {       // white on black, to be seen on every picture
                p.setColor(i == 0 ? 0xFF000000 : 0xFFFFFFFF); p.setStrokeWidth(dp(i == 0 ? 5 : 2));
                c.drawLine(ax - n, ay, ax - gap, ay, p); c.drawLine(ax + gap, ay, ax + n, ay, p); c.drawLine(ax, ay - n, ax, ay - gap, p); c.drawLine(ax, ay + gap, ax, ay + n, p);
            }
        }
    }
}
