package com.nocta.satpamlobby.util;

import android.content.Context;
import android.content.SharedPreferences;

import com.nocta.satpamlobby.R;

import org.json.JSONObject;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Menyimpan sesi login (token + data akun) dan alamat server. */
public final class Session {

    private static SharedPreferences sp;
    private static String baseUrl = "";
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    private Session() {}

    public static void init(Context c) {
        sp = c.getSharedPreferences("nocta_session", Context.MODE_PRIVATE);
        String u = c.getString(R.string.api_base_url).trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        baseUrl = u;
    }

    public static String baseUrl() { return baseUrl; }

    public static boolean configured() {
        return baseUrl.startsWith("http") && !baseUrl.contains("GANTI");
    }

    public static String token() { return sp.getString("token", ""); }
    public static boolean loggedIn() { return !token().isEmpty(); }
    public static String uid() { return sp.getString("uid", ""); }
    public static String username() { return sp.getString("username", ""); }
    public static String name() { return sp.getString("name", ""); }
    public static String role() { return sp.getString("role", "user"); }
    public static boolean isOwner() { return "owner".equals(role()); }

    public static void save(String token, JSONObject user) {
        sp.edit().putString("token", token).apply();
        writeUser(user);
        fire();
    }

    public static void updateUser(JSONObject user) {
        writeUser(user);
        fire();
    }

    private static void writeUser(JSONObject user) {
        if (user == null) return;
        sp.edit()
                .putString("uid", user.optString("id"))
                .putString("username", user.optString("username"))
                .putString("name", user.optString("name"))
                .putString("role", user.optString("role", "user"))
                .apply();
    }

    public static void clear() {
        long seen = lastNotifSeen();
        sp.edit().clear().putLong("notif_seen", seen).apply();
        fire();
    }

    public static long lastNotifSeen() { return sp.getLong("notif_seen", 0); }
    public static void setLastNotifSeen(long id) { sp.edit().putLong("notif_seen", id).apply(); }

    public static void addListener(Runnable r) { if (!LISTENERS.contains(r)) LISTENERS.add(r); }
    public static void removeListener(Runnable r) { LISTENERS.remove(r); }

    private static void fire() {
        for (Runnable r : LISTENERS) r.run();
    }
}
