import { DEFAULT_GITHUB_REPO, WEB_APP_VERSION } from "../firebase-config.js";
import {
  BlokD1Directory,
  CurrencyFormat,
  escapeHtml,
  GithubReleaseHelper,
  ImageCompression,
  PinSecurity
} from "./directory.js";
import {
  computeYearlyBalance,
  isUserAuthorizedTreasurer,
  paidHousesCountForMonth,
  TreasuryRepo,
  WebAuthService
} from "./repository.js";
import {
  renderAccessApprovalModal,
  renderAnnouncementModal,
  renderEditPaymentModal,
  renderHouseDetailModal,
  renderInstallAppModal,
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

const state = {
  user: undefined, // undefined = checking auth, null = logged out, object = logged in
  authBusy: false,
  authError: null,
  accessStatus: "loading", // loading | pending_approval | granted | error
  bootstrapError: null,
  ledgerConfig: null,
  yearSummary: null,
  monthDoc: null,
  qrisBase64: null,
  announcements: [],
  tenantHistory: [],
  myAccessRequest: null,
  pendingAccessRequests: [],
  sessionRole: null, // null | { kind: "warga", houseId, residentName } | { kind: "bendahara" }
  selectedYear: Math.min(2030, Math.max(2024, now.getFullYear())),
  selectedMonth: now.getMonth() + 1,
  activeTab: 0,
  reportsSubTab: 0,
  balanceHidden: false,
  chartMode: "BAR",
  donutMode: "EXPENSE",
  duesViewMode: "LIST",
  duesFilter: "ALL",
  duesSearch: "",
  txFilterType: "ALL",
  txSearch: "",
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
  modalHtml: ""
};

let unsubs = [];
let periodUnsubs = [];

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
  if (meta) meta.setAttribute("content", dark ? "#0D1017" : "#F5F6FA");
}

function showToast(msg, isError = false) {
  const el = document.getElementById("toastHost");
  if (!el) return;
  el.textContent = msg;
  el.className = `toast-host is-visible ${isError ? "is-error" : ""}`;
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => {
    el.className = "toast-host";
  }, 3400);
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
  const root = document.getElementById("appRoot");
  if (!root) return;

  if (state.user === undefined) {
    root.innerHTML = `
      <div class="auth-backdrop">
        <div class="card center-loader">
          <img src="./assets/logo_blok_d1.png" alt="Logo" class="avatar-56" />
          <div class="h3-title">Memuat Kas Blok D1...</div>
          <div class="muted-sub">Menghubungkan ke server Firestore</div>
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
      <div class="page-center">
        <div class="card center-loader">
          <div class="h3-title">Memeriksa Akses Warga...</div>
          <div class="muted-sub">${escapeHtml(state.user.email || "")}</div>
        </div>
      </div>
    `;
    return;
  }

  if (state.accessStatus === "error") {
    root.innerHTML = `
      <div class="page-center">
        <div class="card stack-12">
          <div class="h3-title text-coral">Gagal Terhubung ke Server</div>
          <div class="body-muted">${escapeHtml(state.bootstrapError || "Periksa koneksi internet Anda.")}</div>
          <div class="row-gap-8">
            <button type="button" class="btn btn-primary" data-action="retry-bootstrap">Coba Lagi</button>
            <button type="button" class="btn btn-outline" data-action="signout">Keluar</button>
          </div>
        </div>
      </div>
    `;
    return;
  }

  if (state.accessStatus === "pending_approval") {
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

function subscribePeriodListeners() {
  periodUnsubs.forEach((u) => u && u());
  periodUnsubs = [];
  if (state.accessStatus !== "granted") return;

  periodUnsubs.push(
    TreasuryRepo.observeYearSummary(
      state.selectedYear,
      (data) => {
        state.yearSummary = data;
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
}

async function resolveGithubApkOnce() {
  const appUpdate = state.ledgerConfig?.appUpdate || {};
  const repo = GithubReleaseHelper.resolveEffectiveRepo(appUpdate, DEFAULT_GITHUB_REPO);
  if (!repo) return;
  try {
    state.githubRelease = await GithubReleaseHelper.fetchLatestRelease(repo);
  } catch {
    // Ignore optional GitHub release fetch error
  }
}

function startLedgerListeners() {
  unsubs.forEach((u) => u && u());
  unsubs = [];

  unsubs.push(
    TreasuryRepo.observeLedgerConfig(
      (cfg) => {
        state.ledgerConfig = cfg;
        resolveGithubApkOnce();
        if (isUserAuthorizedTreasurer(cfg, state.user?.uid, state.user?.email)) {
          if (!unsubs._pendingStarted) {
            unsubs._pendingStarted = true;
            unsubs.push(
              TreasuryRepo.observePendingAccessRequests((list) => {
                state.pendingAccessRequests = list;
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
  state.accessStatus = "loading";
  state.bootstrapError = null;
  render();

  try {
    const res = await TreasuryRepo.checkOrBootstrapLedgerAccess();
    if (res.status === "pending_approval") {
      state.accessStatus = "pending_approval";
      unsubs.push(
        TreasuryRepo.observeMyAccessRequest(user.uid, async (req) => {
          state.myAccessRequest = req;
          if (req && req.status === "approved") {
            await bootstrapUserSession(user);
            return;
          }
          render();
        })
      );
      render();
      return;
    }

    state.ledgerConfig = res.ledgerConfig;
    state.accessStatus = "granted";
    startLedgerListeners();

    const saved = await TreasuryRepo.getUserSessionProfile();
    if (saved) {
      if (
        saved.selectedRole === "bendahara" &&
        isUserAuthorizedTreasurer(res.ledgerConfig, user.uid, user.email)
      ) {
        state.sessionRole = { kind: "bendahara" };
      } else if (saved.selectedRole === "warga" && saved.selectedHouseId) {
        const resName =
          res.ledgerConfig.residents?.[saved.selectedHouseId] ||
          BlokD1Directory.defaultResidentMap[saved.selectedHouseId] ||
          saved.selectedHouseId;
        state.sessionRole = {
          kind: "warga",
          houseId: saved.selectedHouseId,
          residentName: resName
        };
      }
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

function resolveApkInfo() {
  const up = state.ledgerConfig?.appUpdate || {};
  const direct = String(up.downloadUrl || "").trim();
  const apkUrl = direct.startsWith("https://")
    ? direct
    : state.githubRelease?.apkUrl || "";
  const releasePageUrl =
    state.githubRelease?.releasePageUrl ||
    (up.githubRepo ? `https://github.com/${up.githubRepo}/releases/latest` : "");
  const apkVersionLabel = up.latestVersionName || state.githubRelease?.versionName || WEB_APP_VERSION;
  return { apkUrl, releasePageUrl, apkVersionLabel };
}

function openInstallModal() {
  const { apkUrl, releasePageUrl, apkVersionLabel } = resolveApkInfo();
  openModal(
    renderInstallAppModal({
      canPromptPwa: Boolean(state.deferredInstallPrompt),
      isStandalone: state.isStandalone,
      isIos: state.isIos,
      apkUrl,
      apkVersionLabel,
      releasePageUrl
    })
  );
}

// Event delegation for clicks & forms
document.addEventListener("click", async (e) => {
  const target = e.target.closest("[data-action]");
  if (!target) return;
  const action = target.dataset.action;

  try {
    if (action === "backdrop-close" && e.target !== target) return;
    if (action === "close-modal" || action === "backdrop-close") {
      closeModal();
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
      closeModal();
      await WebAuthService.signOutGoogle();
      return;
    }

    if (action === "retry-bootstrap" && state.user) {
      await bootstrapUserSession(state.user);
      return;
    }

    if (action === "open-install-modal") {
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

    if (action === "cancel-access-req") {
      await TreasuryRepo.cancelMyAccessRequest();
      state.editingAccessRequest = false;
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
      await TreasuryRepo.saveUserSessionProfile("warga", houseId);
      render();
      return;
    }

    if (action === "switch-role") {
      state.sessionRole = null;
      render();
      return;
    }

    if (action === "goto-tab") {
      state.activeTab = Number(target.dataset.arg || 0);
      render();
      return;
    }

    if (action === "open-admin") {
      state.activeTab = 3;
      state.reportsSubTab = 1;
      render();
      return;
    }

    if (action === "reports-subtab") {
      state.reportsSubTab = Number(target.dataset.sub || 0);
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

    if (action === "chart-mode") {
      state.chartMode = target.dataset.mode;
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

    if (action === "tx-filter") {
      state.txFilterType = target.dataset.type;
      render();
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
      state.selectedYear = y;
      state.selectedMonth = m;
      subscribePeriodListeners();
      render();
      return;
    }

    if (action === "open-period-picker") {
      openModal(renderPeriodPickerModal(state.selectedYear, state.selectedMonth));
      return;
    }

    if (action === "modal-pick-year") {
      state.selectedYear = Number(target.dataset.year);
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
          isBendahara: state.sessionRole?.kind === "bendahara"
        })
      );
      return;
    }

    if (action === "open-edit-payment") {
      openModal(
        renderEditPaymentModal(state.ledgerConfig?.paymentInfo || {}, Boolean(state.qrisBase64))
      );
      return;
    }

    if (action === "open-add-tx") {
      openModal(
        renderTransactionFormModal({
          existingTx: null,
          selectedMonth: state.selectedMonth,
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
            <div class="modal-head"><h3>Foto Bukti / Struk</h3><button type="button" class="icon-btn" data-action="close-modal">✕</button></div>
            <div class="qris-preview-box"><img src="data:image/jpeg;base64,${b64}" alt="Struk" /></div>
          </div>
        `);
      } else {
        showToast("Foto struk tidak ditemukan.", true);
      }
      return;
    }

    if (action === "click-tx") {
      const txId = target.dataset.txid;
      const tx = (state.monthDoc?.transactions || []).find((t) => t.txId === txId);
      if (!tx) return;
      if (tx.hasReceipt && (state.sessionRole?.kind !== "bendahara" || tx.type === "DUES")) {
        const b64 = await TreasuryRepo.fetchReceiptImage(tx.txId);
        if (b64) {
          openModal(`
            <div class="modal-card">
              <div class="modal-head"><h3>Foto Bukti / Struk</h3><button type="button" class="icon-btn" data-action="close-modal">✕</button></div>
              <div class="qris-preview-box"><img src="data:image/jpeg;base64,${b64}" alt="Struk" /></div>
            </div>
          `);
          return;
        }
      }
      if (state.sessionRole?.kind === "bendahara" && tx.type !== "DUES") {
        openModal(
          renderTransactionFormModal({
            existingTx: tx,
            selectedMonth: state.selectedMonth,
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
            isBendahara: state.sessionRole?.kind === "bendahara",
            currentUserId: state.user?.uid
          })
        );
      }
      return;
    }

    if (action === "delete-tx") {
      const txId = target.dataset.txid;
      await TreasuryRepo.updateOrDeleteCashTransaction({
        year: state.selectedYear,
        month: state.selectedMonth,
        txId,
        updatedTx: null
      });
      closeModal();
      showToast("Transaksi dihapus.");
      return;
    }

    if (action === "quick-toggle-dues" || action === "toggle-dues-single" || action === "matrix-toggle") {
      e.stopPropagation();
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
      showToast(`${houseId} ditandai ${markPaid ? "Lunas" : "Belum"}.`);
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
            currentUserId: state.user?.uid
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
          isBendahara: state.sessionRole?.kind === "bendahara",
          currentUserId: state.user?.uid
        })
      );
      return;
    }

    if (action === "delete-tenant-history") {
      await TreasuryRepo.deleteTenantHistoryRecord(target.dataset.id);
      showToast("Riwayat penghuni dihapus.");
      closeModal();
      return;
    }

    if (action === "open-approvals") {
      openModal(renderAccessApprovalModal(state.pendingAccessRequests));
      return;
    }

    if (action === "approve-req") {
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
      const uid = target.dataset.uid;
      const req = state.pendingAccessRequests.find((r) => (r.userId || r.id) === uid);
      if (!req) return;
      await TreasuryRepo.rejectAccessRequest(req, "Ditolak oleh Bendahara.");
      showToast(`Permintaan ${req.requesterName} ditolak.`);
      closeModal();
      return;
    }

    if (action === "new-ann") {
      openModal(renderAnnouncementModal(null));
      return;
    }

    if (action === "edit-ann") {
      const ann = state.announcements.find((a) => (a.id || a.docId) === target.dataset.id);
      if (ann) openModal(renderAnnouncementModal(ann));
      return;
    }

    if (action === "del-ann") {
      await TreasuryRepo.deleteAnnouncement(target.dataset.id);
      showToast("Pengumuman dihapus.");
      return;
    }

    if (action === "sync-directory") {
      const plan = await TreasuryRepo.syncDefaultDirectoryToCloud();
      showToast(
        plan.changedHousesCount === 0
          ? "Seluruh 21 kontak warga sudah sinkron."
          : `${plan.changedHousesCount} data rumah berhasil disinkronkan.`
      );
      return;
    }

    if (action === "open-simple-modal") {
      openModal(renderSimpleTreasurerModals(target.dataset.modal, state));
      return;
    }

    if (action === "fetch-prev-balance") {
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

// Live search inputs without losing focus
document.addEventListener("input", (e) => {
  if (e.target.id === "duesSearchInput") {
    state.duesSearch = e.target.value;
    const pos = e.target.selectionStart;
    render();
    const next = document.getElementById("duesSearchInput");
    if (next) {
      next.focus();
      next.setSelectionRange(pos, pos);
    }
  } else if (e.target.id === "txSearchInput") {
    state.txSearch = e.target.value;
    const pos = e.target.selectionStart;
    render();
    const next = document.getElementById("txSearchInput");
    if (next) {
      next.focus();
      next.setSelectionRange(pos, pos);
    }
  } else if (e.target.id === "loginSearchInput") {
    state.loginSearch = e.target.value;
    const pos = e.target.selectionStart;
    render();
    const next = document.getElementById("loginSearchInput");
    if (next) {
      next.focus();
      next.setSelectionRange(pos, pos);
    }
  }
});

// Form submissions
document.addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = e.target;
  const fd = new FormData(form);

  try {
    if (form.id === "accessRequestForm") {
      await TreasuryRepo.submitAccessRequest(state.reqHouseId, fd.get("residentName"));
      state.editingAccessRequest = false;
      showToast("Permintaan akses berhasil dikirim ke Bendahara!");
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
      await TreasuryRepo.saveUserSessionProfile("bendahara", "");
      render();
      return;
    }

    if (form.id === "resetPinForm") {
      const newPin = String(fd.get("newPin") || "").trim();
      await TreasuryRepo.setupOrUpdateTreasurerPin(newPin);
      state.showResetPin = false;
      state.sessionRole = { kind: "bendahara" };
      await TreasuryRepo.saveUserSessionProfile("bendahara", "");
      showToast("PIN baru disimpan.");
      render();
      return;
    }

    if (form.id === "txForm") {
      const txId = String(fd.get("txId") || "");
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
        const old = (state.monthDoc?.transactions || []).find((t) => t.txId === txId);
        await TreasuryRepo.updateOrDeleteCashTransaction({
          year: state.selectedYear,
          month: state.selectedMonth,
          txId,
          updatedTx: { ...old, category, amount, note },
          newReceiptBase64: receiptBase64,
          removeReceipt
        });
        showToast("Perubahan transaksi disimpan.");
      }
      closeModal();
      return;
    }

    if (form.id === "multiMonthPayForm") {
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
      return;
    }

    if (form.id === "editResidentForm") {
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
      await TreasuryRepo.updateOpeningBalance(state.selectedYear, Number(fd.get("amount")));
      showToast("Saldo awal tahun diperbarui.");
      closeModal();
      return;
    }

    if (form.id === "monthlyFeeForm") {
      await TreasuryRepo.updateMonthlyFee(Number(fd.get("fee")));
      showToast("Nominal iuran bulanan diperbarui.");
      closeModal();
      return;
    }

    if (form.id === "changePinForm") {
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
      await TreasuryRepo.updateAppUpdateInfo({
        latestVersionName: fd.get("latestVersionName"),
        latestVersionCode: fd.get("latestVersionCode"),
        githubRepo: fd.get("githubRepo"),
        downloadUrl: fd.get("downloadUrl"),
        releaseNotes: fd.get("releaseNotes")
      });
      showToast("Pengaturan link APK & rilis disimpan.");
      closeModal();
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
window.matchMedia("(prefers-color-scheme: dark)").addEventListener("change", applyTheme);

WebAuthService.checkRedirect();
WebAuthService.observeAuth((user) => {
  state.user = user || null;
  if (user) {
    bootstrapUserSession(user);
  } else {
    clearAllUnsubs();
    state.sessionRole = null;
    state.ledgerConfig = null;
    render();
  }
});
