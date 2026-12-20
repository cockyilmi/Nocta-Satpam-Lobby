package com.nocta.satpamlobby.ui;

import android.app.Activity;
import android.app.Dialog;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.nocta.satpamlobby.MainActivity;
import com.nocta.satpamlobby.R;
import com.nocta.satpamlobby.util.Api;
import com.nocta.satpamlobby.util.Session;
import com.nocta.satpamlobby.util.Ui;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.regex.Pattern;

/** Dialog Masuk / Daftar. Daftar: password diketik dua kali. Ada tombol Lihat/Sembunyi di tiap kolom password. */
public final class AuthDialog {

    public interface OnDone {
        void onDone();
    }

    private static final Pattern USER = Pattern.compile("^[A-Za-z0-9_.]{3,20}$");

    private AuthDialog() {}

    public static void show(final Activity act, boolean startRegister, final OnDone done) {
        final View v = LayoutInflater.from(act).inflate(R.layout.dialog_auth, null);
        final Dialog d = Ui.dialog(act, v, true);

        final TextView title = v.findViewById(R.id.authTitle);
        final Button tabLogin = v.findViewById(R.id.authTabLogin);
        final Button tabReg = v.findViewById(R.id.authTabRegister);
        final EditText user = v.findViewById(R.id.authUser);
        final EditText pass = v.findViewById(R.id.authPass);
        final EditText pass2 = v.findViewById(R.id.authPass2);
        final View confirmWrap = v.findViewById(R.id.authConfirmWrap);
        final TextView error = v.findViewById(R.id.authError);
        final Button submit = v.findViewById(R.id.btnAuthSubmit);
        final boolean[] reg = {startRegister};

        Ui.bindPasswordToggle(pass, (TextView) v.findViewById(R.id.authPassToggle));
        Ui.bindPasswordToggle(pass2, (TextView) v.findViewById(R.id.authPass2Toggle));

        final Runnable apply = () -> {
            tabLogin.setSelected(!reg[0]);
            tabReg.setSelected(reg[0]);
            confirmWrap.setVisibility(reg[0] ? View.VISIBLE : View.GONE);
            title.setText(reg[0] ? "Buat akun" : "Masuk");
            submit.setText(reg[0] ? "Daftar" : "Masuk");
            pass.setImeOptions(reg[0] ? android.view.inputmethod.EditorInfo.IME_ACTION_NEXT
                    : android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
            error.setVisibility(View.GONE);
        };
        tabLogin.setOnClickListener(x -> { reg[0] = false; apply.run(); });
        tabReg.setOnClickListener(x -> { reg[0] = true; apply.run(); });
        apply.run();

        v.findViewById(R.id.btnAuthClose).setOnClickListener(x -> d.dismiss());

        submit.setOnClickListener(x -> {
            String u = user.getText().toString().trim();
            String p = pass.getText().toString();
            String p2 = pass2.getText().toString();

            if (u.isEmpty()) { showError(error, "Username wajib diisi"); return; }
            if (reg[0]) {
                if (!USER.matcher(u).matches()) {
                    showError(error, "Username 3-20 karakter: huruf, angka, titik, atau underscore");
                    return;
                }
                if (p.length() < 6) { showError(error, "Password minimal 6 karakter"); return; }
                if (!p.equals(p2)) { showError(error, "Konfirmasi password tidak sama"); return; }
            } else if (p.isEmpty()) {
                showError(error, "Password wajib diisi");
                return;
            }

            JSONObject body = new JSONObject();
            try {
                body.put("username", u);
                body.put("password", p);
                if (reg[0]) body.put("password2", p2);
            } catch (JSONException ignored) {
                // tidak mungkin terjadi untuk string biasa
            }

            error.setVisibility(View.GONE);
            submit.setEnabled(false);
            submit.setText("Memproses...");
            final boolean wasRegister = reg[0];
            Api.async("POST", wasRegister ? "/api/register" : "/api/login", body, false, (r, e) -> {
                submit.setEnabled(true);
                submit.setText(wasRegister ? "Daftar" : "Masuk");
                if (e != null) { showError(error, e.getMessage()); return; }
                Session.save(r.optString("token"), r.optJSONObject("user"));
                d.dismiss();
                if (act instanceof MainActivity) {
                    ((MainActivity) act).notifySuccess(wasRegister ? "Akun dibuat, selamat datang!" : "Login berhasil");
                }
                if (done != null) done.onDone();
            });
        });

        Ui.show(d, act);
    }

    private static void showError(TextView t, String msg) {
        t.setText(msg);
        t.setVisibility(View.VISIBLE);
    }
}
