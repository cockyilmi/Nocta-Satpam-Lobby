package com.nocta.satpamlobby.ui;

import android.app.Activity;
import android.app.Dialog;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;

import com.nocta.satpamlobby.MainActivity;
import com.nocta.satpamlobby.R;
import com.nocta.satpamlobby.util.Api;
import com.nocta.satpamlobby.util.Ui;

import org.json.JSONException;
import org.json.JSONObject;

/** Panel owner: kirim notifikasi ke semua orang + atur info update APK. */
public final class OwnerPanelDialog {

    private OwnerPanelDialog() {}

    public static void show(final Activity act) {
        final View v = LayoutInflater.from(act).inflate(R.layout.dialog_owner, null);
        final Dialog d = Ui.dialog(act, v, true);

        final EditText nTitle = v.findViewById(R.id.ownNotifTitle);
        final EditText nBody = v.findViewById(R.id.ownNotifBody);
        final Button send = v.findViewById(R.id.btnOwnSend);
        final EditText vCode = v.findViewById(R.id.ownVerCode);
        final EditText vName = v.findViewById(R.id.ownVerName);
        final EditText vUrl = v.findViewById(R.id.ownVerUrl);
        final EditText vNotes = v.findViewById(R.id.ownVerNotes);
        final CheckBox vForce = v.findViewById(R.id.ownVerForce);
        final Button saveVer = v.findViewById(R.id.btnOwnSaveVer);

        v.findViewById(R.id.btnOwnClose).setOnClickListener(x -> d.dismiss());

        // isi form dengan info update yang sekarang aktif di server
        Api.async("GET", "/api/app-version", null, false, (r, e) -> {
            if (e != null || r == null) return;
            if (r.optInt("versionCode", 0) > 0) vCode.setText(String.valueOf(r.optInt("versionCode")));
            vName.setText(r.optString("versionName"));
            vUrl.setText(r.optString("url"));
            vNotes.setText(r.optString("notes"));
            vForce.setChecked(r.optBoolean("force", true));
        });

        send.setOnClickListener(x -> {
            String t = nTitle.getText().toString().trim();
            String b = nBody.getText().toString().trim();
            if (t.isEmpty() || b.isEmpty()) {
                toast(act, false, "Judul dan isi notifikasi wajib diisi");
                return;
            }
            JSONObject body = new JSONObject();
            try {
                body.put("title", t);
                body.put("body", b);
            } catch (JSONException ignored) {
                return;
            }
            send.setEnabled(false);
            Api.async("POST", "/api/admin/notifications", body, true, (r, e) -> {
                send.setEnabled(true);
                if (e != null) {
                    toast(act, false, e.getMessage());
                    return;
                }
                nTitle.setText("");
                nBody.setText("");
                toast(act, true, "Notifikasi terkirim ke semua orang");
                if (act instanceof MainActivity) ((MainActivity) act).refreshNotifications();
            });
        });

        saveVer.setOnClickListener(x -> {
            String code = vCode.getText().toString().trim();
            String url = vUrl.getText().toString().trim();
            if (code.isEmpty() || url.isEmpty()) {
                toast(act, false, "Version Code dan link APK wajib diisi");
                return;
            }
            JSONObject body = new JSONObject();
            try {
                body.put("versionCode", Integer.parseInt(code));
                body.put("versionName", vName.getText().toString().trim());
                body.put("url", url);
                body.put("notes", vNotes.getText().toString().trim());
                body.put("force", vForce.isChecked());
            } catch (JSONException | NumberFormatException ex) {
                toast(act, false, "Version Code harus berupa angka");
                return;
            }
            saveVer.setEnabled(false);
            Api.async("POST", "/api/admin/app-version", body, true, (r, e) -> {
                saveVer.setEnabled(true);
                if (e != null) {
                    toast(act, false, e.getMessage());
                    return;
                }
                toast(act, true, "Info update disimpan");
            });
        });

        Ui.show(d, act);
    }

    private static void toast(Activity act, boolean ok, String msg) {
        if (!(act instanceof MainActivity)) return;
        if (ok) ((MainActivity) act).notifySuccess(msg);
        else ((MainActivity) act).notifyError(msg);
    }
}
