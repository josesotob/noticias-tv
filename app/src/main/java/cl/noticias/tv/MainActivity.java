package cl.noticias.tv;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends Activity {

    private static final String MENU = "file:///android_asset/menu.html";

    private FrameLayout root;
    private WebView web;
    private View customView;
    private WebChromeClient.CustomViewCallback customCb;
    private SharedPreferences prefs;
    private boolean onMenu = true;
    private long lastPageStart = 0;

    // Puntero (como un mouse) para manejar los reproductores con el control remoto
    private View cursor;
    private int cursorSize = 40;
    private float cx = 0;
    private float cy = 0;
    private boolean cursorInit = false;
    private boolean cursorMode = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideCursor = new Runnable() {
        @Override
        public void run() {
            if (cursor != null && !cursorMode) cursor.setVisibility(View.INVISIBLE);
        }
    };

    // Script que intenta activar el sonido del video
    private String unmuteJs = "";
    private String fullscreenJs = "";
    private int pageToken = 0;
    private int autoTaps = 0;
    private boolean confirming = false;

    // Dominios de anuncios que no se cargan (archivo assets/blocklist.txt)
    private final List<String> blockedHosts = new ArrayList<String>();
    private final List<String> blockedScopes = new ArrayList<String>();
    private volatile String pageHost = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("nc", MODE_PRIVATE);
        unmuteJs = readAsset("unmute.js");
        fullscreenJs = readAsset("fullscreen.js");
        String[] lines = readAsset("blocklist.txt").split("\n");
        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i].trim().toLowerCase();
            if (ln.length() == 0 || ln.startsWith("#")) continue;
            String scope = "";
            int bar = ln.indexOf('|');
            if (bar >= 0) {
                scope = ln.substring(bar + 1).trim();
                ln = ln.substring(0, bar).trim();
            }
            if (ln.length() > 0) {
                blockedHosts.add(ln);
                blockedScopes.add(scope);
            }
        }

        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        float density = getResources().getDisplayMetrics().density;
        cursorSize = (int) (30 * density);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(0xCCFFFFFF);
        gd.setStroke((int) (3 * density), 0xFFE0242A);
        cursor = new View(this);
        cursor.setBackground(gd);
        cursor.setVisibility(View.INVISIBLE);
        root.addView(cursor, new FrameLayout.LayoutParams(cursorSize, cursorSize));

        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
                try {
                    String host = req.getUrl().getHost();
                    if (host != null && isBlocked(host.toLowerCase())) {
                        return new WebResourceResponse("text/plain", "UTF-8", 404, "Blocked",
                                Collections.<String, String>emptyMap(),
                                new ByteArrayInputStream(new byte[0]));
                    }
                } catch (Exception ex) {
                    // si algo falla, se carga normal
                }
                return super.shouldInterceptRequest(v, req);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                if (url == null) return true;
                return !(url.startsWith("http://") || url.startsWith("https://") || url.startsWith("file:"));
            }

            @Override
            public void onPageStarted(WebView v, String url, Bitmap favicon) {
                super.onPageStarted(v, url, favicon);
                lastPageStart = SystemClock.uptimeMillis();
                pageToken++;
                autoTaps = 0;
                confirming = false;
                String ph = null;
                try {
                    ph = Uri.parse(url).getHost();
                } catch (Exception ex) {
                    // sin direccion
                }
                pageHost = (ph == null) ? "" : ph.toLowerCase();
                boolean wasMenu = onMenu;
                onMenu = url != null && url.startsWith("file:");
                // Si venimos del menu y vamos a un canal, lo recordamos para la proxima vez
                if (wasMenu && !onMenu && url != null && url.startsWith("http")) {
                    prefs.edit().putString("last", url).apply();
                    showHintOnce();
                }
                cursorMode = false;
                cursor.setVisibility(View.INVISIBLE);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                super.onPageFinished(v, url);
                if (onMenu) return;
                // Intentar activar el sonido varias veces mientras carga el reproductor
                final int tok = pageToken;
                int[] delays = {1500, 4000, 6000, 8000, 10000, 12000, 15000, 20000, 28000, 40000};
                for (int i = 0; i < delays.length; i++) {
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (tok == pageToken && !onMenu) runUnmute();
                        }
                    }, delays[i]);
                }
                // Si el video sigue pausado (esperando Play), tocar el centro de la pantalla
                int[] tapDelays = {2000, 3500, 5500, 9000, 14000, 20000, 30000};
                for (int t = 0; t < tapDelays.length; t++) {
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (tok == pageToken && !onMenu && customView == null) autoStartIfPaused();
                        }
                    }, tapDelays[t]);
                }
                // En la pagina de Chilevision: mostrar solo el reproductor, a pantalla completa
                if (pageHost.equals("chilevision.cl") || pageHost.endsWith(".chilevision.cl")) {
                    int[] fsDelays = {2000, 4000, 7000, 11000, 16000, 24000};
                    for (int j = 0; j < fsDelays.length; j++) {
                        handler.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                if (tok == pageToken && !onMenu && fullscreenJs.length() > 0) {
                                    web.evaluateJavascript(fullscreenJs, null);
                                }
                            }
                        }, fsDelays[j]);
                    }
                }
            }

            @SuppressWarnings("deprecation")
            @Override
            public void onReceivedError(WebView v, int code, String desc, String failingUrl) {
                if (onMenu || failingUrl == null) return;
                if (failingUrl.equals(v.getUrl()) || failingUrl.equals(v.getOriginalUrl())) {
                    loadMenu("1");
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCb = callback;
                root.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                web.setVisibility(View.GONE);
                cursor.bringToFront();
            }

            @Override
            public void onHideCustomView() {
                removeCustom(false);
            }
        });

        String last = prefs.getString("last", null);
        if (last != null && last.startsWith("https://")) {
            web.loadUrl(last);
        } else {
            loadMenu(null);
        }
    }

    private boolean isBlocked(String host) {
        String ph = pageHost;
        for (int i = 0; i < blockedHosts.size(); i++) {
            String b = blockedHosts.get(i);
            String sc = blockedScopes.get(i);
            boolean match = host.equals(b) || host.endsWith("." + b);
            if (!match) continue;
            // sin pagina indicada: vale siempre; con pagina: solo si estamos en esa pagina
            if (sc.length() == 0 || ph.equals(sc) || ph.endsWith("." + sc)) return true;
        }
        return false;
    }

    private String readAsset(String name) {
        try {
            InputStream in = getAssets().open(name);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            in.close();
            return bo.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static final String CHECK_JS =
            "(function(){var v=document.querySelectorAll('video');"
            + "for(var i=0;i<v.length;i++){if(!v[i].paused)return 'playing';}"
            + "return v.length?'paused':'none';})()";

    private void checkPaused(final Runnable ifPaused) {
        web.evaluateJavascript(CHECK_JS, new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String value) {
                if (value != null && value.contains("paused") && !onMenu && customView == null) {
                    ifPaused.run();
                }
            }
        });
    }

    // Si el video esta pausado: confirmar dos veces (con 0,8 s de diferencia) y recien ahi tocar.
    // Si un toque lo dejara pausado por error, la siguiente revision lo vuelve a arrancar.
    private void autoStartIfPaused() {
        if (autoTaps >= 4 || web == null || confirming) return;
        final int tok = pageToken;
        checkPaused(new Runnable() {
            @Override
            public void run() {
                confirming = true;
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        confirming = false;
                        if (tok != pageToken) return;
                        checkPaused(new Runnable() {
                            @Override
                            public void run() {
                                autoTaps++;
                                tapAt(web, web.getWidth() / 2f, web.getHeight() / 2f);
                            }
                        });
                    }
                }, 800);
            }
        });
    }

    private void runUnmute() {
        if (unmuteJs.length() > 0 && web != null) {
            web.evaluateJavascript(unmuteJs, null);
        }
    }

    private void showHintOnce() {
        int n = prefs.getInt("hints", 0);
        if (n < 4) {
            prefs.edit().putInt("hints", n + 1).apply();
            Toast.makeText(this,
                    "OK: activar sonido  -  Play/Pausa: puntero  -  Atras: volver a los canales",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void loadMenu(String err) {
        String last = prefs.getString("last", "");
        String u = MENU + "?last=" + Uri.encode(last);
        if (err != null) u += "&err=" + Uri.encode(err);
        cursorMode = false;
        cursor.setVisibility(View.INVISIBLE);
        web.loadUrl(u);
    }

    private void removeCustom(boolean notify) {
        if (customView == null) return;
        root.removeView(customView);
        customView = null;
        web.setVisibility(View.VISIBLE);
        if (notify && customCb != null) customCb.onCustomViewHidden();
        customCb = null;
    }

    private void ensureCursor() {
        if (!cursorInit) {
            cx = root.getWidth() / 2f;
            cy = root.getHeight() / 2f;
            cursorInit = true;
        }
    }

    private void showCursorAt() {
        cursor.setX(cx - cursorSize / 2f);
        cursor.setY(cy - cursorSize / 2f);
        cursor.setVisibility(View.VISIBLE);
        cursor.bringToFront();
        handler.removeCallbacks(hideCursor);
        handler.postDelayed(hideCursor, 5000);
    }

    private void moveCursor(int dx, int dy) {
        ensureCursor();
        int w = root.getWidth();
        int h = root.getHeight();
        float nx = Math.max(0, Math.min(w - 1, cx + dx));
        float ny = Math.max(0, Math.min(h - 1, cy + dy));
        boolean stuckY = (ny == cy);
        cx = nx;
        cy = ny;
        showCursorAt();
        // Si el puntero ya esta en el borde de arriba/abajo, desplazar la pagina
        if (dy != 0 && stuckY && customView == null) {
            web.scrollBy(0, dy * 6);
        }
    }

    private void tapAt(View v, float x, float y) {
        long t = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0);
        v.dispatchTouchEvent(down);
        down.recycle();
        MotionEvent up = MotionEvent.obtain(t, t + 80, MotionEvent.ACTION_UP, x, y, 0);
        v.dispatchTouchEvent(up);
        up.recycle();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        // Boton de menu del control: volver a la lista de canales
        if (k == KeyEvent.KEYCODE_MENU) {
            if (e.getAction() == KeyEvent.ACTION_UP) {
                removeCustom(true);
                loadMenu(null);
            }
            return true;
        }
        if (!onMenu) {
            // Play/Pausa del control: enciende o apaga el puntero
            if (k == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || k == KeyEvent.KEYCODE_MEDIA_PLAY
                    || k == KeyEvent.KEYCODE_MEDIA_PAUSE) {
                if (e.getAction() == KeyEvent.ACTION_UP) {
                    cursorMode = !cursorMode;
                    if (cursorMode) {
                        ensureCursor();
                        showCursorAt();
                    } else {
                        cursor.setVisibility(View.INVISIBLE);
                    }
                }
                return true;
            }
            // Con el puntero encendido, las flechas lo mueven
            if (cursorMode && (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
                    || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                if (e.getAction() == KeyEvent.ACTION_DOWN) {
                    int step = 30 + Math.min(e.getRepeatCount(), 20) * 8;
                    int dx = 0;
                    int dy = 0;
                    if (k == KeyEvent.KEYCODE_DPAD_LEFT) dx = -step;
                    if (k == KeyEvent.KEYCODE_DPAD_RIGHT) dx = step;
                    if (k == KeyEvent.KEYCODE_DPAD_UP) dy = -step;
                    if (k == KeyEvent.KEYCODE_DPAD_DOWN) dy = step;
                    moveCursor(dx, dy);
                }
                return true;
            }
            // OK: activar sonido (y, con el puntero encendido, tocar donde esta)
            if (k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) {
                if (e.getAction() == KeyEvent.ACTION_UP
                        && SystemClock.uptimeMillis() - lastPageStart > 1500) {
                    runUnmute();
                    if (cursorMode) {
                        ensureCursor();
                        showCursorAt();
                        tapAt(customView != null ? customView : web, cx, cy);
                    }
                }
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            removeCustom(true);
            return;
        }
        if (!onMenu) {
            loadMenu(null);
            return;
        }
        super.onBackPressed();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (web != null) {
            root.removeView(web);
            web.destroy();
        }
        super.onDestroy();
    }
}
