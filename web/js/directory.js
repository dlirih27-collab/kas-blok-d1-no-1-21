export const BlokD1Directory = {
  LEDGER_ID: "blok-d1",
  DEFAULT_LEDGER_TITLE: "Kas Warga Blok D1",
  MONTHLY_FEE_IDR: 10000,
  QRIS_ASSET_ID: "qris_main",
  SUPER_ADMIN_EMAIL: "dlirih27@gmail.com",

  defaultResidents: [
    ["D1-01", "Loyo"],
    ["D1-02", "Wahyu"],
    ["D1-03", "Pakde Qomar"],
    ["D1-04", "Ardi"],
    ["D1-05", "Vero"],
    ["D1-06", "Rahes / Tadi"],
    ["D1-07", "Hafis / Hadi (Ayah Salma)"],
    ["D1-08", "Abdul"],
    ["D1-09", "Rosul / Abah Sila"],
    ["D1-10", "Hendri"],
    ["D1-11", "Juned"],
    ["D1-12", "Rey (Ayah Rey)"],
    ["D1-13", "Rasyid"],
    ["D1-14", "Maman"],
    ["D1-15", "Wito"],
    ["D1-16", "Abas"],
    ["D1-17", "Pak Sigit / Bapak Enggar"],
    ["D1-18", "Ayah Tasya"],
    ["D1-19", "Irfan (Om Scoopy Merah)"],
    ["D1-20", "Arif / Tante Saroh"],
    ["D1-21", "Mblon"]
  ],

  defaultResidentPhones: [
    ["D1-01", "082226944009"],
    ["D1-02", "0822298988375"],
    ["D1-03", "0895615723729"],
    ["D1-04", "088808702645"],
    ["D1-05", "081251828041"],
    ["D1-06", "082310886790"],
    ["D1-07", "088223767874"],
    ["D1-08", "085694698042"],
    ["D1-09", "0895345866700"],
    ["D1-10", "089612426372"],
    ["D1-11", "085718531044"],
    ["D1-12", "08872394854"],
    ["D1-13", "+6289667867344"],
    ["D1-14", "085215142426"],
    ["D1-15", "085778842880"],
    ["D1-16", "083871999473"],
    ["D1-17", "081262192193"],
    ["D1-18", "081386604430"],
    ["D1-19", "083139979745"],
    ["D1-20", "08972071877"],
    ["D1-21", "08990037276"]
  ],

  monthNamesShort: [
    "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
    "Jul", "Agt", "Sep", "Okt", "Nov", "Des"
  ],

  monthNamesFull: [
    "Januari", "Februari", "Maret", "April", "Mei", "Juni",
    "Juli", "Agustus", "September", "Oktober", "November", "Desember"
  ],

  expenseCategories: [
    "Kebersihan",
    "Keamanan",
    "Perbaikan",
    "Sosial & Acara",
    "Operasional"
  ],

  otherIncomeCategories: [
    "Sumbangan Warga",
    "Dana Kegiatan",
    "Bunga / Lainnya"
  ],

  announcementCategories: [
    "Info",
    "Kegiatan",
    "Keamanan",
    "Iuran"
  ],

  unmergedLegacyNames: {
    "D1-06": ["rahes", "tadi"],
    "D1-07": ["hafis", "hadi", "ayah salma"],
    "D1-09": ["rosul", "abah sila"],
    "D1-12": ["rey", "ayah rey"],
    "D1-17": ["bapak enggar", "pak sigit"],
    "D1-19": ["irfan", "om scoopy merah"],
    "D1-20": ["saroh", "tante saroh", "arif"]
  },

  get houseIds() {
    return this.defaultResidents.map(([id]) => id);
  },

  get defaultResidentMap() {
    return Object.fromEntries(this.defaultResidents);
  },

  get defaultResidentPhoneMap() {
    return Object.fromEntries(this.defaultResidentPhones);
  },

  formatMonthKey(year, month) {
    const m = Math.max(1, Math.min(12, Number(month) || 1));
    return `${year}-${String(m).padStart(2, "0")}`;
  },

  orderedResidents(config) {
    const map = config?.residents || {};
    const defMap = this.defaultResidentMap;
    return this.houseIds.map((id) => [id, map[id] || defMap[id] || id]);
  },

  computeDirectorySyncPlan(config) {
    const updatedResidents = {};
    const updatedPhones = { ...(config?.residentPhones || {}) };
    const defMap = this.defaultResidentMap;
    const defPhoneMap = this.defaultResidentPhoneMap;
    let changedHousesCount = 0;
    let missingPhonesFilledCount = 0;
    let namesMergedCount = 0;

    for (const houseId of this.houseIds) {
      const currentName = String(config?.residents?.[houseId] || "").trim();
      const targetName = defMap[houseId] || houseId;
      const legacySet = this.unmergedLegacyNames[houseId] || [];
      const shouldUpdateName =
        !currentName ||
        (legacySet.includes(currentName.toLowerCase()) &&
          currentName.toLowerCase() !== targetName.toLowerCase());
      updatedResidents[houseId] = shouldUpdateName ? targetName : currentName;

      const currentPhone = String(config?.residentPhones?.[houseId] || "").trim();
      const targetPhone = defPhoneMap[houseId] || "";
      const shouldFillPhone = !currentPhone && Boolean(targetPhone);
      if (shouldFillPhone) {
        updatedPhones[houseId] = targetPhone;
      }

      if (shouldUpdateName) namesMergedCount++;
      if (shouldFillPhone) missingPhonesFilledCount++;
      if (shouldUpdateName || shouldFillPhone) changedHousesCount++;
    }

    return {
      updatedResidents,
      updatedPhones,
      changedHousesCount,
      missingPhonesFilledCount,
      namesMergedCount
    };
  }
};

export const CurrencyFormat = {
  formatRupiah(amount) {
    const val = Math.round(Number(amount) || 0);
    const neg = val < 0;
    const absStr = Math.abs(val)
      .toString()
      .replace(/\B(?=(\d{3})+(?!\d))/g, ".");
    return `${neg ? "-Rp " : "Rp "}${absStr}`;
  },

  formatCompactRupiah(amount) {
    const val = Math.round(Number(amount) || 0);
    const neg = val < 0;
    const abs = Math.abs(val);
    let out;
    if (abs >= 1_000_000) {
      const jt = abs / 1_000_000;
      out = `${Number.isInteger(jt) ? jt : jt.toFixed(1).replace(".", ",")}jt`;
    } else if (abs >= 1_000) {
      const rb = abs / 1_000;
      out = `${Number.isInteger(rb) ? rb : rb.toFixed(1).replace(".", ",")}rb`;
    } else {
      out = String(abs);
    }
    return neg ? `-${out}` : out;
  }
};

export const PhoneFormat = {
  sanitizeInput(raw) {
    const trimmed = String(raw || "").trim();
    const hasPlus = trimmed.startsWith("+");
    const digits = trimmed.replace(/\D/g, "").slice(0, 15);
    return hasPlus && digits ? `+${digits}` : digits;
  },

  isValidOrBlank(phone) {
    const clean = String(phone || "").trim();
    if (!clean) return true;
    const digits = clean.replace(/\D/g, "");
    return digits.length >= 8 && digits.length <= 15;
  },

  toWhatsAppDigits(phone) {
    const digits = String(phone || "").replace(/\D/g, "");
    if (!digits) return "";
    if (digits.startsWith("62")) return digits;
    if (digits.startsWith("0") && digits.length > 1) return `62${digits.slice(1)}`;
    if (digits.startsWith("8")) return `62${digits}`;
    return digits;
  }
};

export const PinSecurity = {
  generateSalt() {
    const bytes = new Uint8Array(16);
    crypto.getRandomValues(bytes);
    return Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
  },

  async hashPin(pin, salt) {
    const encoded = new TextEncoder().encode(`${salt}:${pin}`);
    const hashBuf = await crypto.subtle.digest("SHA-256", encoded);
    return Array.from(new Uint8Array(hashBuf), (b) => b.toString(16).padStart(2, "0")).join("");
  },

  async verifyPin(pin, salt, expectedHash) {
    if (!salt || !expectedHash || expectedHash.length !== 64) return false;
    const candidate = await this.hashPin(pin, salt);
    if (candidate.length !== expectedHash.length) return false;
    let diff = 0;
    for (let i = 0; i < candidate.length; i++) {
      diff |= candidate.charCodeAt(i) ^ expectedHash.charCodeAt(i);
    }
    return diff === 0;
  }
};

export const ImageCompression = {
  async compressImageFileToBase64(file, maxDim = 900, maxBase64Len = 210000) {
    const dataUrl = await new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(String(reader.result || ""));
      reader.onerror = () => reject(new Error("Gagal membaca file gambar."));
      reader.readAsDataURL(file);
    });

    const img = await new Promise((resolve, reject) => {
      const el = new Image();
      el.onload = () => resolve(el);
      el.onerror = () => reject(new Error("File gambar tidak valid."));
      el.src = dataUrl;
    });

    let width = img.naturalWidth || img.width;
    let height = img.naturalHeight || img.height;
    if (width > maxDim || height > maxDim) {
      const ratio = Math.min(maxDim / width, maxDim / height);
      width = Math.max(1, Math.round(width * ratio));
      height = Math.max(1, Math.round(height * ratio));
    }

    const canvas = document.createElement("canvas");
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext("2d");
    ctx.fillStyle = "#FFFFFF";
    ctx.fillRect(0, 0, width, height);
    ctx.drawImage(img, 0, 0, width, height);

    let quality = 0.82;
    let base64 = "";
    while (quality >= 0.3) {
      const outUrl = canvas.toDataURL("image/jpeg", quality);
      base64 = outUrl.split(",")[1] || "";
      if (base64.length <= maxBase64Len) return base64;
      quality -= 0.12;
    }
    throw new Error("Ukuran gambar masih terlalu besar setelah kompresi.");
  }
};

export const GithubReleaseHelper = {
  normalizeRepo(raw) {
    const trimmed = String(raw || "").trim();
    if (!trimmed) return "";
    const match = trimmed.match(/github\.com\/([A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+)/i);
    const candidate = (match ? match[1] : trimmed).replace(/\.git$/i, "").replace(/^\/+|\/+$/g, "");
    const parts = candidate.split("/").filter(Boolean);
    if (parts.length < 2) return "";
    const [owner, repo] = parts;
    const valid = /^[A-Za-z0-9_.-]{1,64}$/;
    return valid.test(owner) && valid.test(repo) ? `${owner}/${repo}` : "";
  },

  isGithubReleasePageUrl(rawUrl) {
    const clean = String(rawUrl || "").trim();
    if (!clean) return false;
    return /^https:\/\/github\.com\/[A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+\/releases(\/latest|\/tag\/[^/?#]+)?\/?(\?.*)?(#.*)?$/i.test(
      clean
    );
  },

  normalizeDirectUrl(rawUrl) {
    const clean = String(rawUrl || "").trim();
    if (!clean) return "";
    const driveFileMatch = clean.match(
      /^https:\/\/drive\.google\.com\/file\/d\/([A-Za-z0-9_-]+)(?:\/.*)?$/i
    );
    if (driveFileMatch) {
      return `https://drive.google.com/uc?export=download&id=${driveFileMatch[1]}`;
    }
    const driveOpenMatch = clean.match(
      /^https:\/\/drive\.google\.com\/open\?(?:.*&)?id=([A-Za-z0-9_-]+)(?:&.*)?$/i
    );
    if (driveOpenMatch) {
      return `https://drive.google.com/uc?export=download&id=${driveOpenMatch[1]}`;
    }
    return clean;
  },

  isDirectApkUrl(rawUrl) {
    const clean = String(rawUrl || "").trim();
    if (!clean.startsWith("https://")) return false;
    if (/^https:\/\/play\.google\.com\//i.test(clean)) return false;
    if (this.isGithubReleasePageUrl(clean)) return false;
    return true;
  },

  isDirectFileAssetUrl(rawUrl) {
    const clean = String(rawUrl || "").trim().toLowerCase();
    return (
      clean.startsWith("https://") &&
      (/\.apk($|\?)/.test(clean) || clean.includes("/releases/download/") || clean.includes("/releases/latest/download/"))
    );
  },

  buildLatestDownloadFallback(repoInput, versionName = "") {
    const repo = this.normalizeRepo(repoInput);
    if (!repo) return "";
    const cleanVer = String(versionName || "")
      .trim()
      .replace(/^v/i, "")
      .split(/\s+/)[0];
    return cleanVer
      ? `https://github.com/${repo}/releases/latest/download/Kas-Blok-D1-v${cleanVer}.apk`
      : `https://github.com/${repo}/releases/latest/download/Kas-Blok-D1-latest.apk`;
  },

  resolveEffectiveRepo(appUpdate, fallbackRepo = "") {
    const fromField = this.normalizeRepo(appUpdate?.githubRepo);
    if (fromField) return fromField;
    const fromUrl = this.normalizeRepo(appUpdate?.downloadUrl);
    if (fromUrl) return fromUrl;
    return this.normalizeRepo(fallbackRepo);
  },

  async fetchLatestRelease(repoInput) {
    const repo = this.normalizeRepo(repoInput);
    if (!repo) return null;
    const res = await fetch(`https://api.github.com/repos/${repo}/releases/latest`, {
      headers: { Accept: "application/vnd.github+json" }
    });
    if (!res.ok) return null;
    const data = await res.json();
    const assets = Array.isArray(data.assets) ? data.assets : [];
    const apkAsset =
      assets.find(
        (a) =>
          String(a?.name || "").toLowerCase().endsWith(".apk") &&
          !String(a?.name || "").toLowerCase().endsWith("-latest.apk") &&
          String(a?.browser_download_url || "").startsWith("https://")
      ) ||
      assets.find(
        (a) =>
          String(a?.name || "").toLowerCase().endsWith(".apk") &&
          String(a?.browser_download_url || "").startsWith("https://")
      );
    return {
      repo,
      tagName: data.tag_name || "",
      versionName: String(data.tag_name || "").replace(/^v/i, "").split("-")[0],
      apkUrl: apkAsset?.browser_download_url || "",
      releasePageUrl: data.html_url || `https://github.com/${repo}/releases/latest`
    };
  }
};

export function escapeHtml(str) {
  return String(str ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

export function formatShortDate(millis) {
  const d = new Date(Number(millis) || Date.now());
  return `${d.getDate()} ${BlokD1Directory.monthNamesShort[d.getMonth()]} ${d.getFullYear()}`;
}

export function formatDayGroupLabel(millis) {
  const m = Number(millis) || 0;
  if (m <= 0) return "Baru Tercatat";
  const d = new Date(m);
  const now = new Date();
  const yest = new Date(now);
  yest.setDate(now.getDate() - 1);

  if (
    d.getFullYear() === now.getFullYear() &&
    d.getMonth() === now.getMonth() &&
    d.getDate() === now.getDate()
  ) {
    return "Hari Ini";
  }
  if (
    d.getFullYear() === yest.getFullYear() &&
    d.getMonth() === yest.getMonth() &&
    d.getDate() === yest.getDate()
  ) {
    return "Kemarin";
  }
  return `${d.getDate()} ${BlokD1Directory.monthNamesShort[d.getMonth()]} ${d.getFullYear()}`;
}

export function formatHouseMonogram(houseId) {
  const parts = String(houseId || "").split("-");
  return parts[1] || String(houseId || "").slice(0, 2);
}

export const NtfyHelper = {
  normalizeTopic(raw) {
    return String(raw || "")
      .trim()
      .replace(/^https?:\/\/ntfy\.sh\//i, "")
      .replace(/^\/+|\/+$/g, "")
      .slice(0, 64);
  },

  isValidTopic(topic) {
    return /^[A-Za-z0-9_-]{8,64}$/.test(String(topic || "").trim());
  },

  generateDefaultTopic() {
    const hex =
      typeof crypto.randomUUID === "function"
        ? crypto.randomUUID().replace(/-/g, "").slice(0, 12)
        : `${Date.now().toString(16)}${Math.random().toString(16).slice(2, 10)}`.slice(0, 12);
    return `kas-blok-d1-${hex}`;
  }
};

