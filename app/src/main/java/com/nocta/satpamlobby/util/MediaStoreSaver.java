package com.nocta.satpamlobby.util;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Simpan file hasil (foto lobby, hasil download TikTok, hasil HD enhance)
 * ke penyimpanan publik device - MediaStore di Android 10+, fallback file
 * langsung di Android 9 ke bawah. Dipakai bersama oleh semua fitur.
 */
public class MediaStoreSaver {

    private static final String TAG = "NoctaSatpamLobby";
    private static final String SUBFOLDER = "NoctaSatpamLobby";

    public static boolean saveBitmap(Context context, Bitmap bitmap, String filename, Bitmap.CompressFormat format, int quality) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(format, quality, out);
        String mime = format == Bitmap.CompressFormat.PNG ? "image/png" : "image/jpeg";
        try {
            return saveBytes(context, out.toByteArray(), filename, mime);
        } catch (IOException e) {
            Log.e(TAG, "Gagal simpan bitmap", e);
            return false;
        }
    }

    public static boolean saveBytes(Context context, byte[] bytes, String filename, String mime) throws IOException {
        if (mime == null) mime = "application/octet-stream";

        String baseDir;
        if (mime.startsWith("image/")) baseDir = Environment.DIRECTORY_PICTURES;
        else if (mime.startsWith("video/")) baseDir = Environment.DIRECTORY_MOVIES;
        else if (mime.startsWith("audio/")) baseDir = Environment.DIRECTORY_MUSIC;
        else baseDir = Environment.DIRECTORY_DOWNLOADS;

        ContentResolver resolver = context.getContentResolver();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Uri collection;
            if (mime.startsWith("image/")) collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            else if (mime.startsWith("video/")) collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            else if (mime.startsWith("audio/")) collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
            else collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI;

            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
            values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, baseDir + "/" + SUBFOLDER);
            Uri itemUri = resolver.insert(collection, values);
            if (itemUri == null) return false;
            try (OutputStream os = resolver.openOutputStream(itemUri)) {
                if (os == null) return false;
                os.write(bytes);
            }
            return true;
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(baseDir), SUBFOLDER);
            if (!dir.exists() && !dir.mkdirs()) {
                Log.w(TAG, "Gagal membuat folder " + dir);
            }
            File outFile = new File(dir, filename);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                fos.write(bytes);
            }
            context.sendBroadcast(new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, Uri.fromFile(outFile)));
            return true;
        }
    }

    /** Simpan file yang sudah ada di penyimpanan app (mis. hasil export video) ke MediaStore publik. */
    public static boolean saveExistingFile(Context context, File source, String filename, String mime) {
        try {
            byte[] bytes = readAllBytes(source);
            return saveBytes(context, bytes, filename, mime);
        } catch (IOException e) {
            Log.e(TAG, "Gagal copy file ke MediaStore", e);
            return false;
        }
    }

    private static byte[] readAllBytes(File file) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        try (java.io.FileInputStream fis = new java.io.FileInputStream(file)) {
            while ((n = fis.read(buf)) != -1) out.write(buf, 0, n);
        }
        return out.toByteArray();
    }
}
