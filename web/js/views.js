import {
  BlokD1Directory,
  CurrencyFormat,
  escapeHtml,
  formatDayGroupLabel,
  formatHouseMonogram,
  formatShortDate
} from "./directory.js";
import {
  renderDonutChartHtml,
  renderHeroProgressRingSvg,
  renderMonthlyBarChartHtml
} from "./charts.js";
import {
  computeYearlyBalance,
  isHousePaidInYear,
  isUserAuthorizedTreasurer,
  ownedHouseIdFor,
  paidHousesCountForMonth
} from "./repository.js";

function resolveInstallBannerButton(state) {
  const canPrompt = Boolean(state.deferredInstallPrompt);
  const isStandalone = state.isStandalone;
  if (isStandalone) {
    return `<span class="pill pill-emerald">✓ Terpasang</span>`;
  }
  return `
    <button type="button" class="btn btn-gold btn-sm" data-action="open-install-modal">
      📲 ${canPrompt ? "Instal Web App" : "Instal Aplikasi"}
    </button>
  `;
}

export function renderAuthScreenView(state) {
  const errHtml = state.authError
    ? `<div class="alert-error">${escapeHtml(state.authError)}</div>`
    : "";
  const busy = state.authBusy;
  return `
    <div class="auth-backdrop">
      <div class="auth-card">
        <div class="auth-logo-wrap">
          <img src="./assets/logo_blok_d1.png" alt="Logo Kas Blok D1" class="auth-logo" />
        </div>
        <h1 class="auth-title">Kas Blok D1 No. 1-21</h1>
        <p class="auth-subtitle">Buku Kas Digital Warga Blok D1 No. 1–21 · Versi Web Tersinkron Real-Time</p>

        <div class="stack-10 w-full">
          <div class="feature-row">
            <span class="feature-icon">🏠</span>
            <div>
              <div class="fw-bold">Satu Data dengan Aplikasi Android</div>
              <div class="muted-sub">Iuran, mutasi kas, pengumuman, dan direktori warga langsung tersinkron.</div>
            </div>
          </div>
          <div class="feature-row">
            <span class="feature-icon">🔒</span>
            <div>
              <div class="fw-bold">Akses Terverifikasi Google & PIN</div>
              <div class="muted-sub">Warga melihat data transparan; hanya Bendahara ber-PIN yang dapat mencatat kas.</div>
            </div>
          </div>
        </div>

        ${errHtml}

        <button type="button" class="btn btn-primary btn-block btn-lg" data-action="google-signin" ${busy ? "disabled" : ""}>
          ${busy ? "Memproses Login Google..." : "Masuk dengan Google"}
        </button>

        <div class="install-inline-strip">
          <div>
            <div class="fw-bold">Pasang di HP / Desktop</div>
            <div class="muted-sub">Buka cepat dari layar utama atau unduh APK Android.</div>
          </div>
          <button type="button" class="btn btn-gold btn-sm" data-action="open-install-modal">📲 Instal</button>
        </div>

        <button type="button" class="btn-link" data-action="open-privacy">Kebijakan Privasi Aplikasi</button>
      </div>
    </div>
  `;
}

export function renderAccessRequestView(state) {
  const req = state.myAccessRequest;
  const showPending = req && req.status === "pending" && !state.editingAccessRequest;
  const selectedHouse = state.reqHouseId || req?.requestedHouseId || "";
  const reqName = state.reqName ?? (req?.requesterName || state.user?.displayName || "");

  const houseCards = BlokD1Directory.houseIds
    .map((id) => {
      const active = id === selectedHouse;
      const occupant = BlokD1Directory.defaultResidentMap[id] || id;
      return `
        <button type="button" class="house-pick-tile ${active ? "is-active" : ""}" data-action="pick-req-house" data-house="${id}">
          <span class="fw-bold">${id}</span>
          <span class="muted-sub text-truncate">${escapeHtml(occupant)}</span>
        </button>
      `;
    })
    .join("");

  return `
    <div class="page-center">
      <div class="topbar-simple">
        <div class="row-gap-10">
          <img src="./assets/logo_blok_d1.png" alt="Logo" class="avatar-44" />
          <div>
            <div class="h2-title">Verifikasi Warga Blok D1</div>
            <div class="muted-sub">${escapeHtml(state.user?.email || "")}</div>
          </div>
        </div>
        <div class="row-gap-8">
          <button type="button" class="btn btn-outline btn-sm" data-action="open-install-modal">📲 Instal</button>
          <button type="button" class="btn btn-outline btn-sm" data-action="signout">Keluar</button>
        </div>
      </div>

      ${
        showPending
          ? `
        <div class="card border-gold stack-12">
          <div class="row-gap-10">
            <span class="badge-circle bg-gold-soft">⏳</span>
            <div>
              <div class="h3-title">Menunggu Persetujuan Bendahara</div>
              <div class="muted-sub">Rumah ${escapeHtml(req.requestedHouseId)} · ${escapeHtml(req.requesterName)}</div>
            </div>
          </div>
          <p class="body-muted">Permintaan akses Anda sudah masuk ke antrean Bendahara. Status akan diperbarui otomatis begitu disetujui.</p>
          <div class="row-gap-8">
            <button type="button" class="btn btn-primary flex-1" data-action="refresh-access">Periksa Status</button>
            <button type="button" class="btn btn-outline" data-action="edit-access-req">Ubah</button>
            <button type="button" class="btn btn-danger-outline" data-action="cancel-access-req">Batalkan</button>
          </div>
        </div>
      `
          : `
        ${
          req?.status === "rejected"
            ? `<div class="alert-error">Permintaan sebelumnya ditolak${req.reviewNote ? `: ${escapeHtml(req.reviewNote)}` : "."}</div>`
            : ""
        }
        <form id="accessRequestForm" class="card stack-14">
          <div>
            <div class="h3-title">Pilih Nomor Rumah Blok D1</div>
            <div class="muted-sub">Akun Google Anda akan dikaitkan khusus dengan 1 rumah setelah disetujui Bendahara.</div>
          </div>
          <label class="field-group">
            <span class="field-label">Nama Penghuni</span>
            <input type="text" name="residentName" class="input" required minlength="2" maxlength="40" value="${escapeHtml(reqName)}" placeholder="Masukkan nama panggilan / KK" />
          </label>
          <div class="field-group">
            <span class="field-label">Nomor Rumah (D1-01 s/d D1-21)</span>
            <div class="house-pick-grid">${houseCards}</div>
          </div>
          <button type="submit" class="btn btn-primary btn-block" ${!selectedHouse || state.mutating ? "disabled" : ""}>
            Ajukan Akses ke Bendahara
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
  const ownedHouse = ownedHouseIdFor(config, state.user?.uid);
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
            <span class="house-pill">${id}</span>
            <span class="fw-bold text-truncate">${escapeHtml(name)}</span>
            <span class="muted-sub">Lihat Buku Kas →</span>
          </button>
        `
          )
          .join("")
      : `<div class="muted-note">Rumah untuk akun Google ini belum terikat. Hubungi Bendahara.</div>`;

  const pinConfigured = Boolean(config.pinConfigured && config.pinHash);

  return `
    <div class="page-center">
      <div class="topbar-simple">
        <div class="row-gap-10">
          <img src="./assets/logo_blok_d1.png" alt="Logo" class="avatar-44" />
          <div>
            <div class="h2-title">Masuk Kas Blok D1</div>
            <div class="muted-sub">Terhubung: ${escapeHtml(state.user?.email || "")}</div>
          </div>
        </div>
        <div class="row-gap-8">
          <button type="button" class="btn btn-outline btn-sm" data-action="open-install-modal">📲 Instal</button>
          <button type="button" class="btn btn-outline btn-sm" data-action="signout">Keluar</button>
        </div>
      </div>

      ${
        isTreasurer
          ? `
        <div class="segmented-2 card-compact">
          <button type="button" class="seg-btn ${tab === "warga" ? "is-active" : ""}" data-action="login-tab" data-tab="warga">🏠 Pratinjau Warga</button>
          <button type="button" class="seg-btn ${tab === "bendahara" ? "is-active" : ""}" data-action="login-tab" data-tab="bendahara">🛡 Bendahara (PIN)</button>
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
            <div class="muted-sub">${pinConfigured ? "PIN sama dengan yang digunakan di aplikasi Android." : "PIN 6 angka mengamankan fitur edit kas & persetujuan warga."}</div>
          </div>
          ${state.pinError ? `<div class="alert-error">${escapeHtml(state.pinError)}</div>` : ""}
          <label class="field-group">
            <span class="field-label">PIN 6 Angka</span>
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
            ${pinConfigured ? "Buka Mode Bendahara" : "Simpan PIN & Masuk"}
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
            <p class="muted-sub">Tersedia khusus untuk akun Bendahara/Admin terverifikasi (${escapeHtml(state.user?.email || "")}).</p>
            <input type="password" name="newPin" class="input input-pin" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" required placeholder="PIN Baru (6 angka)" />
            <button type="submit" class="btn btn-gold btn-block">Simpan PIN Baru</button>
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
              ? `<input type="search" class="input" id="loginSearchInput" placeholder="Cari nomor rumah atau nama..." value="${escapeHtml(state.loginSearch || "")}" />`
              : ""
          }
          <div class="house-login-grid">${housesHtml}</div>
        </div>
      `
      }
    </div>
  `;
}

function renderTransactionRowHtml(tx, isBendahara) {
  const isExpense = tx.type === "EXPENSE";
  const isDues = tx.type === "DUES";
  const title = isDues
    ? `${tx.houseId || ""} · ${tx.residentName || "Warga"}`
    : tx.note || tx.category;
  const sub = isDues ? tx.note : tx.category;
  const badge = isExpense ? "KELUAR" : isDues ? "IURAN" : "MASUK";
  const badgeClass = isExpense ? "is-coral" : isDues ? "is-emerald" : "is-sky";

  return `
    <div class="tx-row" data-action="click-tx" data-txid="${escapeHtml(tx.txId)}">
      <div class="tx-avatar ${badgeClass}">${isExpense ? "↑" : "↓"}</div>
      <div class="tx-body">
        <div class="tx-title-row">
          <span class="fw-bold text-truncate">${escapeHtml(title)}</span>
          <span class="mini-tag ${badgeClass}">${badge}</span>
          ${tx.hasReceipt ? `<span class="mini-tag is-gold" title="Ada bukti foto">📎 Struk</span>` : ""}
        </div>
        <div class="muted-sub text-truncate">${escapeHtml(sub)}${tx.dateMillis ? ` · ${formatShortDate(tx.dateMillis)}` : ""}</div>
      </div>
      <div class="tx-amount ${isExpense ? "text-coral" : "text-emerald"}">
        ${isExpense ? "-" : "+"}${CurrencyFormat.formatRupiah(tx.amount)}
      </div>
    </div>
  `;
}

export function renderMainShellView(state) {
  const config = state.ledgerConfig || {};
  const summary = state.yearSummary || {};
  const monthDoc = state.monthDoc || { transactions: [] };
  const txs = monthDoc.transactions || [];
  const month = state.selectedMonth;
  const year = state.selectedYear;
  const monthShort = BlokD1Directory.monthNamesShort[month - 1];
  const monthFull = BlokD1Directory.monthNamesFull[month - 1];
  const isBendahara = state.sessionRole?.kind === "bendahara";
  const canSwitchRole = isUserAuthorizedTreasurer(config, state.user?.uid, state.user?.email);
  const roleLabel = isBendahara ? "Bendahara" : state.sessionRole?.houseId || "Warga";

  const balance = computeYearlyBalance(summary);
  const monthIncome = Number(summary.monthlyIncome?.[String(month)] || 0);
  const monthExpense = Number(summary.monthlyExpense?.[String(month)] || 0);
  const netCashflow = monthIncome - monthExpense;
  const paidCount = paidHousesCountForMonth(summary, month);
  const monthlyFee = Number(config.monthlyFee || BlokD1Directory.MONTHLY_FEE_IDR);
  const paymentInfo = config.paymentInfo || {};

  let tabContentHtml = "";

  if (state.activeTab === 0) {
    // TAB 0: RINGKASAN
    const hidden = state.balanceHidden;
    const netChipText = hidden
      ? "•••"
      : netCashflow > 0
        ? `+${CurrencyFormat.formatCompactRupiah(netCashflow)} ${monthShort}`
        : netCashflow < 0
          ? `${CurrencyFormat.formatCompactRupiah(netCashflow)} ${monthShort}`
          : `Impas ${monthShort}`;

    const monarchNetText = hidden
      ? "Rp •••••"
      : netCashflow > 0
        ? `+${CurrencyFormat.formatRupiah(netCashflow)}`
        : CurrencyFormat.formatRupiah(netCashflow);

    const totalFlow = Math.max(1, monthIncome + monthExpense);
    const incomePct = Math.round((monthIncome / totalFlow) * 100);
    const duesPct = Math.round((paidCount / 21) * 100);

    const quickActions = isBendahara
      ? [
          { label: "Catat Kas", icon: "+", cls: "qa-gold", action: "open-add-tx" },
          { label: "Tandai Iuran", icon: "✓", cls: "qa-emerald", action: "goto-tab", arg: "1" },
          { label: "Bagikan WA", icon: "↗", cls: "qa-sky", action: "share-text-report" },
          { label: "Panel Admin", icon: "⚙", cls: "qa-purple", action: "open-admin" }
        ]
      : [
          { label: paymentInfo.hasQris ? "Bayar QRIS" : "Rekening", icon: "⊞", cls: "qa-gold", action: "open-qris" },
          { label: "Konfirmasi", icon: "💬", cls: "qa-emerald", action: "confirm-wa" },
          { label: "21 Rumah", icon: "🏘", cls: "qa-purple", action: "goto-tab", arg: "1" },
          { label: "Mutasi", icon: "🧾", cls: "qa-sky", action: "goto-tab", arg: "2" }
        ];

    const pendingBanner =
      isBendahara && state.pendingAccessRequests.length > 0
        ? `
        <div class="card border-gold row-between-wrap">
          <div>
            <div class="fw-bold">${state.pendingAccessRequests.length} Permintaan Akses Warga Baru</div>
            <div class="muted-sub">Tinjau akun Google warga sebelum mereka dapat membuka buku kas.</div>
          </div>
          <button type="button" class="btn btn-primary btn-sm" data-action="open-approvals">Tinjau & Setujui</button>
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
            <div class="ann-item">
              <div class="row-between">
                <div class="row-gap-6">
                  ${a.pinned ? `<span class="mini-tag is-gold">📌 Disematkan</span>` : ""}
                  <span class="mini-tag is-sky">${escapeHtml(a.category || "Info")}</span>
                </div>
                ${
                  isBendahara
                    ? `
                  <div class="row-gap-4">
                    <button type="button" class="icon-btn-sm" data-action="edit-ann" data-id="${escapeHtml(a.id || a.docId)}" title="Edit">✎</button>
                    <button type="button" class="icon-btn-sm text-coral" data-action="del-ann" data-id="${escapeHtml(a.id || a.docId)}" title="Hapus">🗑</button>
                  </div>
                `
                    : ""
                }
              </div>
              <div class="fw-bold">${escapeHtml(a.title)}</div>
              <div class="body-muted">${escapeHtml(a.body)}</div>
              <div class="muted-sub">Oleh ${escapeHtml(a.authorName || "Bendahara")}</div>
            </div>
          `
            )
            .join("")
        : `<div class="muted-note">Belum ada pengumuman. Info jadwal kerja bakti, rapat, atau keamanan blok akan tampil di sini.</div>`;

    const recentTxsHtml =
      txs.length > 0
        ? txs.slice(0, 5).map((t) => renderTransactionRowHtml(t, isBendahara)).join("")
        : `<div class="muted-note">Belum ada mutasi tercatat untuk ${monthFull} ${year}.</div>`;

    tabContentHtml = `
      <div class="tab-stack">
        <div class="hero-card">
          <div class="hero-top">
            <div class="hero-left">
              <div class="row-gap-8">
                <span class="hero-pocket-pill">👛 Kantong Utama · ${year}</span>
                <button type="button" class="hero-eye-btn" data-action="toggle-balance-eye" title="Tampilkan / Sembunyikan Saldo">
                  ${hidden ? "🙈" : "👁"}
                </button>
              </div>
              <div class="hero-balance">${hidden ? "Rp ••••••••" : CurrencyFormat.formatRupiah(balance)}</div>
              <div class="row-gap-8">
                <span class="hero-net-chip ${netCashflow >= 0 ? "is-pos" : "is-neg"}">${netChipText}</span>
                <span class="hero-fee-label">Iuran ${CurrencyFormat.formatCompactRupiah(monthlyFee)}/bln</span>
              </div>
            </div>
            ${renderHeroProgressRingSvg(paidCount)}
          </div>

          <div class="hero-pockets-grid">
            <div class="hero-mini-pocket">
              <span class="pocket-arrow is-in">↓</span>
              <div>
                <div class="pocket-label">Kantong Masuk (${monthShort})</div>
                <div class="pocket-val">${hidden ? "Rp •••••" : CurrencyFormat.formatRupiah(monthIncome)}</div>
              </div>
            </div>
            <div class="hero-mini-pocket">
              <span class="pocket-arrow is-out">↑</span>
              <div>
                <div class="pocket-label">Kantong Keluar (${monthShort})</div>
                <div class="pocket-val">${hidden ? "Rp •••••" : CurrencyFormat.formatRupiah(monthExpense)}</div>
              </div>
            </div>
          </div>

          <div class="hero-cta-row">
            <button type="button" class="btn btn-gold flex-1" data-action="share-text-report">↗ Bagikan Rekap</button>
            ${
              canSwitchRole
                ? `<button type="button" class="btn btn-glass flex-1" data-action="switch-role">⇄ Ganti Mode</button>`
                : ""
            }
          </div>
        </div>

        <div class="quick-actions-grid">
          ${quickActions
            .map(
              (qa) => `
            <button type="button" class="qa-btn" data-action="${qa.action}" ${qa.arg ? `data-arg="${qa.arg}"` : ""}>
              <span class="qa-circle ${qa.cls}">${qa.icon}</span>
              <span class="qa-label">${qa.label}</span>
            </button>
          `
            )
            .join("")}
        </div>

        <div class="monarch-grid">
          <button type="button" class="card monarch-widget" data-action="goto-tab" data-arg="1">
            <div class="row-between w-full">
              <span class="muted-sub fw-bold">Iuran ${monthShort}</span>
              <span class="text-emerald">✓</span>
            </div>
            <div class="monarch-val">${paidCount} / 21 Rumah</div>
            <div class="progress-track"><div class="progress-fill is-emerald" style="width:${duesPct}%"></div></div>
            <div class="muted-sub">${CurrencyFormat.formatCompactRupiah(paidCount * monthlyFee)} dr ${CurrencyFormat.formatCompactRupiah(21 * monthlyFee)}</div>
          </button>

          <button type="button" class="card monarch-widget" data-action="goto-tab" data-arg="2">
            <div class="row-between w-full">
              <span class="muted-sub fw-bold">Arus Kas ${monthShort}</span>
              <span class="${netCashflow >= 0 ? "text-emerald" : "text-coral"}">${netCashflow >= 0 ? "↗" : "↘"}</span>
            </div>
            <div class="monarch-val ${netCashflow > 0 ? "text-emerald" : netCashflow < 0 ? "text-coral" : ""}">${monarchNetText}</div>
            <div class="progress-track"><div class="progress-fill ${netCashflow >= 0 ? "is-emerald" : "is-coral"}" style="width:${incomePct}%"></div></div>
            <div class="muted-sub">+${hidden ? "•••" : CurrencyFormat.formatCompactRupiah(monthIncome)} · -${hidden ? "•••" : CurrencyFormat.formatCompactRupiah(monthExpense)}</div>
          </button>
        </div>

        <div class="card install-banner-card">
          <div class="row-between-wrap">
            <div class="row-gap-10">
              <img src="./assets/logo_blok_d1.png" alt="Logo" class="avatar-38" />
              <div>
                <div class="fw-bold">Instal Aplikasi Kas Blok D1</div>
                <div class="muted-sub">Pasang versi Web App ke Layar Utama atau unduh file APK Android.</div>
              </div>
            </div>
            ${resolveInstallBannerButton(state)}
          </div>
        </div>

        ${pendingBanner}

        <div class="card stack-12">
          <div class="row-between">
            <div class="row-gap-10">
              <span class="badge-circle bg-gold-soft">📢</span>
              <div>
                <div class="h3-title">Papan Pengumuman Blok D1</div>
                <div class="muted-sub">${annList.length} info untuk warga</div>
              </div>
            </div>
            ${
              isBendahara
                ? `<button type="button" class="btn btn-outline btn-sm" data-action="new-ann">+ Buat</button>`
                : ""
            }
          </div>
          ${annHtml}
        </div>

        <div class="stack-10">
          <div class="row-between-wrap">
            <div class="h3-title">Analisis Keuangan</div>
            <div class="segmented-mini">
              <button type="button" class="seg-mini-btn ${state.chartMode === "BAR" ? "is-active" : ""}" data-action="chart-mode" data-mode="BAR">Arus Kas</button>
              <button type="button" class="seg-mini-btn ${state.chartMode === "DONUT" ? "is-active" : ""}" data-action="chart-mode" data-mode="DONUT">Komposisi</button>
            </div>
          </div>
          <div class="card">
            ${
              state.chartMode === "BAR"
                ? renderMonthlyBarChartHtml(summary.monthlyIncome, summary.monthlyExpense, month, hidden)
                : `
                <div class="row-between" style="margin-bottom:10px">
                  <span class="fw-bold">Komposisi Kantong</span>
                  <div class="segmented-mini">
                    <button type="button" class="seg-mini-btn ${state.donutMode === "EXPENSE" ? "is-active" : ""}" data-action="donut-mode" data-mode="EXPENSE">Keluar</button>
                    <button type="button" class="seg-mini-btn ${state.donutMode === "FUNDS" ? "is-active" : ""}" data-action="donut-mode" data-mode="FUNDS">Dana</button>
                  </div>
                </div>
                ${renderDonutChartHtml(summary, state.donutMode, hidden)}
              `
            }
          </div>
        </div>

        <div class="card stack-12">
          <div class="row-between">
            <div class="h3-title">Mutasi Terbaru · ${monthShort}</div>
            <button type="button" class="btn-link" data-action="goto-tab" data-arg="2">Semua →</button>
          </div>
          <div class="stack-8">${recentTxsHtml}</div>
        </div>

        <div class="card stack-10">
          <div class="row-between">
            <div>
              <div class="h3-title">Info Pembayaran Iuran</div>
              <div class="muted-sub">Transfer Bank / E-Wallet / QRIS Blok D1</div>
            </div>
            <button type="button" class="btn btn-gold btn-sm" data-action="open-qris">Lihat QRIS</button>
          </div>
          ${
            paymentInfo.bankName || paymentInfo.accountNumber
              ? `<div class="muted-sub">${escapeHtml(paymentInfo.bankName)} · <strong>${escapeHtml(paymentInfo.accountNumber)}</strong> ${paymentInfo.accountHolder ? `a.n ${escapeHtml(paymentInfo.accountHolder)}` : ""}</div>`
              : `<div class="muted-sub">Ketuk Lihat QRIS untuk detail pembayaran atau pengaturan Bendahara.</div>`
          }
        </div>
      </div>
    `;
  } else if (state.activeTab === 1) {
    // TAB 1: IURAN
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
      bodyHtml = `<div class="stack-8">${filtered
        .map(([id, name]) => {
          const paid = isHousePaidInYear(summary, id, month);
          const dots = BlokD1Directory.monthNamesShort
            .map((_, idx) => {
              const p = isHousePaidInYear(summary, id, idx + 1);
              return `<span class="dot-12 ${p ? "is-paid" : ""} ${idx + 1 === month ? "is-cur" : ""}"></span>`;
            })
            .join("");
          return `
            <div class="card dues-row" data-action="open-house" data-house="${id}">
              <div class="house-avatar ${paid ? "is-paid" : ""}">${formatHouseMonogram(id)}</div>
              <div class="tx-body">
                <div class="row-gap-6">
                  <span class="house-pill">${id}</span>
                  <span class="fw-bold text-truncate">${escapeHtml(name)}</span>
                </div>
                <div class="dots-strip">${dots}</div>
              </div>
              <div class="row-gap-6">
                <span class="pill ${paid ? "pill-emerald" : "pill-muted"}">${paid ? "Lunas" : "Belum"}</span>
                ${
                  isBendahara
                    ? `<button type="button" class="btn btn-sm ${paid ? "btn-outline" : "btn-emerald"}" data-action="quick-toggle-dues" data-house="${id}" data-name="${escapeHtml(name)}" data-mark="${paid ? "0" : "1"}">${paid ? "Batal" : "Tandai"}</button>`
                    : ""
                }
              </div>
            </div>
          `;
        })
        .join("")}</div>`;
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
                    <span class="muted-sub text-truncate">${escapeHtml(name)}</span>
                    <span class="denah-status">${paid ? "✓ Lunas" : "Belum"}</span>
                  </button>
                `;
              })
              .join("")}
          </div>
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
                  <button type="button" class="matrix-cell ${paid ? "is-paid" : ""}" ${isBendahara ? `data-action="matrix-toggle" data-house="${id}" data-name="${escapeHtml(name)}" data-month="${m}" data-mark="${paid ? "0" : "1"}"` : `data-action="open-house" data-house="${id}"`}>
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
                <div class="muted-sub text-truncate">${escapeHtml(name)}</div>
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
    } else {
      // ACTIVITY (Splitwise feed)
      const events = [];
      for (const tx of txs) {
        events.push({
          title: tx.type === "DUES" ? `${tx.houseId} (${tx.residentName}) membayar iuran` : `${tx.category}: ${tx.note || "Mutasi kas"}`,
          sub: `${tx.dateMillis ? formatShortDate(tx.dateMillis) : monthFull} · ${CurrencyFormat.formatRupiah(tx.amount)}`,
          isOut: tx.type === "EXPENSE",
          ts: Number(tx.dateMillis || 0)
        });
      }
      for (const h of state.tenantHistory || []) {
        events.push({
          title: `Arsip Penghuni ${h.houseId}: ${h.residentName}`,
          sub: h.periodLabel || h.note || "Perubahan penghuni",
          isOut: false,
          ts: Number(h.movedOutMillis || 0)
        });
      }
      events.sort((a, b) => b.ts - a.ts);
      bodyHtml = `<div class="card stack-10">${
        events.length > 0
          ? events
              .slice(0, 40)
              .map(
                (ev) => `
              <div class="activity-row">
                <span class="tx-avatar ${ev.isOut ? "is-coral" : "is-emerald"}">${ev.isOut ? "↑" : "✓"}</span>
                <div>
                  <div class="fw-bold">${escapeHtml(ev.title)}</div>
                  <div class="muted-sub">${escapeHtml(ev.sub)}</div>
                </div>
              </div>
            `
              )
              .join("")
          : `<div class="muted-note">Belum ada aktivitas anggota di periode ini.</div>`
      }</div>`;
    }

    tabContentHtml = `
      <div class="tab-stack">
        <div class="chip-row">
          <button type="button" class="chip ${viewMode === "LIST" ? "is-active" : ""}" data-action="dues-view" data-mode="LIST">☰ Daftar</button>
          <button type="button" class="chip ${viewMode === "GRID" ? "is-active" : ""}" data-action="dues-view" data-mode="GRID">⊞ Denah</button>
          <button type="button" class="chip ${viewMode === "MATRIX" ? "is-active" : ""}" data-action="dues-view" data-mode="MATRIX">📅 Matriks</button>
          <button type="button" class="chip ${viewMode === "ACTIVITY" ? "is-active" : ""}" data-action="dues-view" data-mode="ACTIVITY">🕒 Aktivitas</button>
        </div>

        <div class="card dues-summary-bar">
          <div>
            <div class="muted-sub">Koleksi Iuran ${monthFull} ${year}</div>
            <div class="h3-title">${paidCount} / 21 Rumah Lunas</div>
          </div>
          <div class="text-right">
            <div class="fw-bold text-emerald">${CurrencyFormat.formatRupiah(paidCount * monthlyFee)}</div>
            <div class="muted-sub">dari ${CurrencyFormat.formatRupiah(21 * monthlyFee)}</div>
          </div>
        </div>

        ${
          viewMode === "LIST"
            ? `
          <div class="row-between-wrap">
            <input type="search" id="duesSearchInput" class="input flex-1" placeholder="Cari rumah, nama, no HP..." value="${escapeHtml(state.duesSearch || "")}" />
            <div class="chip-row">
              <button type="button" class="chip ${filter === "ALL" ? "is-active" : ""}" data-action="dues-filter" data-filter="ALL">Semua</button>
              <button type="button" class="chip ${filter === "PAID" ? "is-active" : ""}" data-action="dues-filter" data-filter="PAID">Lunas</button>
              <button type="button" class="chip ${filter === "UNPAID" ? "is-active" : ""}" data-action="dues-filter" data-filter="UNPAID">Belum</button>
            </div>
          </div>
        `
            : ""
        }

        ${bodyHtml}
      </div>
    `;
  } else if (state.activeTab === 2) {
    // TAB 2: MUTASI
    const fType = state.txFilterType || "ALL";
    const q = (state.txSearch || "").trim().toLowerCase();
    const filteredTxs = txs.filter((tx) => {
      if (fType !== "ALL" && tx.type !== fType) return false;
      if (q) {
        const hay = `${tx.category} ${tx.note} ${tx.houseId} ${tx.residentName}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
    const fInc = filteredTxs.filter((t) => t.type !== "EXPENSE").reduce((a, t) => a + Number(t.amount || 0), 0);
    const fExp = filteredTxs.filter((t) => t.type === "EXPENSE").reduce((a, t) => a + Number(t.amount || 0), 0);
    const fNet = fInc - fExp;

    const groups = new Map();
    for (const tx of filteredTxs) {
      const lbl = formatDayGroupLabel(tx.dateMillis);
      if (!groups.has(lbl)) groups.set(lbl, []);
      groups.get(lbl).push(tx);
    }

    const groupedHtml =
      filteredTxs.length > 0
        ? Array.from(groups.entries())
            .map(
              ([dayLabel, items]) => `
            <div class="stack-8">
              <div class="day-group-label">${escapeHtml(dayLabel)}</div>
              <div class="card stack-10">
                ${items.map((tx) => renderTransactionRowHtml(tx, isBendahara)).join("")}
              </div>
            </div>
          `
            )
            .join("")
        : `<div class="card muted-note">Belum ada transaksi yang sesuai filter untuk ${monthFull} ${year}.</div>`;

    tabContentHtml = `
      <div class="tab-stack">
        <div class="card row-between-wrap">
          <div>
            <div class="muted-sub">Ringkasan Mutasi Terfilter (${filteredTxs.length})</div>
            <div class="fw-bold">
              <span class="text-emerald">+${CurrencyFormat.formatRupiah(fInc)}</span> ·
              <span class="text-coral">-${CurrencyFormat.formatRupiah(fExp)}</span>
            </div>
          </div>
          <div class="pill ${fNet >= 0 ? "pill-emerald" : "pill-coral"}">
            Selisih ${fNet >= 0 ? "+" : ""}${CurrencyFormat.formatRupiah(fNet)}
          </div>
        </div>

        <input type="search" id="txSearchInput" class="input" placeholder="Cari kategori, catatan, atau nomor rumah..." value="${escapeHtml(state.txSearch || "")}" />

        <div class="chip-row">
          <button type="button" class="chip ${fType === "ALL" ? "is-active" : ""}" data-action="tx-filter" data-type="ALL">Semua</button>
          <button type="button" class="chip ${fType === "DUES" ? "is-active" : ""}" data-action="tx-filter" data-type="DUES">Iuran</button>
          <button type="button" class="chip ${fType === "OTHER_INCOME" ? "is-active" : ""}" data-action="tx-filter" data-type="OTHER_INCOME">Pemasukan</button>
          <button type="button" class="chip ${fType === "EXPENSE" ? "is-active" : ""}" data-action="tx-filter" data-type="EXPENSE">Pengeluaran</button>
        </div>

        ${groupedHtml}
      </div>
    `;
  } else {
    // TAB 3: LAPORAN & AKUN
    const subTab = state.reportsSubTab || 0;
    const unpaidCount = 21 - paidCount;

    if (subTab === 0) {
      tabContentHtml = `
        <div class="tab-stack">
          <div class="segmented-2">
            <button type="button" class="seg-btn is-active" data-action="reports-subtab" data-sub="0">Laporan Kas</button>
            <button type="button" class="seg-btn" data-action="reports-subtab" data-sub="1">${isBendahara ? "Panel & Pengaturan" : "Akun & Pengaturan"}</button>
          </div>

          <div class="card stack-10">
            <div class="row-between">
              <div>
                <div class="h3-title">Laporan Posisi Kas</div>
                <div class="muted-sub">Periode ${monthFull} ${year} · ${txs.length} mutasi</div>
              </div>
              <span class="pill pill-emerald">Tersinkron</span>
            </div>
            <div class="divider"></div>
            <div class="section-cap">REKONSILIASI TAHUNAN (${year})</div>
            <div class="report-line"><span>Saldo Awal Tahun (${year})</span><strong>${CurrencyFormat.formatRupiah(summary.openingBalance || 0)}</strong></div>
            <div class="report-line"><span>(+) Total Iuran Wajib</span><strong class="text-emerald">${CurrencyFormat.formatRupiah(summary.totalDuesIncome || 0)}</strong></div>
            <div class="report-line"><span>(+) Total Pemasukan Lain</span><strong class="text-emerald">${CurrencyFormat.formatRupiah(summary.totalOtherIncome || 0)}</strong></div>
            <div class="report-line"><span>(-) Total Pengeluaran</span><strong class="text-coral">${CurrencyFormat.formatRupiah(summary.totalExpense || 0)}</strong></div>
            <div class="divider"></div>
            <div class="report-line"><span>Saldo Kas Terkini</span><strong class="text-gold-dark">${CurrencyFormat.formatRupiah(balance)}</strong></div>

            <div class="section-cap" style="margin-top:6px">RINGKASAN BULAN ${monthFull.toUpperCase()}</div>
            <div class="report-line"><span>Pemasukan (${monthFull})</span><strong class="text-emerald">${CurrencyFormat.formatRupiah(monthIncome)}</strong></div>
            <div class="report-line"><span>Pengeluaran (${monthFull})</span><strong class="text-coral">${CurrencyFormat.formatRupiah(monthExpense)}</strong></div>
            <div class="report-line"><span>Arus Kas Bersih (${monthFull})</span><strong class="${netCashflow >= 0 ? "text-emerald" : "text-coral"}">${CurrencyFormat.formatRupiah(netCashflow)}</strong></div>
            <div class="report-line"><span>Kepatuhan Iuran (${monthFull})</span><strong>${paidCount} / 21 Rumah</strong></div>
          </div>

          <div class="card stack-10">
            <div class="h3-title">Distribusi & Ekspor Laporan</div>
            <div class="muted-sub">Bagikan rekap teks ke WhatsApp warga atau cetak / simpan sebagai dokumen PDF resmi.</div>
            <div class="row-gap-10">
              <button type="button" class="btn btn-primary flex-1" data-action="share-text-report">↗ Bagikan Teks</button>
              <button type="button" class="btn btn-outline flex-1" data-action="print-pdf-report">📄 Cetak / PDF</button>
            </div>
          </div>

          <div class="card">
            ${renderMonthlyBarChartHtml(summary.monthlyIncome, summary.monthlyExpense, month, state.balanceHidden)}
          </div>
          <div class="card">
            ${renderDonutChartHtml(summary, state.donutMode, state.balanceHidden)}
          </div>
        </div>
      `;
    } else {
      const themeMode = state.themeMode || "SYSTEM";
      tabContentHtml = `
        <div class="tab-stack">
          <div class="segmented-2">
            <button type="button" class="seg-btn" data-action="reports-subtab" data-sub="0">Laporan Kas</button>
            <button type="button" class="seg-btn is-active" data-action="reports-subtab" data-sub="1">${isBendahara ? "Panel & Pengaturan" : "Akun & Pengaturan"}</button>
          </div>

          ${
            isBendahara
              ? `
            <div class="card stack-12">
              <div class="row-gap-10">
                <span class="badge-circle bg-sky-soft">🛡</span>
                <div>
                  <div class="h3-title">Panel Administrasi Bendahara</div>
                  <div class="muted-sub">Kontrol buku kas, akses warga & rekening</div>
                </div>
              </div>

              <div class="xero-queue-grid">
                <button type="button" class="xero-tile ${state.pendingAccessRequests.length > 0 ? "is-gold" : ""}" data-action="open-approvals">
                  <span class="muted-sub">Persetujuan</span>
                  <strong>${state.pendingAccessRequests.length} Antri</strong>
                </button>
                <button type="button" class="xero-tile ${unpaidCount > 0 ? "is-coral" : "is-emerald"}" data-action="share-unpaid-wa">
                  <span class="muted-sub">Tagihan ${monthFull}</span>
                  <strong>${unpaidCount} Belum</strong>
                </button>
                <button type="button" class="xero-tile ${paymentInfo.bankName || paymentInfo.hasQris ? "is-emerald" : "is-gold"}" data-action="open-edit-payment">
                  <span class="muted-sub">QRIS & Bank</span>
                  <strong>${paymentInfo.bankName || paymentInfo.hasQris ? "Aktif" : "Atur"}</strong>
                </button>
              </div>

              <div class="divider"></div>
              <div class="section-cap">OPERASIONAL & WARGA</div>
              <button type="button" class="console-row" data-action="open-approvals"><span>Persetujuan Akses Warga (${state.pendingAccessRequests.length})</span><span>›</span></button>
              <button type="button" class="console-row" data-action="open-edit-payment"><span>Atur Rekening Bank & Foto QRIS</span><span>›</span></button>
              <button type="button" class="console-row" data-action="sync-directory"><span>Sinkron Daftar 21 Kontak Default</span><span>›</span></button>

              <div class="section-cap">BUKU BESAR & TARIF</div>
              <button type="button" class="console-row" data-action="open-simple-modal" data-modal="opening-balance"><span>Saldo Awal Tahun ${year} (${CurrencyFormat.formatRupiah(summary.openingBalance || 0)})</span><span>›</span></button>
              <button type="button" class="console-row" data-action="open-simple-modal" data-modal="monthly-fee"><span>Nominal Iuran Bulanan (${CurrencyFormat.formatRupiah(monthlyFee)})</span><span>›</span></button>

              <div class="section-cap">TATA KELOLA & KEAMANAN</div>
              <button type="button" class="console-row" data-action="open-simple-modal" data-modal="treasurer-mgmt"><span>Bendahara & Cadangan (${escapeHtml(config.treasurerName || "Bendahara")})</span><span>›</span></button>
              <button type="button" class="console-row" data-action="open-simple-modal" data-modal="change-pin"><span>Ubah PIN Bendahara (6 Angka)</span><span>›</span></button>
            </div>
          `
              : ""
          }

          <div class="card stack-12">
            <div class="h3-title">Instal Aplikasi & Pembaruan</div>
            <div class="muted-sub">Pasang Kas Blok D1 ke layar utama HP/laptop atau unduh aplikasi Android APK.</div>
            <div class="row-gap-8">
              <button type="button" class="btn btn-gold flex-1" data-action="open-install-modal">📲 Instal Aplikasi</button>
              ${
                isBendahara
                  ? `<button type="button" class="btn btn-outline" data-action="open-simple-modal" data-modal="app-update">Atur Link APK</button>`
                  : ""
              }
            </div>
          </div>

          <div class="card stack-10">
            <div class="h3-title">Tampilan Aplikasi</div>
            <div class="chip-row">
              <button type="button" class="chip ${themeMode === "SYSTEM" ? "is-active" : ""}" data-action="set-theme" data-theme="SYSTEM">🌓 Sistem</button>
              <button type="button" class="chip ${themeMode === "LIGHT" ? "is-active" : ""}" data-action="set-theme" data-theme="LIGHT">☀ Terang</button>
              <button type="button" class="chip ${themeMode === "DARK" ? "is-active" : ""}" data-action="set-theme" data-theme="DARK">🌙 Gelap</button>
            </div>
          </div>

          <div class="card stack-10">
            <div class="h3-title">Akun Google & Keamanan</div>
            <div class="muted-sub">Masuk sebagai: <strong>${escapeHtml(state.user?.email || "")}</strong> · Mode: <strong>${escapeHtml(roleLabel)}</strong></div>
            <div class="row-gap-8">
              <button type="button" class="btn btn-outline flex-1" data-action="open-privacy">Kebijakan Privasi</button>
              <button type="button" class="btn btn-danger-outline flex-1" data-action="signout">Keluar Akun</button>
            </div>
          </div>
        </div>
      `;
    }
  }

  return `
    <div class="app-shell">
      <header class="compact-header">
        <div class="compact-header-inner">
          <div class="header-brand">
            <img src="./assets/logo_blok_d1.png" alt="Logo Kas Blok D1" class="avatar-38" />
            <div class="min-w-0">
              <div class="brand-title">Kas Blok D1</div>
              <button type="button" class="role-badge ${isBendahara ? "is-gold" : ""}" ${canSwitchRole ? `data-action="switch-role"` : ""}>
                🔒 ${escapeHtml(roleLabel)}
              </button>
            </div>
          </div>

          <div class="header-controls">
            <button type="button" class="btn btn-gold btn-xs hide-xs" data-action="open-install-modal" title="Instal Aplikasi">📲 Instal</button>
            <div class="period-pill">
              <button type="button" class="period-step" data-action="step-month" data-delta="-1" aria-label="Bulan sebelumnya">‹</button>
              <button type="button" class="period-center" data-action="open-period-picker">📅 ${monthShort} ${year}</button>
              <button type="button" class="period-step" data-action="step-month" data-delta="1" aria-label="Bulan berikutnya">›</button>
            </div>
            <button type="button" class="icon-btn" data-action="open-admin" aria-label="Pengaturan & Akun">⚙</button>
          </div>
        </div>
      </header>

      <div class="shell-body">
        <aside class="nav-rail" aria-label="Navigasi utama">
          <button type="button" class="rail-item ${state.activeTab === 0 ? "is-active" : ""}" data-action="goto-tab" data-arg="0"><span>🏠</span><span>Ringkasan</span></button>
          <button type="button" class="rail-item ${state.activeTab === 1 ? "is-active" : ""}" data-action="goto-tab" data-arg="1"><span>✓</span><span>Iuran</span></button>
          <button type="button" class="rail-item ${state.activeTab === 2 ? "is-active" : ""}" data-action="goto-tab" data-arg="2"><span>💳</span><span>Mutasi</span></button>
          <button type="button" class="rail-item ${state.activeTab === 3 ? "is-active" : ""}" data-action="goto-tab" data-arg="3"><span>📄</span><span>Laporan</span></button>
        </aside>

        <main class="shell-main">${tabContentHtml}</main>
      </div>

      ${
        isBendahara && state.activeTab === 2
          ? `<button type="button" class="fab-add" data-action="open-add-tx">+ Catat Kas</button>`
          : ""
      }

      <nav class="bottom-nav" aria-label="Navigasi bawah">
        <button type="button" class="bnav-item ${state.activeTab === 0 ? "is-active" : ""}" data-action="goto-tab" data-arg="0">
          <span class="bnav-pill">🏠</span><span class="bnav-lbl">Ringkasan</span>
        </button>
        <button type="button" class="bnav-item ${state.activeTab === 1 ? "is-active" : ""}" data-action="goto-tab" data-arg="1">
          <span class="bnav-pill">✓</span><span class="bnav-lbl">Iuran</span>
        </button>
        <button type="button" class="bnav-item ${state.activeTab === 2 ? "is-active" : ""}" data-action="goto-tab" data-arg="2">
          <span class="bnav-pill">💳</span><span class="bnav-lbl">Mutasi</span>
        </button>
        <button type="button" class="bnav-item ${state.activeTab === 3 ? "is-active" : ""}" data-action="goto-tab" data-arg="3">
          <span class="bnav-pill">📄</span><span class="bnav-lbl">Laporan</span>
        </button>
      </nav>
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
