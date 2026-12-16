package com.nocta.satpamlobby.util;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Downloader TikTok lewat API publik tikwm.com. Request dilakukan native
 * (bukan dari WebView) jadi tidak ada batasan CORS sama sekali.
 *
 * Catatan perbaikan bug sebelumnya: HttpURLConnection.getInputStream() pada
 * respons error (4xx/5xx) melempar FileNotFoundException yang message-nya
 * adalah URL itu sendiri - makanya dulu error yang tampil cuma berupa URL.
 * Sekarang response code dicek dulu & error stream dibaca kalau gagal.
 */
public class TiktokApi {

    public static class Result {
        public String title = "";
        public String cover = "";
        public String hdplay = "";
        public String play = "";
        public String music = "";
        public List<String> images = new ArrayList<>();
    }

    /** Dilempar ketika request gagal; message-nya sudah human-readable. */
    public static class TiktokException extends Exception {
        public TiktokException(String message) {
            super(message);
        }
    }

    public static Result fetch(String tiktokUrl) throws TiktokException {
        String endpoint;
        try {
            endpoint = "https://www.tikwm.com/api/?url="
                    + URLEncoder.encode(tiktokUrl, "UTF-8") + "&hd=1";
        } catch (Exception e) {
            throw new TiktokException("Link tidak valid.");
        }

        String body;
        try {
            body = httpGet(endpoint);
        } catch (HttpStatusException e) {
            throw new TiktokException("Server TikTok menolak permintaan (HTTP " + e.code + "). Coba lagi beberapa saat.");
        } catch (IOException e) {
            throw new TiktokException("Gagal konek ke server: " + e.getMessage());
        }

        JSONObject json;
        try {
            json = new JSONObject(body);
        } catch (Exception e) {
            throw new TiktokException("Respons server tidak bisa dibaca (bukan JSON).");
        }

        int code = json.optInt("code", -1);
        if (code != 0) {
            throw new TiktokException(json.optString("msg", "Gagal mengambil data, cek link-nya."));
        }

        JSONObject data = json.optJSONObject("data");
        if (data == null) {
            throw new TiktokException("Data kosong dari server.");
        }

        Result r = new Result();
        r.title = data.optString("title", "TikTok");
        r.cover = data.optString("cover", "");
        r.hdplay = data.optString("hdplay", "");
        r.play = data.optString("play", "");
        r.music = data.optString("music", "");

        JSONArray imgs = data.optJSONArray("images");
        if (imgs != null) {
            for (int i = 0; i < imgs.length(); i++) {
                r.images.add(imgs.optString(i));
            }
        }
        return r;
    }

    /** Download file apapun (video/foto/audio) dari URL CDN, kembalikan byte-nya. */
    public static byte[] downloadBytes(String url) throws IOException {
        return httpGetBytes(url);
    }

    // ---------------- Internal HTTP helpers ----------------

    private static class HttpStatusException extends IOException {
        final int code;
        HttpStatusException(int code) {
            super("HTTP " + code);
            this.code = code;
        }
    }

    private static String httpGet(String urlStr) throws IOException {
        return new String(httpGetBytes(urlStr), StandardCharsets.UTF_8);
    }

    private static byte[] httpGetBytes(String urlStr) throws IOException {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        // Header browser-like: beberapa endpoint menolak request tanpa User-Agent/Referer yang wajar.
        conn.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Mobile Safari/537.36");
        conn.setRequestProperty("Referer", "https://www.tikwm.com/");
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);

        int status = conn.getResponseCode();
        InputStream in = (status >= 200 && status < 300) ? conn.getInputStream() : conn.getErrorStream();
        if (in == null) {
            conn.disconnect();
            throw new HttpStatusException(status);
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        in.close();
        conn.disconnect();

        if (status < 200 || status >= 300) {
            throw new HttpStatusException(status);
        }
        return out.toByteArray();
    }
}
