package ir.gapgpt.acousticsonar;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.webkit.WebViewAssetLoader;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Arrays;

public class MainActivity extends AppCompatActivity {
    private static final String APP_ORIGIN = "https://appassets.androidplatform.net";
    private static final String START_URL = APP_ORIGIN + "/assets/index.html";
    private WebView webView;
    private PermissionRequest pendingAudioRequest;
    private ActivityResultLauncher<String> audioPermissionLauncher;
    private ActivityResultLauncher<Intent> audioPickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        audioPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    PermissionRequest request = pendingAudioRequest;
                    pendingAudioRequest = null;
                    if (granted && request != null) {
                        request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                    } else {
                        if (request != null) request.deny();
                        notifyAudioDenied();
                        Toast.makeText(this, R.string.microphone_permission_denied, Toast.LENGTH_LONG).show();
                    }
                });

        audioPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                    Uri uri = result.getData().getData();
                    if (uri == null) return;
                    try (InputStream input = getContentResolver().openInputStream(uri);
                         ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                        if (input == null) throw new IllegalStateException("Unable to open selected audio");
                        byte[] buffer = new byte[8192];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                        String encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP);
                        if (webView != null) {
                            webView.evaluateJavascript("if (window.loadAudioFromBase64) window.loadAudioFromBase64('" + encoded + "');", null);
                        }
                    } catch (Exception exception) {
                        Toast.makeText(this, R.string.audio_open_failed, Toast.LENGTH_LONG).show();
                    }
                });

        WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        webView.addJavascriptInterface(new AudioBridge(), "AndroidAudio");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            @SuppressWarnings("deprecation")
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                return assetLoader.shouldInterceptRequest(Uri.parse(url));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (url.startsWith(APP_ORIGIN)) {
                    view.evaluateJavascript("if (window.resumeSonarLifecycle) window.resumeSonarLifecycle();", null);
                }
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                runOnUiThread(() -> handleWebPermissionRequest(request));
            }
        });
        setContentView(webView);
        if (savedInstanceState == null) webView.loadUrl(START_URL);
        else webView.restoreState(savedInstanceState);
    }

    private void handleWebPermissionRequest(PermissionRequest request) {
        if (!APP_ORIGIN.equals(request.getOrigin().toString())) {
            request.deny();
            return;
        }
        boolean asksForAudio = Arrays.asList(request.getResources()).contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE);
        if (!asksForAudio) {
            request.deny();
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
        } else if (pendingAudioRequest == null) {
            pendingAudioRequest = request;
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        } else {
            request.deny();
        }
    }

    private void notifyAudioDenied() {
        if (webView != null) {
            webView.post(() -> webView.evaluateJavascript(
                    "if (window.onAndroidAudioPermissionDenied) window.onAndroidAudioPermissionDenied();", null));
        }
    }

    private class AudioBridge {
        @JavascriptInterface
        public void pickAudioFile() {
            runOnUiThread(() -> {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("audio/*");
                audioPickerLauncher.launch(intent);
            });
        }
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.evaluateJavascript("if (window.stopSonarLifecycle) window.stopSonarLifecycle();", null);
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.evaluateJavascript("if (window.resumeSonarLifecycle) window.resumeSonarLifecycle();", null);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (webView != null) webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.removeJavascriptInterface("AndroidAudio");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
