package com.afrousapl.watch9;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.*;

/** A small camera whose shutter can be pressed on the watch. Photos go to the phone's gallery, in DCIM/Watch9. */
@SuppressLint("MissingPermission")
public class CameraActivity extends Base {
    /** The screen that is open now, if any. */
    static CameraActivity open;
    private TextureView view;
    private TextView note;
    private ImageView last;
    private Uri lastPhoto;
    private HandlerThread thread;
    private Handler work;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private ImageReader reader;
    private Surface surface;
    private CaptureRequest.Builder preview;
    private boolean front, busy, seen;
    private int sensor, turned, turn;       // turn: counts camera starts, so that late answers of an old one are ignored
    private OrientationEventListener tilt;
    private final MediaActionSound click = new MediaActionSound();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getActionBar() != null) getActionBar().hide();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.BLACK); getWindow().setNavigationBarColor(Color.BLACK);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.BLACK);
        FrameLayout box = new FrameLayout(this);
        int wide = getResources().getDisplayMetrics().widthPixels;
        view = new TextureView(this); view.setContentDescription(L.t("Camera picture"));
        box.addView(view, new FrameLayout.LayoutParams(wide, wide * 4 / 3, Gravity.CENTER));
        root.addView(box, new LinearLayout.LayoutParams(-1, 0, 1));
        note = new TextView(this); note.setTextColor(Color.WHITE); note.setTextSize(15); note.setGravity(Gravity.CENTER); note.setPadding(dp(16), dp(10), dp(16), dp(10));
        root.addView(note, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout bar = new LinearLayout(this); bar.setGravity(Gravity.CENTER); bar.setPadding(dp(12), 0, dp(12), dp(20));
        last = new ImageView(this); last.setScaleType(ImageView.ScaleType.CENTER_CROP); last.setContentDescription(L.t("Open the last photo"));
        last.setOnClickListener(v -> { if (lastPhoto != null) try { startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(lastPhoto, "image/jpeg").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); } catch (ActivityNotFoundException e) { say("The photo is in your gallery, album Watch9"); } });
        bar.addView(last, new LinearLayout.LayoutParams(dp(56), dp(56)));
        Button shoot = Ui.button(this, "Take photo", true, v -> shoot());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(60), 1); p.setMargins(dp(12), 0, dp(12), 0); bar.addView(shoot, p);
        bar.addView(Ui.button(this, "Flip", false, v -> { front = !front; stop(); begin(); }), new LinearLayout.LayoutParams(dp(72), dp(56)));
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { begin(); }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) {}
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { stop(); return true; }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture s) {}
        });
        tilt = new OrientationEventListener(this) { @Override public void onOrientationChanged(int d) { if (d != ORIENTATION_UNKNOWN) turned = (d + 45) / 90 * 90 % 360; } };
        click.load(MediaActionSound.SHUTTER_CLICK);
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
    }
    @Override public void onRequestPermissionsResult(int q, String[] p, int[] g) {
        if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) begin(); else if (g.length > 0) say("Watch9 needs the Camera permission for this. You can allow it in the phone's settings.");
    }
    @Override protected void onResume() {
        super.onResume(); open = this; tilt.enable();
        WatchService.cancelCameraNote(this);
        if (WatchService.ready) { WatchService.command(Proto.write(Proto.CAMERA, 1), "camera screen on"); say("Press the camera button on the watch, or Take photo."); }
        else say("The watch is not connected. Take photo still works here.");
        if (view.isAvailable()) begin();
    }
    @Override protected void onPause() {
        super.onPause(); if (open == this) open = null;
        tilt.disable(); stop();
        if (WatchService.ready) WatchService.command(Proto.write(Proto.CAMERA, 0), "camera screen off");
    }
    @Override protected void onDestroy() { super.onDestroy(); click.release(); }
    private int dp(int v) { return Ui.dp(this, v); }
    private void say(String s) { note.setText(L.t(s)); }
    private void failed(String s, Exception e) { WatchService.log("! Camera: " + s + (e == null ? "" : " " + e)); runOnUiThread(() -> say(s)); }

    // ---- camera
    private void begin() {
        if (camera != null || thread != null || open != this || !view.isAvailable() || checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        int n = ++turn;
        CameraManager m = getSystemService(CameraManager.class);
        try {
            String id = null;
            for (String c : m.getCameraIdList()) {
                Integer f = m.getCameraCharacteristics(c).get(CameraCharacteristics.LENS_FACING);
                if (f != null && f == (front ? CameraCharacteristics.LENS_FACING_FRONT : CameraCharacteristics.LENS_FACING_BACK)) { id = c; break; }
            }
            if (id == null) { say("This phone has no " + (front ? "front" : "back") + " camera"); return; }
            CameraCharacteristics c = m.getCameraCharacteristics(id);
            StreamConfigurationMap map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            Integer s = c.get(CameraCharacteristics.SENSOR_ORIENTATION);
            if (map == null || s == null) { say("This camera cannot be used"); return; }
            sensor = s;
            Size photo = best(map.getOutputSizes(ImageFormat.JPEG), Integer.MAX_VALUE), shown = best(map.getOutputSizes(SurfaceTexture.class), 1920);
            thread = new HandlerThread("camera"); thread.start(); work = new Handler(thread.getLooper());
            reader = ImageReader.newInstance(photo.getWidth(), photo.getHeight(), ImageFormat.JPEG, 2);
            reader.setOnImageAvailableListener(this::save, work);
            SurfaceTexture t = view.getSurfaceTexture();
            t.setDefaultBufferSize(shown.getWidth(), shown.getHeight());
            surface = new Surface(t);
            Handler h = work;
            m.openCamera(id, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice d) { runOnUiThread(() -> { if (n != turn) d.close(); else { camera = d; look(n, h); } }); }
                @Override public void onDisconnected(CameraDevice d) { d.close(); runOnUiThread(() -> { if (n == turn) { stop(); say("Another app is using the camera"); } }); }
                @Override public void onError(CameraDevice d, int e) { d.close(); runOnUiThread(() -> { if (n == turn) stop(); }); failed("The camera did not start (" + e + ")", null); }
            }, h);
        } catch (CameraAccessException | RuntimeException e) { stop(); failed("The camera did not start.", e); }
    }
    /** The largest 4:3 size up to a width, or the largest of all when there is none. */
    private static Size best(Size[] all, int widest) {
        Size b = null, any = all[0];
        for (Size s : all) {
            if (s.getWidth() > widest) continue;
            if ((long) s.getWidth() * s.getHeight() > (long) any.getWidth() * any.getHeight() || any.getWidth() > widest) any = s;
            if (Math.abs(s.getWidth() * 3 - s.getHeight() * 4) < 16 && (b == null || s.getWidth() > b.getWidth())) b = s;
        }
        return b == null ? any : b;
    }
    private void look(int n, Handler h) {
        try {
            preview = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW); preview.addTarget(surface);
            preview.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            camera.createCaptureSession(new SessionConfiguration(SessionConfiguration.SESSION_REGULAR, Arrays.asList(new OutputConfiguration(surface), new OutputConfiguration(reader.getSurface())), h::post, new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession s) { runOnUiThread(() -> {
                    if (n != turn || camera == null) return;
                    session = s;
                    try { s.setRepeatingRequest(preview.build(), null, h); } catch (CameraAccessException | RuntimeException e) { failed("The camera picture did not start.", e); }
                }); }
                @Override public void onConfigureFailed(CameraCaptureSession s) { failed("The camera picture did not start.", null); }
            }));
        } catch (CameraAccessException | RuntimeException e) { failed("The camera picture did not start.", e); }
    }
    private void stop() {
        turn++; busy = false; session = null;
        if (camera != null) { camera.close(); camera = null; }
        if (reader != null) { ImageReader r = reader; reader = null; if (work != null) work.post(r::close); else r.close(); }
        if (surface != null) { surface.release(); surface = null; }
        if (thread != null) { thread.quitSafely(); thread = null; work = null; }
    }
    /** Called by the button here and by the watch. */
    void shoot() {
        if (session == null || busy) return;
        busy = true;
        try {
            CaptureRequest.Builder r = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            r.addTarget(reader.getSurface());
            r.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            r.set(CaptureRequest.JPEG_ORIENTATION, (front ? sensor - turned + 360 : sensor + turned) % 360);
            r.set(CaptureRequest.JPEG_QUALITY, (byte) 95);
            int n = turn;
            session.capture(r.build(), new CameraCaptureSession.CaptureCallback() {
                @Override public void onCaptureFailed(CameraCaptureSession s, CaptureRequest q, CaptureFailure f) { runOnUiThread(() -> { if (n == turn) busy = false; }); failed("The photo did not work. Try again.", null); }
            }, work);
            click.play(MediaActionSound.SHUTTER_CLICK);
            view.setAlpha(.3f); view.animate().alpha(1).setDuration(250);
        } catch (CameraAccessException | RuntimeException e) { busy = false; failed("The photo did not work. Try again.", e); }
    }
    private void save(ImageReader from) {
        byte[] b;
        try (Image i = from.acquireNextImage()) { if (i == null) return; ByteBuffer q = i.getPlanes()[0].getBuffer(); b = new byte[q.remaining()]; q.get(b); }
        catch (RuntimeException e) { failed("The photo could not be read.", e); return; }
        Uri u = null;
        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, new java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date()) + ".jpg");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg"); v.put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/Watch9"); v.put(MediaStore.Images.Media.IS_PENDING, 1);
            u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (u == null) throw new java.io.IOException("no place in the gallery");
            try (OutputStream o = getContentResolver().openOutputStream(u)) { if (o == null) throw new java.io.IOException("not writable"); o.write(b); }
            v.clear(); v.put(MediaStore.Images.Media.IS_PENDING, 0); getContentResolver().update(u, v, null, null);
            Bitmap small = getContentResolver().loadThumbnail(u, new Size(160, 160), null);
            Uri done = u;
            WatchService.log("Photo saved, " + b.length / 1024 + " KB");
            runOnUiThread(() -> { lastPhoto = done; last.setImageBitmap(small); say("Saved to your gallery, album Watch9"); });
        } catch (Exception e) {
            if (u != null) try { getContentResolver().delete(u, null, null); } catch (RuntimeException ignored) {}
            failed("The photo could not be saved.", e);
        } finally { runOnUiThread(() -> busy = false); }
    }
}
