// =====================================================================
// Port 1:1 dari logika "fake-ff-v2" (index.js Node/@napi-rs-canvas asli)
// ke HTML5 Canvas, supaya tampilan kartu lobby identik dengan versi bot.
// =====================================================================

const LOBBY_COUNT = 30;
const SQUAD4_LOBBY_COUNT = 17;
const SQUAD5_LOBBY_COUNT = 24;

const LOBBY_CONFIG = {
  solo: { width: 1920, height: 3416 },
  username: {
    a: 2650, b: 2790, c: 727, d: 1319, centerX: 1009, fontSize: 85, maxChars: 20,
  },
  squad: {
    xOffsets4: {
      9: -255, 11: -272, 12: -255, 13: -261, 14: -267, 15: -229, 16: -264, 17: -300,
    },
    xOffsets5: {
      5: 18,
      6: 33, 7: 33, 8: 33, 9: 33, 10: 33,
      11: 31, 12: 31, 13: 31, 14: 31, 15: 31, 16: 31, 17: 31, 18: 31,
      19: 15, 20: 15, 21: 15, 22: 15, 23: 15,
    },
    slots: [
      { a: 1264, b: 1347, c: 489, d: 898, centerX: 694, fontSize: 57, maxChars: 20 },
      { a: 1585, b: 1665, c: 1078, d: 1487, centerX: 1283, fontSize: 57, maxChars: 20 },
      { a: 1881, b: 1961, c: 1683, d: 2087, centerX: 1885, fontSize: 57, maxChars: 20 },
      { a: 1585, b: 1666, c: 2283, d: 2692, centerX: 2488, fontSize: 57, maxChars: 20 },
      { a: 1265, b: 1347, c: 2890, d: 3297, centerX: 3094, fontSize: 57, maxChars: 20 },
    ],
    slots4: [
      { a: 1491, b: 1570, c: 625, d: 1034, centerX: 830, fontSize: 57, maxChars: 20 },
      { a: 1647, b: 1728, c: 1360, d: 1770, centerX: 1565, fontSize: 57, maxChars: 20 },
      { a: 1490, b: 1570, c: 2097, d: 2505, centerX: 2301, fontSize: 57, maxChars: 20 },
      { a: 1276, b: 1358, c: 2776, d: 3185, centerX: 2981, fontSize: 57, maxChars: 20 },
    ],
    slots4_3704: [
      { a: 1467, b: 1549, c: 625, d: 1012, centerX: 818, fontSize: 57, maxChars: 20 },
      { a: 1620, b: 1702, c: 1346, d: 1734, centerX: 1540, fontSize: 57, maxChars: 20 },
      { a: 1467, b: 1549, c: 2070, d: 2456, centerX: 2263, fontSize: 57, maxChars: 20 },
      { a: 1257, b: 1338, c: 2739, d: 3126, centerX: 2932, fontSize: 57, maxChars: 20 },
    ],
    slots4Overrides: {
      10: [
        { a: 1474, b: 1556, c: 610, d: 1004, centerX: 807, fontSize: 57, maxChars: 20 },
        { a: 1629, b: 1712, c: 1343, d: 1738, centerX: 1540, fontSize: 57, maxChars: 20 },
        { a: 1474, b: 1557, c: 2076, d: 2471, centerX: 2273, fontSize: 57, maxChars: 20 },
        { a: 1259, b: 1341, c: 2754, d: 3148, centerX: 2951, fontSize: 57, maxChars: 20 },
      ],
    },
    slots4_1920: [
      { a: 610, b: 644, c: 450, d: 616, centerX: 533, fontSize: 24, maxChars: 20 },
      { a: 673, b: 707, c: 747, d: 913, centerX: 830, fontSize: 24, maxChars: 20 },
      { a: 610, b: 644, c: 1048, d: 1214, centerX: 1131, fontSize: 24, maxChars: 20 },
      { a: 522, b: 556, c: 1328, d: 1494, centerX: 1411, fontSize: 24, maxChars: 20 },
    ],
    slots5_2612: [
      { a: 877, b: 934, c: 287, d: 572, centerX: 430, fontSize: 40, maxChars: 20 },
      { a: 1098, b: 1156, c: 694, d: 980, centerX: 837, fontSize: 40, maxChars: 20 },
      { a: 1304, b: 1362, c: 1115, d: 1400, centerX: 1258, fontSize: 40, maxChars: 20 },
      { a: 1100, b: 1157, c: 1535, d: 1820, centerX: 1678, fontSize: 40, maxChars: 20 },
      { a: 877, b: 934, c: 1958, d: 2225, centerX: 2092, fontSize: 40, maxChars: 20 },
    ],
  },
};

let ffFontReady = false;
async function ensureFfFontLoaded() {
  if (ffFontReady) return;
  try {
    const font = new FontFace('TeutonNormal', "url('../fonts/TeutonNormal.otf')");
    await font.load();
    document.fonts.add(font);
  } catch (e) {
    // @font-face di CSS tetap jadi fallback kalau FontFace API gagal.
  }
  ffFontReady = true;
}

function drawGradientUsername(ctx, username, cfg) {
  if (username === '' || username === null || username === undefined) return;
  const { a, b, c, d, fontSize, maxChars } = cfg;
  const name = String(username).slice(0, maxChars);
  const boxW = d - c;
  const boxH = b - a;
  const cx = cfg.centerX ?? (c + boxW / 2);

  let size = fontSize;
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';

  while (size > 12) {
    ctx.font = `${size}px TeutonNormal`;
    if (ctx.measureText(name).width <= boxW) break;
    size -= 1;
  }

  ctx.font = `${size}px TeutonNormal`;
  const centerY = a + boxH / 2;
  const textW = ctx.measureText(name).width;
  const gradX1 = cx - textW / 2;
  const gradX2 = cx + textW / 2;

  const grad = ctx.createLinearGradient(gradX1, centerY, gradX2, centerY);
  grad.addColorStop(0.0, '#FFFDE7');
  grad.addColorStop(0.35, '#FFE57F');
  grad.addColorStop(0.7, '#FFB300');
  grad.addColorStop(1.0, '#FF8F00');

  const scale = size / 85;
  ctx.save();
  ctx.shadowColor = 'rgba(0,0,0,0.7)';
  ctx.shadowBlur = 8 * scale;
  ctx.shadowOffsetX = 3 * scale;
  ctx.shadowOffsetY = 4 * scale;
  ctx.fillStyle = grad;
  ctx.fillText(name, cx, centerY);
  ctx.restore();
}

function clampLobby(num, maxCount) {
  const n = Number(num);
  if (!n || n < 1) return Math.floor(Math.random() * maxCount) + 1;
  return Math.max(1, Math.min(n, maxCount));
}

function getSquadSlots(squadMode, lobbyNum) {
  const sq = LOBBY_CONFIG.squad;
  let baseSlots;
  let dx = 0;

  if (squadMode === 'squad4') {
    if (sq.slots4Overrides[lobbyNum]) baseSlots = sq.slots4Overrides[lobbyNum];
    else if (lobbyNum >= 11) baseSlots = sq.slots4_1920;
    else if (lobbyNum >= 7) baseSlots = sq.slots4_3704;
    else baseSlots = sq.slots4;
    dx = sq.xOffsets4[lobbyNum] || 0;
  } else {
    baseSlots = lobbyNum === 24 ? sq.slots5_2612 : sq.slots;
    dx = lobbyNum === 24 ? 0 : (sq.xOffsets5[lobbyNum] || 0);
  }

  return dx ? baseSlots.map((s) => ({ ...s, c: s.c + dx, d: s.d + dx, centerX: s.centerX + dx })) : baseSlots;
}

function loadImagePromise(src) {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.onload = () => resolve(img);
    img.onerror = reject;
    img.src = src;
  });
}

/**
 * Render kartu lobby ke <canvas> yang sudah ada di halaman.
 * mode: 'solo' | 'squad4' | 'squad5'
 * lobbyNum: nomor background (akan di-clamp otomatis)
 * names: array string (untuk solo cukup isi index 0)
 */
async function renderLobbyCard(canvas, mode, lobbyNum, names) {
  await ensureFfFontLoaded();

  if (mode === 'solo') {
    const num = clampLobby(lobbyNum, LOBBY_COUNT);
    const img = await loadImagePromise(`img/lobby/solo/${num}.jpg`);
    const { width, height } = LOBBY_CONFIG.solo;
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext('2d');
    ctx.drawImage(img, 0, 0, width, height);
    drawGradientUsername(ctx, names[0] || 'Player', LOBBY_CONFIG.username);
    return { mode, lobby: num };
  }

  const maxCount = mode === 'squad4' ? SQUAD4_LOBBY_COUNT : SQUAD5_LOBBY_COUNT;
  const num = clampLobby(lobbyNum, maxCount);
  const ext = 'jpeg';
  const img = await loadImagePromise(`img/lobby/${mode}/${num}.${ext}`);
  canvas.width = img.naturalWidth;
  canvas.height = img.naturalHeight;
  const ctx = canvas.getContext('2d');
  ctx.drawImage(img, 0, 0);

  const slots = getSquadSlots(mode, num);
  slots.forEach((slot, i) => {
    const val = names[i];
    drawGradientUsername(ctx, val === undefined ? 'Player' : val, slot);
  });

  return { mode, lobby: num };
}

// ===================== WIRING UI =====================

(function initLobbyTab() {
  let currentMode = 'solo';
  const nameFieldsWrap = $('nameFieldsWrap');
  const lobbyNumInput = $('lobbyNumInput');
  const lobbyRangeHint = $('lobbyRangeHint');

  function maxForMode(mode) {
    if (mode === 'solo') return LOBBY_COUNT;
    if (mode === 'squad4') return SQUAD4_LOBBY_COUNT;
    return SQUAD5_LOBBY_COUNT;
  }

  function rebuildNameFields(mode) {
    nameFieldsWrap.innerHTML = '<label>Username</label>';
    const count = mode === 'solo' ? 1 : (mode === 'squad4' ? 4 : 5);
    for (let i = 0; i < count; i++) {
      const input = document.createElement('input');
      input.type = 'text';
      input.className = 'name-input';
      input.maxLength = 20;
      input.placeholder = `Nama Player ${i + 1}`;
      if (mode !== 'solo') input.value = `Player ${i + 1}`;
      nameFieldsWrap.appendChild(input);
    }
  }

  document.querySelectorAll('#lobbyModeChips .chip').forEach((chip) => {
    chip.addEventListener('click', () => {
      document.querySelectorAll('#lobbyModeChips .chip').forEach((c) => c.classList.remove('active'));
      chip.classList.add('active');
      currentMode = chip.dataset.mode;
      const max = maxForMode(currentMode);
      lobbyNumInput.max = max;
      lobbyNumInput.value = 1;
      lobbyRangeHint.textContent = `1 - ${max}`;
      rebuildNameFields(currentMode);
      $('lobbyPreviewBox').style.display = 'none';
    });
  });

  $('lobbyRandomBtn').addEventListener('click', () => {
    const max = maxForMode(currentMode);
    lobbyNumInput.value = Math.floor(Math.random() * max) + 1;
  });

  rebuildNameFields(currentMode);

  $('generateBtn').addEventListener('click', async () => {
    const btn = $('generateBtn');
    btn.disabled = true;
    setStatus('lobbyStatus', 'Membuat kartu lobby...', '');
    try {
      const names = Array.from(nameFieldsWrap.querySelectorAll('.name-input')).map((i) => i.value.trim());
      const canvas = $('lobbyCanvas');
      const info = await renderLobbyCard(canvas, currentMode, lobbyNumInput.value, names);
      $('lobbyPreviewBox').style.display = 'block';
      setStatus('lobbyStatus', `Berhasil! Mode ${info.mode}, lobby #${info.lobby}`, 'ok');
    } catch (e) {
      setStatus('lobbyStatus', 'Gagal: ' + e.message, 'error');
    } finally {
      btn.disabled = false;
    }
  });

  $('saveLobbyBtn').addEventListener('click', async () => {
    try {
      setStatus('lobbyStatus', 'Menyimpan...', '');
      const canvas = $('lobbyCanvas');
      const blob = await canvasToBlob(canvas, 'image/jpeg', 0.95);
      const base64 = await blobToBase64(blob);
      const filename = `nocta_lobby_${currentMode}_${Date.now()}.jpg`;
      await nativeSaveBase64(base64, filename, 'image/jpeg');
      setStatus('lobbyStatus', 'Tersimpan ke galeri ✅', 'ok');
      showToast('Kartu lobby tersimpan!');
    } catch (e) {
      setStatus('lobbyStatus', 'Gagal menyimpan: ' + e.message, 'error');
    }
  });
})();
