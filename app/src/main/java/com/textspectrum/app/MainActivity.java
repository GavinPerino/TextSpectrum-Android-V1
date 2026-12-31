package com.textspectrum.app;
import android.os.Build;
import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * Standalone TextSpectrum messaging app.
 * Loads the designed HTML UI in a full-screen WebView.
 * Header stays at top. Custom keyboard is hidden on open and shown on tap of the input.
 * Supabase (client-side) handles encrypted message send/receive via the Web layer.
 */
public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private static final int FILE_CHOOSER_REQUEST = 1001;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
    }
}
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

        // Keep the whole app between the status bar and nav bar.
        // Padding goes on the WebView's parent, not the WebView itself:
        // WebView ignores its own padding for fixed-position panels,
        // but padding the parent shrinks the WebView's actual bounds.
        View rootView = (View) webView.getParent();
        rootView.setBackgroundColor(0xFF1e1e24);
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return windowInsets;
        });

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
        // Alias so JS can also call AndroidClipboard.getClipboard()
        webView.addJavascriptInterface(new NativeBridge(), "AndroidClipboard");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("https://") || url.startsWith("http://")) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception e) {
                        android.util.Log.d("TextSpectrum", "No browser for " + url);
                    }
                    return true;
                }
                return !url.startsWith("file://");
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

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                MainActivity.this.filePathCallback = filePathCallback;
                Intent intent = fileChooserParams.createIntent();
                try {
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    MainActivity.this.filePathCallback = null;
                    return false;
                }
                return true;
            }
        });
        // Load the designed UI (all icons & features preserved)
        webView.loadUrl("file:///android_asset/TextSpectrum-Keyboard.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (filePathCallback != null) {
                Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            }
        }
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
        @JavascriptInterface
        public void notifyNewMessage(String title, String body, String id) {
            String safeTitle = (title == null || title.isEmpty()) ? "TextSpectrum" : title;
            String safeBody = body == null ? "" : body;
            String safeId = (id == null || id.isEmpty())
                    ? String.valueOf(System.currentTimeMillis()) : id;
            runOnUiThread(() -> new NotificationHelper(MainActivity.this)
                    .showMessageNotification(safeTitle, safeBody, safeId));
        }
               @JavascriptInterface
        public void openNotificationSettings() {
            runOnUiThread(() -> {
                android.content.Intent intent = new android.content.Intent(
                        android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                intent.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
                startActivity(intent);
            });
        }
               @JavascriptInterface
        public boolean areNotificationsEnabled() {
            return androidx.core.app.NotificationManagerCompat
                    .from(MainActivity.this).areNotificationsEnabled();
        } @JavascriptInterface
        public String getClipboard() {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                    CharSequence t = cm.getPrimaryClip().getItemAt(0).getText();
                    return t != null ? t.toString() : "";
                }
            } catch (Exception e) {
                android.util.Log.d("TextSpectrum", "getClipboard failed: " + e.getMessage());
            }
            return "";
        }

        @JavascriptInterface
        public void setClipboard(String text) {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("TextSpectrum", text == null ? "" : text));
                }
            } catch (Exception e) {
                android.util.Log.d("TextSpectrum", "setClipboard failed: " + e.getMessage());
            }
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