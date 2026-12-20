package com.nocta.satpamlobby.ui;

import android.app.Activity;
import android.app.Dialog;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nocta.satpamlobby.R;
import com.nocta.satpamlobby.util.Api;
import com.nocta.satpamlobby.util.Session;
import com.nocta.satpamlobby.util.Ui;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Daftar notifikasi dari owner. Owner melihat tombol Hapus di tiap notifikasi. */
public final class NotificationsDialog {

    private NotificationsDialog() {}

    public static void show(final Activity act, JSONArray items, final Runnable onChanged) {
        final View v = LayoutInflater.from(act).inflate(R.layout.dialog_notifications, null);
        final Dialog d = Ui.dialog(act, v, true);
        LinearLayout list = v.findViewById(R.id.notifList);
        TextView empty = v.findViewById(R.id.notifEmpty);
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault());

        int count = items == null ? 0 : items.length();
        empty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < count; i++) {
            final JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            View row = LayoutInflater.from(act).inflate(R.layout.item_notification, list, false);
            ((TextView) row.findViewById(R.id.nTitle)).setText(o.optString("title"));
            ((TextView) row.findViewById(R.id.nBody)).setText(o.optString("body"));
            ((TextView) row.findViewById(R.id.nTime)).setText(fmt.format(new Date(o.optLong("ts"))));
            TextView del = row.findViewById(R.id.nDelete);
            if (Session.isOwner()) {
                del.setVisibility(View.VISIBLE);
                del.setOnClickListener(x -> {
                    del.setEnabled(false);
                    Api.async("POST", "/api/admin/notifications/" + o.optLong("id") + "/delete",
                            new JSONObject(), true, (r, e) -> {
                                if (e != null) {
                                    del.setEnabled(true);
                                    return;
                                }
                                d.dismiss();
                                if (onChanged != null) onChanged.run();
                            });
                });
            }
            list.addView(row);
        }

        v.findViewById(R.id.btnNotifClose).setOnClickListener(x -> d.dismiss());
        Ui.show(d, act);
    }
}
