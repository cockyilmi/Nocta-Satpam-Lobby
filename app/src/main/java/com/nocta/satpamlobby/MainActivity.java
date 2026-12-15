package com.nocta.satpamlobby;

import android.annotation.SuppressLint;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.util.Base64;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Shell aktivitas tunggal: semua UI (lobby generator, TikTok downloader, HD enhance)
 * ada di assets/www/index.html dan dijalankan di dalam WebView.
 *
 * Java di sini cuma menjembatani 2 hal yang tidak bisa dilakukan WebView sendiri:
 *  1. Fetch ke API TikTok (tikwm) tanpa kena pembatasan CORS browser.
 *  2. Menyimpan file hasil (gambar lobby / hasil download / hasil enhance) ke
 *     penyimpanan publik device lewat MediaStore.
 */
public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private static final int FILE_CHOOSER_REQUEST = 7171;
    private static final int STORAGE_PERM_REQUEST = 7272;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        webView.addJavascriptInterface(new NativeBridge(), "NativeBridge");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                              FileChooserParams params) {
                filePathCallback = callback;
                Intent intent = params.createIntent();
                try {
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });

        ensureStoragePermissionIfNeeded();

        webView.loadUrl("file:///android_asset/www/index.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (filePathCallback == null) return;
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                String dataString = data.getDataString();
                if (dataString != null) {
                    results = new Uri[]{Uri.parse(dataString)};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private void ensureStoragePermissionIfNeeded() {
        // Android 10+ (API 29+) pakai MediaStore langsung, tidak butuh permission ini.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return;
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    STORAGE_PERM_REQUEST);
        }
    }

    private void evalJs(String js) {
        runOnUiThread(() -> webView.evaluateJavascript(js, null));
    }

    private static String jsStringEscape(String s) {
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", "\\n")
                .replace("\r", "");
    }

    /**
     * Semua method di sini dipanggil dari thread background oleh WebView
     * (bukan di main thread), jadi aman untuk jaringan, tapi kita tetap
     * harus balik ke UI thread lewat evalJs() untuk menyentuh WebView.
     */
    private class NativeBridge {

        @JavascriptInterface
        public void tiktokFetch(final String tiktokUrl, final String callbackId) {
            new Thread(() -> {
                String json;
                try {
                    String endpoint = "https://www.tikwm.com/api/?url="
                            + java.net.URLEncoder.encode(tiktokUrl, "UTF-8") + "&hd=1";
                    json = httpGet(endpoint);
                } catch (Exception e) {
                    json = "{\"code\":-1,\"msg\":\"" + jsStringEscape(String.valueOf(e.getMessage())) + "\"}";
                }
                String safe = jsStringEscape(json);
                evalJs("window.__nativeCallback && window.__nativeCallback('" + callbackId + "', '" + safe + "')");
            }).start();
        }

        /**
         * Download media (video/foto/audio TikTok) dari URL CDN langsung ke
         * penyimpanan publik device, lalu beri tahu JS lewat callback.
         */
        @JavascriptInterface
        public void downloadFromUrl(final String mediaUrl, final String filename,
                                     final String mime, final String callbackId) {
            new Thread(() -> {
                boolean ok = false;
                String message;
                try {
                    byte[] bytes = httpGetBytes(mediaUrl);
                    ok = saveBytesToMediaStore(bytes, filename, mime);
                    message = ok ? "Tersimpan di Download/Pictures/Movies" : "Gagal menyimpan file";
                } catch (Exception e) {
                    message = String.valueOf(e.getMessage());
                }
                final boolean okFinal = ok;
                final String msgFinal = jsStringEscape(String.valueOf(message));
                evalJs("window.__nativeCallback && window.__nativeCallback('" + callbackId
                        + "', '" + (okFinal ? "OK" : "ERR") + ":" + msgFinal + "')");
            }).start();
        }

        /**
         * Simpan hasil yang sudah diproses di JS (canvas lobby card, hasil HD enhance foto/video)
         * yang dikirim sebagai base64 (tanpa prefix data:...;base64,).
         */
        @JavascriptInterface
        public void saveBase64(final String base64Data, final String filename,
                                final String mime, final String callbackId) {
            new Thread(() -> {
                boolean ok;
                String message;
                try {
                    byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
                    ok = saveBytesToMediaStore(bytes, filename, mime);
                    message = ok ? "Tersimpan di galeri/Download" : "Gagal menyimpan file";
                } catch (Exception e) {
                    ok = false;
                    message = String.valueOf(e.getMessage());
                }
                final boolean okFinal = ok;
                final String msgFinal = jsStringEscape(String.valueOf(message));
                evalJs("window.__nativeCallback && window.__nativeCallback('" + callbackId
                        + "', '" + (okFinal ? "OK" : "ERR") + ":" + msgFinal + "')");
            }).start();
        }

        @JavascriptInterface
        public void toast(final String msg) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show());
        }
    }

    private static String httpGet(String urlStr) throws IOException {
        byte[] bytes = httpGetBytes(urlStr);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static byte[] httpGetBytes(String urlStr) throws IOException {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) NoctaSatpamLobby");
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        InputStream in = conn.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        in.close();
        conn.disconnect();
        return out.toByteArray();
    }

    /**
     * Simpan byte[] ke koleksi publik yang sesuai (Images/Movies/Downloads) lewat MediaStore
     * di Android 10+, atau fallback ke penulisan file langsung di Android 9 ke bawah.
     */
    private boolean saveBytesToMediaStore(byte[] bytes, String filename, String mime) throws IOException {
        if (mime == null) mime = "application/octet-stream";

        // Nama folder dasar (Pictures/Movies/Music/Download) - konstanta ini ada di semua API level.
        String baseDir;
        if (mime.startsWith("image/")) baseDir = Environment.DIRECTORY_PICTURES;
        else if (mime.startsWith("video/")) baseDir = Environment.DIRECTORY_MOVIES;
        else if (mime.startsWith("audio/")) baseDir = Environment.DIRECTORY_MUSIC;
        else baseDir = Environment.DIRECTORY_DOWNLOADS;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Kelas MediaStore.Downloads baru ada di API 29+, jadi hanya dirujuk di cabang ini.
            android.net.Uri collection;
            if (mime.startsWith("image/")) collection = android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            else if (mime.startsWith("video/")) collection = android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            else if (mime.startsWith("audio/")) collection = android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
            else collection = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI;

            ContentValues values = new ContentValues();
            values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, filename);
            values.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime);
            values.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, baseDir + "/NoctaSatpamLobby");
            Uri itemUri = getContentResolver().insert(collection, values);
            if (itemUri == null) return false;
            try (OutputStream os = getContentResolver().openOutputStream(itemUri)) {
                if (os == null) return false;
                os.write(bytes);
            }
            return true;
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(baseDir), "NoctaSatpamLobby");
            if (!dir.exists() && !dir.mkdirs()) {
                Log.w("NoctaSatpamLobby", "Gagal membuat folder " + dir);
            }
            File outFile = new File(dir, filename);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                fos.write(bytes);
            }
            // Beri tahu media scanner supaya file langsung muncul di galeri.
            sendBroadcast(new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, Uri.fromFile(outFile)));
            return true;
        }
    }
}
