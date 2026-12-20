package com.nocta.satpamlobby.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.nocta.satpamlobby.util.MediaStoreSaver;

/** Editor Foto Miring (HTML dari assets) dalam WebView. Tombol Simpan -> galeri. */
public class MiringFragment extends BaseFragment {

    private WebView web;
    private ValueCallback<Uri[]> chooserCb;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<String> picker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (chooserCb != null) {
                    chooserCb.onReceiveValue(uri == null ? null : new Uri[]{uri});
                    chooserCb = null;
                }
            });

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        FrameLayout root = new FrameLayout(requireContext());
        web = new WebView(requireContext());
        web.setBackgroundColor(0xFF111111);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false); // file:///android_asset tetap bisa dibuka
        web.addJavascriptInterface(new Bridge(), "NoctaBridge");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (chooserCb != null) chooserCb.onReceiveValue(null);
                chooserCb = cb;
                picker.launch("image/*");
                return true;
            }
        });
        web.loadUrl("file:///android_asset/editor_miring.html");
        root.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    @Override
    public void onDestroyView() {
        if (chooserCb != null) {
            chooserCb.onReceiveValue(null);
            chooserCb = null;
        }
        if (web != null) {
            web.removeJavascriptInterface("NoctaBridge");
            web.destroy();
            web = null;
        }
        super.onDestroyView();
    }

    private class Bridge {
        @JavascriptInterface
        public void saveImage(final String base64) {
            final Context ctx = getContext();
            if (ctx == null) return;
            final Context app = ctx.getApplicationContext();
            new Thread(() -> {
                boolean saved = false;
                try {
                    byte[] data = Base64.decode(base64, Base64.DEFAULT);
                    saved = MediaStoreSaver.saveBytes(app, data,
                            "nocta_miring_" + System.currentTimeMillis() + ".png", "image/png");
                } catch (Exception ignored) {
                    // saved tetap false
                }
                final boolean result = saved;
                handler.post(() -> {
                    if (!isAdded()) return;
                    if (result) ok("Foto tersimpan ke galeri");
                    else err("Gagal menyimpan foto");
                });
            }).start();
        }
    }
}
