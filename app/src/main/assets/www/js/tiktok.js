// =====================================================================
// Downloader TikTok (video HD tanpa watermark + foto/slideshow TikTok).
// Request ke API tikwm dilakukan lewat NativeBridge (Java) supaya tidak
// kena pembatasan CORS yang ada kalau fetch langsung dari WebView/JS.
// =====================================================================

function escapeHtml(s) {
  return String(s).replace(/[&<>"']/g, (c) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  }[c]));
}

function renderTiktokResult(data) {
  const box = $('tiktokResult');
  const title = data.title || 'TikTok';
  const thumb = data.cover || data.origin_cover || '';

  let html = '<div class="result-card">';
  if (thumb) html += `<img class="thumb" src="${thumb}" onerror="this.style.display='none'" />`;
  html += `<div class="title">${escapeHtml(title)}</div>`;
  html += '<div class="media-grid">';

  if (data.hdplay) {
    html += mediaButtonHtml('Video HD (no watermark)', data.hdplay, 'video', true);
  }
  if (data.play) {
    html += mediaButtonHtml('Video SD (no watermark)', data.play, 'video', false);
  }
  if (data.music) {
    html += mediaButtonHtml('Audio / Musik', data.music, 'audio', false);
  }
  html += '</div>';

  if (Array.isArray(data.images) && data.images.length > 0) {
    html += `<div class="title" style="margin-top:12px;">Foto / Slideshow (${data.images.length})</div>`;
    html += '<div class="images-strip">';
    data.images.forEach((imgUrl, i) => {
      html += `<img src="${imgUrl}" data-idx="${i}" class="tiktok-img" />`;
    });
    html += '</div>';
    html += '<button class="btn-primary" style="margin-top:10px;" id="dlAllImagesBtn">⬇ Simpan Semua Foto</button>';
  }

  html += '</div>';
  box.innerHTML = html;

  box.querySelectorAll('.media-btn').forEach((btn) => {
    btn.addEventListener('click', () => downloadMedia(btn.dataset.url, btn.dataset.type, btn.dataset.label));
  });

  const dlAllBtn = $('dlAllImagesBtn');
  if (dlAllBtn) {
    dlAllBtn.addEventListener('click', async () => {
      dlAllBtn.disabled = true;
      let ok = 0;
      for (let i = 0; i < data.images.length; i++) {
        try {
          await nativeDownloadFromUrl(data.images[i], `tiktok_img_${Date.now()}_${i + 1}.jpg`, 'image/jpeg');
          ok++;
        } catch (e) { /* lanjut ke foto berikutnya */ }
      }
      dlAllBtn.disabled = false;
      setStatus('tiktokStatus', `${ok}/${data.images.length} foto tersimpan`, ok > 0 ? 'ok' : 'error');
      showToast(`${ok} foto tersimpan ke galeri`);
    });
  }
}

function mediaButtonHtml(label, url, type, isHd) {
  return `<div class="media-btn ${isHd ? 'hd' : ''}" data-url="${url}" data-type="${type}" data-label="${escapeHtml(label)}">
    <span>⬇ ${escapeHtml(label)}</span>
    <span class="tag">${type.toUpperCase()}</span>
  </div>`;
}

async function downloadMedia(url, type, label) {
  const mime = type === 'video' ? 'video/mp4' : (type === 'audio' ? 'audio/mpeg' : 'image/jpeg');
  const ext = type === 'video' ? 'mp4' : (type === 'audio' ? 'mp3' : 'jpg');
  const filename = `tiktok_${sanitizeFilename(label)}_${Date.now()}.${ext}`;
  setStatus('tiktokStatus', `Mengunduh ${label}...`, '');
  try {
    await nativeDownloadFromUrl(url, filename, mime);
    setStatus('tiktokStatus', `${label} tersimpan ✅`, 'ok');
    showToast('Tersimpan ke galeri!');
  } catch (e) {
    setStatus('tiktokStatus', 'Gagal: ' + e.message, 'error');
  }
}

(function initTiktokTab() {
  $('tiktokFetchBtn').addEventListener('click', async () => {
    const url = $('tiktokUrlInput').value.trim();
    if (!url) { showToast('Paste link TikTok dulu'); return; }
    if (!/^https?:\/\//i.test(url)) { showToast('Link tidak valid'); return; }

    const btn = $('tiktokFetchBtn');
    btn.disabled = true;
    $('tiktokResult').innerHTML = '';
    setStatus('tiktokStatus', 'Mengambil data dari TikTok...', '');

    try {
      const res = await nativeTiktokFetch(url);
      if (!res || res.code !== 0 || !res.data) {
        throw new Error((res && res.msg) || 'Gagal mengambil data, cek link-nya.');
      }
      renderTiktokResult(res.data);
      setStatus('tiktokStatus', 'Berhasil ✅', 'ok');
    } catch (e) {
      setStatus('tiktokStatus', 'Error: ' + e.message, 'error');
    } finally {
      btn.disabled = false;
    }
  });

  $('tiktokUrlInput').addEventListener('keydown', (e) => {
    if (e.key === 'Enter') $('tiktokFetchBtn').click();
  });
})();
