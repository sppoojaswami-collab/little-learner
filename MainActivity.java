package com.littlelearners.app;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import java.util.Locale;

public class MainActivity extends Activity {
    private WebView webView;
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xFFEAF0FF);
        getWindow().setNavigationBarColor(0xFFFCE8F2);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        );

        webView = new WebView(this);
        webView.setBackgroundColor(0xFFEAF0FF);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);

        webView.addJavascriptInterface(new TtsBridge(), "AndroidTTS");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        setContentView(webView);

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(Locale.UK);
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA
                    && result != TextToSpeech.LANG_NOT_SUPPORTED;
                if (!ttsReady) {
                    tts.setLanguage(Locale.ENGLISH);
                    ttsReady = true;
                }
                tts.setPitch(1.05f);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) { }
                    @Override public void onDone(String utteranceId) {
                        notifySpeechDone(utteranceId);
                    }
                    @Override public void onError(String utteranceId) {
                        notifySpeechDone(utteranceId);
                    }
                });
            }
        });

        webView.loadUrl("file:///android_asset/index.html");
    }

    private void speakNative(String text, float rate, String utteranceId) {
        if (tts == null || !ttsReady || text == null) return;
        tts.setSpeechRate(Math.max(0.5f, Math.min(rate, 1.5f)));
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId);
    }

    private void notifySpeechDone(String id) {
        if (webView == null) return;
        String safeId = id.replace("\\", "\\\\").replace("'", "\\'");
        webView.post(() -> {
            if (webView != null) {
                webView.evaluateJavascript(
                    "if(window.onNativeSpeechDone)window.onNativeSpeechDone('" + safeId + "');",
                    null
                );
            }
        });
    }

    private class TtsBridge {
        @JavascriptInterface
        public void speak(String text, float rate) {
            runOnUiThread(() -> speakNative(text, rate, "tap-" + System.nanoTime()));
        }

        @JavascriptInterface
        public void speakWithId(String text, float rate, String id) {
            runOnUiThread(() -> speakNative(text, rate, "auto-" + id));
        }

        @JavascriptInterface
        public void stop() {
            runOnUiThread(() -> {
                if (tts != null) tts.stop();
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
