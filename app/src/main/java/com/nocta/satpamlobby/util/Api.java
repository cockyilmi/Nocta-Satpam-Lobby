package com.nocta.satpamlobby.util;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Klien HTTP JSON sederhana untuk server Nocta (login, chat, notifikasi, update). */
public final class Api {

    public static class ApiException extends Exception {
        public final int status;

        public ApiException(String message, int status) {
            super(message);
            this.status = status;
        }
    }

    public interface Result {
        /** Dipanggil di main thread. Salah satu dari json / error pasti null. */
        void onResult(JSONObject json, ApiException error);
    }

    private static final ExecutorService EX = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Api() {}

    public static JSONObject call(String method, String path, JSONObject body, boolean auth) throws ApiException {
        if (!Session.configured()) {
            throw new ApiException("Alamat server belum diatur (isi api_base_url di strings.xml)", 0);
        }
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(Session.baseUrl() + path).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setRequestMethod(method);
            c.setRequestProperty("Accept", "application/json");
            if (auth && Session.loggedIn()) c.setRequestProperty("Authorization", "Bearer " + Session.token());
            if (body != null) {
                byte[] b = body.toString().getBytes("UTF-8");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setFixedLengthStreamingMode(b.length);
                try (OutputStream o = c.getOutputStream()) {
                    o.write(b);
                }
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = in == null ? "" : read(in);
            JSONObject j;
            try {
                j = text.isEmpty() ? new JSONObject() : new JSONObject(text);
            } catch (JSONException e) {
                throw new ApiException("Server membalas HTTP " + code + " (bukan server Nocta?)", code);
            }
            if (code >= 400) throw new ApiException(j.optString("error", "Server membalas HTTP " + code), code);
            return j;
        } catch (ApiException e) {
            throw e;
        } catch (IOException e) {
            throw new ApiException("Tidak bisa terhubung ke server. Cek internet kamu.", 0);
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static void async(final String method, final String path, final JSONObject body,
                             final boolean auth, final Result cb) {
        EX.execute(() -> {
            JSONObject r = null;
            ApiException err = null;
            try {
                r = call(method, path, body, auth);
            } catch (ApiException e) {
                err = e;
            }
            final JSONObject fr = r;
            final ApiException fe = err;
            MAIN.post(() -> {
                if (fe != null && fe.status == 401 && auth && Session.loggedIn()) Session.clear();
                cb.onResult(fr, fe);
            });
        });
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        return out.toString("UTF-8");
    }
}
