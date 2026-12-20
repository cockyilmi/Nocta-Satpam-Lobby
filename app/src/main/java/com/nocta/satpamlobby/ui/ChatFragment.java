package com.nocta.satpamlobby.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.nocta.satpamlobby.R;
import com.nocta.satpamlobby.util.Api;
import com.nocta.satpamlobby.util.Session;
import com.nocta.satpamlobby.util.Ui;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Global chat: wajib login. Server hanya menyimpan 30 pesan terakhir (yang paling lama terhapus otomatis). */
public class ChatFragment extends BaseFragment {

    private static final int MAX = 30;
    private static final long POLL_MS = 3000;

    private static class Msg {
        long id;
        String uid, username, name, role, text;
        long ts;
    }

    private final List<Msg> list = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());

    private View locked, body;
    private TextView status, empty;
    private RecyclerView rv;
    private LinearLayoutManager lm;
    private EditText input;
    private Button sendBtn;
    private Adapter adapter;

    private long lastId = 0;
    private boolean fetching = false;
    private boolean polling = false;

    private final Runnable sessionListener = this::updateState;
    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            if (!canPoll()) {
                polling = false;
                return;
            }
            fetch();
            handler.postDelayed(this, POLL_MS);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_chat, container, false);
        locked = root.findViewById(R.id.chatLocked);
        body = root.findViewById(R.id.chatBody);
        status = root.findViewById(R.id.chatStatus);
        empty = root.findViewById(R.id.chatEmpty);
        rv = root.findViewById(R.id.chatList);
        input = root.findViewById(R.id.chatInput);
        sendBtn = root.findViewById(R.id.btnChatSend);

        lm = new LinearLayoutManager(requireContext());
        lm.setStackFromEnd(true);
        rv.setLayoutManager(lm);
        adapter = new Adapter();
        rv.setAdapter(adapter);

        root.findViewById(R.id.btnChatLogin).setOnClickListener(v ->
                AuthDialog.show(requireActivity(), false, null));
        sendBtn.setOnClickListener(v -> send());
        input.setOnEditorActionListener((tv, actionId, ev) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                send();
                return true;
            }
            return false;
        });

        Session.addListener(sessionListener);
        updateState();
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!isHidden() && Session.loggedIn()) startPolling();
    }

    @Override
    public void onPause() {
        stopPolling();
        super.onPause();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (hidden) stopPolling();
        else if (Session.loggedIn()) startPolling();
    }

    @Override
    public void onDestroyView() {
        stopPolling();
        Session.removeListener(sessionListener);
        rv = null;
        super.onDestroyView();
    }

    private boolean canPoll() {
        return isAdded() && rv != null && !isHidden() && isResumed() && Session.loggedIn();
    }

    private void startPolling() {
        if (polling) return;
        polling = true;
        handler.post(pollTask);
    }

    private void stopPolling() {
        polling = false;
        handler.removeCallbacks(pollTask);
    }

    private void updateState() {
        if (locked == null) return;
        boolean in = Session.loggedIn();
        locked.setVisibility(in ? View.GONE : View.VISIBLE);
        body.setVisibility(in ? View.VISIBLE : View.GONE);
        if (!in) {
            stopPolling();
            list.clear();
            lastId = 0;
            adapter.notifyDataSetChanged();
        } else if (isResumed() && !isHidden()) {
            startPolling();
        }
    }

    private void setStatus(String s) {
        if (status == null) return;
        status.setText(s == null ? "" : s);
        status.setVisibility(s == null ? View.GONE : View.VISIBLE);
    }

    private Msg parse(JSONObject o) {
        Msg m = new Msg();
        m.id = o.optLong("id");
        m.uid = o.optString("uid");
        m.username = o.optString("username");
        m.name = o.optString("name");
        m.role = o.optString("role", "user");
        m.text = o.optString("text");
        m.ts = o.optLong("ts");
        return m;
    }

    private void fetch() {
        if (fetching || !Session.loggedIn()) return;
        fetching = true;
        final boolean first = lastId == 0;
        Api.async("GET", "/api/chat" + (lastId > 0 ? "?after=" + lastId : ""), null, true, (r, e) -> {
            fetching = false;
            if (!isAdded() || rv == null) return;
            if (e != null) {
                if (e.status != 401) setStatus("Tidak bisa terhubung, mencoba lagi...");
                return;
            }
            setStatus(null);
            int lastVisible = lm.findLastVisibleItemPosition();
            boolean atBottom = list.isEmpty() || lastVisible >= list.size() - 1;
            boolean added = false;
            JSONArray a = r.optJSONArray("messages");
            if (a != null) {
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o == null) continue;
                    Msg m = parse(o);
                    if (m.id > lastId) {
                        list.add(m);
                        lastId = m.id;
                        added = true;
                    }
                }
            }
            while (list.size() > MAX) list.remove(0); // sama seperti server: pesan paling lama dibuang
            if (added || first) {
                adapter.notifyDataSetChanged();
                if (atBottom || first) rv.scrollToPosition(Math.max(0, list.size() - 1));
            }
            empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    private void send() {
        final String t = input.getText().toString().trim();
        if (t.isEmpty()) return;
        JSONObject b = new JSONObject();
        try {
            b.put("text", t);
        } catch (JSONException ignored) {
            return;
        }
        sendBtn.setEnabled(false);
        Api.async("POST", "/api/chat", b, true, (r, e) -> {
            if (!isAdded() || rv == null) return;
            sendBtn.setEnabled(true);
            if (e != null) {
                err(e.getMessage());
                return;
            }
            input.setText("");
            fetch();
            handler.postDelayed(this::fetch, 600); // jaga-jaga kalau fetch tadi masih berjalan
        });
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.VH> {

        class VH extends RecyclerView.ViewHolder {
            final TextView avatar, name, text, time;
            final View bubble;

            VH(View v) {
                super(v);
                avatar = v.findViewById(R.id.chatAvatar);
                name = v.findViewById(R.id.chatName);
                text = v.findViewById(R.id.chatText);
                time = v.findViewById(R.id.chatTime);
                bubble = v.findViewById(R.id.chatBubble);
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Msg m = list.get(position);
            boolean mine = m.uid != null && m.uid.equals(Session.uid());
            ((LinearLayout) h.itemView).setGravity(mine ? Gravity.END : Gravity.START);
            h.avatar.setVisibility(mine ? View.GONE : View.VISIBLE);
            Ui.avatar(h.avatar, m.username);
            h.bubble.setBackgroundResource(mine ? R.drawable.bg_bubble_me : R.drawable.bg_bubble_other);
            h.name.setVisibility(mine ? View.GONE : View.VISIBLE);
            h.name.setText("owner".equals(m.role) ? m.name + "  ·  OWNER" : m.name);
            h.text.setText(m.text);
            h.text.setTextColor(mine ? 0xFF1A0A00 : 0xFFF2F2F2);
            h.time.setText(timeFmt.format(new Date(m.ts)));
            h.time.setTextColor(mine ? 0x991A0A00 : 0xFF9A9A9A);
        }

        @Override
        public int getItemCount() {
            return list.size();
        }
    }
}
