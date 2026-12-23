package com.afrousapl.watch9;

import android.content.Context;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import java.io.*;

/** A GIF or video picked by the user. Gives a few evenly spaced pictures of one part of it. */
@SuppressWarnings("deprecation")   // Movie is old, but still the only simple way to read a GIF picture by picture
final class Clip {
    private Movie gif;
    private MediaMetadataRetriever video;
    int duration;                  // ms

    /** Returns null if this is an ordinary photo. */
    static Clip open(Context c, Uri u) throws Exception {
        String type = c.getContentResolver().getType(u);
        if (type == null) type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(android.webkit.MimeTypeMap.getFileExtensionFromUrl(u.toString()));
        Clip k = new Clip();
        if (type != null && type.startsWith("video/")) {
            k.video = new MediaMetadataRetriever(); k.video.setDataSource(c, u);
            String d = k.video.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            k.duration = d == null ? 0 : (int) Math.min(Long.parseLong(d), 3_600_000);
            if (k.duration <= 0) throw new IOException("the video has no length");
            return k;
        }
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
            byte[] b = new byte[32768];
            int n = in.read(b);
            if (n < 6 || b[0] != 'G' || b[1] != 'I' || b[2] != 'F') return null;
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            for (; n > 0; n = in.read(b)) { o.write(b, 0, n); if (o.size() > 40_000_000) throw new IOException("the GIF is too big"); }
            k.gif = Movie.decodeByteArray(o.toByteArray(), 0, o.size());
        }
        if (k.gif == null || k.gif.width() < 1 || k.gif.height() < 1) throw new IOException("the GIF is damaged");
        k.duration = k.gif.duration();
        return k.duration > 0 ? k : null;     // a GIF that does not move is a photo
    }
    Bitmap[] pictures(int from, int length, int count) throws IOException {
        Bitmap[] a = new Bitmap[count];
        for (int i = 0; i < count; i++) {
            int t = Math.min(duration - 1, from + (int) ((long) length * i / count));
            if (gif != null) {
                float s = Math.min(1, 1000f / Math.max(gif.width(), gif.height()));
                a[i] = Bitmap.createBitmap(Math.max(1, Math.round(gif.width() * s)), Math.max(1, Math.round(gif.height() * s)), Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(a[i]); c.drawColor(Color.BLACK); c.scale(s, s);
                gif.setTime(t); gif.draw(c, 0, 0);
            } else {
                a[i] = video.getScaledFrameAtTime(t * 1000L, MediaMetadataRetriever.OPTION_CLOSEST, 1000, 1000);
                if (a[i] == null && i > 0) a[i] = a[i - 1];
            }
            if (a[i] == null || a[i].getWidth() != a[0].getWidth() || a[i].getHeight() != a[0].getHeight()) throw new IOException("no picture at " + t + " ms");
        }
        return a;
    }
    void close() { if (video != null) try { video.release(); } catch (Exception ignored) {} video = null; }
    private Clip() {}
}
