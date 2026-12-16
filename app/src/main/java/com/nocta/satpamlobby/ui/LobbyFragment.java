package com.nocta.satpamlobby.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.nocta.satpamlobby.R;
import com.nocta.satpamlobby.util.LobbyRenderer;
import com.nocta.satpamlobby.util.MediaStoreSaver;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LobbyFragment extends Fragment {

    private static final int GALLERY_ITEM = -1;

    private String currentMode = "solo";
    private int selectedLobbyNum = -1;
    private boolean usingCustomPhoto = false;
    private Uri customPhotoUri = null;
    private Bitmap renderedResult = null;

    private LobbyRenderer renderer;
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private ActivityResultLauncher<String> pickImageLauncher;

    private RecyclerView lobbyGrid;
    private LinearLayout stepBackground, stepName, nameFieldsWrap, previewBox;
    private ImageView previewImage;
    private TextView lobbyStatus;
    private Button chipSolo, chipSquad4, chipSquad5;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pickImageLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri == null) return;
            customPhotoUri = uri;
            usingCustomPhoto = true;
            currentMode = "solo"; // foto custom cuma didukung mode Solo
            showNameStep();
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                              @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_lobby, container, false);
        renderer = new LobbyRenderer(requireContext());

        chipSolo = root.findViewById(R.id.chipSolo);
        chipSquad4 = root.findViewById(R.id.chipSquad4);
        chipSquad5 = root.findViewById(R.id.chipSquad5);
        lobbyGrid = root.findViewById(R.id.lobbyGrid);
        stepBackground = root.findViewById(R.id.stepBackground);
        stepName = root.findViewById(R.id.stepName);
        nameFieldsWrap = root.findViewById(R.id.nameFieldsWrap);
        previewBox = root.findViewById(R.id.previewBox);
        previewImage = root.findViewById(R.id.previewImage);
        lobbyStatus = root.findViewById(R.id.lobbyStatus);
        Button btnBack = root.findViewById(R.id.btnBackToGrid);
        Button btnGenerate = root.findViewById(R.id.btnGenerate);
        Button btnSave = root.findViewById(R.id.btnSaveLobby);

        lobbyGrid.setLayoutManager(new GridLayoutManager(requireContext(), 3));
        refreshGrid();

        chipSolo.setSelected(true); // state awal: mode Solo
        chipSolo.setOnClickListener(v -> switchMode("solo"));
        chipSquad4.setOnClickListener(v -> switchMode("squad4"));
        chipSquad5.setOnClickListener(v -> switchMode("squad5"));

        btnBack.setOnClickListener(v -> {
            stepName.setVisibility(View.GONE);
            stepBackground.setVisibility(View.VISIBLE);
        });

        btnGenerate.setOnClickListener(v -> doGenerate());
        btnSave.setOnClickListener(v -> doSave());

        return root;
    }

    private void switchMode(String mode) {
        currentMode = mode;
        usingCustomPhoto = false;
        customPhotoUri = null;
        selectedLobbyNum = -1;
        chipSolo.setSelected(mode.equals("solo"));
        chipSquad4.setSelected(mode.equals("squad4"));
        chipSquad5.setSelected(mode.equals("squad5"));
        stepName.setVisibility(View.GONE);
        stepBackground.setVisibility(View.VISIBLE);
        previewBox.setVisibility(View.GONE);
        refreshGrid();
    }

    private int maxForMode(String mode) {
        if (mode.equals("squad4")) return LobbyRenderer.SQUAD4_LOBBY_COUNT;
        if (mode.equals("squad5")) return LobbyRenderer.SQUAD5_LOBBY_COUNT;
        return LobbyRenderer.LOBBY_COUNT;
    }

    private String assetPathFor(String mode, int num) {
        if (mode.equals("solo")) return "lobby/solo/" + num + ".jpg";
        return "lobby/" + mode + "/" + num + ".jpeg";
    }

    private void refreshGrid() {
        List<Integer> items = new ArrayList<>();
        int max = maxForMode(currentMode);
        for (int i = 1; i <= max; i++) items.add(i);
        if (currentMode.equals("solo")) items.add(GALLERY_ITEM);
        lobbyGrid.setAdapter(new ThumbAdapter(items));
    }

    private void showNameStep() {
        stepBackground.setVisibility(View.GONE);
        stepName.setVisibility(View.VISIBLE);
        previewBox.setVisibility(View.GONE);
        lobbyStatus.setText("");

        nameFieldsWrap.removeAllViews();
        int count = usingCustomPhoto ? 1 : (currentMode.equals("solo") ? 1 : (currentMode.equals("squad4") ? 4 : 5));
        for (int i = 0; i < count; i++) {
            EditText et = new EditText(requireContext());
            et.setHint("Nama Player " + (i + 1));
            et.setHintTextColor(getResources().getColor(R.color.text_muted));
            et.setTextColor(getResources().getColor(R.color.text_primary));
            et.setBackgroundResource(R.drawable.bg_input);
            et.setPadding(32, 24, 32, 24);
            et.setSingleLine(true);
            et.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(20)});
            if (!usingCustomPhoto && !currentMode.equals("solo")) et.setText("Player " + (i + 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = 20;
            et.setLayoutParams(lp);
            nameFieldsWrap.addView(et);
        }
    }

    private void doGenerate() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < nameFieldsWrap.getChildCount(); i++) {
            names.add(((EditText) nameFieldsWrap.getChildAt(i)).getText().toString().trim());
        }

        lobbyStatus.setText("Membuat kartu lobby...");
        bg.execute(() -> {
            try {
                Bitmap result;
                if (usingCustomPhoto) {
                    Bitmap photo = BitmapFactory.decodeStream(
                            requireContext().getContentResolver().openInputStream(customPhotoUri));
                    result = renderer.renderCustomBackground(photo, names.isEmpty() ? "Player" : names.get(0));
                } else if (currentMode.equals("solo")) {
                    Bitmap bgBmp = BitmapFactory.decodeStream(
                            requireContext().getAssets().open(assetPathFor("solo", selectedLobbyNum)));
                    result = renderer.renderSolo(bgBmp, names.isEmpty() ? "Player" : names.get(0));
                } else {
                    Bitmap bgBmp = BitmapFactory.decodeStream(
                            requireContext().getAssets().open(assetPathFor(currentMode, selectedLobbyNum)));
                    result = renderer.renderSquad(bgBmp, currentMode, selectedLobbyNum,
                            names.toArray(new String[0]));
                }
                renderedResult = result;
                mainHandler.post(() -> {
                    previewImage.setImageBitmap(result);
                    previewBox.setVisibility(View.VISIBLE);
                    lobbyStatus.setText("Berhasil! ✅");
                });
            } catch (Exception e) {
                mainHandler.post(() -> lobbyStatus.setText("Gagal: " + e.getMessage()));
            }
        });
    }

    private void doSave() {
        if (renderedResult == null) return;
        lobbyStatus.setText("Menyimpan...");
        bg.execute(() -> {
            String filename = "nocta_lobby_" + currentMode + "_" + System.currentTimeMillis() + ".jpg";
            boolean ok = MediaStoreSaver.saveBitmap(requireContext(), renderedResult, filename,
                    Bitmap.CompressFormat.JPEG, 95);
            mainHandler.post(() -> {
                lobbyStatus.setText(ok ? "Tersimpan ke galeri ✅" : "Gagal menyimpan");
                if (ok) Toast.makeText(requireContext(), "Kartu lobby tersimpan!", Toast.LENGTH_SHORT).show();
            });
        });
    }

    private class ThumbAdapter extends RecyclerView.Adapter<ThumbAdapter.VH> {
        private final List<Integer> items;

        ThumbAdapter(List<Integer> items) {
            this.items = items;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_lobby_thumb, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            int num = items.get(position);
            boolean isGallery = num == GALLERY_ITEM;

            if (isGallery) {
                holder.label.setText("Galeri");
                holder.image.setImageResource(R.drawable.ic_gallery);
                holder.image.setBackgroundResource(R.drawable.bg_card_glow);
                holder.image.setScaleType(ImageView.ScaleType.CENTER);
                holder.image.setPadding(36, 36, 36, 36);
            } else {
                holder.label.setText(String.valueOf(num));
                holder.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                holder.image.setPadding(0, 0, 0, 0);
                holder.image.setBackgroundResource(R.drawable.bg_card);
                Glide.with(holder.itemView)
                        .load(Uri.parse("file:///android_asset/" + assetPathFor(currentMode, num)))
                        .centerCrop()
                        .into(holder.image);
            }

            boolean selected = !isGallery && !usingCustomPhoto && num == selectedLobbyNum;
            holder.overlay.setVisibility(selected ? View.VISIBLE : View.GONE);

            holder.itemView.setOnClickListener(v -> {
                if (isGallery) {
                    pickImageLauncher.launch("image/*");
                } else {
                    selectedLobbyNum = num;
                    usingCustomPhoto = false;
                    notifyDataSetChanged();
                    showNameStep();
                }
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            ImageView image;
            View overlay;
            TextView label;

            VH(@NonNull View itemView) {
                super(itemView);
                image = itemView.findViewById(R.id.thumbImage);
                overlay = itemView.findViewById(R.id.thumbSelectedOverlay);
                label = itemView.findViewById(R.id.thumbLabel);
            }
        }
    }
}
