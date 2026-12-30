package com.istana.browserpro;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.database.Cursor;
import android.os.Build;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.util.TypedValue;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    static final int BG = 0xFF170A26, BAR = 0xFF2A0F35, CARD = 0xFF3A1747;
    static final int CYAN = 0xFFFF6FB5, TEXT = 0xFFFFFFFF, MUTED = 0xFFF3C6DE;
    static final String HOME = "https://www.google.com";
    static final String UPDATE_FEED = "https://api.github.com/repos/pangeranboss/browser-istana-pro/contents/latest.json";
    static final int VERSION_CODE = 6;
    static final String VERSION_NAME = "1.5";
    long updateDownloadId = -1;
    boolean updateChecking = false;
    boolean updateDialogShowing = false;
    long lastUpdateCheck = 0;
    static final String DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    final List<WebView> tabs = new ArrayList<>();
    int current = 0;
    boolean desktopMode = false;
    FrameLayout webHolder;
    EditText address;
    TextView tabCount;
    ImageView lockIcon, backBtn, forwardBtn;
    ProgressBar progress;
    SharedPreferences prefs;
    ValueCallback<Uri[]> fileCallback;
    static final int REQ_FILE = 77;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    GradientDrawable rounded(int color, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    GradientDrawable gradient(int[] colors, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }
    GradientDrawable barGradient() {
        return gradient(new int[]{0xFF2A0F35, 0xFF4A123F, 0xFF2A0F35}, 0, 0);
    }

    TextView btn(String label, int size, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(label); t.setTextColor(TEXT); t.setTextSize(size);
        t.setGravity(Gravity.CENTER); t.setPadding(dp(6), dp(8), dp(6), dp(8));
        t.setOnClickListener(l);
        return t;
    }

    ImageView iconBtn(int res, int color, String desc, View.OnClickListener l) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setColorFilter(color);
        iv.setContentDescription(desc);
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iv.setPadding(dp(12), dp(12), dp(12), dp(12));
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true);
        iv.setBackgroundResource(tv.resourceId);
        iv.setOnClickListener(l);
        return iv;
    }

    void syncNav() {
        if (tabs.isEmpty() || backBtn == null) return;
        backBtn.setColorFilter(web().canGoBack() ? 0xFFFF8FC7 : 0xFF6E4A63);
        forwardBtn.setColorFilter(web().canGoForward() ? 0xFFC792FF : 0xFF6E4A63);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("browser_istana_pro", MODE_PRIVATE);
        desktopMode = prefs.getBoolean("desktop", false);
        CookieManager.getInstance().setAcceptCookie(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // Address bar row (sesuai mockup: gembok + alamat + tab + titik tiga)
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackground(barGradient());
        top.setPadding(dp(10), dp(8), dp(6), dp(8));

        LinearLayout addrWrap = new LinearLayout(this);
        addrWrap.setOrientation(LinearLayout.HORIZONTAL);
        addrWrap.setGravity(Gravity.CENTER_VERTICAL);
        addrWrap.setBackground(gradient(new int[]{0xFF3A1747, 0xFF57204E}, 22, 0xFFFF6FB5));
        addrWrap.setPadding(dp(12), 0, dp(6), 0);
        lockIcon = new ImageView(this);
        lockIcon.setImageResource(R.drawable.ic_lock);
        lockIcon.setColorFilter(CYAN);
        lockIcon.setContentDescription("Koneksi aman");
        addrWrap.addView(lockIcon, new LinearLayout.LayoutParams(dp(18), dp(18)));
        address = new EditText(this);
        address.setTextColor(TEXT); address.setHintTextColor(MUTED);
        address.setHint("Cari atau ketik alamat web");
        address.setTextSize(15); address.setSingleLine(true);
        address.setBackgroundColor(Color.TRANSPARENT);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setSelectAllOnFocus(true);
        address.setOnEditorActionListener((v, actionId, ev) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || (ev != null && ev.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                loadInput(address.getText().toString()); return true;
            }
            return false;
        });
        addrWrap.addView(address, new LinearLayout.LayoutParams(0, dp(44), 1));
        top.addView(addrWrap, new LinearLayout.LayoutParams(0, dp(46), 1));

        tabCount = btn("1", 14, v -> showTabs());
        tabCount.setBackground(gradient(new int[]{0xFFFF6FB5, 0xFFC792FF}, 10, 0)); tabCount.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tcp = new LinearLayout.LayoutParams(dp(34), dp(34));
        tcp.setMargins(dp(8), 0, dp(2), 0);
        top.addView(tabCount, tcp);
        top.addView(iconBtn(R.drawable.ic_more, 0xFFFF8FC7, "Menu", v -> showMenu(v)),
                new LinearLayout.LayoutParams(dp(40), dp(44)));
        root.addView(top);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        root.addView(progress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));

        webHolder = new FrameLayout(this);
        root.addView(webHolder, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // Toolbar bawah (mockup: kembali, maju, refresh, tab, bookmark, menu)
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setBackground(barGradient());
        bottom.setPadding(dp(4), dp(2), dp(4), dp(6));
        int[] icons = {R.drawable.ic_back, R.drawable.ic_forward, R.drawable.ic_refresh,
                R.drawable.ic_tabs, R.drawable.ic_bookmark, R.drawable.ic_more};
        String[] descs = {"Kembali", "Maju", "Muat ulang", "Tab", "Bookmark", "Menu"};
        View.OnClickListener[] acts = {
            v -> { if (web().canGoBack()) web().goBack(); },
            v -> { if (web().canGoForward()) web().goForward(); },
            v -> web().reload(),
            v -> showTabs(),
            v -> toggleBookmark(),
            v -> showMenu(v)
        };
        int[] iconColors = {0xFFFF8FC7, 0xFFC792FF, 0xFFFF6FAE, 0xFFFFB3D9, 0xFFFF4FA3, 0xFFE8B4FF};
        for (int i = 0; i < icons.length; i++) {
            ImageView t = iconBtn(icons[i], iconColors[i], descs[i], acts[i]);
            if (i == 0) backBtn = t;
            if (i == 1) forwardBtn = t;
            bottom.addView(t, new LinearLayout.LayoutParams(0, dp(52), 1));
        }
        root.addView(bottom);
        setContentView(root);

        String start = HOME;
        Intent in = getIntent();
        if (in != null && in.getData() != null) start = in.getDataString();
        newTab(start);
        registerUpdateReceiver();
        checkUpdate(false);
    }

    WebView web() { return tabs.get(current); }

    WebView makeWebView() {
        WebView w = new WebView(this);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        if (desktopMode) s.setUserAgentString(DESKTOP_UA);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
        w.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (u.startsWith("http://") || u.startsWith("https://")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception ignored) {}
                return true;
            }
            @Override public void onPageStarted(WebView v, String url, Bitmap f) {
                if (v == web()) syncAddress(url);
            }
            @Override public void onPageFinished(WebView v, String url) {
                CookieManager.getInstance().flush();
                if (v == web()) syncAddress(url);
                addHistory(v.getTitle(), url);
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) {
                if (v == web()) {
                    progress.setProgress(p);
                    progress.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
                }
            }
            @Override public boolean onCreateWindow(WebView v, boolean dialog, boolean userGesture, android.os.Message result) {
                WebView nw = makeWebView();
                tabs.add(nw); current = tabs.size() - 1; showCurrent();
                WebView.WebViewTransport t = (WebView.WebViewTransport) result.obj;
                t.setWebView(nw); result.sendToTarget();
                return true;
            }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
                fileCallback = cb;
                Intent i = params.createIntent();
                try { startActivityForResult(i, REQ_FILE); return true; }
                catch (Exception e) { fileCallback = null; return false; }
            }
        });
        w.setDownloadListener((url, ua, cd, mime, len) -> startDownload(url, ua, cd, mime));
        return w;
    }

    void newTab(String url) {
        WebView w = makeWebView();
        tabs.add(w); current = tabs.size() - 1;
        showCurrent();
        w.loadUrl(url);
    }

    void showCurrent() {
        webHolder.removeAllViews();
        WebView w = web();
        if (w.getParent() != null) ((ViewGroup) w.getParent()).removeView(w);
        webHolder.addView(w, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tabCount.setText(String.valueOf(tabs.size()));
        syncAddress(w.getUrl());
    }

    void syncAddress(String url) {
        if (url == null) return;
        if (!address.hasFocus()) address.setText(url);
        lockIcon.setColorFilter(url.startsWith("https://") ? 0xFFFF8FC7 : 0xFFFFB020);
        syncNav();
    }

    void loadInput(String input) {
        String q = input.trim();
        if (q.isEmpty()) return;
        String url;
        if (q.startsWith("http://") || q.startsWith("https://")) url = q;
        else if (!q.contains(" ") && q.contains(".")) url = "https://" + q;
        else url = "https://www.google.com/search?q=" + Uri.encode(q);
        address.clearFocus();
        web().loadUrl(url);
    }

    void showTabs() {
        String[] items = new String[tabs.size()];
        for (int i = 0; i < tabs.size(); i++) {
            String t = tabs.get(i).getTitle();
            String u = tabs.get(i).getUrl();
            items[i] = (i == current ? "\u25CF " : "\u25CB ") + (t != null && !t.isEmpty() ? t : (u == null ? "Tab baru" : u));
        }
        new AlertDialog.Builder(this)
            .setTitle("Tab (" + tabs.size() + ")")
            .setItems(items, (d, which) -> { current = which; showCurrent(); })
            .setPositiveButton("+ Tab Baru", (d, w) -> newTab(HOME))
            .setNeutralButton("Tutup Tab Ini", (d, w) -> closeTab())
            .setNegativeButton("Batal", null)
            .show();
    }

    void closeTab() {
        WebView w = tabs.remove(current);
        w.destroy();
        if (tabs.isEmpty()) { newTab(HOME); return; }
        current = Math.max(0, current - 1);
        showCurrent();
    }

    void showMenu(View anchor) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(16), dp(18), dp(12));
        panel.setBackground(gradient(new int[]{0xFF2A0F35, 0xFF571F4E, 0xFF35163F}, 24, 0xFFFF6FB5));
        TextView title = new TextView(this);
        title.setText("Aurora Glow");
        title.setTextColor(0xFFFFD6EA); title.setTextSize(21);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        panel.addView(title);
        TextView sub = new TextView(this);
        sub.setText("Browser pink aesthetic");
        sub.setTextColor(MUTED); sub.setTextSize(13);
        sub.setPadding(0, dp(2), 0, dp(12));
        panel.addView(sub);
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(430)));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).create();
        String[] labels = {"Tab Baru", "Tambah Bookmark", "Bookmark", "Riwayat", "Unduhan",
                desktopMode ? "Mode Desktop aktif" : "Mode Desktop", "Bagikan Halaman",
                "Halaman Awal (Google)", "Cek Update", "Tentang Aurora Glow"};
        int[] icons = {R.drawable.ic_add, R.drawable.ic_star, R.drawable.ic_bookmark,
                R.drawable.ic_history, R.drawable.ic_download, R.drawable.ic_desktop,
                R.drawable.ic_share, R.drawable.ic_home, R.drawable.ic_update, R.drawable.ic_info};
        int[] colors = {0xFFFF6FB5, 0xFFFFB347, 0xFFFF4FA3, 0xFFC792FF, 0xFF7FE7DC,
                0xFF9DB4FF, 0xFFFF8FC7, 0xFF8FE3A8, 0xFFFF5C8A, 0xFFE8B4FF};
        int[] ids = {1, 2, 3, 4, 5, 6, 7, 8, 10, 9};
        for (int i = 0; i < labels.length; i++) {
            final int id = ids[i];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(10), dp(9));
            row.setBackground(rounded(0x332A0F35, 16, 0x33FF8FC7));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.setMargins(0, 0, 0, dp(7));
            ImageView iv = new ImageView(this);
            iv.setImageResource(icons[i]);
            iv.setColorFilter(colors[i]);
            iv.setPadding(dp(8), dp(8), dp(8), dp(8));
            iv.setBackground(rounded(0xFF2A0F35, 14, colors[i]));
            row.addView(iv, new LinearLayout.LayoutParams(dp(42), dp(42)));
            TextView tv = new TextView(this);
            tv.setText(labels[i]); tv.setTextColor(TEXT); tv.setTextSize(16);
            tv.setPadding(dp(14), 0, 0, 0);
            row.addView(tv, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.setOnClickListener(v -> { dialog.dismiss(); handleMenu(id); });
            list.addView(row, rp);
        }
        dialog.show();
        if (dialog.getWindow() != null)
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    }

    void handleMenu(int id) {
            switch (id) {
                case 1: newTab(HOME); break;
                case 2: toggleBookmark(); break;
                case 3: showList("Bookmark", "bookmarks"); break;
                case 4: showList("Riwayat", "history"); break;
                case 5:
                    try { startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)); }
                    catch (Exception e) { toast("Folder Unduhan tidak tersedia"); }
                    break;
                case 6:
                    desktopMode = !desktopMode;
                    prefs.edit().putBoolean("desktop", desktopMode).apply();
                    for (WebView w : tabs) {
                        w.getSettings().setUserAgentString(desktopMode ? DESKTOP_UA : null);
                        w.getSettings().setLoadWithOverviewMode(desktopMode);
                    }
                    web().reload();
                    toast(desktopMode ? "Mode Desktop aktif" : "Mode Mobile aktif");
                    break;
                case 7:
                    Intent sh = new Intent(Intent.ACTION_SEND);
                    sh.setType("text/plain");
                    sh.putExtra(Intent.EXTRA_TEXT, web().getUrl());
                    startActivity(Intent.createChooser(sh, "Bagikan"));
                    break;
                case 8: web().loadUrl(HOME); break;
                case 10: checkUpdate(true); break;
                case 9:
                    showPrettyDialog("Aurora Glow",
                        "Versi " + VERSION_NAME + "\nBrowser pink aesthetic.\nSesi login tersimpan di perangkat ini.",
                        "OK", null, null, null);
                    break;
            }
    }

    void showPrettyDialog(String titleText, String message, String positive,
                          View.OnClickListener posAction, String negative,
                          View.OnClickListener negAction) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(22), dp(20), dp(22), dp(16));
        panel.setBackground(gradient(new int[]{0xFF2A0F35, 0xFF571F4E, 0xFF35163F}, 26, 0xFFFF6FB5));
        TextView title = new TextView(this);
        title.setText(titleText); title.setTextColor(0xFFFFD6EA);
        title.setTextSize(21); title.setTypeface(Typeface.DEFAULT_BOLD);
        panel.addView(title);
        TextView msg = new TextView(this);
        msg.setText(message); msg.setTextColor(TEXT); msg.setTextSize(15);
        msg.setPadding(0, dp(10), 0, dp(18));
        panel.addView(msg);
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).create();
        if (negative != null) {
            TextView nb = btn(negative, 15, v -> {
                dialog.dismiss(); if (negAction != null) negAction.onClick(v);
            });
            nb.setTextColor(0xFFFFB3D9);
            nb.setPadding(dp(18), dp(10), dp(18), dp(10));
            buttons.addView(nb);
        }
        TextView pb = btn(positive, 15, v -> {
            dialog.dismiss(); if (posAction != null) posAction.onClick(v);
        });
        pb.setTypeface(Typeface.DEFAULT_BOLD);
        pb.setBackground(gradient(new int[]{0xFFFF6FB5, 0xFFFF4FA3, 0xFFC792FF}, 18, 0));
        pb.setPadding(dp(20), dp(10), dp(20), dp(10));
        buttons.addView(pb);
        panel.addView(buttons);
        dialog.setOnCancelListener(d -> { if (negAction != null) negAction.onClick(null); });
        dialog.show();
        if (dialog.getWindow() != null)
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    }

    // Bookmark & riwayat disimpan "judul\turl" per baris
    List<String[]> readList(String key) {
        List<String[]> out = new ArrayList<>();
        String raw = prefs.getString(key, "");
        if (raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            String[] p = line.split("\t", 2);
            if (p.length == 2) out.add(p);
        }
        return out;
    }
    void writeList(String key, List<String[]> list) {
        StringBuilder sb = new StringBuilder();
        for (String[] p : list) sb.append(p[0]).append('\t').append(p[1]).append('\n');
        prefs.edit().putString(key, sb.toString()).apply();
    }
    void toggleBookmark() {
        String url = web().getUrl(); if (url == null) return;
        List<String[]> list = readList("bookmarks");
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i)[1].equals(url)) {
                list.remove(i); writeList("bookmarks", list);
                toast("Bookmark dihapus"); return;
            }
        }
        String t = web().getTitle();
        list.add(0, new String[]{t == null || t.isEmpty() ? url : t, url});
        writeList("bookmarks", list);
        toast("Bookmark ditambahkan \u2606");
    }
    void addHistory(String title, String url) {
        if (url == null || url.startsWith("about:")) return;
        List<String[]> list = readList("history");
        list.removeIf(p -> p[1].equals(url));
        list.add(0, new String[]{title == null || title.isEmpty() ? url : title, url});
        while (list.size() > 100) list.remove(list.size() - 1);
        writeList("history", list);
    }
    void showList(String title, String key) {
        List<String[]> list = readList(key);
        if (list.isEmpty()) { toast(title + " masih kosong"); return; }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) items[i] = list.get(i)[0] + "\n" + list.get(i)[1];
        AlertDialog.Builder b = new AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(items, (d, which) -> web().loadUrl(list.get(which)[1]))
            .setNegativeButton("Tutup", null);
        if (key.equals("history"))
            b.setNeutralButton("Hapus Riwayat", (d, w) -> { writeList("history", new ArrayList<>()); toast("Riwayat dihapus"); });
        b.show();
    }

    void startDownload(String url, String ua, String cd, String mime) {
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.setMimeType(mime);
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null) r.addRequestHeader("Cookie", cookies);
            if (ua != null) r.addRequestHeader("User-Agent", ua);
            String name = URLUtil.guessFileName(url, cd, mime);
            r.setTitle(name);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
            toast("Mengunduh " + name);
        } catch (Exception e) {
            toast("Unduhan gagal dimulai");
        }
    }


    void registerUpdateReceiver() {
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                long id = i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (id == updateDownloadId && id != -1) openUpdateInstaller(id);
            }
        };
        IntentFilter f = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(r, f, Context.RECEIVER_EXPORTED);
        else registerReceiver(r, f);
    }

    void openUpdateInstaller(long id) {
        try {
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            Cursor cur = dm.query(new DownloadManager.Query().setFilterById(id));
            if (cur != null && cur.moveToFirst()) {
                int status = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                cur.close();
                if (status != DownloadManager.STATUS_SUCCESSFUL) { toast("Download update gagal"); return; }
            }
            Uri uri = dm.getUriForDownloadedFile(id);
            if (uri == null) { toast("File update tidak ditemukan"); return; }
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(uri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(install);
        } catch (Exception e) { toast("Tidak bisa membuka installer update"); }
    }

    void checkUpdate(boolean manual) {
        long now = System.currentTimeMillis();
        if (updateChecking || updateDialogShowing) return;
        if (!manual && now - lastUpdateCheck < 60000) return;
        lastUpdateCheck = now;
        updateChecking = true;
        if (manual) toast("Mengecek update...");
        new Thread(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(UPDATE_FEED + "?t=" + System.currentTimeMillis()).openConnection();
                conn.setConnectTimeout(15000); conn.setReadTimeout(15000);
                conn.setRequestProperty("Cache-Control", "no-cache");
                conn.setRequestProperty("Accept", "application/vnd.github.raw+json");
                if (conn.getResponseCode() != 200) throw new Exception("server " + conn.getResponseCode());
                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder(); String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close(); conn.disconnect();
                org.json.JSONObject j = new org.json.JSONObject(sb.toString());
                int code = j.getInt("version_code");
                String version = j.getString("version");
                String url = j.getString("url");
                String notes = j.optString("notes", "");
                runOnUiThread(() -> {
                    updateChecking = false;
                    if (isFinishing() || isDestroyed()) return;
                    if (code > VERSION_CODE) {
                        updateDialogShowing = true;
                        showPrettyDialog("Versi " + version + " sudah tersedia",
                            notes.isEmpty() ? "Update Aurora Glow sekarang?" : notes,
                            "Update Sekarang",
                            v -> { updateDialogShowing = false; downloadUpdate(url, version); },
                            "Nanti", v -> updateDialogShowing = false);
                    } else if (manual) {
                        showPrettyDialog("Sudah versi terbaru",
                            "Aurora Glow versi " + VERSION_NAME + " sudah yang terbaru.",
                            "OK", null, null, null);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    updateChecking = false;
                    if (manual) toast("Gagal cek update, coba lagi sebentar lagi");
                });
            }
        }).start();
    }

    void downloadUpdate(String url, String version) {
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.setMimeType("application/vnd.android.package-archive");
            r.setTitle("Aurora Glow " + version);
            r.setDescription("Mengunduh update...");
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                    "aurora-glow-v" + version + ".apk");
            updateDownloadId = ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
            toast("Mengunduh update versi " + version);
        } catch (Exception e) { toast("Download update gagal dimulai"); }
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_FILE && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCallback = null;
        }
    }

    @Override public void onBackPressed() {
        if (web().canGoBack()) web().goBack();
        else if (tabs.size() > 1) closeTab();
        else super.onBackPressed();
    }

    @Override protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
        for (WebView w : tabs) w.onPause();
    }
    @Override protected void onResume() {
        super.onResume();
        for (WebView w : tabs) w.onResume();
        checkUpdate(false);
    }
}
