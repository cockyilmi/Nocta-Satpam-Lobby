package com.nocta.satpamlobby.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/** Pembuat IQC (screenshot chat iPhone): memanggil API gambar yang sama dengan versi HTML. */
public class IqcApi {

    public static final String[] PROVIDERS = {"Axis", "Telkomsel", "Indosat", "XL", "Three", "Smartfren"};

    public static String buildUrl(String text, String provider, String jam, String baterai) throws IOException {
        return "https://api.nexray.eu.cc/maker/v1/iqc"
                + "?text=" + URLEncoder.encode(text, "UTF-8")
                + "&provider=" + URLEncoder.encode(provider, "UTF-8")
                + "&jam=" + URLEncoder.encode(jam, "UTF-8")
                + "&baterai=" + URLEncoder.encode(baterai, "UTF-8");
    }

    /** Ambil gambar hasil. Melempar IOException dengan pesan yang bisa langsung ditampilkan. */
    public static byte[] fetch(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        try {
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(40000);
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36");
            conn.setRequestProperty("Accept", "image/*,*/*;q=0.8");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("Server IQC membalas HTTP " + code);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = conn.getInputStream()) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            }
            byte[] data = out.toByteArray();
            if (data.length < 100) throw new IOException("Respons kosong dari server IQC");
            return data;
        } finally {
            conn.disconnect();
        }
    }
}
