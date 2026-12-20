package com.nocta.satpamlobby.ui;

import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.pm.PackageInfoCompat;

import com.nocta.satpamlobby.R;
import com.nocta.satpamlobby.util.Api;
import com.nocta.satpamlobby.util.Session;
import com.nocta.satpamlobby.util.Ui;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.regex.Pattern;

/** Profil: hanya bisa ubah username dan nama. Foto profil = huruf pertama username. */
public class ProfileFragment extends BaseFragment {

    private static final Pattern USER = Pattern.compile("^[A-Za-z0-9_.]{3,20}$");

    private TextView avatar, title, sub, userHint, version;
    private View form;
    private Button btnLogin, btnSave, btnOwner;
    private EditText etUser, etName;

    private final Runnable sessionListener = this::refresh;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_profile, container, false);
        avatar = root.findViewById(R.id.profAvatar);
        title = root.findViewById(R.id.profTitle);
        sub = root.findViewById(R.id.profSub);
        userHint = root.findViewById(R.id.profUserHint);
        version = root.findViewById(R.id.profVersion);
        form = root.findViewById(R.id.profForm);
        btnLogin = root.findViewById(R.id.btnProfLogin);
        btnSave = root.findViewById(R.id.btnProfSave);
        btnOwner = root.findViewById(R.id.btnProfOwner);
        etUser = root.findViewById(R.id.profUsername);
        etName = root.findViewById(R.id.profName);

        btnLogin.setOnClickListener(v -> AuthDialog.show(requireActivity(), false, null));
        btnSave.setOnClickListener(v -> save());
        btnOwner.setOnClickListener(v -> OwnerPanelDialog.show(requireActivity()));
        root.findViewById(R.id.btnProfLogout).setOnClickListener(v -> logout());

        try {
            PackageInfo pi = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0);
            version.setText("Versi " + pi.versionName + " (" + PackageInfoCompat.getLongVersionCode(pi) + ")");
        } catch (Exception ignored) {
            version.setText("");
        }

        Session.addListener(sessionListener);
        refresh();
        return root;
    }

    @Override
    public void onDestroyView() {
        Session.removeListener(sessionListener);
        super.onDestroyView();
    }

    private void refresh() {
        if (avatar == null) return;
        boolean in = Session.loggedIn();
        form.setVisibility(in ? View.VISIBLE : View.GONE);
        btnLogin.setVisibility(in ? View.GONE : View.VISIBLE);
        if (!in) {
            Ui.avatar(avatar, "");
            title.setText("Belum login");
            sub.setText("Login itu opsional. Kamu butuh akun untuk Global Chat.");
            return;
        }
        Ui.avatar(avatar, Session.username());
        title.setText(Session.name());
        sub.setText("@" + Session.username() + (Session.isOwner() ? "  ·  OWNER" : ""));
        etUser.setText(Session.username());
        etName.setText(Session.name());
        boolean owner = Session.isOwner();
        etUser.setEnabled(!owner);
        userHint.setText(owner ? "Username owner diatur lewat server (OWNER_USERNAME)."
                : "3-20 karakter: huruf, angka, titik, atau underscore.");
        btnOwner.setVisibility(owner ? View.VISIBLE : View.GONE);
    }

    private void save() {
        String u = etUser.getText().toString().trim();
        String n = etName.getText().toString().trim();
        if (!Session.isOwner() && !USER.matcher(u).matches()) {
            err("Username 3-20 karakter: huruf, angka, titik, atau underscore");
            return;
        }
        if (n.isEmpty()) {
            err("Nama tidak boleh kosong");
            return;
        }
        JSONObject b = new JSONObject();
        try {
            if (!Session.isOwner()) b.put("username", u);
            b.put("name", n);
        } catch (JSONException ignored) {
            return;
        }
        btnSave.setEnabled(false);
        Api.async("POST", "/api/profile", b, true, (r, e) -> {
            if (!isAdded() || btnSave == null) return;
            btnSave.setEnabled(true);
            if (e != null) {
                err(e.getMessage());
                return;
            }
            Session.updateUser(r.optJSONObject("user"));
            ok("Profil diperbarui");
        });
    }

    private void logout() {
        Api.async("POST", "/api/logout", new JSONObject(), true, (r, e) -> { /* abaikan hasil */ });
        Session.clear();
        ok("Kamu sudah keluar");
    }
}
