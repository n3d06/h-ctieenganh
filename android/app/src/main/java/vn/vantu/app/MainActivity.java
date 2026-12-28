package vn.vantu.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.util.Locale;

/** Hiển thị trang học trong assets và cho trang dùng giọng đọc của máy. */
public class MainActivity extends Activity {
    private WebView web;
    private TextToSpeech tts;
    private boolean ready, failed;
    private String pending;
    private float pendingRate = 1f;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.bg));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if ("file".equals(r.getUrl().getScheme())) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()));
                } catch (ActivityNotFoundException e) {
                    note("Máy chưa có trình duyệt để mở liên kết");
                }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "AndroidApp");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        startTts();
    }

    private void startTts() {
        failed = false;
        tts = new TextToSpeech(this, status -> runOnUiThread(() -> {
            int lang = status == TextToSpeech.SUCCESS && tts != null ? tts.setLanguage(Locale.US) : TextToSpeech.ERROR;
            ready = lang >= TextToSpeech.LANG_AVAILABLE;
            failed = !ready;
            if (pending != null) {
                String text = pending;
                pending = null;
                speak(text, pendingRate);
            }
        }));
    }

    private void speak(String text, float rate) {
        if (failed) {
            note("Máy chưa có giọng đọc tiếng Anh. Vào Cài đặt, tìm \"Chuyển văn bản thành giọng nói\", cài Google và tải tiếng Anh.");
            if (tts != null) tts.shutdown();
            startTts(); // lần bấm sau sẽ nhận giọng vừa cài
        } else if (!ready) {
            pending = text;
            pendingRate = rate;
        } else {
            tts.setSpeechRate(rate);
            if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "word") == TextToSpeech.ERROR) {
                ready = false;
                tts.shutdown();
                pending = text;
                pendingRate = rate;
                startTts();
            }
        }
    }

    private void note(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private class Bridge {
        @JavascriptInterface
        public void speak(String text, float rate) {
            runOnUiThread(() -> MainActivity.this.speak(text, rate));
        }

        @JavascriptInterface
        public void stop() {
            runOnUiThread(() -> {
                pending = null;
                if (ready) tts.stop();
            });
        }

        @JavascriptInterface
        public void copy(String text) {
            runOnUiThread(() -> getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Tiến độ", text)));
        }
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.goBack ? goBack() : false", r -> {
            if (!"true".equals(r)) finish();
        });
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        web.destroy();
        super.onDestroy();
    }
}
