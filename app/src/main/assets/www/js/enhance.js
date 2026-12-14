// =====================================================================
// HD Enhance — 100% offline, tanpa server/API eksternal.
// Foto: upscale (2x/3x/4x) + unsharp mask sederhana via canvas.
// Video: re-render tiap frame ke canvas yang diperbesar + filter kontras/
//        saturasi, direkam ulang pakai MediaRecorder -> keluar file .webm.
// =====================================================================

// ---------- Sharpen (unsharp mask ringan) ----------
function sharpenImageData(imageData, amount) {
  const { width, height, data } = imageData;
  const src = new Uint8ClampedArray(data);
  const kernel = [0, -1, 0, -1, 5, -1, 0, -1, 0]; // konvolusi sharpen 3x3 standar
  const strength = amount ?? 1;

  for (let y = 1; y < height - 1; y++) {
    for (let x = 1; x < width - 1; x++) {
      for (let c = 0; c < 3; c++) {
        let sum = 0;
        let k = 0;
        for (let ky = -1; ky <= 1; ky++) {
          for (let kx = -1; kx <= 1; kx++) {
            const idx = ((y + ky) * width + (x + kx)) * 4 + c;
            sum += src[idx] * kernel[k++];
          }
        }
        const idx = (y * width + x) * 4 + c;
        const original = src[idx];
        const sharpened = sum;
        data[idx] = original + (sharpened - original) * strength;
      }
    }
  }
  return imageData;
}

// ---------- FOTO ----------
(function initPhotoEnhance() {
  let scale = 2;
  let lastFile = null;

  document.querySelectorAll('#photoScaleChips .chip').forEach((chip) => {
    chip.addEventListener('click', () => {
      document.querySelectorAll('#photoScaleChips .chip').forEach((c) => c.classList.remove('active'));
      chip.classList.add('active');
      scale = Number(chip.dataset.scale);
    });
  });

  $('photoFileInput').addEventListener('change', (e) => {
    lastFile = e.target.files && e.target.files[0] ? e.target.files[0] : null;
    $('photoPreviewBox').style.display = 'none';
  });

  $('photoEnhanceBtn').addEventListener('click', async () => {
    if (!lastFile) { showToast('Pilih foto dulu'); return; }
    const btn = $('photoEnhanceBtn');
    btn.disabled = true;
    setStatus('photoStatus', 'Memproses foto...', '');

    try {
      const objUrl = URL.createObjectURL(lastFile);
      const img = await new Promise((resolve, reject) => {
        const im = new Image();
        im.onload = () => resolve(im);
        im.onerror = reject;
        im.src = objUrl;
      });

      const canvas = $('photoCanvas');
      const outW = Math.round(img.naturalWidth * scale);
      const outH = Math.round(img.naturalHeight * scale);
      // Batas aman supaya tidak OOM di HP (maks ~4000px di sisi terpanjang).
      const maxSide = 4000;
      const sideScale = Math.min(1, maxSide / Math.max(outW, outH));
      canvas.width = Math.round(outW * sideScale);
      canvas.height = Math.round(outH * sideScale);

      const ctx = canvas.getContext('2d');
      ctx.imageSmoothingEnabled = true;
      ctx.imageSmoothingQuality = 'high';
      ctx.drawImage(img, 0, 0, canvas.width, canvas.height);

      const imageData = ctx.getImageData(0, 0, canvas.width, canvas.height);
      sharpenImageData(imageData, 0.6);
      ctx.putImageData(imageData, 0, 0);

      URL.revokeObjectURL(objUrl);
      $('photoPreviewBox').style.display = 'block';
      setStatus('photoStatus', `Selesai: ${canvas.width}x${canvas.height}px`, 'ok');
    } catch (e) {
      setStatus('photoStatus', 'Gagal: ' + e.message, 'error');
    } finally {
      btn.disabled = false;
    }
  });

  $('savePhotoBtn').addEventListener('click', async () => {
    try {
      setStatus('photoStatus', 'Menyimpan...', '');
      const canvas = $('photoCanvas');
      const blob = await canvasToBlob(canvas, 'image/jpeg', 0.95);
      const base64 = await blobToBase64(blob);
      await nativeSaveBase64(base64, `nocta_hd_${Date.now()}.jpg`, 'image/jpeg');
      setStatus('photoStatus', 'Tersimpan ke galeri ✅', 'ok');
      showToast('Foto HD tersimpan!');
    } catch (e) {
      setStatus('photoStatus', 'Gagal menyimpan: ' + e.message, 'error');
    }
  });
})();

// ---------- VIDEO ----------
(function initVideoEnhance() {
  let scale = 1.5;
  let lastFile = null;

  document.querySelectorAll('#videoScaleChips .chip').forEach((chip) => {
    chip.addEventListener('click', () => {
      document.querySelectorAll('#videoScaleChips .chip').forEach((c) => c.classList.remove('active'));
      chip.classList.add('active');
      scale = Number(chip.dataset.scale);
    });
  });

  $('videoFileInput').addEventListener('change', (e) => {
    lastFile = e.target.files && e.target.files[0] ? e.target.files[0] : null;
  });

  function isVideoEnhanceSupported() {
    const canvas = document.createElement('canvas');
    return typeof canvas.captureStream === 'function' && typeof window.MediaRecorder === 'function';
  }

  $('videoEnhanceBtn').addEventListener('click', async () => {
    if (!lastFile) { showToast('Pilih video dulu'); return; }
    if (!isVideoEnhanceSupported()) {
      setStatus('videoStatus', 'WebView di device ini belum mendukung enhance video. Update "Android System WebView" lewat Play Store lalu coba lagi.', 'error');
      return;
    }

    const btn = $('videoEnhanceBtn');
    btn.disabled = true;
    setStatus('videoStatus', 'Menyiapkan video...', '');

    const video = $('videoSource');
    const canvas = $('videoCanvas');
    const objUrl = URL.createObjectURL(lastFile);
    video.src = objUrl;

    try {
      await new Promise((resolve, reject) => {
        video.onloadedmetadata = resolve;
        video.onerror = reject;
      });

      const maxSide = 1920; // batas aman render per-frame di HP
      const outW = video.videoWidth * scale;
      const outH = video.videoHeight * scale;
      const sideScale = Math.min(1, maxSide / Math.max(outW, outH));
      canvas.width = Math.round(outW * sideScale);
      canvas.height = Math.round(outH * sideScale);
      const ctx = canvas.getContext('2d');

      const fps = 30;
      const stream = canvas.captureStream(fps);
      let mimeType = 'video/webm;codecs=vp8';
      if (!MediaRecorder.isTypeSupported(mimeType)) mimeType = 'video/webm';
      const recorder = new MediaRecorder(stream, { mimeType, videoBitsPerSecond: 6_000_000 });
      const chunks = [];
      recorder.ondataavailable = (e) => { if (e.data && e.data.size > 0) chunks.push(e.data); };

      let drawing = true;
      function drawLoop() {
        if (!drawing) return;
        ctx.filter = 'contrast(112%) saturate(108%) brightness(102%)';
        ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
        requestAnimationFrame(drawLoop);
      }

      const done = new Promise((resolve) => {
        video.onended = () => {
          drawing = false;
          recorder.stop();
        };
        recorder.onstop = resolve;
      });

      setStatus('videoStatus', 'Merekam ulang video dengan resolusi lebih besar + filter tajam...', '');
      recorder.start(250);
      await video.play();
      drawLoop();

      await done;

      const outBlob = new Blob(chunks, { type: 'video/webm' });
      const base64 = await blobToBase64(outBlob);
      setStatus('videoStatus', 'Menyimpan hasil...', '');
      await nativeSaveBase64(base64, `nocta_hd_${Date.now()}.webm`, 'video/webm');
      setStatus('videoStatus', `Selesai! ${canvas.width}x${canvas.height}px, tersimpan ke galeri ✅`, 'ok');
      showToast('Video HD tersimpan!');
    } catch (e) {
      setStatus('videoStatus', 'Gagal: ' + e.message, 'error');
    } finally {
      URL.revokeObjectURL(objUrl);
      btn.disabled = false;
    }
  });
})();
