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
public class FaceActivity extends Activity {
    private static final int[] COLORS = {0xFFFFFFFF, 0xFF000000, 0xFFD9F23C, 0xFFF3CDC9, 0xFFFF5FA2, 0xFFFF9F1C, 0xFF2EC4F1, 0xFF3DDC84};
    private static final String[] PLACES = {"Top right", "Bottom left", "No clock"};
    private int w = 240, h = 294, sw = 160, sh = 189, color = COLORS[0], place;
    private Preview preview;
    private boolean saved;
    private Button nextFrame;
    private int frameNo;
    private Bitmap[] moving = {};      // every picture of a moving face, at most five
    private CheckBox move;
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
        show(frameNo + 1); preview.postDelayed(this, 200);
    } };
    private TextView state;
    private ProgressBar bar;
    private Button send, choose;
    private LinearLayout swatches;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle("Watch face"); Ui.bars(this);
        boolean dark = Ui.dark(this);
        int ink = dark ? 0xFFE8EDEA : 0xFF1C2320;
        if (WatchService.screen != null) { int[] s = WatchService.screen; w = s[0]; h = s[1]; sw = s[2]; sh = s[3]; }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(24));
        ScrollView sv = new ScrollView(this); sv.setFillViewport(true); sv.setBackgroundColor(dark ? 0xFF121614 : 0xFFF4F5F3); sv.addView(root);
        preview = new Preview(this);
        root.addView(preview, new LinearLayout.LayoutParams(dp(240), dp(240) * h / w));
        state = new TextView(this); state.setTextColor(ink); state.setTextSize(15); state.setGravity(Gravity.CENTER); state.setPadding(0, dp(10), 0, dp(6));
        state.setText("Choose a photo, GIF or video, then drag and pinch to fit it. The clock shows about where the watch will draw its own.");
        root.addView(state, new LinearLayout.LayoutParams(-1, -2));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); bar.setMax(100); bar.setVisibility(View.INVISIBLE);
        root.addView(bar, new LinearLayout.LayoutParams(-1, dp(16)));
        choose = Ui.button(this, "Choose photo, GIF or video", false, v -> {
            try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"}).addCategory(Intent.CATEGORY_OPENABLE), 1); }
            catch (ActivityNotFoundException e) { toast("No photo app found"); }
        });
        root.addView(choose, new LinearLayout.LayoutParams(-1, dp(52)));
        Button frame = Ui.button(this, "", false, null);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, dp(52)); fp.topMargin = dp(8); root.addView(frame, fp); frame.setVisibility(View.GONE);
        nextFrame = frame;
        move = new CheckBox(this); move.setText("Moving on the watch"); move.setTextColor(ink); move.setTextSize(16); move.setVisibility(View.GONE);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, dp(48)); cp.topMargin = dp(4); root.addView(move, cp);
        move.setOnCheckedChangeListener((v, on) -> { nextFrame.setVisibility(on ? View.GONE : View.VISIBLE); preview.removeCallbacks(play); if (on) preview.post(play); });
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, dp(52)); mp.topMargin = dp(8);
        root.addView(Ui.button(this, "Flip picture left to right", false, v -> { if (preview.photo == null) toast("Choose a photo first"); else preview.flip(); }), mp);
        part = new LinearLayout(this); part.setOrientation(LinearLayout.VERTICAL); part.setVisibility(View.GONE); part.setPadding(0, dp(10), 0, 0);
        partText = new TextView(this); partText.setTextColor(ink); partText.setTextSize(15); part.addView(partText);
        from = new SeekBar(this); from.setContentDescription("Where to start"); part.addView(from, new LinearLayout.LayoutParams(-1, dp(44)));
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
        TextView t = new TextView(this); t.setText("Clock position"); t.setTextColor(ink); t.setPadding(0, dp(12), 0, 0); root.addView(t, new LinearLayout.LayoutParams(-1, -2));
        RadioGroup g = new RadioGroup(this); g.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 3; i++) { RadioButton r = new RadioButton(this); r.setText(PLACES[i]); r.setId(100 + i); r.setTextColor(ink); g.addView(r, new RadioGroup.LayoutParams(0, dp(48), 1)); }
        g.check(100); g.setOnCheckedChangeListener((x, id) -> { place = id - 100; preview.invalidate(); });
        root.addView(g, new LinearLayout.LayoutParams(-1, -2));
        g.getChildAt(2).setVisibility("Yes".equals(WatchService.features.get("Face without clock")) ? View.VISIBLE : View.GONE);
        t = new TextView(this); t.setText("The watch draws the clock itself and only knows these places. If it covers something, move or flip the picture."); t.setTextColor(dark ? 0xFFA9B5AF : 0xFF5C6661); t.setTextSize(13); t.setPadding(0, 0, 0, dp(10)); root.addView(t, new LinearLayout.LayoutParams(-1, -2));
        t = new TextView(this); t.setText("Clock colour"); t.setTextColor(ink); root.addView(t, new LinearLayout.LayoutParams(-1, -2));
        swatches = new LinearLayout(this); root.addView(swatches, new LinearLayout.LayoutParams(-1, dp(52)));
        for (int c : COLORS) {
            View s = new View(this); s.setTag(c); s.setContentDescription(String.format("Colour #%06X", c & 0xFFFFFF));
            s.setOnClickListener(x -> { color = c; paint(); preview.invalidate(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1); p.setMargins(dp(3), dp(6), dp(3), dp(6)); swatches.addView(s, p);
        }
        paint();
        send = Ui.button(this, "Send to watch", true, v -> ask());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(56)); p.topMargin = dp(12); root.addView(send, p);
        setContentView(sv);
        WatchService.faceListener = (percent, text) -> {
            state.setText(text); bar.setProgress(Math.max(0, percent)); bar.setVisibility(percent < 0 ? View.INVISIBLE : View.VISIBLE); send.setEnabled(percent < 0 || percent == 100);
        };
        send.setEnabled(!WatchService.sendingFace());
        String face = getIntent().getStringExtra("face"), test = getIntent().getStringExtra("clip");
        if (test != null && (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) preview.post(() -> onActivityResult(1, RESULT_OK, new Intent().setData(Uri.parse(test))));
        if (face != null) {
            Bitmap m = BitmapFactory.decodeFile(face);
            java.io.File file = new java.io.File(face);
            int count = Faces.frames(file);
            if (m != null && Faces.original(file).exists()) {
                whole = Faces.original(file);
                for (int i = 0; i < root.getChildCount(); i++) { View v = root.getChildAt(i); if (v != preview && v != state && v != bar && v != send) v.setVisibility(View.GONE); }
                moving = new Bitmap[count];
                for (int k = 0; k < count; k++) { moving[k] = BitmapFactory.decodeFile(Faces.frame(file, k).getPath()); if (moving[k] == null) moving[k] = m; }
                state.setText("A complete face made for this watch. The time here is only an example.");
                preview.post(() -> { preview.load(m); preview.post(play); });
                return;
            }
            if (m != null && count > 1) {
                int n = Math.min(count, Proto.MAX_MOVING);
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
            if (m != null) { saved = true; preview.post(() -> { preview.load(m); state.setText("Drag to move, pinch to zoom. The watch draws its own clock on this picture."); }); }
        }
    }
    private void span() { from.setMax(Math.max(0, clip.duration - clipLength)); from.setEnabled(clip.duration > clipLength); partText(); }
    private void partText() {
        if (clip == null) return;
        partText.setText(String.format(Locale.UK, "Part used: %.1f to %.1f of %.1f seconds", from.getProgress() / 1000f, (from.getProgress() + clipLength) / 1000f, clip.duration / 1000f));
        longer.setText(String.format(Locale.UK, "Length: %.1f s. Tap to change", clipLength / 1000f));
    }
    /** Takes five pictures from the chosen part. */
    private void grab(boolean fresh) {
        Clip c = clip;
        if (c == null) return;
        int turn = ++grabbing, at = from.getProgress(), len = clipLength;
        state.setText("Taking " + Proto.MAX_MOVING + " pictures…"); send.setEnabled(false);
        new Thread(() -> {
            Bitmap[] got = null;
            try { synchronized (c) { got = c.pictures(at, len, Proto.MAX_MOVING); } } catch (Exception | OutOfMemoryError e) { WatchService.log("! Clip: " + e); }
            Bitmap[] all = got;
            runOnUiThread(() -> {
                if (turn != grabbing || isFinishing() || isDestroyed()) return;
                send.setEnabled(!WatchService.sendingFace());
                if (all == null) { state.setText("Could not read this clip. Try another part or another file."); return; }
                moving = all; saved = false; frameNo = 0;
                if (fresh) preview.load(all[0]); else show(0);
                boolean can = "Yes".equals(WatchService.features.get("Video watch face"));
                nextFrame.setText(frameText()); nextFrame.setOnClickListener(v -> show(frameNo + 1));
                if (fresh) { move.setVisibility(can ? View.VISIBLE : View.GONE); nextFrame.setVisibility(View.VISIBLE); if (can) move.setChecked(true); }
                state.setText(can ? "The watch gets " + all.length + " pictures of this part. Drag to move, pinch to zoom." : "Connect the watch to send a moving face. Now one picture is used.");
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
    @Override protected void onDestroy() { super.onDestroy(); preview.removeCallbacks(play); noClip(); WatchService.faceListener = null; }
    private void paint() {
        for (int i = 0; i < swatches.getChildCount(); i++) {
            View s = swatches.getChildAt(i); int c = (int) s.getTag();
            GradientDrawable d = new GradientDrawable(); d.setColor(c); d.setCornerRadius(dp(10)); d.setStroke(dp(c == color ? 4 : 1), c == color ? 0xFF3FA37F : 0xFF8A9690); s.setBackground(d); s.setSelected(c == color);
        }
    }
    private void ask() {
        if (preview.photo == null) { toast("Choose a picture first"); return; }
        if (!WatchService.ready) { toast("Connect the watch first"); return; }
        if (whole != null) {
            if (preview.photo.getWidth() != w || preview.photo.getHeight() != h) { new AlertDialog.Builder(this).setMessage("This face is " + preview.photo.getWidth() + " x " + preview.photo.getHeight() + ", but this watch needs " + w + " x " + h + ". It was not sent.").setPositiveButton("OK", null).show(); return; }
            new AlertDialog.Builder(this).setTitle("Send this face?").setMessage("This is a complete face made for this watch (" + whole.length() / 1024 + " KB). Keep the watch next to the phone and leave both alone until it is done.")
                    .setPositiveButton("Send", (d, i) -> {
                        try { byte[] f = java.nio.file.Files.readAllBytes(whole.toPath()); if (NativeFace.read(f) == null) toast("The file is damaged"); else WatchService.sendFace(f); }
                        catch (java.io.IOException e) { WatchService.log("! Could not read the face: " + e); toast("Could not read the file"); }
                    }).setNegativeButton("Cancel", null).show();
            return;
        }
        boolean all = move.isChecked() && moving.length > 1;
        new AlertDialog.Builder(this).setTitle(all ? "Send this moving face?" : "Send this face?").setMessage((all ? "It is " + moving.length + " pictures, so it takes about " + moving.length + " times as long as a normal face. "
                : "It takes about a minute. ") + "Keep the watch next to the phone and leave both alone until it is done. It replaces the watch's current photo face.")
                .setPositiveButton("Send", (d, i) -> {
                    preview.removeCallbacks(play);
                    int[][] many = new int[all ? moving.length : 1][];
                    for (int k = 0; k < many.length; k++) { if (all) show(k); many[k] = pixels(w, h, false); }
                    if (all) show(0);
                    int[] big = many[0], small = pixels(sw, sh, true);
                    if (!saved) try {
                        Bitmap[] keep = new Bitmap[many.length];
                        for (int k = 0; k < keep.length; k++) keep[k] = Bitmap.createBitmap(many[k], w, h, Bitmap.Config.ARGB_8888);
                        Faces.save(this, all ? "Moving" : "Photo", keep); saved = true;
                    } catch (Exception e) { WatchService.log("! Could not keep the face: " + e); }
                    WatchService.sendFace(Proto.photoFace(place, color, w, h, sw, sh, many, small));
                    if (all) preview.post(play);
                }).setNegativeButton("Cancel", null).show();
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
        noClip(); moving = new Bitmap[0]; frameNo = 0; move.setChecked(false); move.setVisibility(View.GONE); nextFrame.setVisibility(View.GONE);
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
            saved = false; state.setText("Drag to move, pinch to zoom.");
        } catch (Exception e) { WatchService.log("! Could not open the file: " + e); toast("Could not open this file"); }
    }
    private int dp(int v) { return Ui.dp(this, v); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private class Preview extends View {
        Bitmap photo;
        private float scale = 1, min = 1, x, y, lx, ly;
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
            setContentDescription("Watch face preview");
        }
        void load(Bitmap b) {
            photo = b; scale = min = Math.max(getWidth() / (float) b.getWidth(), getHeight() / (float) b.getHeight());
            x = (getWidth() - b.getWidth() * scale) / 2; y = (getHeight() - b.getHeight() * scale) / 2; fit();
        }
        boolean flipped;
        Bitmap mirror(Bitmap b) { Matrix m = new Matrix(); m.setScale(-1, 1); return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true); }
        void flip() { x = getWidth() - x - photo.getWidth() * scale; photo = mirror(photo); flipped = !flipped; fit(); }
        private void fit() { x = Math.min(0, Math.max(getWidth() - photo.getWidth() * scale, x)); y = Math.min(0, Math.max(getHeight() - photo.getHeight() * scale, y)); invalidate(); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (photo == null || whole != null) return false;
            getParent().requestDisallowInterceptTouchEvent(true);
            pinch.onTouchEvent(e);
            if (e.getActionMasked() == MotionEvent.ACTION_MOVE && e.getPointerCount() == 1 && !pinch.isInProgress()) { x += e.getX() - lx; y += e.getY() - ly; fit(); }
            int up = e.getActionMasked() == MotionEvent.ACTION_POINTER_UP && e.getActionIndex() == 0 ? 1 : 0;
            if (e.getPointerCount() > up) { lx = e.getX(up); ly = e.getY(up); }
            return true;
        }
        void paintFace(Canvas c, boolean clock) {
            c.drawColor(0xFF000000);
            if (photo != null) { Matrix m = new Matrix(); m.setScale(scale, scale); m.postTranslate(x, y); c.drawBitmap(photo, m, p); }
            if (!clock || place == 2 || whole != null) return;
            // Both places are measured from photos of the real watch.
            float W = getWidth(), H = getHeight(), left = W * (place == 1 ? .105f : .45f), base = H * (place == 1 ? .915f : .32f), day = H * (place == 1 ? .71f : .145f);
            p.setColor(color); p.setTextAlign(Paint.Align.LEFT); p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            text(c, "10:09", left, base, W * .48f);
            text(c, "23 WED", left + W * .025f, day, W * .355f);
        }
        private void text(Canvas c, String s, float left, float base, float width) { p.setTextSize(100); p.setTextSize(100 * width / p.measureText(s)); c.drawText(s, left, base, p); }
        @Override protected void onDraw(Canvas c) {
            Path q = new Path(); float r = getWidth() * .18f; q.addRoundRect(0, 0, getWidth(), getHeight(), r, r, Path.Direction.CW);
            c.clipPath(q); paintFace(c, true);
        }
    }
}
