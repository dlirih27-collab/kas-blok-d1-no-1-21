import { BlokD1Directory, CurrencyFormat, escapeHtml, formatShortDate, PhoneFormat } from "./directory.js";
import { icon } from "./icons.js";
import { isHousePaidInYear } from "./repository.js";

function sortIndicator(currentSort, currentDir, targetCol) {
  if (currentSort !== targetCol) return `<span class="sort-icon is-idle">${icon("arrow-up-down", "", 13)}</span>`;
  return `<span class="sort-icon is-active">${currentDir === "asc" ? "↑" : "↓"}</span>`;
}

function renderPaginationControls(totalItems, page, pageSize, scopePrefix) {
  const totalPages = Math.max(1, Math.ceil(totalItems / pageSize));
  const safePage = Math.min(Math.max(1, page), totalPages);
  const start = totalItems === 0 ? 0 : (safePage - 1) * pageSize + 1;
  const end = Math.min(totalItems, safePage * pageSize);

  const pageButtons = [];
  for (let p = 1; p <= totalPages; p++) {
    if (totalPages <= 7 || p === 1 || p === totalPages || Math.abs(p - safePage) <= 1) {
      pageButtons.push(
        `<button type="button" class="btn btn-xs ${p === safePage ? "btn-primary" : "btn-ghost"}" data-action="${scopePrefix}-page" data-page="${p}">${p}</button>`
      );
    } else if (
      (p === 2 && safePage > 3) ||
      (p === totalPages - 1 && safePage < totalPages - 2)
    ) {
      pageButtons.push(`<span class="muted-sub" style="padding:0 4px">…</span>`);
    }
  }

  return `
    <div class="table-footer">
      <div class="muted-sub">Menampilkan <strong>${start}–${end}</strong> dari <strong>${totalItems}</strong> data</div>
      <div class="pagination-controls">
        <button type="button" class="btn btn-outline btn-xs" data-action="${scopePrefix}-page" data-page="${safePage - 1}" ${safePage <= 1 ? "disabled" : ""}>
          ${icon("chevron-left", "", 14)} Sebelumnya
        </button>
        <div class="page-numbers">${pageButtons.join("")}</div>
        <button type="button" class="btn btn-outline btn-xs" data-action="${scopePrefix}-page" data-page="${safePage + 1}" ${safePage >= totalPages ? "disabled" : ""}>
          Berikutnya ${icon("chevron-right", "", 14)}
        </button>
      </div>
    </div>
  `;
}

export function getFilteredSortedTransactions(txs, { filterType, filterCategory, search, sortBy, sortDir }) {
  const q = String(search || "").trim().toLowerCase();
  const list = (txs || []).filter((tx) => {
    if (filterType && filterType !== "ALL" && tx.type !== filterType) return false;
    if (filterCategory && filterCategory !== "ALL" && tx.category !== filterCategory) return false;
    if (q) {
      const hay = `${tx.category || ""} ${tx.note || ""} ${tx.houseId || ""} ${tx.residentName || ""}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  const dir = sortDir === "asc" ? 1 : -1;
  list.sort((a, b) => {
    if (sortBy === "amount") {
      return (Number(a.amount || 0) - Number(b.amount || 0)) * dir;
    }
    if (sortBy === "category") {
      return String(a.category || "").localeCompare(String(b.category || "")) * dir;
    }
    if (sortBy === "type") {
      return String(a.type || "").localeCompare(String(b.type || "")) * dir;
    }
    return (Number(a.dateMillis || 0) - Number(b.dateMillis || 0)) * dir;
  });
  return list;
}

export function renderRecentTransactionsTable(txs, { isBendahara, balanceHidden }) {
  const items = (txs || []).slice(0, 6);
  if (items.length === 0) {
    return `
      <div class="empty-state">
        <div class="empty-icon">${icon("arrow-left-right", "", 22)}</div>
        <div class="fw-semibold">Belum ada transaksi tercatat</div>
        <div class="muted-sub">Mutasi iuran warga, pemasukan, dan pengeluaran akan muncul otomatis di sini.</div>
      </div>
    `;
  }

  const rowsHtml = items
    .map((tx) => {
      const isExpense = tx.type === "EXPENSE";
      const isDues = tx.type === "DUES";
      const desc = isDues ? `${tx.houseId || ""} · ${tx.residentName || "Warga"}` : tx.note || tx.category;
      const jenisBadge = isExpense
        ? `<span class="badge badge-danger">Pengeluaran</span>`
        : isDues
          ? `<span class="badge badge-success">Iuran</span>`
          : `<span class="badge badge-info">Pemasukan</span>`;
      const statusBadge = tx.hasReceipt
        ? `<span class="badge badge-warning">${icon("paperclip", "", 11)} Struk</span>`
        : `<span class="badge badge-neutral">Tercatat</span>`;
      const amountStr = balanceHidden
        ? "Rp •••••"
        : `${isExpense ? "-" : "+"}${CurrencyFormat.formatRupiah(tx.amount)}`;

      return `
        <tr class="table-row-clickable" data-action="click-tx" data-txid="${escapeHtml(tx.txId)}" data-month="${tx._month || ""}">
          <td class="cell-nowrap muted-sub">${tx.dateMillis ? formatShortDate(tx.dateMillis) : "-"}</td>
          <td>
            <div class="fw-semibold text-truncate" style="max-width:240px">${escapeHtml(desc)}</div>
            ${isDues && tx.note ? `<div class="muted-xs text-truncate">${escapeHtml(tx.note)}</div>` : ""}
          </td>
          <td><span class="cat-pill">${escapeHtml(tx.category || "-")}</span></td>
          <td>${jenisBadge}</td>
          <td class="text-right cell-nowrap fw-bold ${isExpense ? "text-danger" : "text-success"}">${amountStr}</td>
          <td>${statusBadge}</td>
        </tr>
      `;
    })
    .join("");

  const mobileCards = items
    .map((tx) => {
      const isExpense = tx.type === "EXPENSE";
      const isDues = tx.type === "DUES";
      const desc = isDues ? `${tx.houseId || ""} · ${tx.residentName || "Warga"}` : tx.note || tx.category;
      const amountStr = balanceHidden
        ? "Rp •••••"
        : `${isExpense ? "-" : "+"}${CurrencyFormat.formatRupiah(tx.amount)}`;
      return `
        <div class="mobile-list-card" data-action="click-tx" data-txid="${escapeHtml(tx.txId)}" data-month="${tx._month || ""}">
          <div class="row-between">
            <span class="badge ${isExpense ? "badge-danger" : isDues ? "badge-success" : "badge-info"}">
              ${isExpense ? "Pengeluaran" : isDues ? "Iuran" : "Pemasukan"}
            </span>
            <span class="muted-xs">${tx.dateMillis ? formatShortDate(tx.dateMillis) : "-"}</span>
          </div>
          <div class="row-between" style="margin-top:6px">
            <div class="min-w-0">
              <div class="fw-semibold text-truncate">${escapeHtml(desc)}</div>
              <div class="muted-xs">${escapeHtml(tx.category || "-")}</div>
            </div>
            <div class="fw-bold ${isExpense ? "text-danger" : "text-success"} cell-nowrap">${amountStr}</div>
          </div>
        </div>
      `;
    })
    .join("");

  return `
    <div class="table-responsive desktop-only-table">
      <table class="saas-table">
        <thead>
          <tr>
            <th>Tanggal</th>
            <th>Keterangan</th>
            <th>Kategori</th>
            <th>Jenis</th>
            <th class="text-right">Nominal</th>
            <th>Status</th>
          </tr>
        </thead>
        <tbody>${rowsHtml}</tbody>
      </table>
    </div>
    <div class="mobile-cards-list">${mobileCards}</div>
  `;
}

export function renderFullTransactionsTable({
  txs,
  periodScope,
  selectedMonth,
  selectedYear,
  filterType,
  filterCategory,
  search,
  sortBy,
  sortDir,
  page,
  pageSize,
  isBendahara,
  balanceHidden,
  loading
}) {
  const categories = Array.from(
    new Set([
      "Iuran Warga",
      ...BlokD1Directory.otherIncomeCategories,
      ...BlokD1Directory.expenseCategories,
      ...(txs || []).map((t) => t.category).filter(Boolean)
    ])
  );

  const filtered = getFilteredSortedTransactions(txs, {
    filterType,
    filterCategory,
    search,
    sortBy,
    sortDir
  });

  const totalPages = Math.max(1, Math.ceil(filtered.length / pageSize));
  const safePage = Math.min(Math.max(1, page), totalPages);
  const pageItems = filtered.slice((safePage - 1) * pageSize, safePage * pageSize);

  const totalInc = filtered.filter((t) => t.type !== "EXPENSE").reduce((a, t) => a + Number(t.amount || 0), 0);
  const totalExp = filtered.filter((t) => t.type === "EXPENSE").reduce((a, t) => a + Number(t.amount || 0), 0);

  let tableBodySection = "";
  if (loading) {
    tableBodySection = `
      <div class="skeleton-stack">
        <div class="skeleton-row"></div>
        <div class="skeleton-row"></div>
        <div class="skeleton-row"></div>
        <div class="skeleton-row"></div>
      </div>
    `;
  } else if (filtered.length === 0) {
    tableBodySection = `
      <div class="empty-state">
        <div class="empty-icon">${icon("search", "", 22)}</div>
        <div class="fw-semibold">Tidak ada transaksi ditemukan</div>
        <div class="muted-sub">Ubah kata kunci pencarian, filter kategori, atau periode waktu.</div>
      </div>
    `;
  } else {
    const rowsHtml = pageItems
      .map((tx) => {
        const isExpense = tx.type === "EXPENSE";
        const isDues = tx.type === "DUES";
        const desc = isDues ? `${tx.houseId || ""} · ${tx.residentName || "Warga"}` : tx.note || tx.category;
        const jenisBadge = isExpense
          ? `<span class="badge badge-danger">Pengeluaran</span>`
          : isDues
            ? `<span class="badge badge-success">Iuran</span>`
            : `<span class="badge badge-info">Pemasukan</span>`;
        const statusBadge = tx.hasReceipt
          ? `<span class="badge badge-warning">${icon("paperclip", "", 11)} Struk</span>`
          : `<span class="badge badge-neutral">Tercatat</span>`;
        const amountStr = balanceHidden
          ? "Rp •••••"
          : `${isExpense ? "-" : "+"}${CurrencyFormat.formatRupiah(tx.amount)}`;

        const txMonth = tx._month || selectedMonth;
        const actionsHtml = `
          <div class="row-actions">
            ${
              tx.hasReceipt
                ? `<button type="button" class="icon-btn-sm" data-action="view-receipt" data-txid="${escapeHtml(tx.txId)}" title="Lihat Bukti Struk">${icon("eye", "", 14)}</button>`
                : ""
            }
            ${
              isBendahara && !isDues
                ? `
                <button type="button" class="icon-btn-sm" data-action="edit-tx" data-txid="${escapeHtml(tx.txId)}" data-month="${txMonth}" title="Edit Transaksi">${icon("pencil", "", 14)}</button>
                <button type="button" class="icon-btn-sm text-danger" data-action="confirm-delete-tx" data-txid="${escapeHtml(tx.txId)}" data-month="${txMonth}" title="Hapus Transaksi">${icon("trash-2", "", 14)}</button>
              `
                : isDues && tx.houseId
                  ? `<button type="button" class="icon-btn-sm" data-action="open-house" data-house="${escapeHtml(tx.houseId)}" title="Detail Rumah">${icon("home", "", 14)}</button>`
                  : ""
            }
          </div>
        `;

        return `
          <tr>
            <td class="cell-nowrap muted-sub">${tx.dateMillis ? formatShortDate(tx.dateMillis) : "-"}</td>
            <td>
              <div class="fw-semibold">${escapeHtml(desc)}</div>
              ${isDues && tx.note ? `<div class="muted-xs">${escapeHtml(tx.note)}</div>` : ""}
            </td>
            <td><span class="cat-pill">${escapeHtml(tx.category || "-")}</span></td>
            <td>${jenisBadge}</td>
            <td class="text-right cell-nowrap fw-bold ${isExpense ? "text-danger" : "text-success"}">${amountStr}</td>
            <td>${statusBadge}</td>
            <td class="text-right">${actionsHtml}</td>
          </tr>
        `;
      })
      .join("");

    const mobileCards = pageItems
      .map((tx) => {
        const isExpense = tx.type === "EXPENSE";
        const isDues = tx.type === "DUES";
        const desc = isDues ? `${tx.houseId || ""} · ${tx.residentName || "Warga"}` : tx.note || tx.category;
        const amountStr = balanceHidden
          ? "Rp •••••"
          : `${isExpense ? "-" : "+"}${CurrencyFormat.formatRupiah(tx.amount)}`;
        const txMonth = tx._month || selectedMonth;
        return `
          <div class="mobile-list-card">
            <div class="row-between">
              <div class="row-gap-6">
                <span class="badge ${isExpense ? "badge-danger" : isDues ? "badge-success" : "badge-info"}">
                  ${isExpense ? "Pengeluaran" : isDues ? "Iuran" : "Pemasukan"}
                </span>
                ${tx.hasReceipt ? `<span class="badge badge-warning">Struk</span>` : ""}
              </div>
              <span class="muted-xs">${tx.dateMillis ? formatShortDate(tx.dateMillis) : "-"}</span>
            </div>
            <div class="row-between" style="margin-top:8px">
              <div class="min-w-0">
                <div class="fw-semibold">${escapeHtml(desc)}</div>
                <div class="muted-xs">${escapeHtml(tx.category || "-")}</div>
              </div>
              <div class="fw-bold ${isExpense ? "text-danger" : "text-success"} cell-nowrap">${amountStr}</div>
            </div>
            <div class="row-between" style="margin-top:10px;padding-top:8px;border-top:1px solid var(--border)">
              <span class="badge badge-neutral">Tercatat</span>
              <div class="row-gap-6">
                ${tx.hasReceipt ? `<button type="button" class="btn btn-outline btn-xs" data-action="view-receipt" data-txid="${escapeHtml(tx.txId)}">Struk</button>` : ""}
                ${
                  isBendahara && !isDues
                    ? `
                    <button type="button" class="btn btn-outline btn-xs" data-action="edit-tx" data-txid="${escapeHtml(tx.txId)}" data-month="${txMonth}">Edit</button>
                    <button type="button" class="btn btn-danger-outline btn-xs" data-action="confirm-delete-tx" data-txid="${escapeHtml(tx.txId)}" data-month="${txMonth}">Hapus</button>
                  `
                    : isDues && tx.houseId
                      ? `<button type="button" class="btn btn-outline btn-xs" data-action="open-house" data-house="${escapeHtml(tx.houseId)}">Detail Rumah</button>`
                      : ""
                }
              </div>
            </div>
          </div>
        `;
      })
      .join("");

    tableBodySection = `
      <div class="table-responsive desktop-only-table">
        <table class="saas-table">
          <thead>
            <tr>
              <th><button type="button" class="th-sort-btn" data-action="tx-sort" data-col="date">Tanggal ${sortIndicator(sortBy, sortDir, "date")}</button></th>
              <th>Keterangan</th>
              <th><button type="button" class="th-sort-btn" data-action="tx-sort" data-col="category">Kategori ${sortIndicator(sortBy, sortDir, "category")}</button></th>
              <th><button type="button" class="th-sort-btn" data-action="tx-sort" data-col="type">Jenis ${sortIndicator(sortBy, sortDir, "type")}</button></th>
              <th class="text-right"><button type="button" class="th-sort-btn is-right" data-action="tx-sort" data-col="amount">Nominal ${sortIndicator(sortBy, sortDir, "amount")}</button></th>
              <th>Status</th>
              <th class="text-right">Aksi</th>
            </tr>
          </thead>
          <tbody>${rowsHtml}</tbody>
        </table>
      </div>
      <div class="mobile-cards-list">${mobileCards}</div>
      ${renderPaginationControls(filtered.length, safePage, pageSize, "tx")}
    `;
  }

  return `
    <div class="card">
      <div class="table-toolbar">
        <div class="table-toolbar-left">
          <div class="search-input-wrap">
            <span class="search-icon">${icon("search", "", 15)}</span>
            <input type="search" id="txSearchInput" class="input input-search" placeholder="Cari keterangan, kategori, rumah..." value="${escapeHtml(search || "")}" />
          </div>
          <select class="input select-sm" id="txTypeSelect" aria-label="Filter jenis transaksi">
            <option value="ALL" ${filterType === "ALL" ? "selected" : ""}>Semua Jenis</option>
            <option value="DUES" ${filterType === "DUES" ? "selected" : ""}>Iuran Warga</option>
            <option value="OTHER_INCOME" ${filterType === "OTHER_INCOME" ? "selected" : ""}>Pemasukan Lain</option>
            <option value="EXPENSE" ${filterType === "EXPENSE" ? "selected" : ""}>Pengeluaran</option>
          </select>
          <select class="input select-sm" id="txCategorySelect" aria-label="Filter kategori">
            <option value="ALL" ${filterCategory === "ALL" ? "selected" : ""}>Semua Kategori</option>
            ${categories.map((c) => `<option value="${escapeHtml(c)}" ${filterCategory === c ? "selected" : ""}>${escapeHtml(c)}</option>`).join("")}
          </select>
        </div>
        <div class="table-toolbar-right">
          <select class="input select-xs" id="txPageSizeSelect" aria-label="Baris per halaman">
            <option value="10" ${pageSize === 10 ? "selected" : ""}>10 / hal</option>
            <option value="25" ${pageSize === 25 ? "selected" : ""}>25 / hal</option>
            <option value="50" ${pageSize === 50 ? "selected" : ""}>50 / hal</option>
          </select>
          <button type="button" class="btn btn-outline btn-sm" data-action="export-tx-csv" title="Unduh CSV">
            ${icon("file-spreadsheet", "", 15)} Ekspor CSV
          </button>
        </div>
      </div>

      <div class="table-summary-strip">
        <div class="muted-sub">
          Periode: <strong>${periodScope === "ANNUAL" ? `Tahun ${selectedYear}` : `${BlokD1Directory.monthNamesFull[selectedMonth - 1]} ${selectedYear}`}</strong> · ${filtered.length} mutasi
        </div>
        <div class="row-gap-12">
          <span class="badge badge-success">Masuk: +${balanceHidden ? "•••" : CurrencyFormat.formatRupiah(totalInc)}</span>
          <span class="badge badge-danger">Keluar: -${balanceHidden ? "•••" : CurrencyFormat.formatRupiah(totalExp)}</span>
        </div>
      </div>

      ${tableBodySection}
    </div>
  `;
}

export function combineHouseRegistrations(ledgerConfig, allRegistrations) {
  const baseList = Array.isArray(allRegistrations) ? allRegistrations : [];
  const seenUids = new Set(baseList.map((r) => r.userId).filter(Boolean));
  const seenHouseEmails = new Set(
    baseList
      .map((r) => `${String(r.houseId || "")}|${String(r.email || "").trim().toLowerCase()}`)
      .filter((k) => !k.endsWith("|"))
  );

  const combined = baseList.map((r) => ({
    ...r,
    docId: r.docId || r.id || r.userId || "",
    isLegacyOnly: false
  }));

  const ownerUids = ledgerConfig?.houseOwnerUids || {};
  const ownerEmails = ledgerConfig?.houseOwnerEmails || {};
  const residents = ledgerConfig?.residents || {};

  for (const houseId of BlokD1Directory.houseIds) {
    const uid = String(ownerUids[houseId] || "").trim();
    const email = String(ownerEmails[houseId] || "").trim().toLowerCase();
    if (!uid && !email) continue;
    const key = `${houseId}|${email}`;
    if ((uid && seenUids.has(uid)) || (email && seenHouseEmails.has(key))) continue;
    combined.push({
      id: `legacy_${houseId}_${uid || "owner"}`,
      docId: `legacy_${houseId}_${uid || "owner"}`,
      userId: uid,
      email: email || "(Akun lama tanpa email)",
      residentName: residents[houseId] || BlokD1Directory.defaultResidentMap[houseId] || houseId,
      houseId,
      status: "active",
      note: "Tertaut dari sistem persetujuan lama",
      isLegacyOnly: true
    });
  }

  combined.sort((a, b) => {
    const hc = String(a.houseId || "").localeCompare(String(b.houseId || ""));
    if (hc !== 0) return hc;
    if ((a.status === "blocked") !== (b.status === "blocked")) {
      return a.status === "blocked" ? 1 : -1;
    }
    return String(a.email || "").localeCompare(String(b.email || ""));
  });
  return combined;
}

export function renderHouseRegistrationsDirectoryCard({
  ledgerConfig,
  allRegistrations,
  search = "",
  statusFilter = "ALL"
}) {
  const combined = combineHouseRegistrations(ledgerConfig, allRegistrations);
  const activeCount = combined.filter((r) => r.status !== "blocked").length;
  const blockedCount = combined.filter((r) => r.status === "blocked").length;
  const coveredHouses = new Set(combined.filter((r) => r.status !== "blocked").map((r) => r.houseId)).size;

  const q = String(search || "").trim().toLowerCase();
  const filtered = combined.filter((r) => {
    if (statusFilter === "ACTIVE" && r.status === "blocked") return false;
    if (statusFilter === "BLOCKED" && r.status !== "blocked") return false;
    if (q) {
      const hay = `${r.houseId || ""} ${r.email || ""} ${r.residentName || ""} ${r.note || ""}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  const rowsHtml = filtered
    .map((r) => {
      const isBlocked = r.status === "blocked";
      const regKey = r.docId || r.id || "";
      return `
        <tr>
          <td><span class="house-badge">${escapeHtml(r.houseId || "-")}</span></td>
          <td>
            <div class="fw-semibold">${escapeHtml(r.residentName || "-")}</div>
            ${r.note ? `<div class="muted-xs">${escapeHtml(r.note)}</div>` : ""}
          </td>
          <td>
            <div class="fw-semibold">${escapeHtml(r.email || "-")}</div>
            ${r.isLegacyOnly ? `<span class="badge badge-neutral" style="margin-top:2px">Legacy</span>` : ""}
          </td>
          <td>
            <span class="badge ${isBlocked ? "badge-danger" : "badge-success"}">
              ${isBlocked ? "Diblokir" : "Aktif"}
            </span>
          </td>
          <td class="text-right">
            <div class="row-actions">
              <button type="button" class="btn btn-outline btn-xs" data-action="edit-reg" data-regid="${escapeHtml(regKey)}">
                ${icon("pencil", "", 13)} Edit
              </button>
              <button type="button" class="btn ${isBlocked ? "btn-success" : "btn-outline"} btn-xs" data-action="toggle-reg-status" data-regid="${escapeHtml(regKey)}">
                ${isBlocked ? "Aktifkan" : "Blokir"}
              </button>
              <button type="button" class="icon-btn-sm text-danger" data-action="confirm-del-reg" data-regid="${escapeHtml(regKey)}" title="Hapus akun terdaftar">
                ${icon("trash-2", "", 14)}
              </button>
            </div>
          </td>
        </tr>
      `;
    })
    .join("");

  const mobileCards = filtered
    .map((r) => {
      const isBlocked = r.status === "blocked";
      const regKey = r.docId || r.id || "";
      return `
        <div class="mobile-list-card">
          <div class="row-between">
            <div class="row-gap-8 min-w-0">
              <span class="house-badge">${escapeHtml(r.houseId || "-")}</span>
              <span class="fw-semibold text-truncate">${escapeHtml(r.residentName || "-")}</span>
            </div>
            <span class="badge ${isBlocked ? "badge-danger" : "badge-success"}">
              ${isBlocked ? "Diblokir" : "Aktif"}
            </span>
          </div>
          <div class="muted-sub" style="margin-top:6px;word-break:break-all">${escapeHtml(r.email || "-")}</div>
          ${r.note ? `<div class="muted-xs" style="margin-top:3px">${escapeHtml(r.note)}</div>` : ""}
          <div class="row-gap-6 flex-wrap" style="margin-top:10px;padding-top:8px;border-top:1px solid var(--border)">
            <button type="button" class="btn btn-primary btn-xs" data-action="edit-reg" data-regid="${escapeHtml(regKey)}">
              ${icon("pencil", "", 12)} Edit Email & Rumah
            </button>
            <button type="button" class="btn ${isBlocked ? "btn-success" : "btn-outline"} btn-xs" data-action="toggle-reg-status" data-regid="${escapeHtml(regKey)}">
              ${isBlocked ? "Aktifkan" : "Blokir"}
            </button>
            <button type="button" class="btn btn-danger-outline btn-xs" data-action="confirm-del-reg" data-regid="${escapeHtml(regKey)}">
              Hapus
            </button>
          </div>
        </div>
      `;
    })
    .join("");

  return `
    <div class="card stack-12">
      <div class="card-head">
        <div class="row-gap-10">
          <span class="icon-badge is-navy">${icon("shield", "", 18)}</span>
          <div>
            <div class="h3-title">Daftar Email Google & No. Rumah Terdaftar (Khusus Bendahara)</div>
            <div class="muted-sub">${combined.length} akun terdaftar · ${activeCount} aktif · ${blockedCount} diblokir · ${coveredHouses}/21 rumah terwakili</div>
          </div>
        </div>
        <button type="button" class="btn btn-primary btn-sm" data-action="open-add-reg">
          ${icon("plus", "", 15)} Tambah Email
        </button>
      </div>

      <div class="table-toolbar" style="margin-bottom:0">
        <div class="table-toolbar-left">
          <div class="search-input-wrap">
            <span class="search-icon">${icon("search", "", 15)}</span>
            <input type="search" id="regDirSearchInput" class="input input-search" placeholder="Cari email Google, nomor rumah (D1-05), atau nama..." value="${escapeHtml(search || "")}" />
          </div>
          <div class="chip-row">
            <button type="button" class="chip ${statusFilter === "ALL" ? "is-active" : ""}" data-action="reg-dir-filter" data-filter="ALL">Semua (${combined.length})</button>
            <button type="button" class="chip ${statusFilter === "ACTIVE" ? "is-active" : ""}" data-action="reg-dir-filter" data-filter="ACTIVE">Aktif (${activeCount})</button>
            <button type="button" class="chip ${statusFilter === "BLOCKED" ? "is-active" : ""}" data-action="reg-dir-filter" data-filter="BLOCKED">Diblokir (${blockedCount})</button>
          </div>
        </div>
      </div>

      ${
        filtered.length === 0
          ? `
            <div class="empty-state compact">
              <div class="fw-semibold">Belum ada akun Google terdaftar sesuai filter</div>
              <div class="muted-sub">Warga yang login dan memilih rumah akan otomatis muncul di daftar ini agar Bendahara bisa meninjau atau mengeditnya.</div>
            </div>
          `
          : `
            <div class="table-responsive desktop-only-table">
              <table class="saas-table">
                <thead>
                  <tr>
                    <th>Rumah</th>
                    <th>Nama Warga</th>
                    <th>Email Google</th>
                    <th>Status</th>
                    <th class="text-right">Aksi Bendahara</th>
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
}

export function renderResidentsDataTable({
  ledgerConfig,
  yearSummary,
  allRegistrations = [],
  selectedYear,
  selectedMonth,
  search,
  filterAccount,
  sortBy,
  sortDir,
  page,
  pageSize,
  isBendahara,
  ownedHouseId
}) {
  const q = String(search || "").trim().toLowerCase();
  const regsByHouse = new Map();
  for (const reg of allRegistrations || []) {
    if (!reg.houseId || reg.status === "blocked") continue;
    const list = regsByHouse.get(reg.houseId) || [];
    list.push(reg);
    regsByHouse.set(reg.houseId, list);
  }

  let rows = BlokD1Directory.orderedResidents(ledgerConfig).map(([id, name]) => {
    const phone = ledgerConfig?.residentPhones?.[id] || "";
    const legacyEmail = ledgerConfig?.houseOwnerEmails?.[id] || "";
    const ownerUid = ledgerConfig?.houseOwnerUids?.[id] || "";
    const houseRegs = regsByHouse.get(id) || [];
    const activeEmails = Array.from(
      new Set([
        ...houseRegs.map((r) => String(r.email || "").trim()).filter(Boolean),
        ...(legacyEmail ? [legacyEmail] : [])
      ])
    );
    const paidMonths = Array.isArray(yearSummary?.duesMonths?.[id]) ? yearSummary.duesMonths[id].length : 0;
    const paidThisMonth = isHousePaidInYear(yearSummary, id, selectedMonth);
    return {
      id,
      name,
      phone,
      activeEmails,
      ownerEmail: activeEmails.join(", "),
      linked: Boolean(ownerUid) || houseRegs.length > 0,
      paidMonths,
      paidThisMonth
    };
  });

  rows = rows.filter((r) => {
    if (filterAccount === "LINKED" && !r.linked) return false;
    if (filterAccount === "UNLINKED" && r.linked) return false;
    if (q) {
      const hay = `${r.id} ${r.name} ${r.phone} ${isBendahara || ownedHouseId === r.id ? r.ownerEmail : ""}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  const dir = sortDir === "desc" ? -1 : 1;
  rows.sort((a, b) => {
    if (sortBy === "name") return a.name.localeCompare(b.name) * dir;
    if (sortBy === "paidMonths") return (a.paidMonths - b.paidMonths) * dir;
    return a.id.localeCompare(b.id) * dir;
  });

  const totalPages = Math.max(1, Math.ceil(rows.length / pageSize));
  const safePage = Math.min(Math.max(1, page), totalPages);
  const pageItems = rows.slice((safePage - 1) * pageSize, safePage * pageSize);

  const tableRowsHtml = pageItems
    .map((r) => {
      const waDigits = PhoneFormat.toWhatsAppDigits(r.phone);
      const isSelf = ownedHouseId === r.id;
      const pct = Math.round((r.paidMonths / 12) * 100);
      return `
        <tr>
          <td><span class="house-badge">${escapeHtml(r.id)}</span></td>
          <td>
            <div class="fw-semibold">${escapeHtml(r.name)} ${isSelf ? `<span class="badge badge-navy" style="margin-left:4px">Rumah Saya</span>` : ""}</div>
            ${r.ownerEmail && (isBendahara || isSelf) ? `<div class="muted-xs">${escapeHtml(r.ownerEmail)}</div>` : ""}
          </td>
          <td class="cell-nowrap">${r.phone ? escapeHtml(r.phone) : `<span class="muted-sub">Belum diisi</span>`}</td>
          <td>
            ${
              r.linked
                ? `<span class="badge badge-success">${icon("user-check", "", 12)} ${r.activeEmails.length > 1 ? `${r.activeEmails.length} Akun` : "Terdaftar"}</span>`
                : `<span class="badge badge-neutral">Belum Daftar</span>`
            }
          </td>
          <td>
            <div class="row-gap-8">
              <div class="mini-progress-track"><div class="mini-progress-fill" style="width:${pct}%"></div></div>
              <span class="muted-xs cell-nowrap fw-semibold">${r.paidMonths}/12 bln</span>
            </div>
          </td>
          <td class="text-right">
            <div class="row-actions">
              ${
                waDigits
                  ? `<a class="icon-btn-sm" href="https://wa.me/${waDigits}" target="_blank" rel="noopener" title="Chat WhatsApp">${icon("message-circle", "", 14)}</a>`
                  : ""
              }
              <button type="button" class="btn btn-outline btn-xs" data-action="open-house" data-house="${escapeHtml(r.id)}">
                ${isBendahara ? "Kelola" : isSelf ? "Edit HP" : "Detail"}
              </button>
            </div>
          </td>
        </tr>
      `;
    })
    .join("");

  const mobileCards = pageItems
    .map((r) => {
      const waDigits = PhoneFormat.toWhatsAppDigits(r.phone);
      const isSelf = ownedHouseId === r.id;
      return `
        <div class="mobile-list-card">
          <div class="row-between">
            <div class="row-gap-8">
              <span class="house-badge">${escapeHtml(r.id)}</span>
              <span class="fw-semibold">${escapeHtml(r.name)}</span>
            </div>
            <span class="badge ${r.linked ? "badge-success" : "badge-neutral"}">${r.linked ? "Terdaftar" : "Belum Daftar"}</span>
          </div>
          ${r.ownerEmail && (isBendahara || isSelf) ? `<div class="muted-xs" style="margin-top:4px">${escapeHtml(r.ownerEmail)}</div>` : ""}
          <div class="row-between" style="margin-top:8px">
            <span class="muted-xs">${r.phone ? `WA: ${escapeHtml(r.phone)}` : "No. WA belum ada"} · Iuran ${selectedYear}: ${r.paidMonths}/12</span>
            <div class="row-gap-6">
              ${waDigits ? `<a class="btn btn-outline btn-xs" href="https://wa.me/${waDigits}" target="_blank" rel="noopener">WA</a>` : ""}
              <button type="button" class="btn btn-primary btn-xs" data-action="open-house" data-house="${escapeHtml(r.id)}">${isBendahara || isSelf ? "Kelola" : "Detail"}</button>
            </div>
          </div>
        </div>
      `;
    })
    .join("");

  return `
    <div class="card">
      <div class="table-toolbar">
        <div class="table-toolbar-left">
          <div class="search-input-wrap">
            <span class="search-icon">${icon("search", "", 15)}</span>
            <input type="search" id="resSearchInput" class="input input-search" placeholder="Cari rumah, nama warga, nomor HP..." value="${escapeHtml(search || "")}" />
          </div>
          <select class="input select-sm" id="resAccountSelect" aria-label="Filter status akun">
            <option value="ALL" ${filterAccount === "ALL" ? "selected" : ""}>Semua Status Akun</option>
            <option value="LINKED" ${filterAccount === "LINKED" ? "selected" : ""}>Sudah Terdaftar</option>
            <option value="UNLINKED" ${filterAccount === "UNLINKED" ? "selected" : ""}>Belum Daftar Akun</option>
          </select>
        </div>
        <div class="table-toolbar-right">
          <select class="input select-xs" id="resPageSizeSelect" aria-label="Baris per halaman">
            <option value="10" ${pageSize === 10 ? "selected" : ""}>10 / hal</option>
            <option value="21" ${pageSize === 21 ? "selected" : ""}>Semua (21)</option>
          </select>
        </div>
      </div>

      ${
        rows.length === 0
          ? `<div class="empty-state"><div class="fw-semibold">Warga tidak ditemukan</div><div class="muted-sub">Coba kata kunci atau filter lain.</div></div>`
          : `
            <div class="table-responsive desktop-only-table">
              <table class="saas-table">
                <thead>
                  <tr>
                    <th><button type="button" class="th-sort-btn" data-action="res-sort" data-col="id">Rumah ${sortIndicator(sortBy, sortDir, "id")}</button></th>
                    <th><button type="button" class="th-sort-btn" data-action="res-sort" data-col="name">Nama Penghuni ${sortIndicator(sortBy, sortDir, "name")}</button></th>
                    <th>No. WhatsApp</th>
                    <th>Akun Google</th>
                    <th><button type="button" class="th-sort-btn" data-action="res-sort" data-col="paidMonths">Kepatuhan ${selectedYear} ${sortIndicator(sortBy, sortDir, "paidMonths")}</button></th>
                    <th class="text-right">Aksi</th>
                  </tr>
                </thead>
                <tbody>${tableRowsHtml}</tbody>
              </table>
            </div>
            <div class="mobile-cards-list">${mobileCards}</div>
            ${renderPaginationControls(rows.length, safePage, pageSize, "res")}
          `
      }
    </div>
  `;
}

export function exportTransactionsCsv(txs, filename) {
  const headers = ["Tanggal", "Bulan", "Tahun", "Jenis", "Kategori", "Rumah", "Warga", "Keterangan", "Nominal"];
  const escapeCsv = (val) => {
    const s = String(val ?? "").replace(/"/g, '""');
    return `"${s}"`;
  };
  const lines = [headers.join(",")];
  for (const tx of txs || []) {
    const d = tx.dateMillis ? new Date(Number(tx.dateMillis)) : null;
    const dateStr = d ? `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}` : "";
    const jenis = tx.type === "EXPENSE" ? "Pengeluaran" : tx.type === "DUES" ? "Iuran" : "Pemasukan Lain";
    lines.push(
      [
        dateStr,
        tx._month || (d ? d.getMonth() + 1 : ""),
        tx._year || (d ? d.getFullYear() : ""),
        jenis,
        tx.category || "",
        tx.houseId || "",
        tx.residentName || "",
        tx.note || "",
        Number(tx.amount || 0)
      ]
        .map(escapeCsv)
        .join(",")
    );
  }
  const blob = new Blob(["\uFEFF" + lines.join("\n")], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}
