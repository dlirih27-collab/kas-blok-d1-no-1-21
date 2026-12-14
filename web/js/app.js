import {
  DEFAULT_APK_DOWNLOAD_URL,
  DEFAULT_GITHUB_REPO,
  WEB_APP_VERSION
} from "../firebase-config.js";
import {
  BlokD1Directory,
  CurrencyFormat,
  escapeHtml,
  GithubReleaseHelper,
  ImageCompression,
  NtfyHelper,
  PinSecurity
} from "./directory.js";
import { icon } from "./icons.js";
import {
  computeYearlyBalance,
  isUserAuthorizedTreasurer,
  ownedHouseIdFor,
  paidHousesCountForMonth,
  TreasuryRepo,
  WebAuthService
} from "./repository.js";
import { combineHouseRegistrations, exportTransactionsCsv, getFilteredSortedTransactions } from "./tables.js";
import {
  renderAccessApprovalModal,
  renderAnnouncementModal,
  renderConfirmModal,
  renderEditPaymentModal,
  renderHouseDetailModal,
  renderHouseRegistrationFormModal,
  renderInstallAppModal,
  renderNotificationsModal,
  renderPeriodPickerModal,
  renderPrivacyPolicyModal,
  renderQrisModal,
  renderSimpleTreasurerModals,
  renderTransactionFormModal
} from "./ui-modals.js";
import {
  renderAccessRequestView,
  renderAuthScreenView,
  renderHouseLoginView,
  renderMainShellView,
  renderPrintReportHtml
} from "./views.js";

const now = new Date();
const THEME_KEY = "kas_blok_d1_web_theme";
const SIDEBAR_KEY = "kas_blok_d1_sidebar_collapsed";

const state = {
  user: undefined,
  authBusy: false,
  authError: null,
  accessStatus: "loading",
  bootstrapError: null,
  ledgerConfig: null,
  yearSummary: null,
  monthDoc: null,
  yearTransactions: null,
  yearTransactionsLoading: false,
  qrisBase64: null,
  announcements: [],
  tenantHistory: [],
  myAccessRequest: null,
  pendingAccessRequests: [],
  myHouseRegistration: null,
  blockedRegistration: null,
  allRegistrations: [],
  publicSummary: undefined,
  regDirSearch: "",
  regDirFilter: "ALL",
  _lastSyncedPublicKey: "",
  notificationSettings: { ntfyEnabled: false, ntfyTopic: "", updatedBy: "" },
  sessionRole: null,
  selectedYear: Math.min(2030, Math.max(2024, now.getFullYear())),
  selectedMonth: now.getMonth() + 1,
  periodScope: "MONTHLY", // MONTHLY | ANNUAL
  activePage: "dashboard", // dashboard | keuangan | transaksi | warga | iuran | laporan | pengaturan
  sidebarCollapsed: localStorage.getItem(SIDEBAR_KEY) === "1",
  mobileDrawerOpen: false,
  profileMenuOpen: false,
  balanceHidden: false,
  donutMode: "EXPENSE",
  duesViewMode: "LIST",
  duesFilter: "ALL",
  duesSearch: "",
  txFilterType: "ALL",
  txFilterCategory: "ALL",
  txSearch: "",
  txSortBy: "date",
  txSortDir: "desc",
  txPage: 1,
  txPageSize: 10,
  resSearch: "",
  resFilterAccount: "ALL",
  resSortBy: "id",
  resSortDir: "asc",
  resPage: 1,
  resPageSize: 10,
  loginTab: "bendahara",
  loginSearch: "",
  pinError: null,
  showResetPin: false,
  reqHouseId: "",
  reqName: null,
  editingAccessRequest: false,
  mutating: false,
  themeMode: localStorage.getItem(THEME_KEY) || "SYSTEM",
  deferredInstallPrompt: null,
  isStandalone:
    window.matchMedia("(display-mode: standalone)").matches || Boolean(window.navigator.standalone),
  isIos: /iphone|ipad|ipod/i.test(navigator.userAgent),
  githubRelease: null,
  githubReleaseRepo: "",
  resolvedApkInfo: null,
  modalHtml: ""
};

let unsubs = [];
let periodUnsubs = [];
let publicSummaryUnsub = null;

function stopPublicSummaryListener() {
  if (publicSummaryUnsub) {
    publicSummaryUnsub();
    publicSummaryUnsub = null;
  }
}

function startPublicSummaryListener() {
  if (publicSummaryUnsub) return;
  publicSummaryUnsub = TreasuryRepo.observePublicSummary((summary) => {
    state.publicSummary = summary;
    if (!state.user) render();
  });
}

function clearAllUnsubs() {
  unsubs.forEach((u) => u && u());
  unsubs = [];
  periodUnsubs.forEach((u) => u && u());
  periodUnsubs = [];
}

function applyTheme() {
  const prefersDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
  const dark = state.themeMode === "DARK" || (state.themeMode === "SYSTEM" && prefersDark);
  document.documentElement.dataset.theme = dark ? "dark" : "light";
  const meta = document.querySelector('meta[name="theme-color"]');
  if (meta) meta.setAttribute("content", dark ? "#0B1120" : "#F8FAFC");
}

function showToast(msg, isError = false) {
  const el = document.getElementById("toastHost");
  if (!el) return;
  el.innerHTML = `${icon(isError ? "alert-triangle" : "check-circle", "", 16)} <span>${escapeHtml(msg)}</span>`;
  el.className = `toast-host is-visible ${isError ? "is-error" : ""}`;
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => {
    el.className = "toast-host";
  }, 3400);
}

const SEEN_PENDING_KEY = "kas_blok_d1_seen_pending";
const BASE_DOC_TITLE = document.title || "Kas Warga Blok D1 No. 1-21";

function readSeenPendingIds() {
  try {
    const raw = localStorage.getItem(SEEN_PENDING_KEY);
    const parsed = raw ? JSON.parse(raw) : [];
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function writeSeenPendingIds(ids) {
  try {
    localStorage.setItem(SEEN_PENDING_KEY, JSON.stringify(ids));
  } catch {
    // Ignore storage quota error
  }
}

function clearSeenPendingIds() {
  try {
    localStorage.removeItem(SEEN_PENDING_KEY);
  } catch {
    // Ignore
  }
}

function playNotificationChime() {
  try {
    const Ctx = window.AudioContext || window.webkitAudioContext;
    if (!Ctx) return;
    const ctx = new Ctx();
    const nowTime = ctx.currentTime;
    const playNote = (freq, startOffset, duration) => {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = "sine";
      osc.frequency.setValueAtTime(freq, nowTime + startOffset);
      gain.gain.setValueAtTime(0.0001, nowTime + startOffset);
      gain.gain.exponentialRampToValueAtTime(0.08, nowTime + startOffset + 0.02);
      gain.gain.exponentialRampToValueAtTime(0.0001, nowTime + startOffset + duration);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(nowTime + startOffset);
      osc.stop(nowTime + startOffset + duration);
    };
    playNote(880, 0, 0.16);
    playNote(1174.66, 0.13, 0.24);
    setTimeout(() => ctx.close().catch(() => {}), 700);
  } catch {
    // Ignore autoplay restriction
  }
}

function notifyNewPendingRequests(list) {
  document.title = list.length > 0 ? `(${list.length}) ${BASE_DOC_TITLE}` : BASE_DOC_TITLE;
  if (list.length === 0) {
    clearSeenPendingIds();
    return;
  }
  const currentIds = list.map((r) => r.userId || r.id).filter(Boolean);
  const seen = new Set(readSeenPendingIds());
  const unseen = list.filter((r) => {
    const id = r.userId || r.id;
    return id && !seen.has(id);
  });
  writeSeenPendingIds(currentIds);
  if (unseen.length === 0) return;

  const first = unseen[0];
  const toastMsg =
    unseen.length === 1
      ? `Permintaan akses baru: ${first.requesterName} (${first.requestedHouseId})`
      : `${unseen.length} warga baru meminta persetujuan akses.`;
  showToast(toastMsg);
  playNotificationChime();

  if (typeof Notification !== "undefined" && Notification.permission === "granted") {
    try {
      const title =
        unseen.length === 1
          ? `Permintaan Akses Baru · ${first.requestedHouseId}`
          : `${list.length} Warga Menunggu Persetujuan`;
      const body =
        unseen.length === 1
          ? `${first.requesterName} mengajukan akses rumah ${first.requestedHouseId}. Klik untuk meninjau.`
          : unseen
              .slice(0, 3)
              .map((r) => `${r.requestedHouseId} (${r.requesterName})`)
              .join(", ");
      const n = new Notification(title, {
        body,
        icon: "./assets/icon-192.png",
        tag: "kas-blok-d1-access-request"
      });
      n.onclick = () => {
        window.focus();
        if (isTreasurerSessionActive()) {
          openModal(renderAccessApprovalModal(state.pendingAccessRequests));
        }
        n.close();
      };
    } catch {
      // Ignore browser notification failure
    }
  }
}

function openModal(html) {
  state.modalHtml = html;
  const host = document.getElementById("modalHost");
  if (!host) return;
  host.innerHTML = `<div class="modal-backdrop" data-action="backdrop-close">${html}</div>`;
  host.classList.add("is-open");
}

function closeModal() {
  state.modalHtml = "";
  const host = document.getElementById("modalHost");
  if (!host) return;
  host.innerHTML = "";
  host.classList.remove("is-open");
}

function render() {
  state.resolvedApkInfo = resolveApkInfo();
  if (state.resolvedApkInfo?.apkUrl) {
    writeCachedApkInfo(state.resolvedApkInfo.apkUrl, state.resolvedApkInfo.apkVersionLabel);
  }
  const root = document.getElementById("appRoot");
  if (!root) return;

  if (state.user === undefined) {
    root.innerHTML = `
      <div class="auth-page">
        <div class="card center-loader">
          <img src="./assets/logo_blok_d1.png" alt="Logo" class="avatar-56" />
          <div class="h3-title">Memuat Kas Blok D1...</div>
          <div class="muted-sub">Menghubungkan ke server Firestore</div>
          <div class="skeleton-stack w-full" style="margin-top:8px">
            <div class="skeleton-row"></div>
            <div class="skeleton-row"></div>
          </div>
        </div>
      </div>
    `;
    return;
  }

  if (!state.user) {
    root.innerHTML = renderAuthScreenView(state);
    return;
  }

  if (state.accessStatus === "loading") {
    root.innerHTML = `
      <div class="onboarding-wrap">
        <div class="card stack-12">
          <div class="h3-title">Memeriksa Akses Warga...</div>
          <div class="muted-sub">${escapeHtml(state.user.email || "")}</div>
          <div class="skeleton-stack">
            <div class="skeleton-row"></div>
            <div class="skeleton-row"></div>
            <div class="skeleton-row"></div>
          </div>
        </div>
      </div>
    `;
    return;
  }

  if (state.accessStatus === "error") {
    root.innerHTML = `
      <div class="onboarding-wrap">
        <div class="card stack-12">
          <div class="row-gap-10">
            <span class="icon-badge is-danger">${icon("alert-triangle", "", 18)}</span>
            <div>
              <div class="h3-title text-danger">Gagal Terhubung ke Server</div>
              <div class="body-muted">${escapeHtml(state.bootstrapError || "Periksa koneksi internet Anda.")}</div>
            </div>
          </div>
          <div class="row-gap-8">
            <button type="button" class="btn btn-primary" data-action="retry-bootstrap">${icon("refresh-cw", "", 15)} Coba Lagi</button>
            <button type="button" class="btn btn-outline" data-action="signout">Keluar</button>
          </div>
        </div>
      </div>
    `;
    return;
  }

  if (
    state.accessStatus === "needs_house_selection" ||
    state.accessStatus === "blocked" ||
    state.accessStatus === "pending_approval"
  ) {
    root.innerHTML = renderAccessRequestView(state);
    return;
  }

  if (!state.sessionRole) {
    root.innerHTML = renderHouseLoginView(state);
    return;
  }

  root.innerHTML = renderMainShellView(state);
  const printRoot = document.getElementById("printReportRoot");
  if (printRoot) printRoot.innerHTML = renderPrintReportHtml(state);
}

async function refreshYearTransactionsIfNeeded() {
  if (state.periodScope !== "ANNUAL" || state.accessStatus !== "granted") return;
  state.yearTransactionsLoading = true;
  render();
  try {
    state.yearTransactions = await TreasuryRepo.fetchYearTransactions(state.selectedYear);
  } catch (err) {
    showToast(err?.message || "Gagal memuat transaksi tahunan.", true);
  } finally {
    state.yearTransactionsLoading = false;
    render();
  }
}

function subscribePeriodListeners() {
  periodUnsubs.forEach((u) => u && u());
  periodUnsubs = [];
  if (state.accessStatus !== "granted") return;

  periodUnsubs.push(
    TreasuryRepo.observeYearSummary(
      state.selectedYear,
      (data) => {
        state.yearSummary = data;
        if (
          state.selectedYear === new Date().getFullYear() &&
          isUserAuthorizedTreasurer(state.ledgerConfig, state.user?.uid, state.user?.email)
        ) {
          const bal = computeYearlyBalance(data);
          const syncKey = `${state.selectedYear}:${bal}`;
          if (state._lastSyncedPublicKey !== syncKey) {
            state._lastSyncedPublicKey = syncKey;
            TreasuryRepo.syncPublicSummary(state.selectedYear, bal).catch(() => {});
          }
        }
        render();
      },
      (err) => showToast(err.message, true)
    )
  );
  periodUnsubs.push(
    TreasuryRepo.observeMonthDoc(
      state.selectedYear,
      state.selectedMonth,
      (data) => {
        state.monthDoc = data;
        render();
      },
      (err) => showToast(err.message, true)
    )
  );
  if (state.periodScope === "ANNUAL") {
    refreshYearTransactionsIfNeeded();
  }
}

async function resolveGithubApkOnce(force = false) {
  const appUpdate = state.ledgerConfig?.appUpdate || {};
  const repo = GithubReleaseHelper.resolveEffectiveRepo(appUpdate, DEFAULT_GITHUB_REPO);
  if (!repo) {
    state.githubRelease = null;
    state.githubReleaseRepo = "";
    return;
  }
  if (!force && state.githubReleaseRepo === repo && state.githubRelease) return;
  try {
    const rel = await GithubReleaseHelper.fetchLatestRelease(repo);
    state.githubReleaseRepo = repo;
    if (rel) {
      state.githubRelease = rel;
      render();
    }
  } catch {
    // Optional GitHub release fetch
  }
}

function startLedgerListeners() {
  unsubs.forEach((u) => u && u());
  unsubs = [];

  if (state.user?.uid) {
    unsubs.push(
      TreasuryRepo.observeMyHouseRegistration(state.user.uid, (reg) => {
        state.myHouseRegistration = reg;
        const isTreasurer = isUserAuthorizedTreasurer(
          state.ledgerConfig,
          state.user?.uid,
          state.user?.email
        );
        if (!isTreasurer && reg?.status === "blocked") {
          bootstrapUserSession(state.user);
          return;
        }
        if (
          !isTreasurer &&
          state.sessionRole?.kind === "warga" &&
          reg?.status === "active" &&
          reg.houseId &&
          reg.houseId !== state.sessionRole.houseId
        ) {
          const nextName =
            state.ledgerConfig?.residents?.[reg.houseId] ||
            reg.residentName ||
            BlokD1Directory.defaultResidentMap[reg.houseId] ||
            reg.houseId;
          state.sessionRole = {
            kind: "warga",
            houseId: reg.houseId,
            residentName: nextName
          };
        }
        render();
      })
    );
  }

  unsubs.push(
    TreasuryRepo.observeLedgerConfig(
      (cfg) => {
        state.ledgerConfig = cfg;
        resolveGithubApkOnce();
        if (isUserAuthorizedTreasurer(cfg, state.user?.uid, state.user?.email)) {
          if (!unsubs._pendingStarted) {
            unsubs._pendingStarted = true;
            unsubs.push(
              TreasuryRepo.observeAllHouseRegistrations((list) => {
                state.allRegistrations = list;
                render();
              })
            );
            unsubs.push(
              TreasuryRepo.observePendingAccessRequests((list) => {
                state.pendingAccessRequests = list;
                notifyNewPendingRequests(list);
                render();
              })
            );
            unsubs.push(
              TreasuryRepo.observeNotificationSettings((ns) => {
                state.notificationSettings = ns;
                render();
              })
            );
          }
        }
        render();
      },
      (err) => showToast(err.message, true)
    )
  );
  unsubs.push(
    TreasuryRepo.observeQrisImage((b64) => {
      state.qrisBase64 = b64;
      render();
    })
  );
  unsubs.push(
    TreasuryRepo.observeAnnouncements((list) => {
      state.announcements = list;
      render();
    })
  );
  unsubs.push(
    TreasuryRepo.observeTenantHistory((list) => {
      state.tenantHistory = list;
      render();
    })
  );
  subscribePeriodListeners();
}

async function bootstrapUserSession(user) {
  clearAllUnsubs();
  state.sessionRole = null;
  state.ledgerConfig = null;
  state.yearTransactions = null;
  state.blockedRegistration = null;
  state.allRegistrations = [];
  state.accessStatus = "loading";
  state.bootstrapError = null;
  render();

  try {
    const res = await TreasuryRepo.checkOrBootstrapLedgerAccess();
    if (res.status === "blocked") {
      state.accessStatus = "blocked";
      state.blockedRegistration = res.registration || null;
      state.myHouseRegistration = res.registration || null;
      unsubs.push(
        TreasuryRepo.observeMyHouseRegistration(user.uid, (reg) => {
          state.blockedRegistration = reg;
          state.myHouseRegistration = reg;
          if (!reg || reg.status === "active") {
            bootstrapUserSession(user);
            return;
          }
          render();
        })
      );
      render();
      return;
    }

    if (res.status === "needs_house_selection") {
      state.accessStatus = "needs_house_selection";
      state.myHouseRegistration = res.registration || null;
      if (res.registration?.houseId && !state.reqHouseId) {
        state.reqHouseId = res.registration.houseId;
      }
      if (res.registration?.residentName && state.reqName === null) {
        state.reqName = res.registration.residentName;
      }
      render();
      return;
    }

    state.ledgerConfig = res.ledgerConfig;
    state.myHouseRegistration = res.myRegistration || null;
    state.blockedRegistration = null;
    state.accessStatus = "granted";
    startLedgerListeners();

    const isTreasurer = isUserAuthorizedTreasurer(res.ledgerConfig, user.uid, user.email);
    const activeRegHouse =
      res.myRegistration?.status === "active" ? res.myRegistration.houseId : null;
    const resolvedHouseId = activeRegHouse || ownedHouseIdFor(res.ledgerConfig, user.uid);

    const saved = await TreasuryRepo.getUserSessionProfile();
    if (saved) {
      if (saved.selectedRole === "bendahara" && isTreasurer) {
        state.sessionRole = { kind: "bendahara" };
      } else if (saved.selectedRole === "warga" && (resolvedHouseId || saved.selectedHouseId)) {
        const targetHouseId = isTreasurer ? saved.selectedHouseId || resolvedHouseId : resolvedHouseId;
        if (targetHouseId) {
          const resName =
            res.ledgerConfig.residents?.[targetHouseId] ||
            res.myRegistration?.residentName ||
            BlokD1Directory.defaultResidentMap[targetHouseId] ||
            targetHouseId;
          state.sessionRole = {
            kind: "warga",
            houseId: targetHouseId,
            residentName: resName
          };
        }
      }
    } else if (!isTreasurer && resolvedHouseId) {
      const resName =
        res.ledgerConfig.residents?.[resolvedHouseId] ||
        res.myRegistration?.residentName ||
        BlokD1Directory.defaultResidentMap[resolvedHouseId] ||
        resolvedHouseId;
      state.sessionRole = {
        kind: "warga",
        houseId: resolvedHouseId,
        residentName: resName
      };
      TreasuryRepo.saveUserSessionProfile("warga", resolvedHouseId).catch(() => {});
    }
    render();
  } catch (err) {
    state.accessStatus = "error";
    state.bootstrapError = err?.message || "Gagal memuat akses buku kas.";
    render();
  }
}

function buildTextReport() {
  const cfg = state.ledgerConfig || {};
  const sum = state.yearSummary || {};
  const monthFull = BlokD1Directory.monthNamesFull[state.selectedMonth - 1];
  const mInc = Number(sum.monthlyIncome?.[String(state.selectedMonth)] || 0);
  const mExp = Number(sum.monthlyExpense?.[String(state.selectedMonth)] || 0);
  const paid = paidHousesCountForMonth(sum, state.selectedMonth);
  const bal = computeYearlyBalance(sum);

  return [
    `*LAPORAN KAS BLOK D1 NO. 1-21*`,
    `Periode: ${monthFull} ${state.selectedYear}`,
    ``,
    `Saldo Kas Terkini: *${CurrencyFormat.formatRupiah(bal)}*`,
    `Saldo Awal ${state.selectedYear}: ${CurrencyFormat.formatRupiah(sum.openingBalance || 0)}`,
    `Pemasukan ${monthFull}: ${CurrencyFormat.formatRupiah(mInc)}`,
    `Pengeluaran ${monthFull}: ${CurrencyFormat.formatRupiah(mExp)}`,
    `Lunas Iuran ${monthFull}: ${paid} / 21 Rumah`,
    ``,
    `Bendahara: ${cfg.treasurerName || "Bendahara Blok D1"}`
  ].join("\n");
}

const APK_CACHE_KEY = "kas_blok_d1_apk_cache";

function readCachedApkInfo() {
  try {
    const raw = localStorage.getItem(APK_CACHE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (
      parsed &&
      typeof parsed.apkUrl === "string" &&
      GithubReleaseHelper.isDirectApkUrl(parsed.apkUrl)
    ) {
      return parsed;
    }
  } catch {
    // Ignore invalid storage cache
  }
  return null;
}

function writeCachedApkInfo(apkUrl, apkVersionLabel) {
  try {
    if (apkUrl && GithubReleaseHelper.isDirectApkUrl(apkUrl)) {
      localStorage.setItem(APK_CACHE_KEY, JSON.stringify({ apkUrl, apkVersionLabel }));
    }
  } catch {
    // Ignore storage quota error
  }
}

function resolveApkInfo() {
  const up = state.ledgerConfig?.appUpdate || {};
  const fallbackConfigUrl = GithubReleaseHelper.normalizeDirectUrl(DEFAULT_APK_DOWNLOAD_URL);
  const rawDirect = GithubReleaseHelper.normalizeDirectUrl(up.downloadUrl || "");
  const explicitDirect = GithubReleaseHelper.isDirectApkUrl(rawDirect)
    ? rawDirect
    : GithubReleaseHelper.isDirectApkUrl(fallbackConfigUrl)
      ? fallbackConfigUrl
      : "";

  const repo = GithubReleaseHelper.resolveEffectiveRepo(up, DEFAULT_GITHUB_REPO);
  const githubApk = state.githubRelease?.apkUrl || "";
  const apkVersionLabel =
    up.latestVersionName || state.githubRelease?.versionName || WEB_APP_VERSION;

  let apkUrl = explicitDirect || githubApk;
  if (!apkUrl && repo) {
    apkUrl = GithubReleaseHelper.buildLatestDownloadFallback(repo, apkVersionLabel);
  }
  if (!apkUrl && !state.ledgerConfig) {
    const cached = readCachedApkInfo();
    if (cached?.apkUrl) apkUrl = cached.apkUrl;
  }

  const releasePageUrl =
    state.githubRelease?.releasePageUrl ||
    (repo ? `https://github.com/${repo}/releases/latest` : "");

  return {
    apkUrl,
    releasePageUrl,
    apkVersionLabel,
    isDirectFile: GithubReleaseHelper.isDirectFileAssetUrl(apkUrl)
  };
}

async function openInstallModal() {
  await resolveGithubApkOnce();
  const { apkUrl, releasePageUrl, apkVersionLabel, isDirectFile } = resolveApkInfo();
  openModal(
    renderInstallAppModal({
      canPromptPwa: Boolean(state.deferredInstallPrompt),
      isStandalone: state.isStandalone,
      isIos: state.isIos,
      apkUrl,
      apkVersionLabel,
      releasePageUrl,
      isDirectFile
    })
  );
}

function findTxById(txId) {
  const activeList =
    state.periodScope === "ANNUAL" && Array.isArray(state.yearTransactions)
      ? state.yearTransactions
      : state.monthDoc?.transactions || [];
  return activeList.find((t) => t.txId === txId) || (state.monthDoc?.transactions || []).find((t) => t.txId === txId);
}

function isTreasurerSessionActive() {
  return (
    state.sessionRole?.kind === "bendahara" &&
    isUserAuthorizedTreasurer(state.ledgerConfig, state.user?.uid, state.user?.email)
  );
}

// Keyboard shortcuts (Escape closes modals/dropdowns)
document.addEventListener("keydown", (e) => {
  if (e.key === "Escape") {
    closeModal();
    if (state.profileMenuOpen || state.mobileDrawerOpen) {
      state.profileMenuOpen = false;
      state.mobileDrawerOpen = false;
      render();
    }
  }
});

// Delegated click handler
document.addEventListener("click", async (e) => {
  const target = e.target.closest("[data-action]");

  // Close profile dropdown on outside click
  if (state.profileMenuOpen && !e.target.closest(".profile-menu-wrap")) {
    state.profileMenuOpen = false;
    if (!target) {
      render();
      return;
    }
  }

  if (!target) return;
  const action = target.dataset.action;

  try {
    if (action === "backdrop-close" && e.target !== target) return;
    if (action === "close-modal" || action === "backdrop-close") {
      closeModal();
      return;
    }

    if (action === "toggle-sidebar") {
      state.sidebarCollapsed = !state.sidebarCollapsed;
      localStorage.setItem(SIDEBAR_KEY, state.sidebarCollapsed ? "1" : "0");
      render();
      return;
    }

    if (action === "open-mobile-drawer") {
      state.mobileDrawerOpen = true;
      render();
      return;
    }

    if (action === "close-mobile-drawer") {
      state.mobileDrawerOpen = false;
      render();
      return;
    }

    if (action === "toggle-profile-menu") {
      state.profileMenuOpen = !state.profileMenuOpen;
      render();
      return;
    }

    if (action === "goto-page") {
      state.activePage = target.dataset.page || "dashboard";
      state.mobileDrawerOpen = false;
      state.profileMenuOpen = false;
      render();
      window.scrollTo({ top: 0, behavior: "smooth" });
      return;
    }

    if (action === "open-notifications") {
      openModal(
        renderNotificationsModal({
          pendingAccessRequests: state.pendingAccessRequests || [],
          announcements: state.announcements || [],
          isBendahara: isTreasurerSessionActive()
        })
      );
      return;
    }

    if (action === "set-period-scope") {
      state.periodScope = target.dataset.scope === "ANNUAL" ? "ANNUAL" : "MONTHLY";
      state.txPage = 1;
      if (state.periodScope === "ANNUAL") {
        await refreshYearTransactionsIfNeeded();
      } else {
        render();
      }
      return;
    }

    if (action === "google-signin") {
      state.authBusy = true;
      state.authError = null;
      render();
      try {
        await WebAuthService.signInGoogle();
      } catch (err) {
        state.authError =
          err?.code === "auth/unauthorized-domain"
            ? `Domain web ini (${window.location.hostname}) belum didaftarkan di Firebase Console → Authentication → Settings → Authorized domains.`
            : err?.message || "Gagal login Google.";
      } finally {
        state.authBusy = false;
        render();
      }
      return;
    }

    if (action === "signout") {
      state.profileMenuOpen = false;
      closeModal();
      document.title = BASE_DOC_TITLE;
      clearSeenPendingIds();
      await WebAuthService.signOutGoogle();
      return;
    }

    if (action === "retry-bootstrap" && state.user) {
      await bootstrapUserSession(state.user);
      return;
    }

    if (action === "open-install-modal") {
      state.profileMenuOpen = false;
      state.mobileDrawerOpen = false;
      openInstallModal();
      return;
    }

    if (action === "trigger-pwa-install") {
      if (state.deferredInstallPrompt) {
        state.deferredInstallPrompt.prompt();
        const choice = await state.deferredInstallPrompt.userChoice;
        if (choice?.outcome === "accepted") {
          state.deferredInstallPrompt = null;
          closeModal();
          showToast("Aplikasi sedang dipasang ke perangkat Anda!");
        }
      } else {
        showToast(
          state.isIos
            ? "Di Safari: ketuk tombol Bagikan lalu pilih 'Tambah ke Layar Utama'."
            : "Buka menu browser (⋮) lalu pilih 'Tambahkan ke Layar Utama / Instal Aplikasi'."
        );
      }
      return;
    }

    if (action === "open-privacy") {
      openModal(renderPrivacyPolicyModal());
      return;
    }

    if (action === "pick-req-house") {
      state.reqHouseId = target.dataset.house;
      render();
      return;
    }

    if (action === "edit-access-req") {
      state.editingAccessRequest = true;
      render();
      return;
    }

    if (action === "confirm-cancel-access") {
      openModal(
        renderConfirmModal({
          title: "Batalkan Pengajuan Akses?",
          message: "Permintaan akses rumah Anda yang sedang menunggu peninjauan akan dihapus.",
          confirmLabel: "Ya, Batalkan",
          confirmAction: "cancel-access-confirmed"
        })
      );
      return;
    }

    if (action === "cancel-access-confirmed") {
      await TreasuryRepo.cancelMyAccessRequest();
      state.editingAccessRequest = false;
      closeModal();
      showToast("Permintaan akses dibatalkan.");
      return;
    }

    if (action === "refresh-access" && state.user) {
      await bootstrapUserSession(state.user);
      return;
    }

    if (action === "login-tab") {
      state.loginTab = target.dataset.tab;
      state.pinError = null;
      render();
      return;
    }

    if (action === "toggle-reset-pin") {
      state.showResetPin = !state.showResetPin;
      render();
      return;
    }

    if (action === "enter-warga") {
      const houseId = target.dataset.house;
      const residentName = target.dataset.name;
      state.sessionRole = { kind: "warga", houseId, residentName };
      state.activePage = "dashboard";
      await TreasuryRepo.saveUserSessionProfile("warga", houseId);
      render();
      return;
    }

    if (action === "switch-role") {
      state.profileMenuOpen = false;
      state.sessionRole = null;
      render();
      return;
    }

    if (action === "set-theme") {
      state.themeMode = target.dataset.theme;
      localStorage.setItem(THEME_KEY, state.themeMode);
      applyTheme();
      render();
      return;
    }

    if (action === "toggle-balance-eye") {
      state.balanceHidden = !state.balanceHidden;
      render();
      return;
    }

    if (action === "donut-mode") {
      state.donutMode = target.dataset.mode;
      render();
      return;
    }

    if (action === "dues-view") {
      state.duesViewMode = target.dataset.mode;
      render();
      return;
    }

    if (action === "dues-filter") {
      state.duesFilter = target.dataset.filter;
      render();
      return;
    }

    if (action === "tx-sort") {
      const col = target.dataset.col;
      if (state.txSortBy === col) {
        state.txSortDir = state.txSortDir === "asc" ? "desc" : "asc";
      } else {
        state.txSortBy = col;
        state.txSortDir = col === "amount" || col === "date" ? "desc" : "asc";
      }
      state.txPage = 1;
      render();
      return;
    }

    if (action === "tx-page") {
      state.txPage = Math.max(1, Number(target.dataset.page || 1));
      render();
      return;
    }

    if (action === "res-sort") {
      const col = target.dataset.col;
      if (state.resSortBy === col) {
        state.resSortDir = state.resSortDir === "asc" ? "desc" : "asc";
      } else {
        state.resSortBy = col;
        state.resSortDir = col === "paidMonths" ? "desc" : "asc";
      }
      state.resPage = 1;
      render();
      return;
    }

    if (action === "res-page") {
      state.resPage = Math.max(1, Number(target.dataset.page || 1));
      render();
      return;
    }

    if (action === "export-tx-csv") {
      const baseTxs =
        state.periodScope === "ANNUAL" && Array.isArray(state.yearTransactions)
          ? state.yearTransactions
          : state.monthDoc?.transactions || [];
      const filtered = getFilteredSortedTransactions(baseTxs, {
        filterType: state.txFilterType,
        filterCategory: state.txFilterCategory,
        search: state.txSearch,
        sortBy: state.txSortBy,
        sortDir: state.txSortDir
      });
      const label =
        state.periodScope === "ANNUAL"
          ? `${state.selectedYear}`
          : `${state.selectedYear}-${String(state.selectedMonth).padStart(2, "0")}`;
      exportTransactionsCsv(filtered, `kas-blok-d1-${label}.csv`);
      showToast(`Diekspor ${filtered.length} transaksi ke CSV.`);
      return;
    }

    if (action === "select-month") {
      state.selectedMonth = Number(target.dataset.month);
      subscribePeriodListeners();
      render();
      return;
    }

    if (action === "step-month") {
      const delta = Number(target.dataset.delta || 0);
      let m = state.selectedMonth + delta;
      let y = state.selectedYear;
      if (m < 1) {
        m = 12;
        y = Math.max(2024, y - 1);
      } else if (m > 12) {
        m = 1;
        y = Math.min(2030, y + 1);
      }
      const yearChanged = y !== state.selectedYear;
      state.selectedYear = y;
      state.selectedMonth = m;
      if (yearChanged) state.yearTransactions = null;
      subscribePeriodListeners();
      render();
      return;
    }

    if (action === "open-period-picker") {
      openModal(renderPeriodPickerModal(state.selectedYear, state.selectedMonth));
      return;
    }

    if (action === "modal-pick-year") {
      const nextY = Number(target.dataset.year);
      if (nextY !== state.selectedYear) state.yearTransactions = null;
      state.selectedYear = nextY;
      subscribePeriodListeners();
      openModal(renderPeriodPickerModal(state.selectedYear, state.selectedMonth));
      render();
      return;
    }

    if (action === "modal-pick-month") {
      state.selectedMonth = Number(target.dataset.month);
      subscribePeriodListeners();
      closeModal();
      render();
      return;
    }

    if (action === "share-text-report") {
      const text = buildTextReport();
      if (navigator.share) {
        await navigator.share({ title: "Laporan Kas Blok D1", text });
      } else {
        window.open(`https://wa.me/?text=${encodeURIComponent(text)}`, "_blank", "noopener");
      }
      return;
    }

    if (action === "share-unpaid-wa") {
      const unpaid = BlokD1Directory.orderedResidents(state.ledgerConfig)
        .filter(([id]) => !(state.yearSummary?.duesMonths?.[id] || []).includes(state.selectedMonth))
        .map(([id, name]) => `- ${id}: ${name}`);
      const monthFull = BlokD1Directory.monthNamesFull[state.selectedMonth - 1];
      const msg =
        unpaid.length === 0
          ? `Alhamdulillah iuran Kas Blok D1 bulan ${monthFull} ${state.selectedYear} sudah LUNAS semua (21/21 rumah)!`
          : `Pengingat Iuran Kas Blok D1 (${monthFull} ${state.selectedYear}):\n\nBelum tercatat lunas (${unpaid.length} rumah):\n${unpaid.join("\n")}`;
      window.open(`https://wa.me/?text=${encodeURIComponent(msg)}`, "_blank", "noopener");
      return;
    }

    if (action === "confirm-wa") {
      const monthFull = BlokD1Directory.monthNamesFull[state.selectedMonth - 1];
      const fee = Number(state.ledgerConfig?.monthlyFee || BlokD1Directory.MONTHLY_FEE_IDR);
      const h = state.sessionRole?.houseId || "Warga Blok D1";
      const n = state.sessionRole?.residentName || "";
      const msg = `Assalamualaikum Bendahara, saya ${n} (${h}) konfirmasi sudah transfer iuran kas bulan ${monthFull} ${state.selectedYear} sebesar ${CurrencyFormat.formatRupiah(fee)}.`;
      window.open(`https://wa.me/?text=${encodeURIComponent(msg)}`, "_blank", "noopener");
      return;
    }

    if (action === "print-pdf-report") {
      window.print();
      return;
    }

    if (action === "copy-text") {
      await navigator.clipboard.writeText(target.dataset.text || "");
      showToast("Disalin ke clipboard!");
      return;
    }

    if (action === "open-qris") {
      openModal(
        renderQrisModal({
          paymentInfo: state.ledgerConfig?.paymentInfo || {},
          qrisBase64: state.qrisBase64,
          monthlyFee: Number(state.ledgerConfig?.monthlyFee || 10000),
          isBendahara: isTreasurerSessionActive()
        })
      );
      return;
    }

    if (action === "open-edit-payment") {
      if (!isTreasurerSessionActive()) return;
      openModal(
        renderEditPaymentModal(state.ledgerConfig?.paymentInfo || {}, Boolean(state.qrisBase64))
      );
      return;
    }

    if (action === "open-add-tx") {
      if (!isTreasurerSessionActive()) return;
      openModal(
        renderTransactionFormModal({
          existingTx: null,
          selectedMonth: state.selectedMonth,
          selectedYear: state.selectedYear
        })
      );
      return;
    }

    if (action === "edit-tx") {
      if (!isTreasurerSessionActive()) return;
      const tx = findTxById(target.dataset.txid);
      if (!tx) return;
      openModal(
        renderTransactionFormModal({
          existingTx: tx,
          selectedMonth: tx._month || state.selectedMonth,
          selectedYear: state.selectedYear
        })
      );
      return;
    }

    if (action === "tx-pick-type") {
      const nextType = target.dataset.type;
      document.getElementById("txTypeInput").value = nextType;
      document.querySelectorAll('[data-action="tx-pick-type"]').forEach((b) =>
        b.classList.toggle("is-active", b.dataset.type === nextType)
      );
      const cats =
        nextType === "OTHER_INCOME"
          ? BlokD1Directory.otherIncomeCategories
          : BlokD1Directory.expenseCategories;
      document.getElementById("txCatInput").value = cats[0];
      document.getElementById("txCatRow").innerHTML = cats
        .map(
          (c, i) =>
            `<button type="button" class="chip ${i === 0 ? "is-active" : ""}" data-action="tx-pick-cat" data-cat="${escapeHtml(c)}">${escapeHtml(c)}</button>`
        )
        .join("");
      return;
    }

    if (action === "tx-pick-cat") {
      const c = target.dataset.cat;
      document.getElementById("txCatInput").value = c;
      document.querySelectorAll('[data-action="tx-pick-cat"]').forEach((b) =>
        b.classList.toggle("is-active", b.dataset.cat === c)
      );
      return;
    }

    if (action === "view-receipt") {
      const b64 = await TreasuryRepo.fetchReceiptImage(target.dataset.txid);
      if (b64) {
        openModal(`
          <div class="modal-card">
            <div class="modal-head"><h3>Foto Bukti / Struk</h3><button type="button" class="icon-btn-sm" data-action="close-modal">${icon("x", "", 16)}</button></div>
            <div class="qris-preview-box"><img src="data:image/jpeg;base64,${b64}" alt="Struk" /></div>
          </div>
        `);
      } else {
        showToast("Foto struk tidak ditemukan.", true);
      }
      return;
    }

    if (action === "click-tx") {
      const tx = findTxById(target.dataset.txid);
      if (!tx) return;
      if (tx.hasReceipt && (!isTreasurerSessionActive() || tx.type === "DUES")) {
        const b64 = await TreasuryRepo.fetchReceiptImage(tx.txId);
        if (b64) {
          openModal(`
            <div class="modal-card">
              <div class="modal-head"><h3>Foto Bukti / Struk</h3><button type="button" class="icon-btn-sm" data-action="close-modal">${icon("x", "", 16)}</button></div>
              <div class="qris-preview-box"><img src="data:image/jpeg;base64,${b64}" alt="Struk" /></div>
            </div>
          `);
          return;
        }
      }
      if (isTreasurerSessionActive() && tx.type !== "DUES") {
        openModal(
          renderTransactionFormModal({
            existingTx: tx,
            selectedMonth: tx._month || state.selectedMonth,
            selectedYear: state.selectedYear
          })
        );
      } else if (tx.type === "DUES" && tx.houseId) {
        openModal(
          renderHouseDetailModal({
            houseId: tx.houseId,
            ledgerConfig: state.ledgerConfig,
            yearSummary: state.yearSummary,
            tenantHistory: state.tenantHistory,
            selectedYear: state.selectedYear,
            selectedMonth: state.selectedMonth,
            isBendahara: isTreasurerSessionActive(),
            currentUserId: state.user?.uid,
            myHouseRegistration: state.myHouseRegistration,
            allRegistrations: state.allRegistrations
          })
        );
      }
      return;
    }

    if (action === "confirm-delete-tx") {
      if (!isTreasurerSessionActive()) return;
      const txId = target.dataset.txid;
      const txMonth = target.dataset.month || state.selectedMonth;
      openModal(
        renderConfirmModal({
          title: "Hapus Transaksi Kas?",
          message: "Transaksi yang dihapus akan mengurangi/mengembalikan saldo kas tahunan secara otomatis.",
          confirmLabel: "Ya, Hapus Transaksi",
          confirmAction: "delete-tx-confirmed",
          dataAttrs: `data-txid="${escapeHtml(txId)}" data-month="${escapeHtml(txMonth)}"`
        })
      );
      return;
    }

    if (action === "delete-tx-confirmed") {
      if (!isTreasurerSessionActive()) return;
      const txId = target.dataset.txid;
      const txMonth = Number(target.dataset.month || state.selectedMonth);
      await TreasuryRepo.updateOrDeleteCashTransaction({
        year: state.selectedYear,
        month: txMonth,
        txId,
        updatedTx: null
      });
      closeModal();
      showToast("Transaksi kas berhasil dihapus.");
      await refreshYearTransactionsIfNeeded();
      return;
    }

    if (action === "quick-toggle-dues" || action === "toggle-dues-single" || action === "matrix-toggle") {
      e.stopPropagation();
      if (!isTreasurerSessionActive()) return;
      const houseId = target.dataset.house;
      const markPaid = target.dataset.mark === "1";
      const targetMonth = Number(target.dataset.month || state.selectedMonth);
      const name =
        target.dataset.name ||
        state.ledgerConfig?.residents?.[houseId] ||
        BlokD1Directory.defaultResidentMap[houseId] ||
        houseId;
      await TreasuryRepo.toggleHouseDues(
        state.selectedYear,
        targetMonth,
        houseId,
        name,
        markPaid,
        Number(state.ledgerConfig?.monthlyFee || 10000)
      );
      showToast(`${houseId} ditandai ${markPaid ? "Sudah Bayar" : "Belum Bayar"}.`);
      await refreshYearTransactionsIfNeeded();
      if (action === "toggle-dues-single") {
        openModal(
          renderHouseDetailModal({
            houseId,
            ledgerConfig: state.ledgerConfig,
            yearSummary: state.yearSummary,
            tenantHistory: state.tenantHistory,
            selectedYear: state.selectedYear,
            selectedMonth: state.selectedMonth,
            isBendahara: true,
            currentUserId: state.user?.uid,
            myHouseRegistration: state.myHouseRegistration,
            allRegistrations: state.allRegistrations
          })
        );
      }
      return;
    }

    if (action === "open-house") {
      const houseId = target.dataset.house;
      openModal(
        renderHouseDetailModal({
          houseId,
          ledgerConfig: state.ledgerConfig,
          yearSummary: state.yearSummary,
          tenantHistory: state.tenantHistory,
          selectedYear: state.selectedYear,
          selectedMonth: state.selectedMonth,
          isBendahara: isTreasurerSessionActive(),
          currentUserId: state.user?.uid,
          myHouseRegistration: state.myHouseRegistration,
          allRegistrations: state.allRegistrations
        })
      );
      return;
    }

    if (action === "confirm-delete-tenant") {
      if (!isTreasurerSessionActive()) return;
      const id = target.dataset.id;
      openModal(
        renderConfirmModal({
          title: "Hapus Arsip Penghuni?",
          message: "Catatan riwayat penghuni lama ini akan dihapus permanen.",
          confirmLabel: "Ya, Hapus Arsip",
          confirmAction: "delete-tenant-confirmed",
          dataAttrs: `data-id="${escapeHtml(id)}"`
        })
      );
      return;
    }

    if (action === "delete-tenant-confirmed") {
      if (!isTreasurerSessionActive()) return;
      await TreasuryRepo.deleteTenantHistoryRecord(target.dataset.id);
      closeModal();
      showToast("Riwayat penghuni dihapus.");
      return;
    }

    if (action === "open-approvals") {
      if (!isTreasurerSessionActive()) return;
      openModal(renderAccessApprovalModal(state.pendingAccessRequests));
      return;
    }

    if (action === "approve-req") {
      if (!isTreasurerSessionActive()) return;
      const uid = target.dataset.uid;
      const req = state.pendingAccessRequests.find((r) => (r.userId || r.id) === uid);
      if (!req) return;
      const targetHouse = document.getElementById(`approveHouse_${uid}`)?.value || req.requestedHouseId;
      const useName = Boolean(document.getElementById(`useReqName_${uid}`)?.checked);
      await TreasuryRepo.approveAccessRequest(req, targetHouse, useName);
      showToast(`Akses ${req.requesterName} disetujui untuk ${targetHouse}.`);
      closeModal();
      return;
    }

    if (action === "reject-req") {
      if (!isTreasurerSessionActive()) return;
      const uid = target.dataset.uid;
      const req = state.pendingAccessRequests.find((r) => (r.userId || r.id) === uid);
      if (!req) return;
      await TreasuryRepo.rejectAccessRequest(req, "Ditolak oleh Bendahara.");
      showToast(`Permintaan ${req.requesterName} ditolak.`);
      closeModal();
      return;
    }

    if (action === "new-ann") {
      if (!isTreasurerSessionActive()) return;
      openModal(renderAnnouncementModal(null));
      return;
    }

    if (action === "edit-ann") {
      if (!isTreasurerSessionActive()) return;
      const ann = state.announcements.find((a) => (a.id || a.docId) === target.dataset.id);
      if (ann) openModal(renderAnnouncementModal(ann));
      return;
    }

    if (action === "confirm-del-ann") {
      if (!isTreasurerSessionActive()) return;
      const id = target.dataset.id;
      openModal(
        renderConfirmModal({
          title: "Hapus Pengumuman?",
          message: "Pengumuman ini akan dihapus dari papan informasi semua warga.",
          confirmLabel: "Ya, Hapus",
          confirmAction: "del-ann-confirmed",
          dataAttrs: `data-id="${escapeHtml(id)}"`
        })
      );
      return;
    }

    if (action === "del-ann-confirmed") {
      if (!isTreasurerSessionActive()) return;
      await TreasuryRepo.deleteAnnouncement(target.dataset.id);
      closeModal();
      showToast("Pengumuman dihapus.");
      return;
    }

    if (action === "sync-directory") {
      if (!isTreasurerSessionActive()) return;
      const plan = await TreasuryRepo.syncDefaultDirectoryToCloud();
      showToast(
        plan.changedHousesCount === 0
          ? "Seluruh 21 kontak warga sudah sinkron."
          : `${plan.changedHousesCount} data rumah berhasil disinkronkan.`
      );
      return;
    }

    if (action === "open-simple-modal") {
      if (!isTreasurerSessionActive()) return;
      openModal(renderSimpleTreasurerModals(target.dataset.modal, state));
      return;
    }

    if (action === "request-browser-notif") {
      if (typeof Notification === "undefined") {
        showToast("Browser ini tidak mendukung notifikasi desktop.", true);
        return;
      }
      const perm = await Notification.requestPermission();
      if (perm === "granted") {
        showToast("Notifikasi browser berhasil diaktifkan!");
      } else {
        showToast("Izin notifikasi belum diberikan di browser.", true);
      }
      if (isTreasurerSessionActive()) {
        openModal(renderSimpleTreasurerModals("ntfy-settings", state));
      }
      render();
      return;
    }

    if (action === "gen-ntfy-topic") {
      const inp = document.getElementById("ntfyTopicInput");
      if (inp) inp.value = NtfyHelper.generateDefaultTopic();
      return;
    }

    if (action === "copy-ntfy-topic") {
      const inp = document.getElementById("ntfyTopicInput");
      const val = NtfyHelper.normalizeTopic(inp?.value || "");
      if (!val) {
        showToast("Nama topik masih kosong.", true);
        return;
      }
      await navigator.clipboard.writeText(val);
      showToast("Nama topik ntfy disalin!");
      return;
    }

    if (action === "open-ntfy-link") {
      const inp = document.getElementById("ntfyTopicInput");
      const val = NtfyHelper.normalizeTopic(inp?.value || "");
      if (!NtfyHelper.isValidTopic(val)) {
        showToast("Isi nama topik valid (8-64 karakter) terlebih dahulu.", true);
        return;
      }
      window.open(`https://ntfy.sh/${val}`, "_blank", "noopener");
      return;
    }

    if (action === "test-ntfy") {
      if (!isTreasurerSessionActive()) return;
      const inp = document.getElementById("ntfyTopicInput");
      const val = inp?.value || "";
      await TreasuryRepo.sendNtfyTest(val);
      showToast("Notifikasi uji coba terkirim ke ntfy!");
      return;
    }

    if (action === "reg-dir-filter") {
      state.regDirFilter = target.dataset.filter || "ALL";
      render();
      return;
    }

    if (action === "open-add-reg") {
      if (!isTreasurerSessionActive()) return;
      openModal(renderHouseRegistrationFormModal({ existing: null }));
      return;
    }

    if (action === "edit-reg") {
      if (!isTreasurerSessionActive()) return;
      const regId = target.dataset.regid;
      const combined = combineHouseRegistrations(state.ledgerConfig, state.allRegistrations);
      const reg = combined.find((r) => (r.docId || r.id) === regId);
      if (reg) openModal(renderHouseRegistrationFormModal({ existing: reg }));
      return;
    }

    if (action === "toggle-reg-status") {
      if (!isTreasurerSessionActive()) return;
      const regId = target.dataset.regid;
      const combined = combineHouseRegistrations(state.ledgerConfig, state.allRegistrations);
      const reg = combined.find((r) => (r.docId || r.id) === regId);
      if (!reg) return;
      const nextStatus = reg.status === "blocked" ? "active" : "blocked";
      await TreasuryRepo.saveHouseRegistrationByTreasurer({
        docId: reg.docId || reg.id,
        userId: reg.userId,
        email: reg.email,
        houseId: reg.houseId,
        residentName: reg.residentName,
        status: nextStatus,
        note: reg.note || ""
      });
      showToast(
        nextStatus === "blocked"
          ? `Akun ${reg.email} diblokir.`
          : `Akun ${reg.email} diaktifkan kembali.`
      );
      return;
    }

    if (action === "confirm-del-reg") {
      if (!isTreasurerSessionActive()) return;
      const regId = target.dataset.regid;
      const combined = combineHouseRegistrations(state.ledgerConfig, state.allRegistrations);
      const reg = combined.find((r) => (r.docId || r.id) === regId);
      if (!reg) return;
      openModal(
        renderConfirmModal({
          title: "Hapus Akun Warga Terdaftar?",
          message: `Hapus ${reg.email} (${reg.houseId}) dari daftar? Warga terkait harus memilih nomor rumah lagi bila masuk ulang.`,
          confirmLabel: "Ya, Hapus",
          confirmAction: "del-reg-confirmed",
          dataAttrs: `data-regid="${escapeHtml(regId)}"`
        })
      );
      return;
    }

    if (action === "del-reg-confirmed") {
      if (!isTreasurerSessionActive()) return;
      const regId = target.dataset.regid;
      const combined = combineHouseRegistrations(state.ledgerConfig, state.allRegistrations);
      const reg = combined.find((r) => (r.docId || r.id) === regId);
      if (reg) {
        await TreasuryRepo.deleteHouseRegistrationByTreasurer(reg);
      }
      closeModal();
      showToast("Data akun terdaftar berhasil dihapus.");
      return;
    }

    if (action === "fetch-prev-balance") {
      if (!isTreasurerSessionActive()) return;
      const prev = await TreasuryRepo.fetchPreviousYearEndingBalance(state.selectedYear);
      if (prev === null) {
        showToast(`Data tahun ${state.selectedYear - 1} belum tersedia.`, true);
      } else {
        document.getElementById("openingBalanceInput").value = prev;
        showToast(`Diambil saldo akhir ${state.selectedYear - 1}: ${CurrencyFormat.formatRupiah(prev)}`);
      }
    }
  } catch (err) {
    showToast(err?.message || "Terjadi kesalahan.", true);
  }
});

// Live search inputs preserving cursor position
document.addEventListener("input", (e) => {
  const id = e.target.id;
  if (
    id === "duesSearchInput" ||
    id === "txSearchInput" ||
    id === "loginSearchInput" ||
    id === "resSearchInput" ||
    id === "regDirSearchInput"
  ) {
    const pos = e.target.selectionStart;
    if (id === "duesSearchInput") state.duesSearch = e.target.value;
    else if (id === "txSearchInput") {
      state.txSearch = e.target.value;
      state.txPage = 1;
    } else if (id === "resSearchInput") {
      state.resSearch = e.target.value;
      state.resPage = 1;
    } else if (id === "regDirSearchInput") {
      state.regDirSearch = e.target.value;
    } else if (id === "loginSearchInput") {
      state.loginSearch = e.target.value;
    }
    render();
    const next = document.getElementById(id);
    if (next) {
      next.focus();
      try {
        next.setSelectionRange(pos, pos);
      } catch {
        // Ignore non-selectable types
      }
    }
  }
});

// Select dropdown filters for tables
document.addEventListener("change", (e) => {
  const id = e.target.id;
  if (id === "txTypeSelect") {
    state.txFilterType = e.target.value;
    state.txPage = 1;
    render();
  } else if (id === "txCategorySelect") {
    state.txFilterCategory = e.target.value;
    state.txPage = 1;
    render();
  } else if (id === "txPageSizeSelect") {
    state.txPageSize = Number(e.target.value || 10);
    state.txPage = 1;
    render();
  } else if (id === "resAccountSelect") {
    state.resFilterAccount = e.target.value;
    state.resPage = 1;
    render();
  } else if (id === "resPageSizeSelect") {
    state.resPageSize = Number(e.target.value || 10);
    state.resPage = 1;
    render();
  }
});

// Form submissions
document.addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = e.target;
  const fd = new FormData(form);

  try {
    if (form.id === "accessRequestForm") {
      state.mutating = true;
      render();
      try {
        await TreasuryRepo.registerMyHouse(state.reqHouseId, fd.get("residentName"));
        showToast("Rumah berhasil disimpan! Membuka kas Blok D1...");
        await bootstrapUserSession(state.user);
      } finally {
        state.mutating = false;
        render();
      }
      return;
    }

    if (form.id === "houseRegForm") {
      if (!isTreasurerSessionActive()) return;
      await TreasuryRepo.saveHouseRegistrationByTreasurer({
        docId: fd.get("docId"),
        userId: fd.get("userId"),
        email: fd.get("email"),
        houseId: fd.get("houseId"),
        residentName: fd.get("residentName"),
        status: fd.get("status"),
        note: fd.get("note")
      });
      closeModal();
      showToast("Data email & rumah warga berhasil disimpan.");
      return;
    }

    if (form.id === "treasurerPinForm") {
      const pin = String(fd.get("pin") || "").trim();
      const cfg = state.ledgerConfig || {};
      if (cfg.pinConfigured && cfg.pinHash) {
        const ok = await PinSecurity.verifyPin(pin, cfg.pinSalt, cfg.pinHash);
        if (!ok) {
          state.pinError = "PIN Bendahara salah.";
          render();
          return;
        }
      } else {
        const confirm = String(fd.get("confirmPin") || "").trim();
        if (pin !== confirm) {
          state.pinError = "Konfirmasi PIN tidak cocok.";
          render();
          return;
        }
        await TreasuryRepo.setupOrUpdateTreasurerPin(pin);
      }
      state.pinError = null;
      state.sessionRole = { kind: "bendahara" };
      state.activePage = "dashboard";
      await TreasuryRepo.saveUserSessionProfile("bendahara", "");
      render();
      return;
    }

    if (form.id === "resetPinForm") {
      const newPin = String(fd.get("newPin") || "").trim();
      await TreasuryRepo.setupOrUpdateTreasurerPin(newPin);
      state.showResetPin = false;
      state.sessionRole = { kind: "bendahara" };
      state.activePage = "dashboard";
      await TreasuryRepo.saveUserSessionProfile("bendahara", "");
      showToast("PIN baru disimpan.");
      render();
      return;
    }

    if (form.id === "txForm") {
      if (!isTreasurerSessionActive()) throw new Error("Hanya Bendahara yang dapat mencatat kas.");
      const txId = String(fd.get("txId") || "");
      const txMonth = Number(fd.get("txMonth") || state.selectedMonth);
      const type = String(fd.get("type") || "EXPENSE");
      const category = String(fd.get("category") || "Operasional");
      const amount = Number(fd.get("amount") || 0);
      const note = String(fd.get("note") || "");
      const file = fd.get("receiptFile");
      const removeReceipt = fd.get("removeReceipt") === "on";
      let receiptBase64 = null;
      if (file && file.size > 0) {
        receiptBase64 = await ImageCompression.compressImageFileToBase64(file);
      }
      if (!txId) {
        await TreasuryRepo.addCashTransaction({
          year: state.selectedYear,
          month: state.selectedMonth,
          type,
          category,
          amount,
          note,
          dateMillis: Date.now(),
          receiptBase64
        });
        showToast("Transaksi kas berhasil dicatat!");
      } else {
        const old = findTxById(txId);
        await TreasuryRepo.updateOrDeleteCashTransaction({
          year: state.selectedYear,
          month: txMonth,
          txId,
          updatedTx: { ...old, category, amount, note },
          newReceiptBase64: receiptBase64,
          removeReceipt
        });
        showToast("Perubahan transaksi disimpan.");
      }
      closeModal();
      await refreshYearTransactionsIfNeeded();
      return;
    }

    if (form.id === "multiMonthPayForm") {
      if (!isTreasurerSessionActive()) return;
      const houseId = String(fd.get("houseId"));
      const months = fd.getAll("payMonths").map((m) => Number(m));
      const name = state.ledgerConfig?.residents?.[houseId] || houseId;
      await TreasuryRepo.payMultipleMonthsDues(
        state.selectedYear,
        months,
        houseId,
        name,
        Number(state.ledgerConfig?.monthlyFee || 10000)
      );
      showToast("Pembayaran multi-bulan berhasil dicatat!");
      closeModal();
      await refreshYearTransactionsIfNeeded();
      return;
    }

    if (form.id === "editResidentForm") {
      if (!isTreasurerSessionActive()) return;
      const houseId = String(fd.get("houseId"));
      await TreasuryRepo.updateResidentContact(
        houseId,
        fd.get("name"),
        fd.get("phone"),
        fd.get("resetLock") === "on"
      );
      showToast(`Data warga ${houseId} diperbarui.`);
      closeModal();
      return;
    }

    if (form.id === "switchTenantForm") {
      if (!isTreasurerSessionActive()) return;
      const houseId = String(fd.get("houseId"));
      await TreasuryRepo.switchHouseTenant({
        houseId,
        newName: fd.get("newName"),
        newPhone: fd.get("newPhone"),
        oldPeriodLabel: fd.get("oldPeriodLabel"),
        oldNote: fd.get("oldNote"),
        resetOwnerLock: fd.get("resetLock") === "on"
      });
      showToast(`Pengontrak ${houseId} berhasil diganti & data lama diarsipkan.`);
      closeModal();
      return;
    }

    if (form.id === "selfPhoneForm") {
      const houseId = String(fd.get("houseId"));
      await TreasuryRepo.updateSelfHousePhone(houseId, fd.get("phone"));
      showToast("Nomor WhatsApp Anda diperbarui.");
      closeModal();
      return;
    }

    if (form.id === "paymentInfoForm") {
      if (!isTreasurerSessionActive()) return;
      const file = fd.get("qrisFile");
      let qrisB64 = null;
      if (file && file.size > 0) {
        qrisB64 = await ImageCompression.compressImageFileToBase64(file);
      }
      await TreasuryRepo.updatePaymentInfo(
        {
          bankName: fd.get("bankName"),
          accountNumber: fd.get("accountNumber"),
          accountHolder: fd.get("accountHolder"),
          ewalletNote: fd.get("ewalletNote"),
          hasQris: Boolean(state.qrisBase64)
        },
        qrisB64,
        fd.get("removeQris") === "on"
      );
      showToast("Info rekening & QRIS berhasil disimpan.");
      closeModal();
      return;
    }

    if (form.id === "announcementForm") {
      if (!isTreasurerSessionActive()) return;
      await TreasuryRepo.saveAnnouncement({
        id: String(fd.get("id") || "") || null,
        title: fd.get("title"),
        body: fd.get("body"),
        category: fd.get("category"),
        pinned: fd.get("pinned") === "on",
        authorName: state.ledgerConfig?.treasurerName || "Bendahara"
      });
      showToast("Pengumuman berhasil diterbitkan.");
      closeModal();
      return;
    }

    if (form.id === "openingBalanceForm") {
      if (!isTreasurerSessionActive()) return;
      await TreasuryRepo.updateOpeningBalance(state.selectedYear, Number(fd.get("amount")));
      showToast("Saldo awal tahun diperbarui.");
      closeModal();
      return;
    }

    if (form.id === "monthlyFeeForm") {
      if (!isTreasurerSessionActive()) return;
      await TreasuryRepo.updateMonthlyFee(Number(fd.get("fee")));
      showToast("Nominal iuran bulanan diperbarui.");
      closeModal();
      return;
    }

    if (form.id === "changePinForm") {
      if (!isTreasurerSessionActive()) return;
      const cfg = state.ledgerConfig || {};
      const ok = await PinSecurity.verifyPin(String(fd.get("oldPin")), cfg.pinSalt, cfg.pinHash);
      if (!ok) {
        showToast("PIN lama tidak sesuai.", true);
        return;
      }
      await TreasuryRepo.setupOrUpdateTreasurerPin(String(fd.get("newPin")));
      showToast("PIN Bendahara berhasil diubah.");
      closeModal();
      return;
    }

    if (form.id === "treasurerMgmtForm") {
      if (!isTreasurerSessionActive()) return;
      const emails = String(fd.get("backupEmails") || "")
        .split(/[\n,]+/)
        .map((s) => s.trim())
        .filter(Boolean);
      await TreasuryRepo.updateTreasurerManagement(
        fd.get("treasurerName"),
        emails,
        fd.get("claimPrimary") === "on"
      );
      showToast("Pengaturan Bendahara disimpan.");
      closeModal();
      return;
    }

    if (form.id === "appUpdateForm") {
      if (!isTreasurerSessionActive()) return;
      await TreasuryRepo.updateAppUpdateInfo({
        latestVersionName: fd.get("latestVersionName"),
        latestVersionCode: fd.get("latestVersionCode"),
        githubRepo: fd.get("githubRepo"),
        downloadUrl: fd.get("downloadUrl"),
        releaseNotes: fd.get("releaseNotes")
      });
      state.githubRelease = null;
      state.githubReleaseRepo = "";
      await resolveGithubApkOnce(true);
      showToast("Pengaturan link APK & rilis disimpan.");
      closeModal();
      render();
      return;
    }

    if (form.id === "ntfySettingsForm") {
      if (!isTreasurerSessionActive()) return;
      const ntfyEnabled = fd.get("ntfyEnabled") === "on";
      const ntfyTopic = String(fd.get("ntfyTopic") || "");
      await TreasuryRepo.updateNotificationSettings(ntfyEnabled, ntfyTopic);
      showToast(
        ntfyEnabled
          ? "Notifikasi instan ntfy aktif & tersimpan."
          : "Pengaturan notifikasi persetujuan disimpan."
      );
      closeModal();
      render();
    }
  } catch (err) {
    showToast(err?.message || "Gagal memproses permintaan.", true);
  }
});

// PWA install lifecycle
window.addEventListener("beforeinstallprompt", (ev) => {
  ev.preventDefault();
  state.deferredInstallPrompt = ev;
  render();
});

window.addEventListener("appinstalled", () => {
  state.deferredInstallPrompt = null;
  state.isStandalone = true;
  render();
  showToast("Kas Blok D1 berhasil dipasang di perangkat Anda!");
});

if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("./sw.js").catch(() => {});
}

applyTheme();
resolveGithubApkOnce();
window.matchMedia("(prefers-color-scheme: dark)").addEventListener("change", applyTheme);

WebAuthService.checkRedirect();
WebAuthService.observeAuth((user) => {
  state.user = user || null;
  if (user) {
    stopPublicSummaryListener();
    bootstrapUserSession(user);
  } else {
    clearAllUnsubs();
    document.title = BASE_DOC_TITLE;
    clearSeenPendingIds();
    state.pendingAccessRequests = [];
    state.myHouseRegistration = null;
    state.blockedRegistration = null;
    state.allRegistrations = [];
    state.notificationSettings = { ntfyEnabled: false, ntfyTopic: "", updatedBy: "" };
    state.sessionRole = null;
    state.ledgerConfig = null;
    state.yearTransactions = null;
    startPublicSummaryListener();
    render();
  }
});
