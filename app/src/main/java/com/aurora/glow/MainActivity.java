package com.aurora.glow;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.res.Configuration;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.database.Cursor;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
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
    static final int CYAN = 0xFFFF4FA3;
    boolean darkMode = false;
    int TEXT = 0xFF5B2144, MUTED = 0xFFA05C7E;
    int bgColor() { return darkMode ? 0xFF1A0F16 : 0xFFFFF7FA; }
    int titleColor() { return darkMode ? 0xFFFF8FC7 : 0xFFD6337A; }
    int rowColor() { return darkMode ? 0xFF3A1E30 : 0xFFFFEAF3; }
    int iconBgColor() { return darkMode ? 0xFF2E1626 : 0xFFFFF0F6; }
    GradientDrawable panelGradient(int radius) {
        return darkMode
            ? gradient(new int[]{0xFF2A1622, 0xFF351B2C, 0xFF24121E}, radius, 0xFFFF6FB5)
            : gradient(new int[]{0xFFFFFFFF, 0xFFFFE4F0, 0xFFFFF7FA}, radius, 0xFFFF6FB5);
    }
    static final String HOME = "https://www.google.com";
    static final String UPDATE_FEED = "https://api.github.com/repos/pangeranboss/browser-istana-pro/contents/latest.json";
    // Versi dibaca dari APK terinstall agar tidak loop menawarkan versi yang sama.
    int installedVersionCode() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; }
        catch (Exception e) { return 15; }
    }
    String installedVersionName() {
        try { String v = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
              return v == null ? "2.4" : v; }
        catch (Exception e) { return "2.4"; }
    }
    long updateDownloadId = -1;
    final Handler handler = new Handler(Looper.getMainLooper());
    final java.util.Map<Long,String> activeDownloads = new java.util.HashMap<>();
    boolean updateChecking = false;
    boolean updateDialogShowing = false;
    long lastUpdateCheck = 0;
    static final String DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    final List<WebView> tabs = new ArrayList<>();
    int current = 0;
    boolean desktopMode = false;
    LinearLayout rootLayout, topBar, bottomBar, addrWrapLayout;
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
        return darkMode
            ? gradient(new int[]{0xFF24121E, 0xFF2E1626, 0xFF24121E}, 0, 0)
            : gradient(new int[]{0xFFFFFFFF, 0xFFFFE4F0, 0xFFFFFFFF}, 0, 0);
    }
    GradientDrawable addrGradient() {
        return darkMode
            ? gradient(new int[]{0xFF331A2B, 0xFF2A1422}, 22, 0xFFFF6FB5)
            : gradient(new int[]{0xFFFFE4F0, 0xFFFFF0F6}, 22, 0xFFFF6FB5);
    }
    void applyTheme() {
        TEXT = darkMode ? 0xFFFFE4F0 : 0xFF5B2144;
        MUTED = darkMode ? 0xFFD8A7BE : 0xFFA05C7E;
        if (rootLayout != null) rootLayout.setBackgroundColor(bgColor());
        if (topBar != null) topBar.setBackground(barGradient());
        if (bottomBar != null) bottomBar.setBackground(barGradient());
        if (addrWrapLayout != null) addrWrapLayout.setBackground(addrGradient());
        if (address != null) { address.setTextColor(TEXT); address.setHintTextColor(MUTED); }
        if (webHolder != null) webHolder.setBackgroundColor(bgColor());
        getWindow().setStatusBarColor(bgColor());
        getWindow().setNavigationBarColor(bgColor());
        View decor = getWindow().getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (darkMode) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        else flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        decor.setSystemUiVisibility(flags);
        for (WebView w : tabs) { w.setBackgroundColor(bgColor()); applyWebDark(w); }
        syncNav();
    }
    // Google asli: JANGAN paksa gelap (force-dark/algorithmic/invert) karena
    // halaman jadi hitam tapi gambar doodle tetap kotak putih. Tema web murni
    // dari prefers-color-scheme (uiMode di attachBaseContext), jadi Google
    // menyajikan tema dark/terang aslinya sendiri, logo menyatu tanpa kotak.
    void applyWebDark(WebView w) {
        if (w == null) return;
        try {
            java.lang.reflect.Method m = w.getSettings().getClass()
                    .getMethod("setAlgorithmicDarkeningAllowed", boolean.class);
            m.invoke(w.getSettings(), false);
        } catch (Exception ignored) {}
        try {
            java.lang.reflect.Method m = w.getSettings().getClass()
                    .getMethod("setForceDark", int.class);
            m.invoke(w.getSettings(), 0);
        } catch (Exception ignored) {}
        // Bersihkan sisa style invert dari versi lama bila masih menempel.
        try { w.evaluateJavascript(
            "(function(){var s=document.getElementById('aurora-dark');if(s)s.remove();})()", null);
        } catch (Exception ignored) {}
        fixGoogleLogo(w);
    }
    // Google asli standar: doodle bergerak/musiman di homepage diganti logo
    // Google biasa (transparan) dari server Google sendiri, jadi tidak ada
    // gambar bergerak dan tidak ada kotak putih. Dark pakai logo versi light,
    // terang pakai logo warna biasa. Hanya homepage Google, bukan hasil cari.
    void fixGoogleLogo(WebView w) {
        if (w == null) return;
        String url = w.getUrl();
        if (url == null) return;
        try {
            Uri u = Uri.parse(url);
            String host = u.getHost();
            if (host == null || !(host.contains("google."))) return;
            String path = u.getPath();
            if (path != null && !(path.equals("/") || path.equals("/webhp")
                    || path.equals("/search") && u.getQueryParameter("q") == null)) return;
            if (u.getQueryParameter("q") != null) return;
        } catch (Exception ignored) { return; }
        String logo = darkMode
            ? "https://www.google.com/images/branding/googlelogo/2x/googlelogo_light_color_272x92dp.png"
            : "https://www.google.com/images/branding/googlelogo/2x/googlelogo_color_272x92dp.png";
        String js = "(function(){var logo='" + logo + "';"
            + "function std(img){if(img.dataset.auroraStd)return;img.dataset.auroraStd='1';"
            + "img.removeAttribute('srcset');img.src=logo;img.alt='Google';"
            + "img.style.background='transparent';img.style.width='272px';"
            + "img.style.maxWidth='82vw';img.style.height='auto';img.style.objectFit='contain';"
            + "var p=img.parentElement;for(var i=0;i<5&&p&&p!==document.body;i++){"
            + "p.style.background='transparent';p.style.backgroundImage='none';"
            + "p.style.height='auto';p.style.minHeight='0';p=p.parentElement;}}"
            + "function fix(){try{"
            + "var links=document.querySelectorAll('a[href*=\"doodles\"]');"
            + "for(var i=0;i<links.length;i++){var a=links[i];"
            + "if(!a.dataset.auroraStd){a.dataset.auroraStd='1';"
            + "a.innerHTML='<img alt=\"Google\">';std(a.querySelector('img'));}}"
            + "var imgs=document.querySelectorAll('img');"
            + "for(var j=0;j<imgs.length;j++){var im=imgs[j];var s=im.src||'';"
            + "if(s.indexOf('/logos/doodles/')>=0||im.alt==='Google')std(im);}"
            + "}catch(e){}}"
            + "fix();var n=0;var iv=setInterval(function(){fix();if(++n>25)clearInterval(iv);},400);"
            + "})()";
        try { w.evaluateJavascript(js, null); } catch (Exception ignored) {}
    }
    // Reset preferensi tema Google (cookie PREF) + cache agar Google tidak
    // menyajikan tema lama dari cache/cookie. Cookie login tidak disentuh.
    void resetGoogleTheme() {
        try {
            CookieManager cm = CookieManager.getInstance();
            String exp = "PREF=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/";
            cm.setCookie("https://www.google.com", exp);
            cm.setCookie("https://google.com", exp + "; Domain=.google.com");
            cm.flush();
        } catch (Exception ignored) {}
        try { new WebView(this).clearCache(true); } catch (Exception ignored) {}
    }

    @Override protected void attachBaseContext(Context base) {
        boolean dark = base.getSharedPreferences("browser_istana_pro", MODE_PRIVATE)
                .getBoolean("dark", false);
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (dark ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        super.attachBaseContext(base.createConfigurationContext(cfg));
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
        backBtn.setColorFilter(web().canGoBack() ? 0xFFFF4FA3 : (darkMode ? 0xFF7A4A63 : 0xFFD8A7BE));
        forwardBtn.setColorFilter(web().canGoForward() ? 0xFFC792FF : (darkMode ? 0xFF7A4A63 : 0xFFD8A7BE));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("browser_istana_pro", MODE_PRIVATE);
        desktopMode = prefs.getBoolean("desktop", false);
        darkMode = prefs.getBoolean("dark", false);
        setTheme(darkMode ? R.style.AppThemeDark : R.style.AppTheme);
        TEXT = darkMode ? 0xFFFFE4F0 : 0xFF5B2144;
        MUTED = darkMode ? 0xFFD8A7BE : 0xFFA05C7E;
        CookieManager.getInstance().setAcceptCookie(true);
        if (!prefs.getBoolean("googleNativeV24", false)) {
            resetGoogleTheme();
            prefs.edit().putBoolean("googleNativeV24", true).apply();
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bgColor()); rootLayout = root;

        // Address bar row (sesuai mockup: gembok + alamat + tab + titik tiga)
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackground(barGradient()); topBar = top;
        top.setPadding(dp(10), dp(8), dp(6), dp(8));

        LinearLayout addrWrap = new LinearLayout(this);
        addrWrap.setOrientation(LinearLayout.HORIZONTAL);
        addrWrap.setGravity(Gravity.CENTER_VERTICAL);
        addrWrap.setBackground(addrGradient()); addrWrapLayout = addrWrap;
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
        tabCount.setBackground(gradient(new int[]{0xFFFF6FB5, 0xFFC792FF}, 10, 0)); tabCount.setTextColor(0xFFFFFFFF); tabCount.setTypeface(Typeface.DEFAULT_BOLD);
        tabCount.setTextColor(0xFFFFFFFF);
        LinearLayout.LayoutParams tcp = new LinearLayout.LayoutParams(dp(34), dp(34));
        tcp.setMargins(dp(8), 0, dp(2), 0);
        top.addView(tabCount, tcp);
        top.addView(iconBtn(R.drawable.ic_more, 0xFFFF4FA3, "Menu", v -> showMenu(v)),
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
        bottom.setBackground(barGradient()); bottomBar = bottom;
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
        int[] iconColors = {0xFFFF4FA3, 0xFFC792FF, 0xFFFF6FAE, 0xFFE75496, 0xFFFF4FA3, 0xFFB388FF};
        for (int i = 0; i < icons.length; i++) {
            ImageView t = iconBtn(icons[i], iconColors[i], descs[i], acts[i]);
            if (i == 0) backBtn = t;
            if (i == 1) forwardBtn = t;
            bottom.addView(t, new LinearLayout.LayoutParams(0, dp(52), 1));
        }
        root.addView(bottom);
        setContentView(root);
        applyTheme();

        String start = HOME;
        Intent in = getIntent();
        if (in != null && in.getData() != null) start = in.getDataString();
        String savedTabs = prefs.getString("restoreTabs", null);
        if (savedTabs != null && !savedTabs.isEmpty()) {
            prefs.edit().remove("restoreTabs").apply();
            String[] urls = savedTabs.split("\n");
            for (String u : urls) if (!u.isEmpty()) newTab(u);
            int cur = prefs.getInt("restoreCurrent", tabs.size() - 1);
            if (cur >= 0 && cur < tabs.size()) { current = cur; showCurrent(); }
        } else newTab(start);
        registerUpdateReceiver();
        checkUpdate(false);
    }

    WebView web() { return tabs.get(current); }

    WebView makeWebView() {
        WebView w = new WebView(this);
        w.setBackgroundColor(bgColor());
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
                applyWebDark(v);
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
        lockIcon.setColorFilter(url.startsWith("https://") ? 0xFFFF4FA3 : 0xFFFFB020);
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
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(18), dp(20), dp(14));
        panel.setBackground(panelGradient(26));
        TextView title = new TextView(this);
        title.setText("Tab (" + tabs.size() + ")");
        title.setTextColor(titleColor()); title.setTextSize(21);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        panel.addView(title);
        TextView sub = new TextView(this);
        sub.setText("Pilih tab yang mau dibuka");
        sub.setTextColor(MUTED); sub.setTextSize(13);
        sub.setPadding(0, dp(2), 0, dp(12));
        panel.addView(sub);
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(Math.min(360, 64 * tabs.size() + 8))));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).create();
        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            String t = tabs.get(i).getTitle(); String u = tabs.get(i).getUrl();
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setBackground(i == current
                ? gradient(new int[]{0xFFFF6FB5, 0xFFFF4FA3, 0xFFC792FF}, 16, 0)
                : rounded(rowColor(), 16, 0x55FF4FA3));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.setMargins(0, 0, 0, dp(7));
            TextView dot = new TextView(this);
            dot.setText(i == current ? "\u25CF" : "\u25CB");
            dot.setTextColor(i == current ? 0xFFFFFFFF : 0xFFFF4FA3); dot.setTextSize(16);
            row.addView(dot);
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(10), 0, 0, 0);
            TextView name = new TextView(this);
            name.setText(t != null && !t.isEmpty() ? t : "Tab baru");
            name.setTextColor(i == current ? 0xFFFFFFFF : TEXT); name.setTextSize(16); name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(name);
            TextView url = new TextView(this);
            url.setText(u == null ? HOME : u);
            url.setTextColor(i == current ? 0xFFFFE3F1 : MUTED); url.setTextSize(12);
            url.setMaxLines(1); url.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(url);
            row.addView(texts, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.setOnClickListener(v -> { dialog.dismiss(); current = idx; showCurrent(); });
            list.addView(row, rp);
        }
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END);
        buttons.setPadding(0, dp(6), 0, 0);
        TextView close = btn("Tutup Tab Ini", 14, v -> { dialog.dismiss(); closeTab(); });
        close.setTextColor(0xFFE75496); close.setPadding(dp(12), dp(10), dp(12), dp(10));
        buttons.addView(close);
        TextView cancel = btn("Batal", 14, v -> dialog.dismiss());
        cancel.setTextColor(0xFFE75496); cancel.setPadding(dp(12), dp(10), dp(12), dp(10));
        buttons.addView(cancel);
        TextView add = btn("+ Tab Baru", 14, v -> { dialog.dismiss(); newTab(HOME); });
        add.setTypeface(Typeface.DEFAULT_BOLD);
        add.setBackground(gradient(new int[]{0xFFFF6FB5, 0xFFFF4FA3, 0xFFC792FF}, 18, 0));
        add.setTextColor(0xFFFFFFFF);
        add.setPadding(dp(16), dp(10), dp(16), dp(10));
        buttons.addView(add);
        panel.addView(buttons);
        dialog.show();
        if (dialog.getWindow() != null)
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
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
        panel.setBackground(panelGradient(24));
        TextView title = new TextView(this);
        title.setText("Aurora Glow");
        title.setTextColor(titleColor()); title.setTextSize(21);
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
                ViewGroup.LayoutParams.MATCH_PARENT, dp(480)));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).create();
        String[] labels = {"Tab Baru", "Tambah Bookmark", "Bookmark", "Riwayat", "Unduhan",
                desktopMode ? "Mode Desktop aktif" : "Mode Desktop",
                darkMode ? "Mode Dark aktif" : "Mode Dark", "Bagikan Halaman",
                "Halaman Awal (Google)", "Cek Update", "Tentang Aurora Glow"};
        int[] icons = {R.drawable.ic_add, R.drawable.ic_star, R.drawable.ic_bookmark,
                R.drawable.ic_history, R.drawable.ic_download, R.drawable.ic_desktop,
                R.drawable.ic_dark, R.drawable.ic_share, R.drawable.ic_home,
                R.drawable.ic_update, R.drawable.ic_info};
        int[] colors = {0xFFFF6FB5, 0xFFF59E0B, 0xFFFF4FA3, 0xFFC792FF, 0xFF14B8A6,
                0xFF6366F1, 0xFF8B5CF6, 0xFFFF4FA3, 0xFF2E9E5B, 0xFFFF5C8A, 0xFFB388FF};
        int[] ids = {1, 2, 3, 4, 5, 6, 11, 7, 8, 10, 9};
        for (int i = 0; i < labels.length; i++) {
            final int id = ids[i];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(9), dp(10), dp(9));
            row.setBackground(rounded(rowColor(), 16, 0x33FF8FC7));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.setMargins(0, 0, 0, dp(7));
            ImageView iv = new ImageView(this);
            iv.setImageResource(icons[i]);
            iv.setColorFilter(colors[i]);
            iv.setPadding(dp(8), dp(8), dp(8), dp(8));
            iv.setBackground(rounded(iconBgColor(), 14, colors[i]));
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
                case 5: showDownloads(); break;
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
                case 11:
                    darkMode = !darkMode;
                    StringBuilder sb = new StringBuilder();
                    for (WebView w : tabs) {
                        String u = w.getUrl();
                        sb.append(u == null ? HOME : u).append("\n");
                    }
                    resetGoogleTheme();
                    prefs.edit().putBoolean("dark", darkMode)
                            .putString("restoreTabs", sb.toString())
                            .putInt("restoreCurrent", current).apply();
                    toast(darkMode ? "Mode Dark aktif" : "Mode Terang aktif");
                    recreate();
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
                        "Versi " + installedVersionName() + "\nBrowser pink aesthetic.\nSesi login tersimpan di perangkat ini.",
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
        panel.setBackground(panelGradient(26));
        TextView title = new TextView(this);
        title.setText(titleText); title.setTextColor(titleColor());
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
            nb.setTextColor(0xFFE75496);
            nb.setPadding(dp(18), dp(10), dp(18), dp(10));
            buttons.addView(nb);
        }
        TextView pb = btn(positive, 15, v -> {
            dialog.dismiss(); if (posAction != null) posAction.onClick(v);
        });
        pb.setTypeface(Typeface.DEFAULT_BOLD);
        pb.setBackground(gradient(new int[]{0xFFFF6FB5, 0xFFFF4FA3, 0xFFC792FF}, 18, 0));
        pb.setTextColor(0xFFFFFFFF);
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
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(18), dp(20), dp(14));
        panel.setBackground(panelGradient(26));
        TextView tvTitle = new TextView(this);
        tvTitle.setText(title); tvTitle.setTextColor(titleColor()); tvTitle.setTextSize(21);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD); tvTitle.setPadding(0, 0, 0, dp(12));
        panel.addView(tvTitle);
        ScrollView scroll = new ScrollView(this);
        LinearLayout rows = new LinearLayout(this); rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rows);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(380)));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).create();
        for (String[] item : list) {
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(12), dp(9), dp(12), dp(9));
            row.setBackground(rounded(rowColor(), 16, 0x55FF4FA3));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.setMargins(0, 0, 0, dp(7));
            TextView n = new TextView(this); n.setText(item[0]); n.setTextColor(TEXT);
            n.setTextSize(15); n.setMaxLines(1);
            n.setEllipsize(android.text.TextUtils.TruncateAt.END); row.addView(n);
            TextView u = new TextView(this); u.setText(item[1]); u.setTextColor(MUTED);
            u.setTextSize(12); u.setMaxLines(1);
            u.setEllipsize(android.text.TextUtils.TruncateAt.END); row.addView(u);
            row.setOnClickListener(v -> { dialog.dismiss(); web().loadUrl(item[1]); });
            rows.addView(row, rp);
        }
        LinearLayout buttons = new LinearLayout(this); buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END); buttons.setPadding(0, dp(6), 0, 0);
        if (key.equals("history")) {
            TextView clear = btn("Hapus Riwayat", 14, v -> {
                dialog.dismiss(); writeList("history", new ArrayList<>()); toast("Riwayat dihapus");
            });
            clear.setTextColor(0xFFE75496); clear.setPadding(dp(12), dp(10), dp(12), dp(10));
            buttons.addView(clear);
        }
        TextView close = btn("Tutup", 14, v -> dialog.dismiss());
        close.setTypeface(Typeface.DEFAULT_BOLD);
        close.setBackground(gradient(new int[]{0xFFFF6FB5, 0xFFFF4FA3, 0xFFC792FF}, 18, 0));
        close.setTextColor(0xFFFFFFFF);
        close.setPadding(dp(18), dp(10), dp(18), dp(10));
        buttons.addView(close); panel.addView(buttons);
        dialog.show();
        if (dialog.getWindow() != null)
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    }

    // Daftar unduhan di dalam Aurora Glow (tidak membuka aplikasi Files)
    void showDownloads() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(18), dp(20), dp(14));
        panel.setBackground(panelGradient(26));
        TextView tvTitle = new TextView(this);
        tvTitle.setText("Unduhan"); tvTitle.setTextColor(titleColor()); tvTitle.setTextSize(21);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        panel.addView(tvTitle);
        TextView sub = new TextView(this);
        sub.setText("File yang diunduh dari Aurora Glow");
        sub.setTextColor(MUTED); sub.setTextSize(13);
        sub.setPadding(0, dp(2), 0, dp(12));
        panel.addView(sub);
        ScrollView scroll = new ScrollView(this);
        LinearLayout rows = new LinearLayout(this); rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rows);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(420)));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).create();

        int count = 0;
        try {
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            Cursor cur = dm.query(new DownloadManager.Query()
                    .setFilterByStatus(DownloadManager.STATUS_SUCCESSFUL
                            | DownloadManager.STATUS_RUNNING
                            | DownloadManager.STATUS_PENDING
                            | DownloadManager.STATUS_PAUSED
                            | DownloadManager.STATUS_FAILED));
            java.text.SimpleDateFormat fmt =
                    new java.text.SimpleDateFormat("d MMM yyyy, HH:mm", new java.util.Locale("id", "ID"));
            if (cur != null) {
                // Terbaru di atas
                if (cur.moveToLast()) {
                    do {
                        final long id = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));
                        String name = cur.getString(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE));
                        if (name == null || name.isEmpty()) name = "File unduhan";
                        int st = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                        long total = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                        long done = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                        long when = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP));
                        String statusText; int statusColor;
                        if (st == DownloadManager.STATUS_SUCCESSFUL) { statusText = "Selesai"; statusColor = 0xFF2E9E5B; }
                        else if (st == DownloadManager.STATUS_RUNNING) { statusText = "Mengunduh"; statusColor = 0xFFFF4FA3; }
                        else if (st == DownloadManager.STATUS_FAILED) { statusText = "Gagal"; statusColor = 0xFFE5484D; }
                        else if (st == DownloadManager.STATUS_PAUSED) { statusText = "Dijeda"; statusColor = 0xFFF59E0B; }
                        else { statusText = "Menunggu"; statusColor = 0xFFE75496; }
                        long size = total > 0 ? total : done;
                        final String fileName = name;
                        final String fileStatus = statusText;
                        String meta = statusText + "  •  " + humanSize(size)
                                + (when > 0 ? "  •  " + fmt.format(new java.util.Date(when)) : "");

                        LinearLayout row = new LinearLayout(this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(dp(12), dp(10), dp(8), dp(10));
                        row.setBackground(rounded(rowColor(), 16, 0x55FF4FA3));
                        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        rp.setMargins(0, 0, 0, dp(7));
                        ImageView iv = new ImageView(this);
                        iv.setImageResource(R.drawable.ic_download);
                        iv.setColorFilter(statusColor);
                        iv.setPadding(dp(8), dp(8), dp(8), dp(8));
                        iv.setBackground(rounded(iconBgColor(), 14, statusColor));
                        row.addView(iv, new LinearLayout.LayoutParams(dp(42), dp(42)));
                        LinearLayout texts = new LinearLayout(this);
                        texts.setOrientation(LinearLayout.VERTICAL);
                        texts.setPadding(dp(12), 0, dp(4), 0);
                        TextView n = new TextView(this); n.setText(name); n.setTextColor(TEXT);
                        n.setTextSize(15); n.setMaxLines(2);
                        n.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE); texts.addView(n);
                        TextView m = new TextView(this); m.setText(meta); m.setTextColor(MUTED);
                        m.setTextSize(12); m.setPadding(0, dp(2), 0, 0); texts.addView(m);
                        row.addView(texts, new LinearLayout.LayoutParams(0,
                                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                        TextView del = btn("Hapus", 13, v -> {
                            try { dm.remove(id); } catch (Exception ignored) {}
                            activeDownloads.remove(id);
                            dialog.dismiss(); toast("Unduhan dihapus"); showDownloads();
                        });
                        del.setTextColor(0xFFFF4FA3);
                        del.setPadding(dp(10), dp(10), dp(10), dp(10));
                        row.addView(del);
                        if (st == DownloadManager.STATUS_SUCCESSFUL) {
                            row.setOnClickListener(v -> { dialog.dismiss(); openDownloadedFile(id); });
                        } else {
                            row.setOnClickListener(v -> toast(fileStatus + ": " + fileName));
                        }
                        rows.addView(row, rp);
                        count++;
                    } while (cur.moveToPrevious() && count < 100);
                }
                cur.close();
            }
        } catch (Exception ignored) {}
        if (count == 0) {
            TextView empty = new TextView(this);
            empty.setText("Belum ada unduhan.\nFile yang boss unduh dari Aurora Glow akan tampil di sini.");
            empty.setTextColor(MUTED); empty.setTextSize(15);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(12), dp(36), dp(12), dp(36));
            empty.setBackground(rounded(rowColor(), 16, 0x55FF4FA3));
            rows.addView(empty);
        }
        LinearLayout buttons = new LinearLayout(this); buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END); buttons.setPadding(0, dp(6), 0, 0);
        TextView close = btn("Tutup", 14, v -> dialog.dismiss());
        close.setTypeface(Typeface.DEFAULT_BOLD);
        close.setBackground(gradient(new int[]{0xFFFF6FB5, 0xFFFF4FA3, 0xFFC792FF}, 18, 0));
        close.setTextColor(0xFFFFFFFF);
        close.setPadding(dp(18), dp(10), dp(18), dp(10));
        buttons.addView(close); panel.addView(buttons);
        dialog.show();
        if (dialog.getWindow() != null)
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    }

    void startDownload(String url, String ua, String cd, String mime) {
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            if (mime != null) r.setMimeType(mime);
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null) r.addRequestHeader("Cookie", cookies);
            if (ua != null) r.addRequestHeader("User-Agent", ua);
            String name = URLUtil.guessFileName(url, cd, mime);
            r.setTitle(name);
            r.setDescription("Mengunduh dari Aurora Glow");
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            long id = ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(r);
            activeDownloads.put(id, name);
            showDownloadProgress(id, name);
        } catch (Exception e) {
            toast("Unduhan gagal dimulai");
        }
    }

    String humanSize(long bytes) {
        if (bytes < 0) return "?";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0);
    }

    void showDownloadProgress(long id, String name) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(22), dp(20), dp(22), dp(16));
        panel.setBackground(panelGradient(26));
        TextView title = new TextView(this);
        title.setText("Mengunduh file"); title.setTextColor(titleColor());
        title.setTextSize(20); title.setTypeface(Typeface.DEFAULT_BOLD);
        panel.addView(title);
        TextView file = new TextView(this);
        file.setText(name); file.setTextColor(TEXT); file.setTextSize(15);
        file.setPadding(0, dp(8), 0, dp(12)); file.setMaxLines(2);
        file.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        panel.addView(file);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100); bar.setProgress(0);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFFFF4FA3));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(darkMode ? 0xFF3A1E30 : 0xFFFFE4F0));
        panel.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(14)));
        TextView status = new TextView(this);
        status.setText("Menyiapkan unduhan..."); status.setTextColor(MUTED);
        status.setTextSize(13); status.setPadding(0, dp(8), 0, dp(14));
        panel.addView(status);
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL); buttons.setGravity(Gravity.END);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).setCancelable(false).create();
        TextView cancel = btn("Batalkan", 14, v -> {
            try { ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).remove(id); } catch (Exception ignored) {}
            activeDownloads.remove(id); dialog.dismiss(); toast("Unduhan dibatalkan");
        });
        cancel.setTextColor(0xFFE75496); cancel.setPadding(dp(14), dp(10), dp(14), dp(10));
        buttons.addView(cancel);
        TextView hide = btn("Sembunyikan", 14, v -> dialog.dismiss());
        hide.setTypeface(Typeface.DEFAULT_BOLD);
        hide.setBackground(gradient(new int[]{0xFFFF6FB5, 0xFFFF4FA3, 0xFFC792FF}, 18, 0));
        hide.setTextColor(0xFFFFFFFF);
        hide.setPadding(dp(16), dp(10), dp(16), dp(10));
        buttons.addView(hide); panel.addView(buttons);
        dialog.show();
        if (dialog.getWindow() != null)
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        pollDownload(id, name, dialog, bar, status, title, buttons);
    }

    void pollDownload(long id, String name, AlertDialog dialog, ProgressBar bar,
                      TextView status, TextView title, LinearLayout buttons) {
        if (!dialog.isShowing()) return;
        try {
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            Cursor cur = dm.query(new DownloadManager.Query().setFilterById(id));
            if (cur == null || !cur.moveToFirst()) {
                if (cur != null) cur.close();
                handler.postDelayed(() -> pollDownload(id, name, dialog, bar, status, title, buttons), 700);
                return;
            }
            int st = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            long done = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            long total = cur.getLong(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
            cur.close();
            if (st == DownloadManager.STATUS_SUCCESSFUL) {
                activeDownloads.remove(id);
                title.setText("Unduhan selesai");
                bar.setProgress(100);
                status.setText(name + " tersimpan di folder Download" +
                        (total > 0 ? " (" + humanSize(total) + ")" : ""));
                buttons.removeAllViews();
                TextView close = btn("Tutup", 14, v -> dialog.dismiss());
                close.setTextColor(0xFFE75496); close.setPadding(dp(14), dp(10), dp(14), dp(10));
                buttons.addView(close);
                TextView open = btn("Buka File", 14, v -> { dialog.dismiss(); openDownloadedFile(id); });
                open.setTypeface(Typeface.DEFAULT_BOLD);
                open.setBackground(gradient(new int[]{0xFFFF6FB5, 0xFFFF4FA3, 0xFFC792FF}, 18, 0));
        open.setTextColor(0xFFFFFFFF);
                open.setPadding(dp(16), dp(10), dp(16), dp(10));
                buttons.addView(open);
                return;
            }
            if (st == DownloadManager.STATUS_FAILED) {
                activeDownloads.remove(id);
                title.setText("Unduhan gagal");
                status.setText("File tidak berhasil diunduh, coba lagi ya.");
                buttons.removeAllViews();
                TextView close = btn("Tutup", 14, v -> dialog.dismiss());
                close.setTypeface(Typeface.DEFAULT_BOLD);
                close.setBackground(gradient(new int[]{0xFFFF6FB5, 0xFFFF4FA3, 0xFFC792FF}, 18, 0));
        close.setTextColor(0xFFFFFFFF);
                close.setPadding(dp(16), dp(10), dp(16), dp(10));
                buttons.addView(close);
                return;
            }
            if (total > 0) {
                int pct = (int) (done * 100 / total);
                bar.setIndeterminate(false); bar.setProgress(pct);
                status.setText(pct + "%  •  " + humanSize(done) + " dari " + humanSize(total));
            } else {
                bar.setIndeterminate(true);
                status.setText("Mengunduh... " + humanSize(done));
            }
        } catch (Exception ignored) {}
        handler.postDelayed(() -> pollDownload(id, name, dialog, bar, status, title, buttons), 500);
    }

    void openDownloadedFile(long id) {
        try {
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            Uri uri = dm.getUriForDownloadedFile(id);
            if (uri == null) { toast("File tidak ditemukan"); return; }
            String type = dm.getMimeTypeForDownloadedFile(id);
            Intent open = new Intent(Intent.ACTION_VIEW);
            open.setDataAndType(uri, type == null ? "*/*" : type);
            open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(open);
        } catch (Exception e) { toast("Tidak ada aplikasi untuk membuka file ini"); }
    }

    void registerUpdateReceiver() {
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                long id = i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (id == updateDownloadId && id != -1) openUpdateInstaller(id);
                else if (activeDownloads.containsKey(id)) {
                    String n = activeDownloads.remove(id);
                    toast("Unduhan selesai: " + n);
                }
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
                String feedPackage = j.optString("package", "");
                runOnUiThread(() -> {
                    updateChecking = false;
                    if (isFinishing() || isDestroyed()) return;
                    boolean samePackage = feedPackage.isEmpty() || feedPackage.equals(getPackageName());
                    int dismissed = prefs == null ? 0 : prefs.getInt("dismissed_update_code", 0);
                    if (samePackage && code > installedVersionCode() && (manual || code != dismissed)) {
                        updateDialogShowing = true;
                        showPrettyDialog("Versi " + version + " sudah tersedia",
                            notes.isEmpty() ? "Update Aurora Glow sekarang?" : notes,
                            "Update Sekarang",
                            v -> { updateDialogShowing = false; downloadUpdate(url, version); },
                            "Nanti", v -> { updateDialogShowing = false;
                                if (prefs != null) prefs.edit().putInt("dismissed_update_code", code).apply(); });
                    } else if (manual) {
                        showPrettyDialog("Sudah versi terbaru",
                            "Aurora Glow versi " + installedVersionName() + " sudah yang terbaru.",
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
