// ===================== UTIL UMUM =====================

const $ = (id) => document.getElementById(id);

function showToast(msg) {
  const t = $('toast');
  t.textContent = msg;
  t.classList.add('show');
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => t.classList.remove('show'), 2600);
}

function setStatus(elId, msg, type) {
  const el = $(elId);
  if (!el) return;
  el.textContent = msg || '';
  el.className = 'status-line' + (type ? ' ' + type : '');
}

// ----- Jembatan ke NativeBridge (Java) -----
// Semua pemanggilan native bersifat async: kita kasih callbackId unik,
// Java akan panggil balik window.__nativeCallback(id, hasil) dari evaluateJavascript.

window.__pendingBridge = {};
window.__bridgeSeq = 0;

window.__nativeCallback = function (id, payload) {
  const resolver = window.__pendingBridge[id];
  if (resolver) {
    delete window.__pendingBridge[id];
    resolver(payload);
  }
};

function hasNativeBridge() {
  return typeof NativeBridge !== 'undefined' && NativeBridge !== null;
}

function bridgeCall(methodName, args) {
  return new Promise((resolve, reject) => {
    if (!hasNativeBridge()) {
      reject(new Error('NativeBridge tidak tersedia (jalankan sebagai APK).'));
      return;
    }
    const id = 'cb_' + (window.__bridgeSeq++) + '_' + Date.now();
    window.__pendingBridge[id] = resolve;
    try {
      NativeBridge[methodName](...args, id);
    } catch (e) {
      delete window.__pendingBridge[id];
      reject(e);
    }
  });
}

/** Simpan base64 (tanpa prefix data:...;base64,) lewat native MediaStore. */
async function nativeSaveBase64(base64Data, filename, mime) {
  const result = await bridgeCall('saveBase64', [base64Data, filename, mime]);
  if (String(result).startsWith('OK')) return true;
  throw new Error(String(result).replace(/^ERR:/, '') || 'Gagal menyimpan');
}

/** Download langsung dari URL (CDN) lewat native, hindari CORS. */
async function nativeDownloadFromUrl(url, filename, mime) {
  const result = await bridgeCall('downloadFromUrl', [url, filename, mime]);
  if (String(result).startsWith('OK')) return true;
  throw new Error(String(result).replace(/^ERR:/, '') || 'Gagal download');
}

/** Panggil endpoint TikTok (tikwm) lewat native supaya tidak kena CORS. */
async function nativeTiktokFetch(tiktokUrl) {
  const raw = await bridgeCall('tiktokFetch', [tiktokUrl]);
  return JSON.parse(raw);
}

function blobToBase64(blob) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onloadend = () => {
      const result = reader.result; // data:...;base64,XXXX
      const idx = result.indexOf(',');
      resolve(idx >= 0 ? result.slice(idx + 1) : result);
    };
    reader.onerror = reject;
    reader.readAsDataURL(blob);
  });
}

function canvasToBlob(canvas, type, quality) {
  return new Promise((resolve) => canvas.toBlob(resolve, type, quality));
}

function sanitizeFilename(name) {
  return String(name || 'nocta').replace(/[^a-zA-Z0-9_\-\.]/g, '_').slice(0, 60);
}

// ===================== NAVIGASI TAB BAWAH =====================

document.querySelectorAll('.nav-btn').forEach((btn) => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('.nav-btn').forEach((b) => b.classList.remove('active'));
    document.querySelectorAll('.tab-panel').forEach((p) => p.classList.remove('active'));
    btn.classList.add('active');
    $(btn.dataset.tab).classList.add('active');
  });
});

// ===================== SUB-TAB (HD Enhance: Foto / Video) =====================

document.querySelectorAll('.sub-tab').forEach((btn) => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('.sub-tab').forEach((b) => b.classList.remove('active'));
    document.querySelectorAll('.sub-panel').forEach((p) => p.classList.remove('active'));
    btn.classList.add('active');
    $('enhance-' + btn.dataset.sub).classList.add('active');
  });
});
