package com.textspectrum.app;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * Standalone TextSpectrum messaging app.
 * Loads the designed HTML UI in a full-screen WebView.
 * Header stays at top. Custom keyboard is hidden on open and shown on tap of the input.
 * Supabase (client-side) handles encrypted message send/receive via the Web layer.
 */
public class MainActivity extends AppCompatActivity {

    private WebView webView;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Edge-to-edge, dark status/nav bars; keyboard starts hidden
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(0xFF1e1e24);
        getWindow().setNavigationBarColor(0xFF1e1e24);
        WindowInsetsControllerCompat insets = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (insets != null) {
            insets.setAppearanceLightStatusBars(false);
            insets.setAppearanceLightNavigationBars(false);
        }
        getWindow().setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
                        | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        setContentView(R.layout.activity_main);
        webView = findViewById(R.id.webview);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        // Network required for Supabase
        s.setBlockNetworkLoads(false);
        s.setBlockNetworkImage(false);

        webView.setBackgroundColor(0xFF1e1e24);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        // Bridge for any native helpers (clipboard, toast, etc.)
        webView.addJavascriptInterface(new NativeBridge(), "Native");
        webView.addJavascriptInterface(new NativeBridge(), "AndroidKeyboard");
        webView.addJavascriptInterface(new NativeBridge(), "AndroidInterface");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // Keep navigation inside the app
                String url = request.getUrl().toString();
                if (url.startsWith("file://") || url.startsWith("https://") || url.startsWith("http://")) {
                    return false;
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                // Ensure custom keyboard starts hidden (HTML already does this, reinforce)
                view.evaluateJavascript(
                        "(function(){var k=document.getElementById('kb');if(k)k.style.display='none';})();",
                        null);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                android.util.Log.d("TextSpectrum",
                        consoleMessage.message() + " -- line " + consoleMessage.lineNumber());
                return true;
            }
        });

        // Load the designed UI (all icons & features preserved)
        webView.loadUrl("file:///android_asset/TextSpectrum-Keyboard.html");
    }

    @Override
    public void onBackPressed() {
        // Let the HTML handle back (close panels) if possible; otherwise exit
        webView.evaluateJavascript(
                "(function(){" +
                        "var panels=['side-menu','variants-panel','emoji-panel','stickers-panel'," +
                        "'tools-panel','clipboard-panel','settings-panel','drawer1'];" +
                        "for(var i=0;i<panels.length;i++){" +
                        "  var el=document.getElementById(panels[i]);" +
                        "  if(el && el.style.display!=='none' && !el.classList.contains('hidden')){" +
                        "    el.style.display='none'; el.classList.add('hidden'); return true;" +
                        "  }" +
                        "}" +
                        "var kb=document.getElementById('kb');" +
                        "if(kb && kb.style.display==='block'){kb.style.display='none'; return true;}" +
                        "return false;" +
                        "})();",
                value -> {
                    if ("true".equals(value) || "\"true\"".equals(value)) {
                        // handled in web
                    } else {
                        if (webView.canGoBack()) {
                            webView.goBack();
                        } else {
                            MainActivity.super.onBackPressed();
                        }
                    }
                });
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    /**
     * Minimal native bridge. Message crypto & Supabase live in the Web layer.
     */
    public class NativeBridge {
        @JavascriptInterface
        public void showToast(String msg) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show());
        }

        @JavascriptInterface
        public void log(String msg) {
            android.util.Log.d("TextSpectrumJS", msg);
        }

        // Compatibility stubs from previous IME version (no-ops in standalone)
        @JavascriptInterface
        public void insertText(String text) { /* not used in standalone */ }

        @JavascriptInterface
        public void deleteText() { /* not used */ }

        @JavascriptInterface
        public void enterKey() { /* not used */ }

        @JavascriptInterface
        public void setColor(String hex) { /* colour handled in web */ }

        @JavascriptInterface
        public void setColor(int color) { /* colour handled in web */ }
    }
}
