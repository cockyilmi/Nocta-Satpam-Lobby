package com.nocta.satpamlobby.util;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.TextView;

import java.util.Locale;

/** Helper kecil: avatar huruf pertama, tombol lihat/sembunyikan password, dialog seragam. */
public final class Ui {

    private static final int[] PALETTE = {
            0xFFFFC400, 0xFFFF8F00, 0xFFFF6B6B, 0xFF5CB8FF,
            0xFF7DD87D, 0xFFC39BFF, 0xFF4FD8C8, 0xFFFF8FBF
    };

    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Lingkaran berisi huruf pertama username (warna mengikuti huruf itu). */
    public static void avatar(TextView tv, String username) {
        boolean empty = username == null || username.isEmpty();
        String letter = empty ? "?" : username.substring(0, 1).toUpperCase(Locale.ROOT);
        int idx = empty ? 0 : Math.abs((int) Character.toLowerCase(username.charAt(0))) % PALETTE.length;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(empty ? 0xFF3A3A3A : PALETTE[idx]);
        tv.setBackground(g);
        tv.setText(letter);
        tv.setTextColor(empty ? 0xFFCCCCCC : 0xFF1A0A00);
    }

    /** Teks "Lihat" / "Sembunyi" yang membuka-tutup isi kolom password. */
    public static void bindPasswordToggle(final EditText et, final TextView toggle) {
        toggle.setOnClickListener(v -> {
            boolean hidden = et.getTransformationMethod() instanceof PasswordTransformationMethod;
            et.setTransformationMethod(hidden
                    ? HideReturnsTransformationMethod.getInstance()
                    : PasswordTransformationMethod.getInstance());
            et.setSelection(et.getText().length());
            toggle.setText(hidden ? "Sembunyi" : "Lihat");
        });
    }

    public static Dialog dialog(Context c, View content, boolean cancelable) {
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(content);
        d.setCancelable(cancelable);
        d.setCanceledOnTouchOutside(cancelable);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        return d;
    }

    public static void show(Dialog d, Context c) {
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            w.setLayout((int) (c.getResources().getDisplayMetrics().widthPixels * 0.92f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }
}
