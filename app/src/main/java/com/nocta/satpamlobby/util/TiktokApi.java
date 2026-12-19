package com.nocta.satpamlobby.util;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Downloader TikTok, 100% native (tanpa WebView, tanpa CORS).
 *
 * Perbaikan HTTP 403: sebelumnya cuma 1x GET ke tikwm dengan User-Agent HP.
 * Server (Cloudflare) sering menolak itu. Sekarang urutannya:
 *   1. Ambil link dari teks yang di-paste, lalu buka link pendek (vt.tiktok.com)
 *      ke link aslinya.
 *   2. tikwm via POST form + header ala browser (www.tikwm.com lalu tikwm.com),
 *      dengan jeda & ulang otomatis kalau kena batas 1 request/detik.
 *   3. Cadangan terakhir: baca langsung halaman TikTok (tanpa pihak ketiga).
 * Kalau semuanya gagal, pesan error menyebut penyebab tiap langkah.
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

    private static final String UA_DESKTOP =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    private static final String UA_MOBILE =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36";
    private static final String[] TIKWM_HOSTS = {"https://www.tikwm.com", "https://tikwm.com"};

    /** Cookie dari halaman TikTok (dipakai kalau file diunduh dari CDN TikTok langsung). */
    private static volatile String tiktokCookie = "";

    // ======================= PUBLIC =======================

    public static Result fetch(String input) throws TiktokException {
        String url = extractUrl(input);
        if (url == null) throw new TiktokException("Link tidak valid.");
        String resolved = resolveRedirect(url);

        List<String> problems = new ArrayList<>();

        // --- 2. tikwm ---
        List<String> targets = new ArrayList<>();
        targets.add(resolved);
        if (!resolved.equals(url)) targets.add(url);
        for (String target : targets) {
            try {
                return fetchViaTikwm(target);
            } catch (TiktokException e) {
                problems.add("tikwm: " + e.getMessage());
                if (isFinal(e.getMessage())) break; // link salah/privat, percuma coba yang lain
            }
        }

        // --- 3. halaman TikTok langsung ---
        try {
            return fetchViaTiktokPage(resolved);
        } catch (TiktokException e) {
            problems.add("langsung: " + e.getMessage());
        }

        StringBuilder sb = new StringBuilder("Gagal mengambil media. ");
        for (int i = 0; i < problems.size(); i++) {
            if (i > 0) sb.append(" | ");
            sb.append(problems.get(i));
        }
        sb.append(". Coba lagi sebentar atau ganti jaringan (WiFi/data).");
        throw new TiktokException(sb.toString());
    }

    /** Download file apapun (video/foto/audio) dari URL CDN, kembalikan byte-nya. */
    public static byte[] downloadBytes(String url) throws IOException {
        boolean viaTikwm = url.contains("tikwm.com");
        Map<String, String> h = new LinkedHashMap<>();
        h.put("User-Agent", viaTikwm ? UA_DESKTOP : UA_MOBILE);
        h.put("Accept", "*/*");
        h.put("Referer", viaTikwm ? "https://www.tikwm.com/" : "https://www.tiktok.com/");
        String cookie = tiktokCookie;
        if (!viaTikwm && !cookie.isEmpty()) h.put("Cookie", cookie);

        Resp r = http("GET", url, null, h, 90000);
        if (r.code < 200 || r.code >= 300) throw new HttpStatusException(r.code);
        return r.body;
    }

    // ======================= PROVIDER: TIKWM =======================

    private static Result fetchViaTikwm(String target) throws TiktokException {
        String lastProblem = "tidak ada respons";
        for (String host : TIKWM_HOSTS) {
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    Map<String, String> h = new LinkedHashMap<>();
                    h.put("User-Agent", UA_DESKTOP);
                    h.put("Accept", "application/json, text/javascript, */*; q=0.01");
                    h.put("Accept-Language", "en-US,en;q=0.9,id;q=0.8");
                    h.put("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                    h.put("Origin", host);
                    h.put("Referer", host + "/");
                    h.put("X-Requested-With", "XMLHttpRequest");

                    String body = "url=" + URLEncoder.encode(target, "UTF-8") + "&count=12&cursor=0&web=1&hd=1";
                    Resp r = http("POST", host + "/api/", body, h, 30000);

                    if (r.code != 200) {
                        lastProblem = "HTTP " + r.code;
                        break; // coba host berikutnya
                    }

                    JSONObject json;
                    try {
                        json = new JSONObject(new String(r.body, StandardCharsets.UTF_8));
                    } catch (Exception e) {
                        lastProblem = "respons bukan JSON";
                        break;
                    }

                    int code = json.optInt("code", -1);
                    String msg = json.optString("msg", "");
                    if (code == 0 && json.optJSONObject("data") != null) {
                        return parseTikwm(json.getJSONObject("data"), host);
                    }
                    if (msg.toLowerCase().contains("limit")) { // 1 request/detik
                        lastProblem = "kena batas request";
                        sleep(1500);
                        continue;
                    }
                    // Link salah / video privat / dihapus: jangan dicoba ulang.
                    throw new TiktokException(msg.isEmpty() ? "Gagal mengambil data, cek link-nya." : msg);
                } catch (TiktokException e) {
                    throw e;
                } catch (IOException e) {
                    lastProblem = e.getMessage() == null ? "gagal konek" : e.getMessage();
                    break;
                } catch (Exception e) {
                    lastProblem = String.valueOf(e.getMessage());
                    break;
                }
            }
        }
        throw new TiktokException(lastProblem);
    }

    private static Result parseTikwm(JSONObject data, String host) {
        Result r = new Result();
        r.title = data.optString("title", "TikTok");
        r.cover = abs(data.optString("cover", ""), host);
        r.hdplay = abs(data.optString("hdplay", ""), host);
        r.play = abs(data.optString("play", ""), host);
        r.music = abs(data.optString("music", ""), host);
        JSONArray imgs = data.optJSONArray("images");
        if (imgs != null) {
            for (int i = 0; i < imgs.length(); i++) r.images.add(abs(imgs.optString(i), host));
        }
        return r;
    }

    private static String abs(String u, String host) {
        if (u == null || u.isEmpty()) return "";
        if (u.startsWith("//")) return "https:" + u;
        if (u.startsWith("/")) return host + u;
        return u;
    }

    // ======================= PROVIDER: HALAMAN TIKTOK =======================

    private static Result fetchViaTiktokPage(String pageUrl) throws TiktokException {
        try {
            Map<String, String> h = new LinkedHashMap<>();
            h.put("User-Agent", UA_DESKTOP);
            h.put("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
            h.put("Accept-Language", "en-US,en;q=0.9");
            Resp r = http("GET", pageUrl, null, h, 30000);
            if (r.code != 200) throw new TiktokException("HTTP " + r.code);

            String html = new String(r.body, StandardCharsets.UTF_8);
            int marker = html.indexOf("__UNIVERSAL_DATA_FOR_REHYDRATION__");
            if (marker < 0) throw new TiktokException("data video tidak ditemukan di halaman");
            int start = html.indexOf('>', marker) + 1;
            int end = html.indexOf("</script>", start);
            if (start <= 0 || end < 0) throw new TiktokException("format halaman berubah");

            JSONObject root = new JSONObject(html.substring(start, end));
            JSONObject detail = root.getJSONObject("__DEFAULT_SCOPE__").optJSONObject("webapp.video-detail");
            if (detail == null) throw new TiktokException("video tidak ditemukan / privat");
            JSONObject item = detail.optJSONObject("itemInfo") == null ? null
                    : detail.getJSONObject("itemInfo").optJSONObject("itemStruct");
            if (item == null) throw new TiktokException("video tidak ditemukan / privat");

            Result res = new Result();
            res.title = item.optString("desc", "TikTok");

            JSONObject video = item.optJSONObject("video");
            JSONObject imagePost = item.optJSONObject("imagePost");
            if (video != null) res.cover = video.optString("cover", "");

            if (imagePost != null && imagePost.optJSONArray("images") != null) {
                JSONArray arr = imagePost.getJSONArray("images");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject iu = arr.getJSONObject(i).optJSONObject("imageURL");
                    if (iu != null && iu.optJSONArray("urlList") != null && iu.getJSONArray("urlList").length() > 0) {
                        res.images.add(iu.getJSONArray("urlList").getString(0));
                    }
                }
            } else if (video != null) {
                res.play = video.optString("playAddr", "");
                if (res.play.isEmpty()) res.play = video.optString("downloadAddr", "");
                // bitrate tertinggi sebagai "HD"
                JSONArray br = video.optJSONArray("bitrateInfo");
                long best = -1;
                if (br != null) {
                    for (int i = 0; i < br.length(); i++) {
                        JSONObject b = br.optJSONObject(i);
                        if (b == null) continue;
                        JSONObject pa = b.optJSONObject("PlayAddr");
                        long rate = b.optLong("Bitrate", 0);
                        if (pa != null && pa.optJSONArray("UrlList") != null
                                && pa.getJSONArray("UrlList").length() > 0 && rate > best) {
                            best = rate;
                            res.hdplay = pa.getJSONArray("UrlList").getString(0);
                        }
                    }
                }
                if (res.hdplay.isEmpty()) res.hdplay = res.play;
            }
            JSONObject music = item.optJSONObject("music");
            if (music != null) res.music = music.optString("playUrl", "");

            if (res.play.isEmpty() && res.images.isEmpty()) {
                throw new TiktokException("tidak ada media yang bisa diunduh");
            }
            tiktokCookie = r.cookies; // dibutuhkan CDN TikTok saat download
            return res;
        } catch (TiktokException e) {
            throw e;
        } catch (IOException e) {
            throw new TiktokException(e.getMessage() == null ? "gagal konek" : e.getMessage());
        } catch (Exception e) {
            throw new TiktokException("gagal membaca data (" + e.getClass().getSimpleName() + ")");
        }
    }

    // ======================= UTIL =======================

    /** Ambil URL pertama dari teks (orang sering paste caption + link sekaligus). */
    private static String extractUrl(String input) {
        if (input == null) return null;
        Matcher m = Pattern.compile("https?://[^\\s]+").matcher(input.trim());
        return m.find() ? m.group() : null;
    }

    /** Buka link pendek (vt./vm.tiktok.com) jadi link asli; kalau gagal pakai link semula. */
    private static String resolveRedirect(String url) {
        if (!(url.contains("vt.tiktok.com") || url.contains("vm.tiktok.com") || url.contains("/t/"))) return url;
        try {
            Map<String, String> h = new LinkedHashMap<>();
            h.put("User-Agent", UA_DESKTOP);
            Resp r = http("GET", url, null, h, 15000);
            String fin = r.finalUrl;
            if (fin != null && fin.contains("tiktok.com") && !fin.equals(url)) {
                int q = fin.indexOf('?');
                return q > 0 ? fin.substring(0, q) : fin;
            }
        } catch (Exception ignored) {
            // pakai link semula
        }
        return url;
    }

    /** Pesan error yang tidak berguna kalau dicoba ulang di server lain. */
    private static boolean isFinal(String msg) {
        if (msg == null) return false;
        String m = msg.toLowerCase();
        return m.contains("privat") || m.contains("private") || m.contains("removed")
                || m.contains("deleted") || m.contains("not exist") || m.contains("invalid");
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ======================= HTTP =======================

    private static class HttpStatusException extends IOException {
        final int code;

        HttpStatusException(int code) {
            super("HTTP " + code);
            this.code = code;
        }
    }

    private static class Resp {
        int code;
        byte[] body = new byte[0];
        String finalUrl = "";
        String cookies = "";
    }

    private static Resp http(String method, String urlStr, String postBody, Map<String, String> headers,
                             int readTimeoutMs) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        try {
            conn.setRequestMethod(method);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(readTimeoutMs);
            conn.setInstanceFollowRedirects(true);
            for (Map.Entry<String, String> e : headers.entrySet()) {
                conn.setRequestProperty(e.getKey(), e.getValue());
            }
            if (postBody != null) {
                byte[] b = postBody.getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setFixedLengthStreamingMode(b.length);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(b);
                }
            }

            Resp r = new Resp();
            r.code = conn.getResponseCode();
            InputStream in = r.code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (in != null) {
                try (InputStream is = in) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = is.read(buf)) != -1) out.write(buf, 0, n);
                    r.body = out.toByteArray();
                }
            }
            r.finalUrl = conn.getURL() == null ? "" : conn.getURL().toString();

            StringBuilder ck = new StringBuilder();
            for (Map.Entry<String, List<String>> e : conn.getHeaderFields().entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase("Set-Cookie")) {
                    for (String c : e.getValue()) {
                        int semi = c.indexOf(';');
                        if (ck.length() > 0) ck.append("; ");
                        ck.append(semi > 0 ? c.substring(0, semi) : c);
                    }
                }
            }
            r.cookies = ck.toString();
            return r;
        } finally {
            conn.disconnect();
        }
    }
}
