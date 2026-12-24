package com.afrousapl.watch9;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.*;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Log reader: filter, search, copy, share or save. */
public class LogActivity extends Base {
    private static final String[] FILTERS = {"Everything", "Problems only", "Without Bluetooth data", "Bluetooth data only"};
    private int filter;
    private String find = "";
    private TextView view, count;
    private ScrollView scroll;
    private boolean dark, pending;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(L.t("Log"));
        dark = Ui.dark(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), 0);
        root.setBackgroundColor(Ui.back(this));
        Spinner sp = new Spinner(this);
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, L.all(FILTERS)));
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a, View v, int i, long id) { filter = i; draw(true); }
            @Override public void onNothingSelected(AdapterView<?> a) {}
        });
        root.addView(sp, new LinearLayout.LayoutParams(-1, Ui.dp(this, 48)));
        EditText e = new EditText(this);
        e.setHint(L.t("Search the log")); e.setSingleLine(true);
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { find = s.toString().toLowerCase(Locale.ROOT); draw(true); }
            @Override public void afterTextChanged(Editable s) {}
        });
        root.addView(e, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout r = new LinearLayout(this);
        add(r, "Copy", v -> { getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Watch9 log", report())); toast("Log copied"); });
        add(r, "Share", v -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report()), L.t("Share log"))));
        add(r, "Save", v -> {
            try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(Intent.EXTRA_TITLE, "watch9_log.txt"), 1); }
            catch (ActivityNotFoundException x) { toast("No file picker on this phone. Use Copy or Share."); }
        });
        add(r, "Clear|log", v -> new AlertDialog.Builder(this).setMessage(L.t("Delete the whole log?")).setPositiveButton(L.t("Delete"), (d, i) -> { AppLog.clear(); draw(true); }).setNegativeButton(L.t("Cancel"), null).show());
        root.addView(r, new LinearLayout.LayoutParams(-1, -2));
        count = new TextView(this); count.setTextColor(dark ? 0xFF9AA69F : 0xFF5D6862);
        root.addView(count, new LinearLayout.LayoutParams(-1, -2));
        view = new TextView(this);
        view.setTypeface(Typeface.MONOSPACE); view.setTextDirection(View.TEXT_DIRECTION_LTR); view.setTextSize(12); view.setTextIsSelectable(true); view.setTextColor(dark ? 0xFFE8EDEA : 0xFF1C2320);
        scroll = new ScrollView(this); scroll.addView(view);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }
    @Override protected void onResume() { super.onResume(); WatchService.listener = this::later; draw(true); }
    @Override protected void onPause() { super.onPause(); WatchService.listener = null; }
    private void later() { if (!pending) { pending = true; WatchService.ui.postDelayed(() -> { pending = false; draw(false); }, 500); } }

    private List<String> chosen() {
        List<String> out = new ArrayList<>();
        for (String l : AppLog.all()) {
            String m = l.length() > 16 ? l.substring(16) : l;
            boolean bad = m.startsWith("!"), data = m.startsWith("<") || m.startsWith(">");
            if (filter == 1 && !bad || filter == 2 && data || filter == 3 && !data) continue;
            if (!find.isEmpty() && !l.toLowerCase(Locale.ROOT).contains(find)) continue;
            out.add(l);
        }
        return out;
    }
    private void draw(boolean toEnd) {
        boolean atEnd = toEnd || !scroll.canScrollVertically(1);
        List<String> l = chosen();
        count.setText(L.t(l.size() + " lines" + (l.size() > 500 ? ", showing the last 500" : "")));
        SpannableStringBuilder s = new SpannableStringBuilder();
        for (String x : l.subList(Math.max(0, l.size() - 500), l.size())) {
            int a = s.length();
            s.append(x).append('\n');
            char c = x.length() > 16 ? x.charAt(16) : ' ';
            int col = c == '!' ? (dark ? 0xFFFF8F7A : 0xFFA8321F) : c == '<' ? (dark ? 0xFF4CC79C : 0xFF0B6B50) : c == '>' ? (dark ? 0xFF8AB8FF : 0xFF1F5FA8) : 0;
            if (col != 0) s.setSpan(new ForegroundColorSpan(col), a, s.length(), 0);
        }
        view.setText(s);
        if (atEnd) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }
    /** Phone and watch details plus the chosen lines; the end is kept if it is very long. */
    private String report() {
        String t = String.join("\n", chosen());
        return WatchService.summary(this) + "\n\n" + (t.length() > 120_000 ? "…\n" + t.substring(t.length() - 120_000) : t);
    }
    @Override protected void onActivityResult(int q, int res, Intent d) {
        if (q != 1 || res != RESULT_OK || d == null || d.getData() == null) return;
        try (OutputStream o = getContentResolver().openOutputStream(d.getData(), "wt")) {
            o.write((WatchService.summary(this) + "\n\n" + String.join("\n", AppLog.all())).getBytes(StandardCharsets.UTF_8));
            toast("Log saved");
        } catch (Exception e) { toast("Could not save: " + e.getMessage()); }
    }
    private void add(LinearLayout r, String s, View.OnClickListener a) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.setMargins(6, 6, 6, 6);
        r.addView(Ui.button(this, s, false, a), p);
    }
    private void toast(String s) { Toast.makeText(this, L.t(s), Toast.LENGTH_LONG).show(); }
}
