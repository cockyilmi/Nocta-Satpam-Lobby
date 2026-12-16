package com.nocta.satpamlobby.util;

import android.content.Context;
import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.Contrast;
import androidx.media3.effect.Presentation;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * HD Enhance video - 100% offline, pakai androidx.media3 Transformer
 * (decode -> apply effect -> encode -> mux, semua ditangani library,
 * termasuk audio track yang otomatis dipertahankan).
 *
 * Catatan jujur: ini BUKAN AI upscaling. "HD" di sini = render ulang ke
 * resolusi lebih besar (Presentation) + sedikit boost kontras supaya
 * terlihat lebih tajam (Contrast) - sesuai pilihan "enhance dasar offline".
 * Fitur ini yang paling kompleks & paling mungkin perlu penyesuaian setelah
 * benar-benar di-build, karena behavior MediaCodec encoder/decoder bisa
 * beda-beda antar device.
 */
@UnstableApi
public class VideoEnhancer {

    public interface Listener {
        void onSuccess(File outputFile);
        void onFailure(String message);
    }

    public static void enhance(Context context, Uri inputUri, File outputFile,
                                int targetWidth, int targetHeight, Listener listener) {
        if (outputFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            outputFile.delete();
        }

        List<androidx.media3.common.Effect> videoEffects = new ArrayList<>();
        videoEffects.add(Presentation.createForWidthAndHeight(
                targetWidth, targetHeight, Presentation.LAYOUT_SCALE_TO_FIT));
        videoEffects.add(new Contrast(0.12f)); // boost kontras ringan, kesan "lebih tajam"

        Effects effects = new Effects(Collections.emptyList(), videoEffects);

        EditedMediaItem editedMediaItem = new EditedMediaItem.Builder(MediaItem.fromUri(inputUri))
                .setEffects(effects)
                .build();

        Transformer transformer = new Transformer.Builder(context)
                .addListener(new Transformer.Listener() {
                    @Override
                    public void onCompleted(Composition composition, ExportResult exportResult) {
                        listener.onSuccess(outputFile);
                    }

                    @Override
                    public void onError(Composition composition, ExportResult exportResult,
                                         ExportException exception) {
                        listener.onFailure(exception.getMessage() != null
                                ? exception.getMessage() : "Gagal memproses video.");
                    }
                })
                .build();

        transformer.start(editedMediaItem, outputFile.getAbsolutePath());
    }
}
