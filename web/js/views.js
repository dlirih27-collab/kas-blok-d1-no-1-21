import {
  BlokD1Directory,
  CurrencyFormat,
  escapeHtml,
  formatHouseMonogram,
  formatShortDate
} from "./directory.js";
import { icon } from "./icons.js";
import {
  renderBalanceTrendAreaChartHtml,
  renderDonutChartHtml,
  renderDuesCollectionChartHtml,
  renderIncomeExpenseBarChartHtml
} from "./charts.js";
import {
  combineHouseRegistrations,
  renderFullTransactionsTable,
  renderHouseRegistrationsDirectoryCard,
  renderRecentTransactionsTable,
  renderResidentsDataTable
} from "./tables.js";
import {
  computeYearlyBalance,
  isHousePaidInYear,
  isUserAuthorizedTreasurer,
  ownedHouseIdFor,
  paidHousesCountForMonth
} from "./repository.js";

export const NAV_ITEMS = [
  { id: "dashboard", label: "Dashboard", icon: "layout-dashboard" },
  { id: "keuangan", label: "Keuangan", icon: "wallet" },
  { id: "transaksi", label: "Transaksi", icon: "arrow-left-right" },
  { id: "warga", label: "Data Warga", icon: "users" },
  { id: "iuran", label: "Iuran Warga", icon: "check-circle" },
  { id: "laporan", label: "Laporan", icon: "file-bar-chart" },
  { id: "pengaturan", label: "Pengaturan", icon: "settings" }
];

function getRoleMeta(state) {
  const config = state.ledgerConfig || {};
  const email = String(state.user?.email || "").trim().toLowerCase();
  const isAdmin = email === BlokD1Directory.SUPER_ADMIN_EMAIL;
  const isTreasurer = isUserAuthorizedTreasurer(config, state.user?.uid, state.user?.email);
  const isBendahara = state.sessionRole?.kind === "bendahara" && isTreasurer;
  const roleName = isBendahara ? (isAdmin ? "Admin" : "Bendahara") : `Warga ${state.sessionRole?.houseId || ""}`.trim();
  const activeRegHouse =
    state.myHouseRegistration?.status === "active" ? state.myHouseRegistration.houseId : null;
  const ownedHouse = activeRegHouse || ownedHouseIdFor(config, state.user?.uid) || state.sessionRole?.houseId || null;
  return { isAdmin, isTreasurer, isBendahara, roleName, ownedHouse };
}

export function renderAuthScreenView(state) {
  const errHtml = state.authError
    ? `<div class="alert-danger">${icon("alert-triangle", "", 16)} <span>${escapeHtml(state.authError)}</span></div>`
    : "";
  const busy = state.authBusy;
  const pub = state.publicSummary;
  const pubLoading = pub === undefined;
  const pubYear = pub?.currentYear || state.selectedYear || new Date().getFullYear();
  const pubBalanceText = pubLoading
    ? "Memuat saldo..."
    : pub
      ? CurrencyFormat.formatRupiah(pub.currentBalance)
      : "Belum tersinkron";

  return `
    <div class="auth-page">
      <div class="auth-card">
        <div class="auth-brand-head">
          <img src="./assets/logo_blok_d1.png" alt="Logo Kas Blok D1" class="auth-logo" />
          <div>
            <div class="badge badge-navy" style="margin-bottom:6px">Blok D1 Financial SaaS</div>
            <h1 class="auth-title">Kas Warga Blok D1 No. 1–21</h1>
            <p class="auth-subtitle">Transparansi saldo kas warga Blok D1, real-time antara Web & Aplikasi Android.</p>
          </div>
        </div>

        <div class="auth-balance-card">
          <div class="auth-balance-head">
            <span class="auth-balance-label">SALDO KAS SAAT INI</span>
            <span class="auth-balance-year">Tahun ${escapeHtml(String(pubYear))}</span>
          </div>
          <div class="auth-balance-value">${escapeHtml(pubBalanceText)}</div>
          <div class="auth-balance-prompt">
            ${icon("lock", "", 15)}
            <span>Ingin melihat rincian dana, mutasi transaksi, dan status iuran? <strong>Harap Login</strong> dengan akun Google Anda.</span>
          </div>
        </div>

        <div class="auth-features">
          <div class="auth-feature-item">
            <span class="icon-badge is-navy">${icon("shield", "", 17)}</span>
            <div>
              <div class="fw-semibold">Akses Instan Warga Blok D1</div>
              <div class="muted-xs">Setelah login Google, pilih nomor rumah sekali untuk langsung masuk kas. Boleh lebih dari 1 email per rumah.</div>
            </div>
          </div>
        </div>

        ${errHtml}

        <button type="button" class="btn btn-primary btn-lg btn-block" data-action="google-signin" ${busy ? "disabled" : ""}>
          ${icon("lock", "", 17)} ${busy ? "Memproses Login Google..." : "Login Google · Lihat Rincian Dana"}
        </button>

        ${(() => {
          const apk = state.resolvedApkInfo || {};
          const dlAttrs = apk.isDirectFile
            ? `download="Kas-Blok-D1-${escapeHtml(apk.apkVersionLabel || "latest")}.apk" rel="noopener"`
            : `target="_blank" rel="noopener"`;
          return `
            <div class="auth-install-box">
              <div>
                <div class="fw-semibold">Instal di HP atau Laptop</div>
                <div class="muted-xs">Unduh langsung APK Android atau pasang sebagai Web App.</div>
              </div>
              <div class="row-gap-6">
                ${
                  apk.apkUrl
                    ? `<a href="${escapeHtml(apk.apkUrl)}" ${dlAttrs} class="btn btn-success btn-sm">${icon("download", "", 14)} Unduh APK</a>`
                    : ""
                }
                <button type="button" class="btn btn-outline btn-sm" data-action="open-install-modal">
                  ${icon("smartphone", "", 14)} ${apk.apkUrl ? "Web" : "Instal"}
                </button>
              </div>
            </div>
          `;
        })()}

        <button type="button" class="btn-link" data-action="open-privacy">Kebijakan Privasi Aplikasi</button>
      </div>
    </div>
  `;
}

export function renderAccessRequestView(state) {
  const isBlocked = state.accessStatus === "blocked";
  const reg = state.blockedRegistration || state.myHouseRegistration;
  const selectedHouse = state.reqHouseId || reg?.houseId || "";
  const reqName = state.reqName ?? (reg?.residentName || state.user?.displayName || "");

  const houseCards = BlokD1Directory.houseIds
    .map((id) => {
      const active = id === selectedHouse;
      const occupant = BlokD1Directory.defaultResidentMap[id] || id;
      return `
        <button type="button" class="house-pick-tile ${active ? "is-active" : ""}" data-action="pick-req-house" data-house="${id}">
          <span class="fw-bold">${id}</span>
          <span class="muted-xs text-truncate">${escapeHtml(occupant)}</span>
        </button>
      `;
    })
    .join("");

  return `
    <div class="onboarding-wrap">
      <div class="card row-between-wrap">
        <div class="row-gap-12">
          <img src="./assets/logo_blok_d1.png" alt="Logo" class="avatar-42" />
          <div>
            <div class="h2-title">${isBlocked ? "Akses Akun Dibatasi" : "Pilih Rumah Blok D1"}</div>
            <div class="muted-sub">${escapeHtml(state.user?.email || "")}</div>
          </div>
        </div>
        <div class="row-gap-8">
          <button type="button" class="btn btn-outline btn-sm" data-action="open-install-modal">${icon("download", "", 14)} Instal</button>
          <button type="button" class="btn btn-outline btn-sm" data-action="signout">${icon("log-out", "", 14)} Keluar</button>
        </div>
      </div>

      ${
        isBlocked
          ? `
        <div class="card stack-14" style="border-color:var(--danger)">
          <div class="row-gap-12">
            <span class="icon-badge is-danger">${icon("alert-triangle", "", 18)}</span>
            <div>
              <div class="h3-title text-danger">Akses Akun Anda Diblokir oleh Bendahara</div>
              <div class="muted-sub">Rumah tercatat: ${escapeHtml(reg?.houseId || "-")} · ${escapeHtml(reg?.email || state.user?.email || "")}</div>
            </div>
          </div>
          ${reg?.note ? `<div class="info-banner">Catatan Bendahara: <strong>${escapeHtml(reg.note)}</strong></div>` : ""}
          <p class="body-muted">Untuk membuka kembali akses buku kas dan rincian dana, silakan hubungi Bendahara Blok D1.</p>
          <div class="row-gap-8 flex-wrap">
            <button type="button" class="btn btn-primary" data-action="refresh-access">${icon("refresh-cw", "", 15)} Periksa Status Lagi</button>
            <button type="button" class="btn btn-outline" data-action="signout">Keluar Akun</button>
          </div>
        </div>
      `
          : `
        <form id="accessRequestForm" class="card stack-14">
          <div>
            <div class="h3-title">Pilih Nomor Rumah Sekali, Langsung Masuk Kas</div>
            <div class="muted-sub">Tidak perlu menunggu persetujuan. Satu rumah boleh didaftarkan lebih dari satu email Google (misal suami, istri, atau anggota keluarga lain).</div>
          </div>
          <label class="field-group">
            <span class="field-label">Nama Penghuni / Anggota Keluarga</span>
            <input type="text" name="residentName" class="input" required minlength="2" maxlength="40" value="${escapeHtml(reqName)}" placeholder="Masukkan nama panggilan / KK" />
          </label>
          <div class="field-group">
            <span class="field-label">Nomor Rumah (D1-01 s/d D1-21)</span>
            <div class="house-pick-grid">${houseCards}</div>
          </div>
          <button type="submit" class="btn btn-primary btn-block" ${!selectedHouse || state.mutating ? "disabled" : ""}>
            ${state.mutating ? "Menyimpan & Membuka Kas..." : "Simpan Rumah & Masuk Kas"}
          </button>
        </form>
      `
      }
    </div>
  `;
}

export function renderHouseLoginView(state) {
  const config = state.ledgerConfig || {};
  const isTreasurer = isUserAuthorizedTreasurer(config, state.user?.uid, state.user?.email);
  const activeRegHouse =
    state.myHouseRegistration?.status === "active" ? state.myHouseRegistration.houseId : null;
  const ownedHouse = activeRegHouse || ownedHouseIdFor(config, state.user?.uid);
  const tab = isTreasurer ? state.loginTab || "bendahara" : "warga";
  const ordered = BlokD1Directory.orderedResidents(config);
  const q = (state.loginSearch || "").trim().toLowerCase();

  const visibleHouses = (isTreasurer ? ordered : ordered.filter(([id]) => id === ownedHouse)).filter(
    ([id, name]) => !q || id.toLowerCase().includes(q) || name.toLowerCase().includes(q)
  );

  const housesHtml =
    visibleHouses.length > 0
      ? visibleHouses
          .map(
            ([id, name]) => `
          <button type="button" class="house-login-card" data-action="enter-warga" data-house="${id}" data-name="${escapeHtml(name)}">
            <span class="house-badge">${id}</span>
            <span class="fw-bold text-truncate" style="margin-top:4px">${escapeHtml(name)}</span>
            <span class="muted-xs">Masuk Dashboard Warga →</span>
          </button>
        `
          )
          .join("")
      : `<div class="muted-note">Rumah untuk akun Google ini belum terikat. Hubungi Bendahara.</div>`;

  const pinConfigured = Boolean(config.pinConfigured && config.pinHash);

  return `
    <div class="onboarding-wrap">
      <div class="card row-between-wrap">
        <div class="row-gap-12">
          <img src="./assets/logo_blok_d1.png" alt="Logo" class="avatar-42" />
          <div>
            <div class="h2-title">Pilih Mode Akses Kas</div>
            <div class="muted-sub">Akun Google: ${escapeHtml(state.user?.email || "")}</div>
          </div>
        </div>
        <div class="row-gap-8">
          <button type="button" class="btn btn-outline btn-sm" data-action="open-install-modal">${icon("download", "", 14)} Instal</button>
          <button type="button" class="btn btn-outline btn-sm" data-action="signout">${icon("log-out", "", 14)} Keluar</button>
        </div>
      </div>

      ${
        isTreasurer
          ? `
        <div class="segmented-2">
          <button type="button" class="seg-btn ${tab === "bendahara" ? "is-active" : ""}" data-action="login-tab" data-tab="bendahara">${icon("shield", "", 15)} Mode Bendahara / Admin</button>
          <button type="button" class="seg-btn ${tab === "warga" ? "is-active" : ""}" data-action="login-tab" data-tab="warga">${icon("home", "", 15)} Pratinjau Warga</button>
        </div>
      `
          : ""
      }

      ${
        tab === "bendahara" && isTreasurer
          ? `
        <form id="treasurerPinForm" class="card stack-14">
          <div>
            <div class="h3-title">${pinConfigured ? "Masukkan PIN Bendahara (6 Angka)" : "Buat PIN Bendahara Pertama Kali"}</div>
            <div class="muted-sub">${pinConfigured ? "PIN sama dengan yang digunakan di aplikasi Android." : "PIN 6 angka melindungi pencatatan kas & administrasi warga."}</div>
          </div>
          ${state.pinError ? `<div class="alert-danger">${icon("alert-triangle", "", 15)} <span>${escapeHtml(state.pinError)}</span></div>` : ""}
          <label class="field-group">
            <span class="field-label">PIN Keamanan (6 Angka)</span>
            <input type="password" name="pin" class="input input-pin" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" required placeholder="••••••" />
          </label>
          ${
            !pinConfigured
              ? `
            <label class="field-group">
              <span class="field-label">Ulangi PIN 6 Angka</span>
              <input type="password" name="confirmPin" class="input input-pin" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" required placeholder="••••••" />
            </label>
          `
              : ""
          }
          <button type="submit" class="btn btn-primary btn-block" ${state.mutating ? "disabled" : ""}>
            ${icon("key", "", 16)} ${pinConfigured ? "Masuk ke Dashboard Bendahara" : "Simpan PIN & Masuk"}
          </button>
          ${
            pinConfigured
              ? `<button type="button" class="btn-link" data-action="toggle-reset-pin">${state.showResetPin ? "Tutup Form Reset PIN" : "Lupa PIN? Atur Ulang PIN Baru"}</button>`
              : ""
          }
        </form>
        ${
          state.showResetPin && pinConfigured
            ? `
          <form id="resetPinForm" class="card stack-12">
            <div class="h3-title">Atur Ulang PIN Bendahara</div>
            <p class="muted-sub">Tersedia khusus akun Bendahara/Admin terverifikasi (${escapeHtml(state.user?.email || "")}).</p>
            <input type="password" name="newPin" class="input input-pin" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" required placeholder="PIN Baru (6 angka)" />
            <button type="submit" class="btn btn-primary btn-block">Simpan PIN Baru</button>
          </form>
        `
            : ""
        }
      `
          : `
        <div class="card stack-12">
          <div class="info-banner">
            ${isTreasurer ? "Mode Pratinjau Warga: pilih salah satu rumah untuk melihat tampilan warga." : "Rumah Anda terverifikasi dan terikat ke akun Google ini."}
          </div>
          ${
            isTreasurer
              ? `<div class="search-input-wrap"><span class="search-icon">${icon("search", "", 15)}</span><input type="search" class="input input-search" id="loginSearchInput" placeholder="Cari nomor rumah atau nama..." value="${escapeHtml(state.loginSearch || "")}" /></div>`
              : ""
          }
          <div class="house-login-grid">${housesHtml}</div>
        </div>
      `
      }
    </div>
  `;
}

function renderDashboardPage(state, meta) {
  const config = state.ledgerConfig || {};
  const summary = state.yearSummary || {};
  const monthDoc = state.monthDoc || { transactions: [] };
  const month = state.selectedMonth;
  const year = state.selectedYear;
  const monthShort = BlokD1Directory.monthNamesShort[month - 1];
  const monthFull = BlokD1Directory.monthNamesFull[month - 1];
  const hidden = state.balanceHidden;
  const scope = state.periodScope || "MONTHLY";

  const balance = computeYearlyBalance(summary);
  const opening = Number(summary.openingBalance || 0);
  const monthIncome = Number(summary.monthlyIncome?.[String(month)] || 0);
  const monthExpense = Number(summary.monthlyExpense?.[String(month)] || 0);
  const yearIncome = Number(summary.totalDuesIncome || 0) + Number(summary.totalOtherIncome || 0);
  const yearExpense = Number(summary.totalExpense || 0);

  const dispIncome = scope === "ANNUAL" ? yearIncome : monthIncome;
  const dispExpense = scope === "ANNUAL" ? yearExpense : monthExpense;
  const netDelta = dispIncome - dispExpense;

  const paidCount = paidHousesCountForMonth(summary, month);
  const unpaidCount = 21 - paidCount;
  const paidPct = Math.round((paidCount / 21) * 100);
  const monthlyFee = Number(config.monthlyFee || BlokD1Directory.MONTHLY_FEE_IDR);
  const periodLabel = scope === "ANNUAL" ? `Tahun ${year}` : `${monthFull} ${year}`;

  const fmtRp = (v) => (hidden ? "Rp ••••••" : CurrencyFormat.formatRupiah(v));

  const pendingBanner =
    meta.isBendahara && state.pendingAccessRequests.length > 0
      ? `
      <div class="alert-banner is-warning">
        <div class="row-gap-12">
          <span class="icon-badge is-warning">${icon("users", "", 18)}</span>
          <div>
            <div class="fw-bold">${state.pendingAccessRequests.length} Permintaan Akses Warga Menunggu</div>
            <div class="muted-sub">Tinjau akun Google warga baru agar mereka dapat mengakses buku kas Blok D1.</div>
          </div>
        </div>
        <button type="button" class="btn btn-primary btn-sm" data-action="open-approvals">Tinjau Sekarang</button>
      </div>
    `
      : "";

  const myHouseId = meta.ownedHouse;
  const myPaidThisMonth = myHouseId ? isHousePaidInYear(summary, myHouseId, month) : false;
  const myPaidMonthsCount = myHouseId && Array.isArray(summary.duesMonths?.[myHouseId]) ? summary.duesMonths[myHouseId].length : 0;

  const wargaSelfBanner =
    !meta.isBendahara && myHouseId
      ? `
      <div class="card row-between-wrap" style="border-left:4px solid ${myPaidThisMonth ? "var(--success)" : "var(--warning)"}">
        <div class="row-gap-12">
          <span class="icon-badge ${myPaidThisMonth ? "is-success" : "is-warning"}">${icon(myPaidThisMonth ? "check-circle" : "clock", "", 18)}</span>
          <div>
            <div class="fw-bold">Status Iuran Rumah ${escapeHtml(myHouseId)} · ${monthFull} ${year}</div>
            <div class="muted-sub">
              ${myPaidThisMonth ? `Sudah Lunas (${CurrencyFormat.formatRupiah(monthlyFee)})` : `Belum Tercatat Lunas (${CurrencyFormat.formatRupiah(monthlyFee)})`}
              · Total ${myPaidMonthsCount}/12 bulan di ${year}
            </div>
          </div>
        </div>
        <div class="row-gap-8">
          <button type="button" class="btn btn-outline btn-sm" data-action="open-qris">${icon("qr-code", "", 14)} Bayar QRIS</button>
          <button type="button" class="btn btn-primary btn-sm" data-action="confirm-wa">${icon("message-circle", "", 14)} Konfirmasi WA</button>
        </div>
      </div>
    `
      : "";

  const annList = state.announcements || [];
  const annHtml =
    annList.length > 0
      ? annList
          .slice(0, 4)
          .map(
            (a) => `
          <div class="ann-card-row">
            <div class="row-between">
              <div class="row-gap-6">
                ${a.pinned ? `<span class="badge badge-warning">${icon("pin", "", 11)} Disematkan</span>` : ""}
                <span class="badge badge-info">${escapeHtml(a.category || "Info")}</span>
              </div>
              ${
                meta.isBendahara
                  ? `
                <div class="row-gap-4">
                  <button type="button" class="icon-btn-sm" data-action="edit-ann" data-id="${escapeHtml(a.id || a.docId)}" title="Edit">${icon("pencil", "", 13)}</button>
                  <button type="button" class="icon-btn-sm text-danger" data-action="confirm-del-ann" data-id="${escapeHtml(a.id || a.docId)}" title="Hapus">${icon("trash-2", "", 13)}</button>
                </div>
              `
                  : ""
              }
            </div>
            <div class="fw-semibold" style="margin-top:6px">${escapeHtml(a.title)}</div>
            <div class="muted-sub" style="margin-top:2px">${escapeHtml(a.body)}</div>
            <div class="muted-xs" style="margin-top:4px">Oleh ${escapeHtml(a.authorName || "Bendahara")}</div>
          </div>
        `
          )
          .join("")
      : `<div class="empty-state compact"><div class="muted-sub">Belum ada pengumuman aktif dari pengurus Blok D1.</div></div>`;

  const recentTxs =
    scope === "ANNUAL" && Array.isArray(state.yearTransactions)
      ? state.yearTransactions
      : monthDoc.transactions || [];

  return `
    <div class="page-stack">
      <div class="page-head-row">
        <div>
          <h2 class="page-title">Ringkasan Keuangan Blok D1</h2>
          <p class="page-sub">Periode ${periodLabel} · Tarif iuran ${CurrencyFormat.formatRupiah(monthlyFee)}/rumah/bulan</p>
        </div>
        <div class="row-gap-8 flex-wrap">
          <div class="segmented-mini">
            <button type="button" class="seg-mini-btn ${scope === "MONTHLY" ? "is-active" : ""}" data-action="set-period-scope" data-scope="MONTHLY">Bulanan</button>
            <button type="button" class="seg-mini-btn ${scope === "ANNUAL" ? "is-active" : ""}" data-action="set-period-scope" data-scope="ANNUAL">Tahunan</button>
          </div>
          <button type="button" class="btn btn-outline btn-sm" data-action="toggle-balance-eye" title="Tampilkan / Sembunyikan Nominal">
            ${icon(hidden ? "eye-off" : "eye", "", 15)} ${hidden ? "Tampilkan" : "Sembunyikan"}
          </button>
          ${
            meta.isBendahara
              ? `<button type="button" class="btn btn-primary btn-sm" data-action="open-add-tx">${icon("plus", "", 15)} Catat Transaksi</button>`
              : `<button type="button" class="btn btn-primary btn-sm" data-action="open-qris">${icon("qr-code", "", 15)} Info Bayar Iuran</button>`
          }
        </div>
      </div>

      ${pendingBanner}
      ${wargaSelfBanner}

      <div class="kpi-grid-5">
        <div class="kpi-card is-primary-kpi">
          <div class="kpi-top">
            <span class="kpi-label">Total Saldo Kas</span>
            <span class="icon-badge is-navy">${icon("wallet", "", 17)}</span>
          </div>
          <div class="kpi-value">${fmtRp(balance)}</div>
          <div class="kpi-meta">
            <span class="badge ${netDelta >= 0 ? "badge-success" : "badge-danger"}">
              ${netDelta >= 0 ? "+" : ""}${hidden ? "•••" : CurrencyFormat.formatCompactRupiah(netDelta)} (${scope === "ANNUAL" ? year : monthShort})
            </span>
            <span class="muted-xs">Saldo awal ${hidden ? "•••" : CurrencyFormat.formatCompactRupiah(opening)}</span>
          </div>
        </div>

        <div class="kpi-card">
          <div class="kpi-top">
            <span class="kpi-label">Total Pemasukan</span>
            <span class="icon-badge is-success">${icon("trending-up", "", 17)}</span>
          </div>
          <div class="kpi-value text-success">${fmtRp(dispIncome)}</div>
          <div class="kpi-meta">
            <span class="badge badge-success">Iuran & Lainnya</span>
            <span class="muted-xs">${scope === "ANNUAL" ? `Tahun ${year}` : monthFull}</span>
          </div>
        </div>

        <div class="kpi-card">
          <div class="kpi-top">
            <span class="kpi-label">Total Pengeluaran</span>
            <span class="icon-badge is-danger">${icon("trending-down", "", 17)}</span>
          </div>
          <div class="kpi-value text-danger">${fmtRp(dispExpense)}</div>
          <div class="kpi-meta">
            <span class="badge badge-danger">${dispIncome > 0 ? `${Math.round((dispExpense / dispIncome) * 100)}% dr masuk` : "0%"}</span>
            <span class="muted-xs">${scope === "ANNUAL" ? `Tahun ${year}` : monthFull}</span>
          </div>
        </div>

        <div class="kpi-card kpi-clickable" data-action="goto-page" data-page="iuran">
          <div class="kpi-top">
            <span class="kpi-label">Warga Sudah Bayar</span>
            <span class="icon-badge is-success">${icon("user-check", "", 17)}</span>
          </div>
          <div class="kpi-value">${paidCount} <span class="kpi-unit">/ 21 Rumah</span></div>
          <div class="kpi-meta">
            <span class="badge badge-success">${paidPct}% Lunas</span>
            <span class="muted-xs">${monthShort} ${year}</span>
          </div>
        </div>

        <div class="kpi-card kpi-clickable" data-action="goto-page" data-page="iuran">
          <div class="kpi-top">
            <span class="kpi-label">Warga Belum Bayar</span>
            <span class="icon-badge is-warning">${icon("user-x", "", 17)}</span>
          </div>
          <div class="kpi-value ${unpaidCount > 0 ? "text-warning" : "text-success"}">${unpaidCount} <span class="kpi-unit">Rumah</span></div>
          <div class="kpi-meta">
            <span class="badge ${unpaidCount > 0 ? "badge-warning" : "badge-success"}">${unpaidCount > 0 ? "Perlu Tindak Lanjut" : "Semua Lunas"}</span>
            <span class="muted-xs">${monthShort} ${year}</span>
          </div>
        </div>
      </div>

      <div class="charts-grid-2">
        <div class="card">
          <div class="card-head">
            <div>
              <div class="h3-title">Pemasukan vs Pengeluaran (${year})</div>
              <div class="muted-sub">Klik batang bulan untuk memilih periode aktif</div>
            </div>
          </div>
          ${renderIncomeExpenseBarChartHtml(summary.monthlyIncome, summary.monthlyExpense, month, hidden)}
        </div>

        <div class="card">
          <div class="card-head">
            <div>
              <div class="h3-title">Perkembangan Saldo Kas (${year})</div>
              <div class="muted-sub">Akumulasi saldo dari Saldo Awal hingga Desember</div>
            </div>
          </div>
          ${renderBalanceTrendAreaChartHtml(summary, month, hidden)}
        </div>
      </div>

      <div class="charts-grid-2">
        <div class="card">
          <div class="card-head">
            <div>
              <div class="h3-title">Pembayaran Iuran per Bulan (${year})</div>
              <div class="muted-sub">Jumlah rumah lunas dari total 21 rumah</div>
            </div>
          </div>
          ${renderDuesCollectionChartHtml(summary, monthlyFee, month, hidden)}
        </div>

        <div class="card">
          <div class="card-head">
            <div>
              <div class="h3-title">Komposisi Kas (${year})</div>
              <div class="muted-sub">Distribusi kategori pengeluaran & sumber dana</div>
            </div>
            <div class="segmented-mini">
              <button type="button" class="seg-mini-btn ${state.donutMode === "EXPENSE" ? "is-active" : ""}" data-action="donut-mode" data-mode="EXPENSE">Pengeluaran</button>
              <button type="button" class="seg-mini-btn ${state.donutMode === "FUNDS" ? "is-active" : ""}" data-action="donut-mode" data-mode="FUNDS">Sumber Dana</button>
            </div>
          </div>
          ${renderDonutChartHtml(summary, state.donutMode, hidden)}
        </div>
      </div>

      <div class="dashboard-bottom-grid">
        <div class="card stack-12">
          <div class="card-head">
            <div>
              <div class="h3-title">Transaksi Terbaru · ${periodLabel}</div>
              <div class="muted-sub">Aktivitas pencatatan iuran, pemasukan, dan pengeluaran</div>
            </div>
            <button type="button" class="btn btn-outline btn-sm" data-action="goto-page" data-page="transaksi">
              Lihat Seluruh Transaksi ${icon("chevron-right", "", 14)}
            </button>
          </div>
          ${renderRecentTransactionsTable(recentTxs, { isBendahara: meta.isBendahara, balanceHidden: hidden })}
        </div>

        <div class="card stack-12">
          <div class="card-head">
            <div class="row-gap-8">
              <span class="icon-badge is-navy">${icon("megaphone", "", 16)}</span>
              <div>
                <div class="h3-title">Papan Pengumuman</div>
                <div class="muted-sub">${annList.length} info warga Blok D1</div>
              </div>
            </div>
            ${
              meta.isBendahara
                ? `<button type="button" class="btn btn-outline btn-xs" data-action="new-ann">${icon("plus", "", 13)} Buat</button>`
                : ""
            }
          </div>
          <div class="stack-8">${annHtml}</div>
        </div>
      </div>
    </div>
  `;
}

function renderKeuanganPage(state, meta) {
  const config = state.ledgerConfig || {};
  const summary = state.yearSummary || {};
  const year = state.selectedYear;
  const month = state.selectedMonth;
  const monthFull = BlokD1Directory.monthNamesFull[month - 1];
  const hidden = state.balanceHidden;
  const balance = computeYearlyBalance(summary);
  const opening = Number(summary.openingBalance || 0);
  const totalDues = Number(summary.totalDuesIncome || 0);
  const totalOther = Number(summary.totalOtherIncome || 0);
  const totalExp = Number(summary.totalExpense || 0);
  const monthlyFee = Number(config.monthlyFee || BlokD1Directory.MONTHLY_FEE_IDR);
  const paymentInfo = config.paymentInfo || {};
  const fmt = (v) => (hidden ? "Rp ••••••" : CurrencyFormat.formatRupiah(v));

  return `
    <div class="page-stack">
      <div class="page-head-row">
        <div>
          <h2 class="page-title">Keuangan & Kas Blok D1</h2>
          <p class="page-sub">Pengelolaan saldo kas, tarif iuran, dan rekening pembayaran warga tahun ${year}</p>
        </div>
        <div class="row-gap-8">
          ${
            meta.isBendahara
              ? `
              <button type="button" class="btn btn-outline btn-sm" data-action="open-simple-modal" data-modal="opening-balance">${icon("landmark", "", 15)} Saldo Awal</button>
              <button type="button" class="btn btn-outline btn-sm" data-action="open-simple-modal" data-modal="monthly-fee">${icon("wallet", "", 15)} Tarif Iuran</button>
              <button type="button" class="btn btn-primary btn-sm" data-action="open-add-tx">${icon("plus", "", 15)} Catat Kas</button>
            `
              : `<button type="button" class="btn btn-primary btn-sm" data-action="open-qris">${icon("qr-code", "", 15)} Lihat QRIS & Rekening</button>`
          }
        </div>
      </div>

      <div class="kpi-grid-4">
        <div class="kpi-card is-primary-kpi">
          <div class="kpi-label">Saldo Kas Akhir (${year})</div>
          <div class="kpi-value">${fmt(balance)}</div>
          <div class="muted-xs">Saldo awal + Pemasukan - Pengeluaran</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Saldo Awal Tahun ${year}</div>
          <div class="kpi-value">${fmt(opening)}</div>
          <div class="muted-xs">Bawaan kas tahun sebelumnya</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Total Iuran & Masuk (${year})</div>
          <div class="kpi-value text-success">${fmt(totalDues + totalOther)}</div>
          <div class="muted-xs">Iuran ${fmt(totalDues)} · Lain ${fmt(totalOther)}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Total Pengeluaran (${year})</div>
          <div class="kpi-value text-danger">${fmt(totalExp)}</div>
          <div class="muted-xs">Operasional & pemeliharaan blok</div>
        </div>
      </div>

      <div class="charts-grid-2">
        <div class="card stack-12">
          <div class="card-head">
            <div class="row-gap-8">
              <span class="icon-badge is-navy">${icon("qr-code", "", 17)}</span>
              <div>
                <div class="h3-title">Rekening & QRIS Pembayaran Iuran</div>
                <div class="muted-sub">Tarif wajib: ${CurrencyFormat.formatRupiah(monthlyFee)} / rumah / bulan</div>
              </div>
            </div>
            ${
              meta.isBendahara
                ? `<button type="button" class="btn btn-outline btn-xs" data-action="open-edit-payment">${icon("pencil", "", 13)} Ubah</button>`
                : ""
            }
          </div>
          <div class="kv-box">
            <div><span>Bank / E-Wallet</span><strong>${escapeHtml(paymentInfo.bankName || "Belum diatur")}</strong></div>
            <div>
              <span>No. Rekening</span>
              <strong>
                ${escapeHtml(paymentInfo.accountNumber || "-")}
                ${paymentInfo.accountNumber ? `<button type="button" class="btn btn-outline btn-xs" data-action="copy-text" data-text="${escapeHtml(paymentInfo.accountNumber)}" style="margin-left:6px">${icon("copy", "", 12)} Salin</button>` : ""}
              </strong>
            </div>
            <div><span>Atas Nama</span><strong>${escapeHtml(paymentInfo.accountHolder || "-")}</strong></div>
            ${paymentInfo.ewalletNote ? `<div><span>Catatan</span><strong>${escapeHtml(paymentInfo.ewalletNote)}</strong></div>` : ""}
          </div>
          <div class="row-gap-8">
            <button type="button" class="btn btn-primary btn-sm" data-action="open-qris">${icon("qr-code", "", 15)} Tampilkan QRIS</button>
            ${
              !meta.isBendahara
                ? `<button type="button" class="btn btn-outline btn-sm" data-action="confirm-wa">${icon("message-circle", "", 15)} Konfirmasi Transfer</button>`
                : ""
            }
          </div>
        </div>

        <div class="card stack-12">
          <div class="card-head">
            <div>
              <div class="h3-title">Komposisi Pengeluaran & Dana (${year})</div>
              <div class="muted-sub">Ringkasan distribusi keuangan tahun berjalan</div>
            </div>
            <div class="segmented-mini">
              <button type="button" class="seg-mini-btn ${state.donutMode === "EXPENSE" ? "is-active" : ""}" data-action="donut-mode" data-mode="EXPENSE">Pengeluaran</button>
              <button type="button" class="seg-mini-btn ${state.donutMode === "FUNDS" ? "is-active" : ""}" data-action="donut-mode" data-mode="FUNDS">Dana</button>
            </div>
          </div>
          ${renderDonutChartHtml(summary, state.donutMode, hidden)}
        </div>
      </div>

      <div class="card">
        <div class="card-head">
          <div>
            <div class="h3-title">Perkembangan Saldo Kas Bulanan (${year})</div>
            <div class="muted-sub">Periode fokus: ${monthFull} ${year}</div>
          </div>
        </div>
        ${renderBalanceTrendAreaChartHtml(summary, month, hidden)}
      </div>
    </div>
  `;
}

function renderTransaksiPage(state, meta) {
  const scope = state.periodScope || "MONTHLY";
  const monthFull = BlokD1Directory.monthNamesFull[state.selectedMonth - 1];
  const txs =
    scope === "ANNUAL"
      ? state.yearTransactions || []
      : state.monthDoc?.transactions || [];

  return `
    <div class="page-stack">
      <div class="page-head-row">
        <div>
          <h2 class="page-title">Buku Transaksi Kas</h2>
          <p class="page-sub">Catatan lengkap mutasi pemasukan, iuran warga, dan pengeluaran (${scope === "ANNUAL" ? `Tahun ${state.selectedYear}` : `${monthFull} ${state.selectedYear}`})</p>
        </div>
        <div class="row-gap-8 flex-wrap">
          <div class="segmented-mini">
            <button type="button" class="seg-mini-btn ${scope === "MONTHLY" ? "is-active" : ""}" data-action="set-period-scope" data-scope="MONTHLY">Bulanan</button>
            <button type="button" class="seg-mini-btn ${scope === "ANNUAL" ? "is-active" : ""}" data-action="set-period-scope" data-scope="ANNUAL">Tahunan</button>
          </div>
          ${
            meta.isBendahara
              ? `<button type="button" class="btn btn-primary btn-sm" data-action="open-add-tx">${icon("plus", "", 15)} Catat Transaksi</button>`
              : ""
          }
        </div>
      </div>

      ${renderFullTransactionsTable({
        txs,
        periodScope: scope,
        selectedMonth: state.selectedMonth,
        selectedYear: state.selectedYear,
        filterType: state.txFilterType || "ALL",
        filterCategory: state.txFilterCategory || "ALL",
        search: state.txSearch || "",
        sortBy: state.txSortBy || "date",
        sortDir: state.txSortDir || "desc",
        page: state.txPage || 1,
        pageSize: state.txPageSize || 10,
        isBendahara: meta.isBendahara,
        balanceHidden: state.balanceHidden,
        loading: scope === "ANNUAL" && state.yearTransactionsLoading
      })}
    </div>
  `;
}

function renderWargaPage(state, meta) {
  const config = state.ledgerConfig || {};
  const summary = state.yearSummary || {};
  const allRegs = state.allRegistrations || [];
  const combinedRegs = combineHouseRegistrations(config, allRegs);
  const activeCombinedCount = combinedRegs.filter((r) => r.status !== "blocked").length;
  const coveredHousesCount = new Set(combinedRegs.filter((r) => r.status !== "blocked").map((r) => r.houseId)).size;
  const linkedHousesCount = BlokD1Directory.houseIds.filter(
    (id) =>
      Boolean(config.houseOwnerUids?.[id]) ||
      allRegs.some((r) => r.houseId === id && r.status !== "blocked")
  ).length;
  const phoneCount = BlokD1Directory.houseIds.filter((id) => Boolean(config.residentPhones?.[id])).length;
  const historyList = state.tenantHistory || [];

  return `
    <div class="page-stack">
      <div class="page-head-row">
        <div>
          <h2 class="page-title">Direktori Warga Blok D1 (No. 1–21)</h2>
          <p class="page-sub">${meta.isBendahara ? "Kelola daftar email Google terdaftar, nomor rumah, kontak WhatsApp, dan penghuni." : "Data penghuni terdaftar dan nomor WhatsApp warga Blok D1."}</p>
        </div>
        ${
          meta.isBendahara
            ? `
            <div class="row-gap-8 flex-wrap">
              <button type="button" class="btn btn-outline btn-sm" data-action="sync-directory">${icon("refresh-cw", "", 15)} Sinkron Kontak Default</button>
              <button type="button" class="btn btn-primary btn-sm" data-action="open-add-reg">${icon("plus", "", 15)} Tambah Email Warga</button>
              ${
                state.pendingAccessRequests.length > 0
                  ? `<button type="button" class="btn btn-outline btn-sm" data-action="open-approvals">${icon("user-check", "", 15)} Pengajuan Lama (${state.pendingAccessRequests.length})</button>`
                  : ""
              }
            </div>
          `
            : ""
        }
      </div>

      <div class="kpi-grid-3">
        <div class="kpi-card">
          <div class="kpi-label">Total Rumah Blok D1</div>
          <div class="kpi-value">21 <span class="kpi-unit">Rumah</span></div>
          <div class="muted-xs">Blok D1-01 s/d D1-21</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">${meta.isBendahara ? "Email Google Terdaftar" : "Rumah Terhubung Akun"}</div>
          <div class="kpi-value text-success">${meta.isBendahara ? `${activeCombinedCount} <span class="kpi-unit">Akun</span>` : `${linkedHousesCount} <span class="kpi-unit">/ 21</span>`}</div>
          <div class="muted-xs">${meta.isBendahara ? `${coveredHousesCount}/21 rumah · Boleh multi-email/rumah` : "Akun Google warga aktif"}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Kontak WhatsApp Aktif</div>
          <div class="kpi-value">${phoneCount} <span class="kpi-unit">/ 21</span></div>
          <div class="muted-xs">Untuk pengingat iuran & info</div>
        </div>
      </div>

      ${
        meta.isBendahara
          ? renderHouseRegistrationsDirectoryCard({
              ledgerConfig: config,
              allRegistrations: allRegs,
              search: state.regDirSearch || "",
              statusFilter: state.regDirFilter || "ALL"
            })
          : ""
      }

      ${renderResidentsDataTable({
        ledgerConfig: config,
        yearSummary: summary,
        allRegistrations: allRegs,
        selectedYear: state.selectedYear,
        selectedMonth: state.selectedMonth,
        search: state.resSearch || "",
        filterAccount: state.resFilterAccount || "ALL",
        sortBy: state.resSortBy || "id",
        sortDir: state.resSortDir || "asc",
        page: state.resPage || 1,
        pageSize: state.resPageSize || 10,
        isBendahara: meta.isBendahara,
        ownedHouseId: meta.ownedHouse
      })}

      <div class="card stack-10">
        <div class="card-head">
          <div>
            <div class="h3-title">Arsip Pergantian Penghuni / Pengontrak</div>
            <div class="muted-sub">Riwayat penghuni sebelumnya yang tersimpan oleh Bendahara</div>
          </div>
        </div>
        ${
          historyList.length > 0
            ? `<div class="stack-8">${historyList
                .slice(0, 12)
                .map(
                  (h) => `
                <div class="history-item">
                  <div>
                    <div class="fw-semibold"><span class="house-badge">${escapeHtml(h.houseId)}</span> ${escapeHtml(h.residentName)}</div>
                    <div class="muted-xs" style="margin-top:3px">${escapeHtml(h.periodLabel || "Riwayat lama")}${h.phone ? ` · ${escapeHtml(h.phone)}` : ""}${h.note ? ` · ${escapeHtml(h.note)}` : ""}</div>
                  </div>
                  ${
                    meta.isBendahara
                      ? `<button type="button" class="icon-btn-sm text-danger" data-action="confirm-delete-tenant" data-id="${escapeHtml(h.id || h.docId)}" title="Hapus arsip">${icon("trash-2", "", 14)}</button>`
                      : ""
                  }
                </div>
              `
                )
                .join("")}</div>`
            : `<div class="muted-note">Belum ada arsip pergantian penghuni.</div>`
        }
      </div>
    </div>
  `;
}

function renderIuranPage(state, meta) {
  const config = state.ledgerConfig || {};
  const summary = state.yearSummary || {};
  const txs = state.monthDoc?.transactions || [];
  const month = state.selectedMonth;
  const year = state.selectedYear;
  const monthFull = BlokD1Directory.monthNamesFull[month - 1];
  const monthlyFee = Number(config.monthlyFee || BlokD1Directory.MONTHLY_FEE_IDR);
  const paidCount = paidHousesCountForMonth(summary, month);
  const unpaidCount = 21 - paidCount;

  const viewMode = state.duesViewMode || "LIST";
  const filter = state.duesFilter || "ALL";
  const q = (state.duesSearch || "").trim().toLowerCase();
  const residents = BlokD1Directory.orderedResidents(config);
  const filtered = residents.filter(([id, name]) => {
    const paid = isHousePaidInYear(summary, id, month);
    const phone = config.residentPhones?.[id] || "";
    if (filter === "PAID" && !paid) return false;
    if (filter === "UNPAID" && paid) return false;
    if (q && !id.toLowerCase().includes(q) && !name.toLowerCase().includes(q) && !phone.toLowerCase().includes(q)) {
      return false;
    }
    return true;
  });

  let bodyHtml = "";
  if (viewMode === "LIST") {
    const rowsHtml = filtered
      .map(([id, name]) => {
        const paid = isHousePaidInYear(summary, id, month);
        const isSelf = meta.ownedHouse === id;
        const dots = BlokD1Directory.monthNamesShort
          .map((_, idx) => {
            const p = isHousePaidInYear(summary, id, idx + 1);
            return `<span class="dot-12 ${p ? "is-paid" : ""} ${idx + 1 === month ? "is-cur" : ""}" title="${BlokD1Directory.monthNamesShort[idx]}: ${p ? "Lunas" : "Belum"}"></span>`;
          })
          .join("");
        return `
          <tr>
            <td><span class="house-badge">${id}</span></td>
            <td>
              <div class="fw-semibold">${escapeHtml(name)} ${isSelf ? `<span class="badge badge-navy" style="margin-left:4px">Saya</span>` : ""}</div>
            </td>
            <td><div class="dots-strip">${dots}</div></td>
            <td>
              <span class="badge ${paid ? "badge-success" : "badge-warning"}">
                ${paid ? "Sudah Bayar" : "Belum Bayar"}
              </span>
            </td>
            <td class="text-right">
              <div class="row-actions">
                <button type="button" class="btn btn-outline btn-xs" data-action="open-house" data-house="${id}">Detail</button>
                ${
                  meta.isBendahara
                    ? `<button type="button" class="btn btn-xs ${paid ? "btn-outline" : "btn-success"}" data-action="quick-toggle-dues" data-house="${id}" data-name="${escapeHtml(name)}" data-mark="${paid ? "0" : "1"}">${paid ? "Batalkan" : "Tandai Lunas"}</button>`
                    : ""
                }
              </div>
            </td>
          </tr>
        `;
      })
      .join("");

    const mobileCards = filtered
      .map(([id, name]) => {
        const paid = isHousePaidInYear(summary, id, month);
        return `
          <div class="mobile-list-card">
            <div class="row-between">
              <div class="row-gap-8">
                <span class="house-badge">${id}</span>
                <span class="fw-semibold">${escapeHtml(name)}</span>
              </div>
              <span class="badge ${paid ? "badge-success" : "badge-warning"}">${paid ? "Lunas" : "Belum"}</span>
            </div>
            <div class="row-between" style="margin-top:8px">
              <button type="button" class="btn btn-outline btn-xs" data-action="open-house" data-house="${id}">Riwayat & Bayar</button>
              ${
                meta.isBendahara
                  ? `<button type="button" class="btn btn-xs ${paid ? "btn-outline" : "btn-success"}" data-action="quick-toggle-dues" data-house="${id}" data-name="${escapeHtml(name)}" data-mark="${paid ? "0" : "1"}">${paid ? "Batalkan" : "Tandai Lunas"}</button>`
                  : ""
              }
            </div>
          </div>
        `;
      })
      .join("");

    bodyHtml = `
      <div class="card">
        <div class="table-toolbar">
          <div class="table-toolbar-left">
            <div class="search-input-wrap">
              <span class="search-icon">${icon("search", "", 15)}</span>
              <input type="search" id="duesSearchInput" class="input input-search" placeholder="Cari rumah, nama warga, no HP..." value="${escapeHtml(state.duesSearch || "")}" />
            </div>
            <div class="chip-row">
              <button type="button" class="chip ${filter === "ALL" ? "is-active" : ""}" data-action="dues-filter" data-filter="ALL">Semua (21)</button>
              <button type="button" class="chip ${filter === "PAID" ? "is-active" : ""}" data-action="dues-filter" data-filter="PAID">Lunas (${paidCount})</button>
              <button type="button" class="chip ${filter === "UNPAID" ? "is-active" : ""}" data-action="dues-filter" data-filter="UNPAID">Belum (${unpaidCount})</button>
            </div>
          </div>
        </div>

        ${
          filtered.length === 0
            ? `<div class="empty-state"><div class="fw-semibold">Tidak ada data rumah sesuai filter</div></div>`
            : `
              <div class="table-responsive desktop-only-table">
                <table class="saas-table">
                  <thead>
                    <tr>
                      <th>Rumah</th>
                      <th>Penghuni</th>
                      <th>Progres ${year} (Jan–Des)</th>
                      <th>Status ${monthFull}</th>
                      <th class="text-right">Aksi</th>
                    </tr>
                  </thead>
                  <tbody>${rowsHtml}</tbody>
                </table>
              </div>
              <div class="mobile-cards-list">${mobileCards}</div>
            `
        }
      </div>
    `;
  } else if (viewMode === "MATRIX") {
    const headerCols = BlokD1Directory.monthNamesShort.map((m) => `<th>${m}</th>`).join("");
    const rowsHtml = residents
      .map(([id, name]) => {
        const cells = BlokD1Directory.monthNamesShort
          .map((_, idx) => {
            const m = idx + 1;
            const paid = isHousePaidInYear(summary, id, m);
            return `
              <td>
                <button type="button" class="matrix-cell ${paid ? "is-paid" : ""}" ${meta.isBendahara ? `data-action="matrix-toggle" data-house="${id}" data-name="${escapeHtml(name)}" data-month="${m}" data-mark="${paid ? "0" : "1"}"` : `data-action="open-house" data-house="${id}"`} title="${id} ${BlokD1Directory.monthNamesShort[idx]}: ${paid ? "Lunas" : "Belum"}">
                  ${paid ? "✓" : "·"}
                </button>
              </td>
            `;
          })
          .join("");
        return `
          <tr>
            <td class="matrix-sticky-col" data-action="open-house" data-house="${id}">
              <div class="fw-bold">${id}</div>
              <div class="muted-xs text-truncate">${escapeHtml(name)}</div>
            </td>
            ${cells}
          </tr>
        `;
      })
      .join("");

    bodyHtml = `
      <div class="card matrix-scroll">
        <table class="matrix-table">
          <thead><tr><th class="matrix-sticky-col">Rumah</th>${headerCols}</tr></thead>
          <tbody>${rowsHtml}</tbody>
        </table>
      </div>
    `;
  } else if (viewMode === "GRID") {
    bodyHtml = `
      <div class="card">
        <div class="denah-grid">
          ${residents
            .map(([id, name]) => {
              const paid = isHousePaidInYear(summary, id, month);
              return `
                <button type="button" class="denah-tile ${paid ? "is-paid" : ""}" data-action="open-house" data-house="${id}">
                  <span class="fw-bold">${id}</span>
                  <span class="muted-xs text-truncate">${escapeHtml(name)}</span>
                  <span class="denah-status">${paid ? "Lunas" : "Belum Bayar"}</span>
                </button>
              `;
            })
            .join("")}
        </div>
      </div>
    `;
  } else {
    const duesEvents = txs
      .filter((t) => t.type === "DUES")
      .map((t) => ({
        title: `${t.houseId} (${t.residentName}) membayar iuran`,
        sub: `${t.dateMillis ? formatShortDate(t.dateMillis) : monthFull} · ${CurrencyFormat.formatRupiah(t.amount)}`,
        houseId: t.houseId
      }));
    bodyHtml = `
      <div class="card stack-10">
        <div class="h3-title">Aktivitas Pembayaran Iuran · ${monthFull} ${year}</div>
        ${
          duesEvents.length > 0
            ? duesEvents
                .map(
                  (ev) => `
              <div class="activity-row" data-action="open-house" data-house="${escapeHtml(ev.houseId)}">
                <span class="icon-badge is-success">${icon("check", "", 15)}</span>
                <div>
                  <div class="fw-semibold">${escapeHtml(ev.title)}</div>
                  <div class="muted-xs">${escapeHtml(ev.sub)}</div>
                </div>
              </div>
            `
                )
                .join("")
            : `<div class="empty-state compact"><div class="muted-sub">Belum ada pembayaran iuran tercatat di ${monthFull} ${year}.</div></div>`
        }
      </div>
    `;
  }

  return `
    <div class="page-stack">
      <div class="page-head-row">
        <div>
          <h2 class="page-title">Iuran Warga Blok D1</h2>
          <p class="page-sub">Monitoring pembayaran iuran wajib ${CurrencyFormat.formatRupiah(monthlyFee)}/bulan · ${monthFull} ${year}</p>
        </div>
        <div class="row-gap-8 flex-wrap">
          ${
            meta.isBendahara
              ? `<button type="button" class="btn btn-outline btn-sm" data-action="share-unpaid-wa">${icon("message-circle", "", 15)} Kirim Pengingat WA (${unpaidCount})</button>`
              : `<button type="button" class="btn btn-primary btn-sm" data-action="open-qris">${icon("qr-code", "", 15)} Bayar Iuran / QRIS</button>`
          }
        </div>
      </div>

      <div class="kpi-grid-3">
        <div class="kpi-card">
          <div class="kpi-label">Sudah Bayar (${monthFull})</div>
          <div class="kpi-value text-success">${paidCount} / 21 Rumah</div>
          <div class="muted-xs">Terkumpul ${CurrencyFormat.formatRupiah(paidCount * monthlyFee)}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Belum Bayar (${monthFull})</div>
          <div class="kpi-value ${unpaidCount > 0 ? "text-warning" : "text-success"}">${unpaidCount} Rumah</div>
          <div class="muted-xs">Potensi ${CurrencyFormat.formatRupiah(unpaidCount * monthlyFee)}</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Total Target Bulanan</div>
          <div class="kpi-value">${CurrencyFormat.formatRupiah(21 * monthlyFee)}</div>
          <div class="muted-xs">21 rumah × ${CurrencyFormat.formatRupiah(monthlyFee)}</div>
        </div>
      </div>

      <div class="chip-row">
        <button type="button" class="chip ${viewMode === "LIST" ? "is-active" : ""}" data-action="dues-view" data-mode="LIST">${icon("list", "", 14)} Daftar Bulan Ini</button>
        <button type="button" class="chip ${viewMode === "MATRIX" ? "is-active" : ""}" data-action="dues-view" data-mode="MATRIX">${icon("table", "", 14)} Matriks 12 Bulan</button>
        <button type="button" class="chip ${viewMode === "GRID" ? "is-active" : ""}" data-action="dues-view" data-mode="GRID">${icon("grid", "", 14)} Denah Blok</button>
        <button type="button" class="chip ${viewMode === "ACTIVITY" ? "is-active" : ""}" data-action="dues-view" data-mode="ACTIVITY">${icon("clock", "", 14)} Riwayat Bulan Ini</button>
      </div>

      ${bodyHtml}
    </div>
  `;
}

function renderLaporanPage(state, meta) {
  const config = state.ledgerConfig || {};
  const summary = state.yearSummary || {};
  const monthDoc = state.monthDoc || { transactions: [] };
  const month = state.selectedMonth;
  const year = state.selectedYear;
  const monthFull = BlokD1Directory.monthNamesFull[month - 1];
  const balance = computeYearlyBalance(summary);
  const monthIncome = Number(summary.monthlyIncome?.[String(month)] || 0);
  const monthExpense = Number(summary.monthlyExpense?.[String(month)] || 0);
  const netCashflow = monthIncome - monthExpense;
  const paidCount = paidHousesCountForMonth(summary, month);
  const hidden = state.balanceHidden;
  const fmt = (v) => (hidden ? "Rp ••••••" : CurrencyFormat.formatRupiah(v));

  return `
    <div class="page-stack">
      <div class="page-head-row">
        <div>
          <h2 class="page-title">Laporan Keuangan Kas</h2>
          <p class="page-sub">Rekonsiliasi tahunan ${year} & ringkasan posisi kas bulan ${monthFull} ${year}</p>
        </div>
        <div class="row-gap-8 flex-wrap">
          <button type="button" class="btn btn-outline btn-sm" data-action="export-tx-csv">${icon("file-spreadsheet", "", 15)} Ekspor CSV</button>
          <button type="button" class="btn btn-outline btn-sm" data-action="share-text-report">${icon("share-2", "", 15)} Bagikan Rekap WA</button>
          <button type="button" class="btn btn-primary btn-sm" data-action="print-pdf-report">${icon("printer", "", 15)} Cetak / PDF</button>
        </div>
      </div>

      <div class="charts-grid-2">
        <div class="card stack-10">
          <div class="card-head">
            <div>
              <div class="h3-title">Rekonsiliasi Tahunan (${year})</div>
              <div class="muted-sub">Penanggung jawab: ${escapeHtml(config.treasurerName || "Bendahara Blok D1")}</div>
            </div>
            <span class="badge badge-success">Tersinkron</span>
          </div>
          <div class="ledger-lines">
            <div class="ledger-line"><span>Saldo Awal Tahun (${year})</span><strong>${fmt(summary.openingBalance || 0)}</strong></div>
            <div class="ledger-line"><span>(+) Total Iuran Wajib Warga</span><strong class="text-success">${fmt(summary.totalDuesIncome || 0)}</strong></div>
            <div class="ledger-line"><span>(+) Total Pemasukan Lain</span><strong class="text-success">${fmt(summary.totalOtherIncome || 0)}</strong></div>
            <div class="ledger-line"><span>(-) Total Pengeluaran</span><strong class="text-danger">${fmt(summary.totalExpense || 0)}</strong></div>
            <div class="ledger-line is-total"><span>Saldo Kas Akhir</span><strong>${fmt(balance)}</strong></div>
          </div>
        </div>

        <div class="card stack-10">
          <div class="card-head">
            <div>
              <div class="h3-title">Ringkasan Bulan ${monthFull} ${year}</div>
              <div class="muted-sub">${(monthDoc.transactions || []).length} transaksi tercatat bulan ini</div>
            </div>
          </div>
          <div class="ledger-lines">
            <div class="ledger-line"><span>Pemasukan (${monthFull})</span><strong class="text-success">${fmt(monthIncome)}</strong></div>
            <div class="ledger-line"><span>Pengeluaran (${monthFull})</span><strong class="text-danger">${fmt(monthExpense)}</strong></div>
            <div class="ledger-line"><span>Arus Kas Bersih (${monthFull})</span><strong class="${netCashflow >= 0 ? "text-success" : "text-danger"}">${fmt(netCashflow)}</strong></div>
            <div class="ledger-line is-total"><span>Kepatuhan Iuran (${monthFull})</span><strong>${paidCount} / 21 Rumah (${Math.round((paidCount / 21) * 100)}%)</strong></div>
          </div>
        </div>
      </div>

      <div class="charts-grid-2">
        <div class="card">
          <div class="card-head"><div class="h3-title">Arus Kas Bulanan (${year})</div></div>
          ${renderIncomeExpenseBarChartHtml(summary.monthlyIncome, summary.monthlyExpense, month, hidden)}
        </div>
        <div class="card">
          <div class="card-head"><div class="h3-title">Perkembangan Saldo Kas (${year})</div></div>
          ${renderBalanceTrendAreaChartHtml(summary, month, hidden)}
        </div>
      </div>
    </div>
  `;
}

function renderPengaturanPage(state, meta) {
  const config = state.ledgerConfig || {};
  const summary = state.yearSummary || {};
  const themeMode = state.themeMode || "SYSTEM";
  const monthlyFee = Number(config.monthlyFee || BlokD1Directory.MONTHLY_FEE_IDR);

  const adminSection = meta.isBendahara
    ? `
      <div class="card stack-12">
        <div class="row-gap-10">
          <span class="icon-badge is-navy">${icon("shield", "", 18)}</span>
          <div>
            <div class="h3-title">Administrasi Sistem & Bendahara</div>
            <div class="muted-sub">Khusus ${meta.isAdmin ? "Admin Utama" : "Bendahara"} terverifikasi PIN</div>
          </div>
        </div>
        <div class="settings-list">
          ${(() => {
            const combinedRegs = combineHouseRegistrations(config, state.allRegistrations || []);
            const activeCount = combinedRegs.filter((r) => r.status !== "blocked").length;
            return `
              <button type="button" class="settings-row" data-action="goto-page" data-page="warga">
                <div><div class="fw-semibold">Daftar Email & Rumah Terdaftar</div><div class="muted-xs">${combinedRegs.length} email terdaftar (${activeCount} aktif) · Lihat & edit penuh</div></div>
                ${icon("chevron-right", "", 16)}
              </button>
            `;
          })()}
          ${
            state.pendingAccessRequests.length > 0
              ? `
                <button type="button" class="settings-row" data-action="open-approvals">
                  <div><div class="fw-semibold">Antrian Pengajuan Lama</div><div class="muted-xs">${state.pendingAccessRequests.length} permintaan lama menunggu tinjauan</div></div>
                  ${icon("chevron-right", "", 16)}
                </button>
              `
              : ""
          }
          <button type="button" class="settings-row" data-action="open-simple-modal" data-modal="ntfy-settings">
            <div><div class="fw-semibold">Notifikasi Warga Masuk (ntfy & Browser)</div><div class="muted-xs">${state.notificationSettings?.ntfyEnabled && state.notificationSettings?.ntfyTopic ? "ntfy instan aktif" : "ntfy belum aktif"} · ${typeof Notification !== "undefined" && Notification.permission === "granted" ? "Browser aktif" : "Browser belum aktif"}</div></div>
            ${icon("chevron-right", "", 16)}
          </button>
          <button type="button" class="settings-row" data-action="open-edit-payment">
            <div><div class="fw-semibold">Rekening Bank & Foto QRIS</div><div class="muted-xs">Atur tujuan transfer iuran warga</div></div>
            ${icon("chevron-right", "", 16)}
          </button>
          <button type="button" class="settings-row" data-action="new-ann">
            <div><div class="fw-semibold">Buat Pengumuman Baru</div><div class="muted-xs">Terbitkan info untuk seluruh warga Blok D1</div></div>
            ${icon("chevron-right", "", 16)}
          </button>
          <button type="button" class="settings-row" data-action="open-simple-modal" data-modal="opening-balance">
            <div><div class="fw-semibold">Saldo Awal Tahun ${state.selectedYear}</div><div class="muted-xs">Saat ini: ${CurrencyFormat.formatRupiah(summary.openingBalance || 0)}</div></div>
            ${icon("chevron-right", "", 16)}
          </button>
          <button type="button" class="settings-row" data-action="open-simple-modal" data-modal="monthly-fee">
            <div><div class="fw-semibold">Tarif Iuran Bulanan</div><div class="muted-xs">Saat ini: ${CurrencyFormat.formatRupiah(monthlyFee)} / rumah</div></div>
            ${icon("chevron-right", "", 16)}
          </button>
          <button type="button" class="settings-row" data-action="open-simple-modal" data-modal="treasurer-mgmt">
            <div><div class="fw-semibold">Manajemen Bendahara & Cadangan</div><div class="muted-xs">Penanda tangan: ${escapeHtml(config.treasurerName || "Bendahara")}</div></div>
            ${icon("chevron-right", "", 16)}
          </button>
          <button type="button" class="settings-row" data-action="open-simple-modal" data-modal="change-pin">
            <div><div class="fw-semibold">Ubah PIN Bendahara (6 Angka)</div><div class="muted-xs">Sinkron dengan PIN aplikasi Android</div></div>
            ${icon("chevron-right", "", 16)}
          </button>
          <button type="button" class="settings-row" data-action="open-simple-modal" data-modal="app-update">
            <div><div class="fw-semibold">Pengaturan Link APK & Rilis</div><div class="muted-xs">Konfigurasi tautan unduhan APK Android</div></div>
            ${icon("chevron-right", "", 16)}
          </button>
        </div>
      </div>
    `
    : `
      <div class="card stack-10">
        <div class="row-gap-10">
          <span class="icon-badge is-navy">${icon("lock", "", 18)}</span>
          <div>
            <div class="h3-title">Hak Akses Akun Warga</div>
            <div class="muted-sub">Anda masuk sebagai <strong>${escapeHtml(meta.roleName)}</strong>. Pengelolaan kas dan data warga dikelola khusus oleh Bendahara/Admin.</div>
          </div>
        </div>
      </div>
    `;

  return `
    <div class="page-stack">
      <div class="page-head-row">
        <div>
          <h2 class="page-title">Pengaturan Aplikasi & Akun</h2>
          <p class="page-sub">Preferensi tema tampilan, instalasi aplikasi, keamanan akun, dan konfigurasi sistem</p>
        </div>
      </div>

      <div class="charts-grid-2">
        <div class="card stack-12">
          <div class="h3-title">Tampilan & Tema Dashboard</div>
          <div class="muted-sub">Pilih tema antarmuka yang paling nyaman di perangkat Anda.</div>
          <div class="chip-row">
            <button type="button" class="chip ${themeMode === "SYSTEM" ? "is-active" : ""}" data-action="set-theme" data-theme="SYSTEM">${icon("monitor", "", 14)} Sistem</button>
            <button type="button" class="chip ${themeMode === "LIGHT" ? "is-active" : ""}" data-action="set-theme" data-theme="LIGHT">${icon("sun", "", 14)} Terang</button>
            <button type="button" class="chip ${themeMode === "DARK" ? "is-active" : ""}" data-action="set-theme" data-theme="DARK">${icon("moon", "", 14)} Gelap</button>
          </div>

          <div class="divider"></div>
          <div class="h3-title">Instal Aplikasi (Android APK & PWA)</div>
          <div class="muted-sub">Unduh langsung file APK Android versi terbaru dalam 1 klik atau pasang ke layar utama.</div>
          <div class="row-gap-8 flex-wrap">
            ${(() => {
              const apk = state.resolvedApkInfo || {};
              const dlAttrs = apk.isDirectFile
                ? `download="Kas-Blok-D1-${escapeHtml(apk.apkVersionLabel || "latest")}.apk" rel="noopener"`
                : `target="_blank" rel="noopener"`;
              return apk.apkUrl
                ? `<a href="${escapeHtml(apk.apkUrl)}" ${dlAttrs} class="btn btn-success btn-sm">${icon("download", "", 15)} Unduh APK (${escapeHtml(apk.apkVersionLabel || "")})</a>`
                : "";
            })()}
            <button type="button" class="btn ${state.resolvedApkInfo?.apkUrl ? "btn-outline" : "btn-primary"} btn-sm" data-action="open-install-modal">${icon("smartphone", "", 15)} ${state.resolvedApkInfo?.apkUrl ? "Pasang Web (PWA)" : "Instal Aplikasi"}</button>
          </div>
        </div>

        <div class="card stack-12">
          <div class="h3-title">Akun Google & Sesi Aktif</div>
          <div class="kv-box">
            <div><span>Email Terverifikasi</span><strong>${escapeHtml(state.user?.email || "-")}</strong></div>
            <div><span>Peran Aktif</span><strong>${escapeHtml(meta.roleName)}</strong></div>
            <div><span>Nama Ledger</span><strong>${escapeHtml(config.title || "Kas Warga Blok D1")}</strong></div>
          </div>
          <div class="row-gap-8 flex-wrap">
            ${
              meta.isTreasurer
                ? `<button type="button" class="btn btn-outline btn-sm" data-action="switch-role">${icon("arrow-left-right", "", 14)} Ganti Mode</button>`
                : ""
            }
            <button type="button" class="btn btn-outline btn-sm" data-action="open-privacy">${icon("shield", "", 14)} Kebijakan Privasi</button>
            <button type="button" class="btn btn-danger-outline btn-sm" data-action="signout">${icon("log-out", "", 14)} Keluar Akun</button>
          </div>
        </div>
      </div>

      ${adminSection}
    </div>
  `;
}

export function renderMainShellView(state) {
  const meta = getRoleMeta(state);
  const activePage = state.activePage || "dashboard";
  const activeItem = NAV_ITEMS.find((n) => n.id === activePage) || NAV_ITEMS[0];
  const monthShort = BlokD1Directory.monthNamesShort[state.selectedMonth - 1];
  const year = state.selectedYear;
  const collapsed = Boolean(state.sidebarCollapsed);
  const mobileOpen = Boolean(state.mobileDrawerOpen);
  const notifCount = (meta.isBendahara ? state.pendingAccessRequests.length : 0) + (state.announcements?.length > 0 ? 1 : 0);

  let pageHtml = "";
  if (activePage === "keuangan") pageHtml = renderKeuanganPage(state, meta);
  else if (activePage === "transaksi") pageHtml = renderTransaksiPage(state, meta);
  else if (activePage === "warga") pageHtml = renderWargaPage(state, meta);
  else if (activePage === "iuran") pageHtml = renderIuranPage(state, meta);
  else if (activePage === "laporan") pageHtml = renderLaporanPage(state, meta);
  else if (activePage === "pengaturan") pageHtml = renderPengaturanPage(state, meta);
  else pageHtml = renderDashboardPage(state, meta);

  const navLinksHtml = NAV_ITEMS.map((item) => {
    const isActive = item.id === activePage;
    const badgeHtml =
      item.id === "warga" && meta.isBendahara && state.pendingAccessRequests.length > 0
        ? `<span class="nav-count-badge">${state.pendingAccessRequests.length}</span>`
        : "";
    return `
      <button
        type="button"
        class="sidebar-link ${isActive ? "is-active" : ""}"
        data-action="goto-page"
        data-page="${item.id}"
        title="${escapeHtml(item.label)}"
      >
        <span class="sidebar-icon">${icon(item.icon, "", 18)}</span>
        <span class="sidebar-label">${escapeHtml(item.label)}</span>
        ${badgeHtml}
      </button>
    `;
  }).join("");

  const userInitial = String(state.user?.displayName || state.user?.email || "W").trim().charAt(0).toUpperCase();

  return `
    <div class="saas-shell ${collapsed ? "is-collapsed" : ""}">
      ${mobileOpen ? `<div class="drawer-backdrop" data-action="close-mobile-drawer"></div>` : ""}

      <aside class="saas-sidebar ${mobileOpen ? "is-mobile-open" : ""}" aria-label="Menu navigasi utama">
        <div class="sidebar-brand">
          <div class="sidebar-brand-left">
            <img src="./assets/logo_blok_d1.png" alt="Logo Blok D1" class="sidebar-logo" />
            <div class="sidebar-brand-text">
              <div class="sidebar-title">BLOK D1</div>
              <div class="sidebar-sub">Kas Warga 1–21</div>
            </div>
          </div>
          <button type="button" class="sidebar-collapse-btn desktop-only" data-action="toggle-sidebar" title="${collapsed ? "Perluas sidebar" : "Kecilkan sidebar"}" aria-label="Toggle sidebar">
            ${icon(collapsed ? "panel-left-open" : "panel-left-close", "", 17)}
          </button>
          <button type="button" class="sidebar-collapse-btn mobile-only" data-action="close-mobile-drawer" aria-label="Tutup menu">
            ${icon("x", "", 18)}
          </button>
        </div>

        <div class="sidebar-nav-section">
          <div class="sidebar-group-cap">MENU UTAMA</div>
          <nav class="sidebar-nav">${navLinksHtml}</nav>
        </div>

        <div class="sidebar-footer">
          ${(() => {
            const apk = state.resolvedApkInfo || {};
            const dlAttrs = apk.isDirectFile
              ? `download="Kas-Blok-D1-${escapeHtml(apk.apkVersionLabel || "latest")}.apk" rel="noopener"`
              : `target="_blank" rel="noopener"`;
            return apk.apkUrl
              ? `
                <a href="${escapeHtml(apk.apkUrl)}" ${dlAttrs} class="sidebar-link" title="Unduh Langsung APK (${escapeHtml(apk.apkVersionLabel || "")})">
                  <span class="sidebar-icon">${icon("download", "", 18)}</span>
                  <span class="sidebar-label">Unduh APK</span>
                </a>
                <button type="button" class="sidebar-link" data-action="open-install-modal" title="Pasang Aplikasi Web (PWA)">
                  <span class="sidebar-icon">${icon("smartphone", "", 18)}</span>
                  <span class="sidebar-label">Instal Web</span>
                </button>
              `
              : `
                <button type="button" class="sidebar-link" data-action="open-install-modal" title="Instal Aplikasi">
                  <span class="sidebar-icon">${icon("download", "", 18)}</span>
                  <span class="sidebar-label">Instal Aplikasi</span>
                </button>
              `;
          })()}
          <div class="sidebar-role-chip">
            <span class="badge ${meta.isBendahara ? "badge-navy" : "badge-success"}">${escapeHtml(meta.roleName)}</span>
          </div>
        </div>
      </aside>

      <div class="saas-workspace">
        <header class="saas-topbar">
          <div class="topbar-left">
            <button type="button" class="icon-btn-sm mobile-only" data-action="open-mobile-drawer" aria-label="Buka menu navigasi">
              ${icon("menu", "", 19)}
            </button>
            <div class="topbar-breadcrumb-wrap">
              <div class="breadcrumb">
                <span>Blok D1</span>
                <span>/</span>
                <span class="breadcrumb-cur">${escapeHtml(activeItem.label)}</span>
              </div>
              <h1 class="topbar-page-title">${escapeHtml(activeItem.label)}</h1>
            </div>
          </div>

          <div class="topbar-right">
            <div class="period-pill" title="Pilih periode bulan & tahun">
              <button type="button" class="period-step" data-action="step-month" data-delta="-1" aria-label="Bulan sebelumnya">${icon("chevron-left", "", 15)}</button>
              <button type="button" class="period-center" data-action="open-period-picker">${icon("calendar", "", 14)} <span>${monthShort} ${year}</span></button>
              <button type="button" class="period-step" data-action="step-month" data-delta="1" aria-label="Bulan berikutnya">${icon("chevron-right", "", 15)}</button>
            </div>

            <button type="button" class="topbar-icon-btn" data-action="open-notifications" aria-label="Notifikasi" title="Notifikasi">
              ${icon("bell", "", 18)}
              ${notifCount > 0 ? `<span class="notif-dot"></span>` : ""}
            </button>

            <div class="profile-menu-wrap">
              <button type="button" class="profile-trigger" data-action="toggle-profile-menu" aria-expanded="${Boolean(state.profileMenuOpen)}">
                <span class="profile-avatar">${escapeHtml(userInitial)}</span>
                <span class="profile-text">
                  <span class="profile-name text-truncate">${escapeHtml(state.user?.displayName || meta.roleName)}</span>
                  <span class="profile-role">${escapeHtml(meta.roleName)}</span>
                </span>
                ${icon("chevron-down", "", 14)}
              </button>

              ${
                state.profileMenuOpen
                  ? `
                <div class="profile-dropdown">
                  <div class="profile-dropdown-head">
                    <div class="fw-semibold text-truncate">${escapeHtml(state.user?.displayName || "Pengguna")}</div>
                    <div class="muted-xs text-truncate">${escapeHtml(state.user?.email || "")}</div>
                  </div>
                  <div class="divider"></div>
                  ${
                    meta.isTreasurer
                      ? `<button type="button" class="dropdown-item" data-action="switch-role">${icon("arrow-left-right", "", 15)} Ganti Mode Akses</button>`
                      : ""
                  }
                  <button type="button" class="dropdown-item" data-action="goto-page" data-page="pengaturan">${icon("settings", "", 15)} Pengaturan Akun</button>
                  ${(() => {
                    const apk = state.resolvedApkInfo || {};
                    const dlAttrs = apk.isDirectFile
                      ? `download="Kas-Blok-D1-${escapeHtml(apk.apkVersionLabel || "latest")}.apk" rel="noopener"`
                      : `target="_blank" rel="noopener"`;
                    return apk.apkUrl
                      ? `<a href="${escapeHtml(apk.apkUrl)}" ${dlAttrs} class="dropdown-item">${icon("download", "", 15)} Unduh APK (${escapeHtml(apk.apkVersionLabel || "")})</a>`
                      : "";
                  })()}
                  <button type="button" class="dropdown-item" data-action="open-install-modal">${icon("smartphone", "", 15)} Instal Aplikasi Web</button>
                  <div class="divider"></div>
                  <button type="button" class="dropdown-item text-danger" data-action="signout">${icon("log-out", "", 15)} Keluar Akun</button>
                </div>
              `
                  : ""
              }
            </div>
          </div>
        </header>

        <main class="saas-main">${pageHtml}</main>
      </div>
    </div>
  `;
}

export function renderPrintReportHtml(state) {
  const config = state.ledgerConfig || {};
  const summary = state.yearSummary || {};
  const monthDoc = state.monthDoc || { transactions: [] };
  const month = state.selectedMonth;
  const year = state.selectedYear;
  const monthFull = BlokD1Directory.monthNamesFull[month - 1];
  const balance = computeYearlyBalance(summary);
  const monthIncome = Number(summary.monthlyIncome?.[String(month)] || 0);
  const monthExpense = Number(summary.monthlyExpense?.[String(month)] || 0);
  const paidCount = paidHousesCountForMonth(summary, month);

  const txRows = (monthDoc.transactions || [])
    .map(
      (t) => `
      <tr>
        <td>${t.dateMillis ? formatShortDate(t.dateMillis) : "-"}</td>
        <td>${escapeHtml(t.type === "EXPENSE" ? "Pengeluaran" : t.type === "DUES" ? "Iuran" : "Pemasukan")}</td>
        <td>${escapeHtml(t.houseId ? `${t.houseId} · ${t.residentName}` : t.category)}</td>
        <td>${escapeHtml(t.note || "-")}</td>
        <td style="text-align:right">${t.type === "EXPENSE" ? "-" : "+"}${CurrencyFormat.formatRupiah(t.amount)}</td>
      </tr>
    `
    )
    .join("");

  return `
    <div class="print-doc">
      <h2>LAPORAN KAS WARGA BLOK D1 NO. 1-21</h2>
      <p>Periode: ${monthFull} ${year} · Dicetak: ${formatShortDate(Date.now())}</p>
      <hr />
      <table class="print-summary-table">
        <tr><td>Saldo Awal Tahun ${year}</td><td style="text-align:right">${CurrencyFormat.formatRupiah(summary.openingBalance || 0)}</td></tr>
        <tr><td>Total Iuran Wajib (${year})</td><td style="text-align:right">${CurrencyFormat.formatRupiah(summary.totalDuesIncome || 0)}</td></tr>
        <tr><td>Total Pemasukan Lain (${year})</td><td style="text-align:right">${CurrencyFormat.formatRupiah(summary.totalOtherIncome || 0)}</td></tr>
        <tr><td>Total Pengeluaran (${year})</td><td style="text-align:right">${CurrencyFormat.formatRupiah(summary.totalExpense || 0)}</td></tr>
        <tr><th>Saldo Kas Terkini</th><th style="text-align:right">${CurrencyFormat.formatRupiah(balance)}</th></tr>
        <tr><td>Ringkasan ${monthFull}: Masuk / Keluar / Lunas</td><td style="text-align:right">+${CurrencyFormat.formatRupiah(monthIncome)} / -${CurrencyFormat.formatRupiah(monthExpense)} (${paidCount}/21 rumah)</td></tr>
      </table>
      <h3>Mutasi Kas ${monthFull} ${year}</h3>
      <table class="print-tx-table">
        <thead><tr><th>Tanggal</th><th>Jenis</th><th>Kategori / Warga</th><th>Keterangan</th><th style="text-align:right">Nominal</th></tr></thead>
        <tbody>${txRows || `<tr><td colspan="5">Tidak ada mutasi pada bulan ini.</td></tr>`}</tbody>
      </table>
      <div class="print-sign">
        <div>Mengetahui,</div>
        <div style="margin-top:48px;font-weight:700">${escapeHtml(config.treasurerName || "Bendahara Blok D1")}</div>
        <div>Bendahara Kas Blok D1 No. 1-21</div>
      </div>
    </div>
  `;
}
