import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.1/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut
} from "https://www.gstatic.com/firebasejs/11.6.1/firebase-auth.js";
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getFirestore,
  onSnapshot,
  query,
  runTransaction,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch
} from "https://www.gstatic.com/firebasejs/11.6.1/firebase-firestore.js";
import { FIREBASE_CONFIG, FIRESTORE_DATABASE_ID } from "../firebase-config.js";
import {
  BlokD1Directory,
  formatShortDate,
  GithubReleaseHelper,
  NtfyHelper,
  PhoneFormat,
  PinSecurity
} from "./directory.js";

const firebaseApp = initializeApp(FIREBASE_CONFIG);
export const auth = getAuth(firebaseApp);
export const db = getFirestore(firebaseApp, FIRESTORE_DATABASE_ID);

const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: "select_account" });

function requireUser() {
  const user = auth.currentUser;
  if (!user || !user.uid) {
    throw new Error("Pengguna harus masuk dengan Google terlebih dahulu.");
  }
  return user;
}

function ledgerRef() {
  return doc(db, "ledgers", BlokD1Directory.LEDGER_ID);
}

function yearRef(year) {
  return doc(db, "ledgers", BlokD1Directory.LEDGER_ID, "years", String(year));
}

function monthRef(year, month) {
  return doc(
    db,
    "ledgers",
    BlokD1Directory.LEDGER_ID,
    "months",
    BlokD1Directory.formatMonthKey(year, month)
  );
}

function receiptRef(assetId) {
  return doc(db, "ledgers", BlokD1Directory.LEDGER_ID, "receipts", assetId);
}

function announcementsCol() {
  return collection(db, "ledgers", BlokD1Directory.LEDGER_ID, "announcements");
}

function announcementRef(id) {
  return doc(db, "ledgers", BlokD1Directory.LEDGER_ID, "announcements", id);
}

function tenantsCol() {
  return collection(db, "ledgers", BlokD1Directory.LEDGER_ID, "tenants");
}

function tenantRef(id) {
  return doc(db, "ledgers", BlokD1Directory.LEDGER_ID, "tenants", id);
}

function userRef(uid) {
  return doc(db, "users", uid);
}

function accessRequestsCol() {
  return collection(db, "accessRequests");
}

function accessRequestRef(uid) {
  return doc(db, "accessRequests", uid);
}

function houseRegistrationsCol() {
  return collection(db, "houseRegistrations");
}

function houseRegistrationRef(regId) {
  return doc(db, "houseRegistrations", regId);
}

function notificationMetaRef() {
  return doc(db, "appMeta", "notifications");
}

function publicSummaryRef() {
  return doc(db, "appMeta", "publicSummary");
}

function makeUuidShort(prefix) {
  const raw =
    typeof crypto.randomUUID === "function"
      ? crypto.randomUUID()
      : `${Date.now().toString(16)}${Math.random().toString(16).slice(2, 10)}`;
  return `${prefix}_${raw.slice(0, 12)}`;
}

export function isUserAuthorizedTreasurer(config, uid, email) {
  if (uid && config) {
    if (config.treasurerUid === uid) return true;
    if (Array.isArray(config.backupTreasurerUids) && config.backupTreasurerUids.includes(uid)) {
      return true;
    }
  }
  if (email) {
    const norm = String(email).trim().toLowerCase();
    if (norm === BlokD1Directory.SUPER_ADMIN_EMAIL) return true;
    const backups = Array.isArray(config?.backupTreasurerEmails) ? config.backupTreasurerEmails : [];
    if (backups.some((e) => String(e).trim().toLowerCase() === norm)) return true;
  }
  return false;
}

export function ownedHouseIdFor(config, uid) {
  if (!uid || !config?.houseOwnerUids) return null;
  for (const [houseId, ownerUid] of Object.entries(config.houseOwnerUids)) {
    if (ownerUid === uid) return houseId;
  }
  return null;
}

export function computeYearlyBalance(summary) {
  const opening = Number(summary?.openingBalance || 0);
  const dues = Number(summary?.totalDuesIncome || 0);
  const other = Number(summary?.totalOtherIncome || 0);
  const exp = Number(summary?.totalExpense || 0);
  return opening + dues + other - exp;
}

export function isHousePaidInYear(summary, houseId, month) {
  const list = summary?.duesMonths?.[houseId];
  return Array.isArray(list) && list.some((m) => Number(m) === Number(month));
}

export function paidHousesCountForMonth(summary, month) {
  return BlokD1Directory.houseIds.filter((id) => isHousePaidInYear(summary, id, month)).length;
}

export const WebAuthService = {
  observeAuth(cb) {
    return onAuthStateChanged(auth, cb);
  },

  async checkRedirect() {
    try {
      await getRedirectResult(auth);
    } catch {
      // Ignore redirect errors if not returning from redirect
    }
  },

  async signInGoogle() {
    try {
      const res = await signInWithPopup(auth, googleProvider);
      return res.user;
    } catch (err) {
      const code = err?.code || "";
      if (
        code === "auth/popup-blocked" ||
        code === "auth/operation-not-supported-in-this-environment"
      ) {
        await signInWithRedirect(auth, googleProvider);
        return null;
      }
      throw err;
    }
  },

  async signOutGoogle() {
    await signOut(auth);
  }
};

export const TreasuryRepo = {
  observePublicSummary(onData) {
    return onSnapshot(
      publicSummaryRef(),
      (snap) => {
        if (!snap.exists()) {
          onData(null);
        } else {
          const d = snap.data() || {};
          onData({
            currentBalance: Number(d.currentBalance || 0),
            currentYear: Number(d.currentYear || new Date().getFullYear())
          });
        }
      },
      () => onData(null)
    );
  },

  async syncPublicSummary(year, currentBalance) {
    const user = auth.currentUser;
    if (!user?.uid) return;
    const safeYear = Math.round(Number(year) || new Date().getFullYear());
    if (safeYear < 2020 || safeYear > 2100) return;
    const safeBal = Math.min(100_000_000_000, Math.max(-1_000_000_000, Math.round(Number(currentBalance) || 0)));
    const ref = publicSummaryRef();
    const existing = await getDoc(ref);
    const createdAt = existing.exists() ? existing.data()?.createdAt : null;
    await setDoc(ref, {
      currentBalance: safeBal,
      currentYear: safeYear,
      updatedBy: user.uid,
      createdAt: createdAt || serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  },

  async bestEffortSyncPublicSummaryForYear(year) {
    try {
      const nowYear = new Date().getFullYear();
      if (Number(year) !== nowYear) return;
      const snap = await getDoc(yearRef(year));
      if (!snap.exists()) return;
      const bal = computeYearlyBalance(snap.data());
      await this.syncPublicSummary(year, bal);
    } catch {
      // Abaikan kegagalan sinkronisasi ringkasan publik agar mutasi kas utama tidak terganggu
    }
  },

  async checkOrBootstrapLedgerAccess() {
    const user = requireUser();
    let myReg = null;
    try {
      const regSnap = await getDoc(houseRegistrationRef(user.uid));
      if (regSnap.exists()) {
        myReg = { id: regSnap.id, docId: regSnap.id, ...regSnap.data() };
      }
    } catch {
      // Abaikan jika gagal membaca registrasi sendiri
    }

    const ref = ledgerRef();
    let snap;
    try {
      snap = await getDoc(ref);
    } catch (err) {
      if (err?.code === "permission-denied") {
        if (myReg?.status === "blocked") {
          return { status: "blocked", registration: myReg };
        }
        return { status: "needs_house_selection", registration: myReg };
      }
      throw err;
    }

    if (!snap.exists()) {
      const payload = {
        title: BlokD1Directory.DEFAULT_LEDGER_TITLE,
        monthlyFee: BlokD1Directory.MONTHLY_FEE_IDR,
        treasurerUid: "",
        treasurerName: "Bendahara Blok D1",
        pinHash: "",
        pinSalt: "",
        pinConfigured: false,
        memberUids: [user.uid],
        residents: BlokD1Directory.defaultResidentMap,
        residentPhones: BlokD1Directory.defaultResidentPhoneMap,
        houseOwnerUids: {},
        houseOwnerEmails: {},
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      };
      await setDoc(ref, payload);
      const created = await getDoc(ref);
      return {
        status: "granted",
        ledgerConfig: { id: created.id, ...created.data() },
        myRegistration: myReg
      };
    }

    const ledgerConfig = { id: snap.id, ...snap.data() };
    const isTreasurer = isUserAuthorizedTreasurer(ledgerConfig, user.uid, user.email);
    if (!isTreasurer) {
      if (myReg?.status === "blocked") {
        return { status: "blocked", registration: myReg };
      }
      const hasActiveReg =
        myReg?.status === "active" && BlokD1Directory.houseIds.includes(myReg.houseId);
      const hasLegacyHouse = Boolean(ownedHouseIdFor(ledgerConfig, user.uid));
      if (!hasActiveReg && !hasLegacyHouse) {
        return { status: "needs_house_selection", registration: myReg };
      }
    }

    return { status: "granted", ledgerConfig, myRegistration: myReg };
  },

  observeLedgerConfig(onData, onError) {
    return onSnapshot(
      ledgerRef(),
      (snap) => {
        if (!snap.exists()) return;
        onData({ id: snap.id, ...snap.data() });
      },
      onError
    );
  },

  observeYearSummary(year, onData, onError) {
    return onSnapshot(
      yearRef(year),
      (snap) => {
        if (!snap.exists()) {
          onData({
            id: String(year),
            year,
            openingBalance: 0,
            duesMonths: {},
            monthlyIncome: {},
            monthlyExpense: {},
            categoryExpenses: {},
            totalDuesIncome: 0,
            totalOtherIncome: 0,
            totalExpense: 0
          });
        } else {
          onData({ id: snap.id, ...snap.data() });
        }
      },
      onError
    );
  },

  observeMonthDoc(year, month, onData, onError) {
    const monthKey = BlokD1Directory.formatMonthKey(year, month);
    return onSnapshot(
      monthRef(year, month),
      (snap) => {
        if (!snap.exists()) {
          onData({ id: monthKey, monthKey, year, month, transactions: [] });
        } else {
          const data = snap.data() || {};
          const txs = Array.isArray(data.transactions)
            ? [...data.transactions].sort((a, b) => Number(b.dateMillis || 0) - Number(a.dateMillis || 0))
            : [];
          onData({ id: snap.id, ...data, transactions: txs });
        }
      },
      onError
    );
  },

  async fetchYearTransactions(year) {
    requireUser();
    const months = Array.from({ length: 12 }, (_, idx) => idx + 1);
    const snaps = await Promise.all(months.map((m) => getDoc(monthRef(year, m))));
    const all = [];
    snaps.forEach((snap, idx) => {
      if (!snap.exists()) return;
      const m = idx + 1;
      const data = snap.data() || {};
      const txs = Array.isArray(data.transactions) ? data.transactions : [];
      for (const tx of txs) {
        all.push({ ...tx, _month: m, _year: year });
      }
    });
    return all.sort((a, b) => Number(b.dateMillis || 0) - Number(a.dateMillis || 0));
  },

  observeQrisImage(onData) {
    return onSnapshot(
      receiptRef(BlokD1Directory.QRIS_ASSET_ID),
      (snap) => {
        onData(snap.exists() ? snap.data()?.imageBase64 || null : null);
      },
      () => onData(null)
    );
  },

  observeAnnouncements(onData) {
    return onSnapshot(
      announcementsCol(),
      (qSnap) => {
        const list = qSnap.docs
          .map((d) => ({ docId: d.id, ...d.data() }))
          .sort((a, b) => {
            if (Boolean(a.pinned) !== Boolean(b.pinned)) return a.pinned ? -1 : 1;
            const ta = a.updatedAt?.seconds || 0;
            const tb = b.updatedAt?.seconds || 0;
            return tb - ta;
          });
        onData(list);
      },
      () => onData([])
    );
  },

  observeTenantHistory(onData) {
    return onSnapshot(
      tenantsCol(),
      (qSnap) => {
        const list = qSnap.docs
          .map((d) => ({ docId: d.id, ...d.data() }))
          .sort((a, b) => Number(b.movedOutMillis || 0) - Number(a.movedOutMillis || 0));
        onData(list);
      },
      () => onData([])
    );
  },

  observeMyAccessRequest(uid, onData) {
    return onSnapshot(
      accessRequestRef(uid),
      (snap) => {
        onData(snap.exists() ? { id: snap.id, ...snap.data() } : null);
      },
      () => onData(null)
    );
  },

  observePendingAccessRequests(onData) {
    const q = query(accessRequestsCol(), where("status", "==", "pending"));
    return onSnapshot(
      q,
      (qSnap) => {
        const list = qSnap.docs
          .map((d) => ({ id: d.id, ...d.data() }))
          .sort((a, b) => (b.updatedAt?.seconds || 0) - (a.updatedAt?.seconds || 0));
        onData(list);
      },
      () => onData([])
    );
  },

  observeMyHouseRegistration(uid, onData) {
    return onSnapshot(
      houseRegistrationRef(uid),
      (snap) => {
        onData(snap.exists() ? { id: snap.id, docId: snap.id, ...snap.data() } : null);
      },
      () => onData(null)
    );
  },

  observeAllHouseRegistrations(onData) {
    return onSnapshot(
      houseRegistrationsCol(),
      (qSnap) => {
        const list = qSnap.docs
          .map((d) => ({ id: d.id, docId: d.id, ...d.data() }))
          .sort((a, b) => {
            const hCmp = String(a.houseId || "").localeCompare(String(b.houseId || ""));
            if (hCmp !== 0) return hCmp;
            return String(a.email || "").localeCompare(String(b.email || ""));
          });
        onData(list);
      },
      () => onData([])
    );
  },

  async getUserSessionProfile() {
    const user = auth.currentUser;
    if (!user) return null;
    try {
      const snap = await getDoc(userRef(user.uid));
      return snap.exists() ? { id: snap.id, ...snap.data() } : null;
    } catch {
      return null;
    }
  },

  async saveUserSessionProfile(role, houseId) {
    const user = requireUser();
    const ref = userRef(user.uid);
    const snap = await getDoc(ref);
    if (!snap.exists()) {
      await setDoc(ref, {
        userId: user.uid,
        selectedRole: role,
        selectedHouseId: houseId || "",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    } else {
      await updateDoc(ref, {
        selectedRole: role,
        selectedHouseId: houseId || "",
        updatedAt: serverTimestamp()
      });
    }
  },

  async registerMyHouse(houseId, residentName) {
    const user = requireUser();
    const email = String(user.email || "").trim().toLowerCase();
    if (!email) throw new Error("Email Google terverifikasi tidak ditemukan.");
    if (!BlokD1Directory.houseIds.includes(houseId)) throw new Error("Nomor rumah tidak valid.");
    const cleanName = String(residentName || "").trim().slice(0, 40);
    if (cleanName.length < 2) throw new Error("Nama penghuni minimal 2 karakter.");

    const ref = houseRegistrationRef(user.uid);
    let existing = null;
    try {
      const snap = await getDoc(ref);
      if (snap.exists()) existing = snap.data();
    } catch {
      existing = null;
    }
    if (existing?.status === "blocked") {
      throw new Error("Akun ini diblokir oleh Bendahara. Hubungi Bendahara untuk membuka akses.");
    }

    const payload = {
      userId: user.uid,
      email,
      residentName: cleanName,
      houseId,
      status: "active",
      note: String(existing?.note || ""),
      updatedBy: user.uid,
      createdAt: existing?.createdAt || serverTimestamp(),
      updatedAt: serverTimestamp()
    };
    await setDoc(ref, payload);
    await this.saveUserSessionProfile("warga", houseId);

    try {
      const cfg = await this.fetchNotificationSettingsOnce();
      if (cfg.ntfyEnabled && NtfyHelper.isValidTopic(cfg.ntfyTopic)) {
        await this.sendRegistrationNtfyNotification(cfg.ntfyTopic, houseId, cleanName, email);
      }
    } catch {
      // Abaikan gangguan ntfy agar pendaftaran tetap langsung masuk kas
    }
    return { id: user.uid, docId: user.uid, ...payload };
  },

  async saveHouseRegistrationByTreasurer({ docId, userId, email, houseId, residentName, status, note }) {
    const user = requireUser();
    const cleanEmail = String(email || "").trim().toLowerCase().slice(0, 160);
    if (!cleanEmail || !cleanEmail.includes("@") || !cleanEmail.includes(".")) {
      throw new Error("Format alamat email Google tidak valid.");
    }
    if (!BlokD1Directory.houseIds.includes(houseId)) {
      throw new Error("Nomor rumah harus D1-01 s/d D1-21.");
    }
    const cleanName = String(residentName || "").trim().slice(0, 40);
    if (cleanName.length < 2) throw new Error("Nama warga minimal 2 karakter.");
    const cleanStatus = status === "blocked" ? "blocked" : "active";
    const cleanNote = String(note || "").trim().slice(0, 200);

    const rawId = String(docId || "").trim();
    const cleanUserId = String(userId || "").trim();
    const targetId =
      rawId && !rawId.startsWith("legacy_")
        ? rawId
        : cleanUserId || makeUuidShort("reg");
    const ref = houseRegistrationRef(targetId);
    const snap = await getDoc(ref);
    const existing = snap.exists() ? snap.data() : null;

    await setDoc(ref, {
      userId: existing?.userId || targetId,
      email: cleanEmail,
      residentName: cleanName,
      houseId,
      status: cleanStatus,
      note: cleanNote,
      updatedBy: user.uid,
      createdAt: existing?.createdAt || serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  },

  async deleteHouseRegistrationByTreasurer(reg) {
    requireUser();
    const rawId = String(reg?.docId || reg?.id || "").trim();
    const uid = String(reg?.userId || rawId).trim();
    const houseId = String(reg?.houseId || "").trim();
    const email = String(reg?.email || "").trim().toLowerCase();

    if (rawId && !rawId.startsWith("legacy_")) {
      const snap = await getDoc(houseRegistrationRef(rawId));
      if (snap.exists()) {
        await deleteDoc(houseRegistrationRef(rawId));
      }
    }

    if (houseId) {
      const lSnap = await getDoc(ledgerRef());
      if (lSnap.exists()) {
        const data = lSnap.data() || {};
        const owners = { ...(data.houseOwnerUids || {}) };
        const ownerEmails = { ...(data.houseOwnerEmails || {}) };
        const curOwnerUid = String(owners[houseId] || "");
        const curOwnerEmail = String(ownerEmails[houseId] || "").trim().toLowerCase();
        const matchesOwner =
          (uid && curOwnerUid === uid) || (email && curOwnerEmail && curOwnerEmail === email);
        if (matchesOwner) {
          delete owners[houseId];
          delete ownerEmails[houseId];
          const updates = {
            houseOwnerUids: owners,
            houseOwnerEmails: ownerEmails,
            updatedAt: serverTimestamp()
          };
          const members = new Set(data.memberUids || []);
          const backupUids = data.backupTreasurerUids || [];
          if (
            curOwnerUid &&
            curOwnerUid !== data.treasurerUid &&
            !backupUids.includes(curOwnerUid) &&
            !Object.values(owners).includes(curOwnerUid)
          ) {
            members.delete(curOwnerUid);
            updates.memberUids = Array.from(members);
          }
          await updateDoc(ledgerRef(), updates);
        }
      }
    }
  },

  async submitAccessRequest(houseId, residentName) {
    return this.registerMyHouse(houseId, residentName);
  },

  observeNotificationSettings(onData) {
    return onSnapshot(
      notificationMetaRef(),
      (snap) => {
        if (!snap.exists()) {
          onData({ ntfyEnabled: false, ntfyTopic: "", updatedBy: "" });
        } else {
          const d = snap.data() || {};
          onData({
            ntfyEnabled: Boolean(d.ntfyEnabled),
            ntfyTopic: String(d.ntfyTopic || ""),
            updatedBy: String(d.updatedBy || "")
          });
        }
      },
      () => onData({ ntfyEnabled: false, ntfyTopic: "", updatedBy: "" })
    );
  },

  async fetchNotificationSettingsOnce() {
    try {
      const snap = await getDoc(notificationMetaRef());
      if (!snap.exists()) return { ntfyEnabled: false, ntfyTopic: "", updatedBy: "" };
      const d = snap.data() || {};
      return {
        ntfyEnabled: Boolean(d.ntfyEnabled),
        ntfyTopic: String(d.ntfyTopic || ""),
        updatedBy: String(d.updatedBy || "")
      };
    } catch {
      return { ntfyEnabled: false, ntfyTopic: "", updatedBy: "" };
    }
  },

  async updateNotificationSettings(enabled, rawTopic) {
    const user = requireUser();
    const cleanTopic = NtfyHelper.normalizeTopic(rawTopic);
    if (enabled || cleanTopic) {
      if (!NtfyHelper.isValidTopic(cleanTopic)) {
        throw new Error("Topik ntfy wajib 8-64 karakter (huruf, angka, '-' atau '_').");
      }
    }
    const ref = notificationMetaRef();
    const existing = await getDoc(ref);
    const createdAt = existing.exists() ? existing.data()?.createdAt : null;
    await setDoc(ref, {
      ntfyEnabled: Boolean(enabled),
      ntfyTopic: cleanTopic,
      updatedBy: user.uid,
      createdAt: createdAt || serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  },

  async sendRegistrationNtfyNotification(topicInput, houseId, residentName, email = "") {
    const topic = NtfyHelper.normalizeTopic(topicInput);
    if (!NtfyHelper.isValidTopic(topic)) {
      throw new Error("Topik ntfy minimal 8 karakter (huruf/angka/strip).");
    }
    const emailPart = email ? ` (${email})` : "";
    const res = await fetch(`https://ntfy.sh/${topic}`, {
      method: "POST",
      headers: {
        Title: `Warga Blok D1 Masuk (${houseId})`,
        Priority: "default",
        Tags: "house,bell",
        "Content-Type": "text/plain; charset=utf-8"
      },
      body: `${residentName}${emailPart} mendaftarkan akun untuk rumah ${houseId}.`
    });
    if (!res.ok) {
      throw new Error(`Gagal mengirim ke ntfy.sh (HTTP ${res.status}).`);
    }
  },

  async sendNtfyNotification(topicInput, houseId, residentName) {
    return this.sendRegistrationNtfyNotification(topicInput, houseId, residentName);
  },

  async sendNtfyTest(topicInput) {
    const topic = NtfyHelper.normalizeTopic(topicInput);
    if (!NtfyHelper.isValidTopic(topic)) {
      throw new Error("Topik ntfy minimal 8 karakter (huruf/angka/strip).");
    }
    const res = await fetch(`https://ntfy.sh/${topic}`, {
      method: "POST",
      headers: {
        Title: "Uji Notifikasi Kas Blok D1",
        Priority: "high",
        Tags: "house,bell",
        "Content-Type": "text/plain; charset=utf-8"
      },
      body: "Notifikasi instan Bendahara aktif! Pesan warga yang mendaftar akan langsung muncul seperti ini."
    });
    if (!res.ok) {
      throw new Error(`Gagal mengirim uji ke ntfy.sh (HTTP ${res.status}).`);
    }
  },

  async cancelMyAccessRequest() {
    const user = requireUser();
    const ref = accessRequestRef(user.uid);
    const snap = await getDoc(ref);
    if (snap.exists()) await deleteDoc(ref);
  },

  async approveAccessRequest(request, targetHouseId, useRequesterName = false) {
    const user = requireUser();
    const reqUid = request.userId || request.id;
    const reqRef = accessRequestRef(reqUid);
    const lRef = ledgerRef();

    await runTransaction(db, async (tx) => {
      const ledgerSnap = await tx.get(lRef);
      const reqSnap = await tx.get(reqRef);
      if (!ledgerSnap.exists()) throw new Error("Dokumen kas belum tersedia.");
      if (!reqSnap.exists()) throw new Error("Permintaan akses sudah dibatalkan pemohon.");

      const data = ledgerSnap.data() || {};
      const currentOwners = { ...(data.houseOwnerUids || {}) };
      const currentOwnerEmails = { ...(data.houseOwnerEmails || {}) };
      const currentResidents = {
        ...BlokD1Directory.defaultResidentMap,
        ...(data.residents || {})
      };
      const currentPhones = { ...(data.residentPhones || {}) };
      const currentMembers = new Set(Array.isArray(data.memberUids) ? data.memberUids : []);
      const treasurerUid = data.treasurerUid || "";
      const backupUids = Array.isArray(data.backupTreasurerUids) ? data.backupTreasurerUids : [];

      for (const [k, v] of Object.entries(currentOwners)) {
        if (v === reqUid && k !== targetHouseId) {
          delete currentOwners[k];
          delete currentOwnerEmails[k];
        }
      }

      const prevName = String(currentResidents[targetHouseId] || "").trim();
      const prevPhone = String(currentPhones[targetHouseId] || "").trim();
      const prevEmail = String(currentOwnerEmails[targetHouseId] || "").trim();
      const displacedUid = currentOwners[targetHouseId] || "";

      currentOwners[targetHouseId] = reqUid;
      const cleanEmail = String(request.requesterEmail || "").trim().toLowerCase();
      if (cleanEmail) currentOwnerEmails[targetHouseId] = cleanEmail;

      if (
        displacedUid &&
        displacedUid !== reqUid &&
        displacedUid !== treasurerUid &&
        !backupUids.includes(displacedUid) &&
        !Object.values(currentOwners).includes(displacedUid)
      ) {
        currentMembers.delete(displacedUid);
      }
      currentMembers.add(reqUid);

      const updates = {
        memberUids: Array.from(currentMembers),
        houseOwnerUids: currentOwners,
        houseOwnerEmails: currentOwnerEmails,
        updatedAt: serverTimestamp()
      };

      const reqName = String(request.requesterName || "").trim();
      if (useRequesterName && reqName.length >= 2 && reqName.length <= 40) {
        if (prevName.length >= 2 && prevName.toLowerCase() !== reqName.toLowerCase()) {
          const archiveId = makeUuidShort("ten");
          const nowMillis = Date.now();
          tx.set(tenantRef(archiveId), {
            id: archiveId,
            houseId: targetHouseId,
            residentName: prevName.slice(0, 40),
            phone: prevPhone.slice(0, 20),
            previousEmail: prevEmail.slice(0, 160),
            periodLabel: `Hingga ${formatShortDate(nowMillis)}`,
            status: "ended",
            movedInMillis: 0,
            movedOutMillis: nowMillis,
            note: `Tersimpan otomatis saat persetujuan warga baru (${reqName}).`.slice(0, 200),
            updatedBy: user.uid,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp()
          });
        }
        currentResidents[targetHouseId] = reqName;
        updates.residents = currentResidents;
      }

      tx.update(lRef, updates);
      tx.update(reqRef, {
        status: "approved",
        approvedHouseId: targetHouseId,
        reviewNote: "",
        reviewedBy: user.uid,
        updatedAt: serverTimestamp()
      });
    });
  },

  async rejectAccessRequest(request, reason) {
    const user = requireUser();
    const reqUid = request.userId || request.id;
    await updateDoc(accessRequestRef(reqUid), {
      status: "rejected",
      approvedHouseId: "",
      reviewNote: String(reason || "").trim().slice(0, 160),
      reviewedBy: user.uid,
      updatedAt: serverTimestamp()
    });
  },

  async setupOrUpdateTreasurerPin(newPin) {
    const user = requireUser();
    if (!/^\d{6}$/.test(newPin)) {
      throw new Error("PIN Bendahara harus terdiri dari 6 angka.");
    }
    const salt = PinSecurity.generateSalt();
    const hash = await PinSecurity.hashPin(newPin, salt);
    const snap = await getDoc(ledgerRef());
    const displayName = user.displayName || "Bendahara Blok D1";

    if (!snap.exists()) {
      await setDoc(ledgerRef(), {
        title: BlokD1Directory.DEFAULT_LEDGER_TITLE,
        monthlyFee: BlokD1Directory.MONTHLY_FEE_IDR,
        treasurerUid: user.uid,
        treasurerEmail: user.email || "",
        treasurerName: displayName,
        pinHash: hash,
        pinSalt: salt,
        pinConfigured: true,
        memberUids: [user.uid],
        residents: BlokD1Directory.defaultResidentMap,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    } else {
      const data = snap.data() || {};
      const members = Array.from(new Set([...(data.memberUids || []), user.uid]));
      const updates = {
        pinHash: hash,
        pinSalt: salt,
        pinConfigured: true,
        memberUids: members,
        updatedAt: serverTimestamp()
      };
      if (!data.treasurerUid) {
        updates.treasurerUid = user.uid;
        if (user.email) updates.treasurerEmail = user.email;
        if (!data.treasurerName) updates.treasurerName = displayName;
      }
      await updateDoc(ledgerRef(), updates);
    }
  },

  async toggleHouseDues(year, month, houseId, residentName, markPaid, monthlyFee) {
    const user = requireUser();
    const yRef = yearRef(year);
    const mRef = monthRef(year, month);
    const monthKey = BlokD1Directory.formatMonthKey(year, month);
    const fee = Number(monthlyFee) || BlokD1Directory.MONTHLY_FEE_IDR;

    await runTransaction(db, async (tx) => {
      const ySnap = await tx.get(yRef);
      const mSnap = await tx.get(mRef);

      const yData = ySnap.exists() ? ySnap.data() : {};
      const yCreatedAt = ySnap.exists() ? yData.createdAt : null;
      const mData = mSnap.exists() ? mSnap.data() : {};
      const mCreatedAt = mSnap.exists() ? mData.createdAt : null;

      const duesMonths = { ...(yData.duesMonths || {}) };
      const houseSet = new Set((duesMonths[houseId] || []).map((n) => Number(n)));
      let txs = Array.isArray(mData.transactions) ? [...mData.transactions] : [];
      const duesTxId = `dues_${year}_${month}_${houseId}`;

      if (markPaid) {
        if (houseSet.has(month)) return;
        houseSet.add(month);
        txs = txs.filter((t) => t.txId !== duesTxId);
        txs.unshift({
          txId: duesTxId,
          type: "DUES",
          category: "Iuran Warga",
          amount: fee,
          houseId,
          residentName,
          note: `Iuran ${BlokD1Directory.monthNamesFull[month - 1]} ${year}`,
          hasReceipt: false,
          dateMillis: Date.now(),
          createdBy: user.uid
        });
      } else {
        if (!houseSet.has(month)) return;
        houseSet.delete(month);
        txs = txs.filter((t) => t.txId !== duesTxId);
      }

      if (houseSet.size === 0) {
        delete duesMonths[houseId];
      } else {
        duesMonths[houseId] = Array.from(houseSet).sort((a, b) => a - b);
      }

      const monthlyIncome = { ...(yData.monthlyIncome || {}) };
      const monthlyExpense = { ...(yData.monthlyExpense || {}) };
      monthlyIncome[String(month)] = txs
        .filter((t) => t.type !== "EXPENSE")
        .reduce((acc, t) => acc + Number(t.amount || 0), 0);
      monthlyExpense[String(month)] = txs
        .filter((t) => t.type === "EXPENSE")
        .reduce((acc, t) => acc + Number(t.amount || 0), 0);

      const totalDuesCount = Object.values(duesMonths).reduce(
        (acc, arr) => acc + (Array.isArray(arr) ? arr.length : 0),
        0
      );

      tx.set(yRef, {
        year,
        openingBalance: Number(yData.openingBalance || 0),
        duesMonths,
        monthlyIncome,
        monthlyExpense,
        categoryExpenses: yData.categoryExpenses || {},
        totalDuesIncome: totalDuesCount * fee,
        totalOtherIncome: Number(yData.totalOtherIncome || 0),
        totalExpense: Number(yData.totalExpense || 0),
        updatedBy: user.uid,
        createdAt: yCreatedAt || serverTimestamp(),
        updatedAt: serverTimestamp()
      });

      tx.set(mRef, {
        monthKey,
        year,
        month,
        transactions: txs,
        updatedBy: user.uid,
        createdAt: mCreatedAt || serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    });
    await this.bestEffortSyncPublicSummaryForYear(year);
  },

  async payMultipleMonthsDues(year, months, houseId, residentName, monthlyFee) {
    const valid = [...new Set(months.filter((m) => m >= 1 && m <= 12))].sort((a, b) => a - b);
    for (const m of valid) {
      await this.toggleHouseDues(year, m, houseId, residentName, true, monthlyFee);
    }
  },

  async addCashTransaction({ year, month, type, category, amount, note, dateMillis, receiptBase64 }) {
    const user = requireUser();
    const numAmount = Math.round(Number(amount) || 0);
    if (numAmount <= 0) throw new Error("Nominal transaksi harus lebih dari Rp 0.");
    if (!category) throw new Error("Kategori wajib dipilih.");

    const txId = makeUuidShort("tx");
    const hasReceipt = Boolean(receiptBase64);
    if (hasReceipt) {
      await setDoc(receiptRef(txId), {
        assetId: txId,
        imageBase64: receiptBase64,
        updatedBy: user.uid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    }

    const yRef = yearRef(year);
    const mRef = monthRef(year, month);
    const monthKey = BlokD1Directory.formatMonthKey(year, month);

    await runTransaction(db, async (tx) => {
      const ySnap = await tx.get(yRef);
      const mSnap = await tx.get(mRef);
      const yData = ySnap.exists() ? ySnap.data() : {};
      const mData = mSnap.exists() ? mSnap.data() : {};

      const txs = Array.isArray(mData.transactions) ? [...mData.transactions] : [];
      txs.unshift({
        txId,
        type,
        category: category.trim(),
        amount: numAmount,
        houseId: "",
        residentName: "",
        note: String(note || "").trim().slice(0, 120),
        hasReceipt,
        dateMillis: Number(dateMillis) || Date.now(),
        createdBy: user.uid
      });

      const monthlyIncome = { ...(yData.monthlyIncome || {}) };
      const monthlyExpense = { ...(yData.monthlyExpense || {}) };
      const categoryExpenses = { ...(yData.categoryExpenses || {}) };
      let totalOtherIncome = Number(yData.totalOtherIncome || 0);
      let totalExpense = Number(yData.totalExpense || 0);

      if (type === "OTHER_INCOME") {
        totalOtherIncome += numAmount;
      } else {
        totalExpense += numAmount;
        const catKey = category.trim();
        categoryExpenses[catKey] = Number(categoryExpenses[catKey] || 0) + numAmount;
      }

      monthlyIncome[String(month)] = txs
        .filter((t) => t.type !== "EXPENSE")
        .reduce((acc, t) => acc + Number(t.amount || 0), 0);
      monthlyExpense[String(month)] = txs
        .filter((t) => t.type === "EXPENSE")
        .reduce((acc, t) => acc + Number(t.amount || 0), 0);

      tx.set(yRef, {
        year,
        openingBalance: Number(yData.openingBalance || 0),
        duesMonths: yData.duesMonths || {},
        monthlyIncome,
        monthlyExpense,
        categoryExpenses,
        totalDuesIncome: Number(yData.totalDuesIncome || 0),
        totalOtherIncome,
        totalExpense,
        updatedBy: user.uid,
        createdAt: ySnap.exists() ? yData.createdAt : serverTimestamp(),
        updatedAt: serverTimestamp()
      });

      tx.set(mRef, {
        monthKey,
        year,
        month,
        transactions: txs,
        updatedBy: user.uid,
        createdAt: mSnap.exists() ? mData.createdAt : serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    });
    await this.bestEffortSyncPublicSummaryForYear(year);
  },

  async updateOrDeleteCashTransaction({ year, month, txId, updatedTx, newReceiptBase64, removeReceipt }) {
    const user = requireUser();
    let finalHasReceipt = Boolean(updatedTx?.hasReceipt);

    if (!updatedTx || removeReceipt) {
      const rSnap = await getDoc(receiptRef(txId));
      if (rSnap.exists()) await deleteDoc(receiptRef(txId));
      finalHasReceipt = false;
    } else if (newReceiptBase64) {
      const rSnap = await getDoc(receiptRef(txId));
      await setDoc(receiptRef(txId), {
        assetId: txId,
        imageBase64: newReceiptBase64,
        updatedBy: user.uid,
        createdAt: rSnap.exists() ? rSnap.data().createdAt : serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      finalHasReceipt = true;
    }

    const yRef = yearRef(year);
    const mRef = monthRef(year, month);
    const monthKey = BlokD1Directory.formatMonthKey(year, month);

    await runTransaction(db, async (tx) => {
      const ySnap = await tx.get(yRef);
      const mSnap = await tx.get(mRef);
      if (!mSnap.exists()) return;

      const yData = ySnap.exists() ? ySnap.data() : {};
      const mData = mSnap.data() || {};
      const txs = Array.isArray(mData.transactions) ? [...mData.transactions] : [];
      const idx = txs.findIndex((t) => t.txId === txId);
      if (idx < 0) return;

      const oldTx = txs[idx];
      if (oldTx.type === "DUES") {
        throw new Error("Transaksi iuran wajib diubah melalui menu Iuran Warga.");
      }

      let totalOtherIncome = Number(yData.totalOtherIncome || 0);
      let totalExpense = Number(yData.totalExpense || 0);
      const categoryExpenses = { ...(yData.categoryExpenses || {}) };

      if (oldTx.type === "OTHER_INCOME") {
        totalOtherIncome = Math.max(0, totalOtherIncome - Number(oldTx.amount || 0));
      } else {
        totalExpense = Math.max(0, totalExpense - Number(oldTx.amount || 0));
        const rem = Number(categoryExpenses[oldTx.category] || 0) - Number(oldTx.amount || 0);
        if (rem <= 0) delete categoryExpenses[oldTx.category];
        else categoryExpenses[oldTx.category] = rem;
      }

      if (!updatedTx) {
        txs.splice(idx, 1);
      } else {
        const amt = Math.round(Number(updatedTx.amount) || 0);
        if (amt <= 0) throw new Error("Nominal harus lebih dari Rp 0.");
        const nextTx = { ...updatedTx, amount: amt, hasReceipt: finalHasReceipt };
        txs[idx] = nextTx;
        if (nextTx.type === "OTHER_INCOME") {
          totalOtherIncome += amt;
        } else {
          totalExpense += amt;
          categoryExpenses[nextTx.category] = Number(categoryExpenses[nextTx.category] || 0) + amt;
        }
      }

      const monthlyIncome = { ...(yData.monthlyIncome || {}) };
      const monthlyExpense = { ...(yData.monthlyExpense || {}) };
      monthlyIncome[String(month)] = txs
        .filter((t) => t.type !== "EXPENSE")
        .reduce((acc, t) => acc + Number(t.amount || 0), 0);
      monthlyExpense[String(month)] = txs
        .filter((t) => t.type === "EXPENSE")
        .reduce((acc, t) => acc + Number(t.amount || 0), 0);

      tx.set(yRef, {
        year,
        openingBalance: Number(yData.openingBalance || 0),
        duesMonths: yData.duesMonths || {},
        monthlyIncome,
        monthlyExpense,
        categoryExpenses,
        totalDuesIncome: Number(yData.totalDuesIncome || 0),
        totalOtherIncome,
        totalExpense,
        updatedBy: user.uid,
        createdAt: ySnap.exists() ? yData.createdAt : serverTimestamp(),
        updatedAt: serverTimestamp()
      });

      tx.set(mRef, {
        monthKey,
        year,
        month,
        transactions: txs,
        updatedBy: user.uid,
        createdAt: mData.createdAt || serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    });
    await this.bestEffortSyncPublicSummaryForYear(year);
  },

  async fetchReceiptImage(assetId) {
    requireUser();
    const snap = await getDoc(receiptRef(assetId));
    return snap.exists() ? snap.data()?.imageBase64 || null : null;
  },

  async fetchPreviousYearEndingBalance(targetYear) {
    requireUser();
    const snap = await getDoc(yearRef(targetYear - 1));
    if (!snap.exists()) return null;
    return computeYearlyBalance(snap.data());
  },

  async updateOpeningBalance(year, amount) {
    const user = requireUser();
    const val = Math.round(Number(amount) || 0);
    if (val < 0) throw new Error("Saldo awal tidak boleh negatif.");
    const yRef = yearRef(year);
    await runTransaction(db, async (tx) => {
      const snap = await tx.get(yRef);
      const data = snap.exists() ? snap.data() : {};
      tx.set(yRef, {
        year,
        openingBalance: val,
        duesMonths: data.duesMonths || {},
        monthlyIncome: data.monthlyIncome || {},
        monthlyExpense: data.monthlyExpense || {},
        categoryExpenses: data.categoryExpenses || {},
        totalDuesIncome: Number(data.totalDuesIncome || 0),
        totalOtherIncome: Number(data.totalOtherIncome || 0),
        totalExpense: Number(data.totalExpense || 0),
        updatedBy: user.uid,
        createdAt: snap.exists() ? data.createdAt : serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    });
    await this.bestEffortSyncPublicSummaryForYear(year);
  },

  async updateMonthlyFee(newFee) {
    requireUser();
    const fee = Math.round(Number(newFee) || 0);
    if (fee < 1000 || fee > 10_000_000) {
      throw new Error("Nominal iuran harus Rp 1.000 s/d Rp 10.000.000.");
    }
    await updateDoc(ledgerRef(), {
      monthlyFee: fee,
      updatedAt: serverTimestamp()
    });
  },

  async updatePaymentInfo(info, newQrisBase64, removeQris) {
    const user = requireUser();
    let hasQris = Boolean(info.hasQris);
    if (removeQris) {
      const qSnap = await getDoc(receiptRef(BlokD1Directory.QRIS_ASSET_ID));
      if (qSnap.exists()) await deleteDoc(receiptRef(BlokD1Directory.QRIS_ASSET_ID));
      hasQris = false;
    } else if (newQrisBase64) {
      const qSnap = await getDoc(receiptRef(BlokD1Directory.QRIS_ASSET_ID));
      await setDoc(receiptRef(BlokD1Directory.QRIS_ASSET_ID), {
        assetId: BlokD1Directory.QRIS_ASSET_ID,
        imageBase64: newQrisBase64,
        updatedBy: user.uid,
        createdAt: qSnap.exists() ? qSnap.data().createdAt : serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      hasQris = true;
    }

    await updateDoc(ledgerRef(), {
      paymentInfo: {
        bankName: String(info.bankName || "").trim(),
        accountNumber: String(info.accountNumber || "").trim(),
        accountHolder: String(info.accountHolder || "").trim(),
        ewalletNote: String(info.ewalletNote || "").trim(),
        hasQris
      },
      updatedAt: serverTimestamp()
    });
  },

  async updateAppUpdateInfo(info) {
    requireUser();
    const cleanVer = String(info.latestVersionName || "").trim().slice(0, 24);
    const code = Math.round(Number(info.latestVersionCode) || 0);
    const rawUrl = String(info.downloadUrl || "").trim();
    const notes = String(info.releaseNotes || "").trim().slice(0, 300);
    let repo = GithubReleaseHelper.normalizeRepo(info.githubRepo || "").slice(0, 100);
    let url = GithubReleaseHelper.normalizeDirectUrl(rawUrl).slice(0, 300);

    if (code < 1 || code > 100000) throw new Error("Kode build harus 1 s/d 100.000.");
    if (!cleanVer) throw new Error("Nama versi wajib diisi.");
    if (url && !url.startsWith("https://")) throw new Error("Tautan unduhan wajib diawali https://.");

    if (GithubReleaseHelper.isGithubReleasePageUrl(url)) {
      if (!repo) repo = GithubReleaseHelper.normalizeRepo(url).slice(0, 100);
      url = "";
    }

    await updateDoc(ledgerRef(), {
      appUpdate: {
        latestVersionCode: code,
        latestVersionName: cleanVer,
        downloadUrl: url,
        releaseNotes: notes,
        githubRepo: repo,
        updatedAtMillis: Date.now()
      },
      updatedAt: serverTimestamp()
    });
  },

  async updateTreasurerManagement(treasurerName, backupEmails, claimPrimary) {
    const user = requireUser();
    const cleanName = String(treasurerName || "").trim().slice(0, 60);
    if (cleanName.length < 2) throw new Error("Nama penanda tangan minimal 2 karakter.");
    const normalized = [...new Set(backupEmails.map((e) => e.trim().toLowerCase()).filter(Boolean))];
    if (normalized.length > 5) throw new Error("Maksimal 5 akun Bendahara cadangan.");
    if (normalized.some((e) => !e.includes("@") || !e.includes("."))) {
      throw new Error("Format email Bendahara cadangan tidak valid.");
    }

    const updates = {
      treasurerName: cleanName,
      backupTreasurerEmails: normalized,
      updatedAt: serverTimestamp()
    };
    if (claimPrimary) {
      updates.treasurerUid = user.uid;
      if (user.email) updates.treasurerEmail = user.email;
    }
    await updateDoc(ledgerRef(), updates);
  },

  async saveAnnouncement({ id, title, body, category, pinned, authorName }) {
    const user = requireUser();
    const targetId = id || makeUuidShort("ann");
    const cleanTitle = String(title || "").trim().slice(0, 80);
    const cleanBody = String(body || "").trim().slice(0, 500);
    if (cleanTitle.length < 2) throw new Error("Judul pengumuman minimal 2 karakter.");
    if (cleanBody.length < 2) throw new Error("Isi pengumuman minimal 2 karakter.");

    const ref = announcementRef(targetId);
    const snap = await getDoc(ref);
    await setDoc(ref, {
      id: targetId,
      title: cleanTitle,
      body: cleanBody,
      category: BlokD1Directory.announcementCategories.includes(category) ? category : "Info",
      pinned: Boolean(pinned),
      authorName: String(authorName || "Bendahara").trim().slice(0, 60) || "Bendahara",
      updatedBy: user.uid,
      createdAt: snap.exists() ? snap.data().createdAt : serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  },

  async deleteAnnouncement(id) {
    requireUser();
    await deleteDoc(announcementRef(id));
  },

  async updateSelfHousePhone(houseId, newPhone) {
    const user = requireUser();
    const cleanPhone = PhoneFormat.sanitizeInput(newPhone);
    if (!PhoneFormat.isValidOrBlank(cleanPhone)) {
      throw new Error("Nomor telepon harus 8-15 digit angka atau kosongkan.");
    }
    const [snap, regSnap] = await Promise.all([
      getDoc(ledgerRef()),
      getDoc(houseRegistrationRef(user.uid)).catch(() => null)
    ]);
    const data = snap.data() || {};
    const isActiveReg =
      regSnap?.exists() &&
      regSnap.data()?.status === "active" &&
      regSnap.data()?.houseId === houseId;
    const isLegacyOwner = data.houseOwnerUids?.[houseId] === user.uid;
    if (!isActiveReg && !isLegacyOwner) {
      throw new Error(`Hanya akun warga rumah ${houseId} yang dapat mengubah nomor HP ini.`);
    }
    const phones = { ...(data.residentPhones || {}) };
    if (!cleanPhone) delete phones[houseId];
    else phones[houseId] = cleanPhone;

    await updateDoc(ledgerRef(), {
      residentPhones: phones,
      phoneEditHouseId: houseId,
      updatedAt: serverTimestamp()
    });
  },

  async updateResidentContact(houseId, newName, newPhone, resetOwnerLock) {
    const user = requireUser();
    const trimmedName = String(newName || "").trim();
    if (trimmedName.length < 2 || trimmedName.length > 40) {
      throw new Error("Nama warga harus 2-40 karakter.");
    }
    const cleanPhone = PhoneFormat.sanitizeInput(newPhone);
    if (!PhoneFormat.isValidOrBlank(cleanPhone)) {
      throw new Error("Nomor telepon harus 8-15 digit angka atau kosongkan.");
    }

    const snap = await getDoc(ledgerRef());
    const data = snap.data() || {};
    const residents = { ...BlokD1Directory.defaultResidentMap, ...(data.residents || {}) };
    const phones = { ...(data.residentPhones || {}) };
    const owners = { ...(data.houseOwnerUids || {}) };
    const ownerEmails = { ...(data.houseOwnerEmails || {}) };

    const oldName = String(residents[houseId] || "").trim();
    const oldPhone = String(phones[houseId] || "").trim();
    const oldEmail = String(ownerEmails[houseId] || "").trim();
    const removedUid = owners[houseId] || "";

    residents[houseId] = trimmedName;
    if (!cleanPhone) delete phones[houseId];
    else phones[houseId] = cleanPhone;

    if (
      oldName.length >= 2 &&
      (oldName.toLowerCase() !== trimmedName.toLowerCase() || (oldPhone && oldPhone !== cleanPhone))
    ) {
      const archiveId = makeUuidShort("ten");
      const nowMillis = Date.now();
      await setDoc(tenantRef(archiveId), {
        id: archiveId,
        houseId,
        residentName: oldName.slice(0, 40),
        phone: oldPhone.slice(0, 20),
        previousEmail: oldEmail.slice(0, 160),
        periodLabel: `Hingga ${formatShortDate(nowMillis)}`,
        status: "ended",
        movedInMillis: 0,
        movedOutMillis: nowMillis,
        note: `Tersimpan otomatis saat pembaruan data warga (${trimmedName}).`.slice(0, 200),
        updatedBy: user.uid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    }

    const updates = {
      residents,
      residentPhones: phones,
      updatedAt: serverTimestamp()
    };

    if (resetOwnerLock) {
      delete owners[houseId];
      delete ownerEmails[houseId];
      updates.houseOwnerUids = owners;
      updates.houseOwnerEmails = ownerEmails;
      const members = new Set(data.memberUids || []);
      const backupUids = data.backupTreasurerUids || [];
      if (
        removedUid &&
        removedUid !== data.treasurerUid &&
        !backupUids.includes(removedUid) &&
        !Object.values(owners).includes(removedUid)
      ) {
        members.delete(removedUid);
        updates.memberUids = Array.from(members);
      }
    }

    await updateDoc(ledgerRef(), updates);

    if (resetOwnerLock && removedUid) {
      const reqSnap = await getDoc(accessRequestRef(removedUid));
      if (reqSnap.exists()) {
        await updateDoc(accessRequestRef(removedUid), {
          status: "rejected",
          approvedHouseId: "",
          reviewNote: `Akses rumah ${houseId} dicabut oleh Bendahara.`,
          reviewedBy: user.uid,
          updatedAt: serverTimestamp()
        });
      }
    }
  },

  async switchHouseTenant({ houseId, newName, newPhone, oldPeriodLabel, oldNote, resetOwnerLock }) {
    const user = requireUser();
    const trimmedNewName = String(newName || "").trim().slice(0, 40);
    if (trimmedNewName.length < 2) throw new Error("Nama pengontrak baru harus 2-40 karakter.");
    const cleanPhone = PhoneFormat.sanitizeInput(newPhone);
    if (!PhoneFormat.isValidOrBlank(cleanPhone)) {
      throw new Error("Nomor telepon pengontrak baru harus 8-15 digit angka atau kosongkan.");
    }

    const snap = await getDoc(ledgerRef());
    const data = snap.data() || {};
    const residents = { ...BlokD1Directory.defaultResidentMap, ...(data.residents || {}) };
    const phones = { ...(data.residentPhones || {}) };
    const owners = { ...(data.houseOwnerUids || {}) };
    const ownerEmails = { ...(data.houseOwnerEmails || {}) };

    const oldName = String(residents[houseId] || "").trim();
    const oldPhone = String(phones[houseId] || "").trim();
    const oldEmail = String(ownerEmails[houseId] || "").trim();
    const removedUid = owners[houseId] || "";

    residents[houseId] = trimmedNewName;
    if (!cleanPhone) delete phones[houseId];
    else phones[houseId] = cleanPhone;

    const nowMillis = Date.now();
    const archiveId = makeUuidShort("ten");
    const batch = writeBatch(db);
    batch.set(tenantRef(archiveId), {
      id: archiveId,
      houseId,
      residentName: (oldName.length >= 2 ? oldName : `Penghuni ${houseId}`).slice(0, 40),
      phone: oldPhone.slice(0, 20),
      previousEmail: oldEmail.slice(0, 160),
      periodLabel: (String(oldPeriodLabel || "").trim() || `Hingga ${formatShortDate(nowMillis)}`).slice(0, 60),
      status: "ended",
      movedInMillis: 0,
      movedOutMillis: nowMillis,
      note: (String(oldNote || "").trim() || `Diganti pengontrak baru (${trimmedNewName}).`).slice(0, 200),
      updatedBy: user.uid,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });

    const updates = {
      residents,
      residentPhones: phones,
      updatedAt: serverTimestamp()
    };

    if (resetOwnerLock) {
      delete owners[houseId];
      delete ownerEmails[houseId];
      updates.houseOwnerUids = owners;
      updates.houseOwnerEmails = ownerEmails;
      const members = new Set(data.memberUids || []);
      const backupUids = data.backupTreasurerUids || [];
      if (
        removedUid &&
        removedUid !== data.treasurerUid &&
        !backupUids.includes(removedUid) &&
        !Object.values(owners).includes(removedUid)
      ) {
        members.delete(removedUid);
        updates.memberUids = Array.from(members);
      }
    }

    batch.update(ledgerRef(), updates);
    await batch.commit();

    if (resetOwnerLock && removedUid) {
      const reqSnap = await getDoc(accessRequestRef(removedUid));
      if (reqSnap.exists()) {
        await updateDoc(accessRequestRef(removedUid), {
          status: "rejected",
          approvedHouseId: "",
          reviewNote: `Rumah ${houseId} dialihkan ke pengontrak baru oleh Bendahara.`,
          reviewedBy: user.uid,
          updatedAt: serverTimestamp()
        });
      }
    }
  },

  async deleteTenantHistoryRecord(recordId) {
    requireUser();
    await deleteDoc(tenantRef(recordId));
  },

  async syncDefaultDirectoryToCloud() {
    const user = requireUser();
    const snap = await getDoc(ledgerRef());
    if (!snap.exists()) throw new Error("Dokumen Kas Blok D1 belum tersedia.");
    const data = snap.data() || {};
    const plan = BlokD1Directory.computeDirectorySyncPlan(data);
    if (plan.changedHousesCount === 0) return plan;

    await updateDoc(ledgerRef(), {
      residents: plan.updatedResidents,
      residentPhones: plan.updatedPhones,
      updatedAt: serverTimestamp()
    });
    return plan;
  }
};
