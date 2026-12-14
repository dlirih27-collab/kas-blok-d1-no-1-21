import {
  BlokD1Directory,
  CurrencyFormat,
  escapeHtml,
  formatShortDate,
  GithubReleaseHelper,
  NtfyHelper,
  PhoneFormat
} from "./directory.js";
import { icon } from "./icons.js";
import { isHousePaidInYear } from "./repository.js";

export function renderConfirmModal({ title, message, confirmLabel, confirmVariant = "danger", confirmAction, dataAttrs = "" }) {
  return `
    <div class="modal-card modal-sm">
      <div class="modal-head">
        <div class="row-gap-10">
          <span class="icon-badge ${confirmVariant === "danger" ? "is-danger" : "is-navy"}">
            ${icon(confirmVariant === "danger" ? "alert-triangle" : "info", "", 18)}
          </span>
          <h3>${escapeHtml(title)}</h3>
        </div>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>
      <p class="body-muted">${escapeHtml(message)}</p>
      <div class="modal-actions">
        <button type="button" class="btn btn-outline" data-action="close-modal">Batal</button>
        <button type="button" class="btn ${confirmVariant === "danger" ? "btn-danger" : "btn-primary"}" data-action="${escapeHtml(confirmAction)}" ${dataAttrs}>
          ${escapeHtml(confirmLabel || "Ya, Lanjutkan")}
        </button>
      </div>
    </div>
  `;
}

export function renderNotificationsModal({ pendingAccessRequests, announcements, isBendahara }) {
  const reqSection =
    isBendahara && pendingAccessRequests.length > 0
      ? `
        <div class="stack-8">
          <div class="section-cap">MENUNGGU PERSETUJUAN (${pendingAccessRequests.length})</div>
          ${pendingAccessRequests
            .map(
              (r) => `
            <div class="notif-item is-warning">
              <div class="row-between">
                <div>
                  <div class="fw-semibold">${escapeHtml(r.requesterName)} → ${escapeHtml(r.requestedHouseId)}</div>
                  <div class="muted-xs">${escapeHtml(r.requesterEmail)}</div>
                </div>
                <button type="button" class="btn btn-primary btn-xs" data-action="open-approvals">Tinjau</button>
              </div>
            </div>
          `
            )
            .join("")}
        </div>
      `
      : "";

  const annSection =
    (announcements || []).length > 0
      ? `
        <div class="stack-8">
          <div class="section-cap">PENGUMUMAN TERBARU</div>
          ${announcements
            .slice(0, 5)
            .map(
              (a) => `
            <div class="notif-item">
              <div class="row-between">
                <span class="badge badge-info">${escapeHtml(a.category || "Info")}</span>
                ${a.pinned ? `<span class="badge badge-warning">Disematkan</span>` : ""}
              </div>
              <div class="fw-semibold" style="margin-top:4px">${escapeHtml(a.title)}</div>
              <div class="muted-xs">${escapeHtml(a.body)}</div>
            </div>
          `
            )
            .join("")}
        </div>
      `
      : `<div class="muted-note">Belum ada pengumuman terbaru.</div>`;

  return `
    <div class="modal-card">
      <div class="modal-head">
        <div class="row-gap-10">
          <span class="icon-badge is-navy">${icon("bell", "", 18)}</span>
          <div>
            <h3>Notifikasi & Info Warga</h3>
            <div class="muted-sub">Aktivitas permintaan akses & papan pengumuman</div>
          </div>
        </div>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>
      ${reqSection}
      ${annSection}
      <div class="modal-actions">
        <button type="button" class="btn btn-outline" data-action="close-modal">Tutup</button>
      </div>
    </div>
  `;
}

export function renderPeriodPickerModal(selectedYear, selectedMonth) {
  const years = [2024, 2025, 2026, 2027, 2028];
  const yearsHtml = years
    .map(
      (yr) => `
      <button type="button" class="chip ${yr === selectedYear ? "is-active" : ""}" data-action="modal-pick-year" data-year="${yr}">
        ${yr}
      </button>
    `
    )
    .join("");

  const monthsHtml = BlokD1Directory.monthNamesShort
    .map((mName, idx) => {
      const mNum = idx + 1;
      return `
        <button type="button" class="month-tile ${mNum === selectedMonth ? "is-active" : ""}" data-action="modal-pick-month" data-month="${mNum}">
          ${mName}
        </button>
      `;
    })
    .join("");

  return `
    <div class="modal-card modal-sm">
      <div class="modal-head">
        <div class="row-gap-8">
          <span class="icon-badge is-navy">${icon("calendar", "", 16)}</span>
          <h3>Pilih Periode Buku Kas</h3>
        </div>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>
      <div class="field-group">
        <div class="field-label">Tahun Buku</div>
        <div class="chip-row">${yearsHtml}</div>
      </div>
      <div class="field-group">
        <div class="field-label">Bulan</div>
        <div class="month-grid">${monthsHtml}</div>
      </div>
    </div>
  `;
}

export function renderInstallAppModal({
  canPromptPwa,
  isStandalone,
  isIos,
  apkUrl,
  apkVersionLabel,
  releasePageUrl,
  isDirectFile
}) {
  const pwaStatusText = isStandalone
    ? "Aplikasi web sudah terpasang dan berjalan dalam mode layar penuh."
    : canPromptPwa
      ? "Browser mendukung pemasangan langsung 1-ketuk ke Layar Utama (Android, iPhone, Desktop)."
      : isIos
        ? "Di Safari iPhone/iPad: ketuk tombol Bagikan, lalu pilih 'Tambah ke Layar Utama'."
        : "Buka menu browser lalu pilih 'Instal Aplikasi' atau 'Tambahkan ke Layar Utama'.";

  const dlFilename = `Kas-Blok-D1-${String(apkVersionLabel || "latest").replace(/[^A-Za-z0-9._-]/g, "")}.apk`;
  const apkBtnHtml = apkUrl
    ? `
      <a href="${escapeHtml(apkUrl)}" ${isDirectFile ? `download="${escapeHtml(dlFilename)}" rel="noopener"` : `target="_blank" rel="noopener"`} class="btn btn-success btn-block">
        ${icon("download", "", 16)} Unduh Langsung APK (${escapeHtml(apkVersionLabel || "")})
      </a>
    `
    : releasePageUrl
      ? `
        <a href="${escapeHtml(releasePageUrl)}" target="_blank" rel="noopener" class="btn btn-outline btn-block">
          ${icon("download", "", 16)} Buka Halaman Rilis GitHub (.APK)
        </a>
      `
      : `
        <div class="info-banner">
          Tautan APK Android belum diatur oleh Bendahara. Buka menu <strong>Pengaturan → Pengaturan Link APK & Rilis</strong> (Bendahara) atau pasang <strong>Aplikasi Web (PWA)</strong> di atas.
        </div>
      `;

  return `
    <div class="modal-card">
      <div class="modal-head">
        <div class="row-gap-10">
          <img src="./assets/logo_blok_d1.png" alt="Logo" class="avatar-38" />
          <div>
            <h3>Instal Aplikasi Kas Blok D1</h3>
            <div class="muted-sub">Satu data server real-time Web & Android</div>
          </div>
        </div>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>

      <div class="install-option-box">
        <span class="badge badge-navy">1. Aplikasi Web (PWA · Tanpa Play Store)</span>
        <p class="body-muted">${pwaStatusText}</p>
        ${
          isStandalone
            ? `<button type="button" class="btn btn-success btn-block" disabled>${icon("check", "", 16)} Sudah Terpasang di Perangkat Ini</button>`
            : `<button type="button" class="btn btn-primary btn-block" data-action="trigger-pwa-install">${icon("smartphone", "", 16)} ${canPromptPwa ? "Pasang Aplikasi Sekarang" : "Panduan Pasang ke Layar Utama"}</button>`
        }
      </div>

      <div class="install-option-box">
        <span class="badge badge-success">2. Aplikasi Android Native (.APK)</span>
        <p class="body-muted">Aplikasi Android lengkap dengan pengingat iuran lokal dan ekspor PDF bawaan.</p>
        ${apkBtnHtml}
      </div>
    </div>
  `;
}

export function renderPrivacyPolicyModal() {
  return `
    <div class="modal-card">
      <div class="modal-head">
        <div class="row-gap-8">
          <span class="icon-badge is-navy">${icon("shield", "", 16)}</span>
          <h3>Kebijakan Privasi Kas Blok D1</h3>
        </div>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>
      <div class="stack-10 body-muted">
        <p><strong>1. Data Akun Google:</strong> Digunakan untuk verifikasi warga Blok D1 No. 1–21 dan otorisasi Bendahara agar hanya penghuni terdaftar yang dapat mengakses buku kas.</p>
        <p><strong>2. Data Kas & Direktori:</strong> Nama penghuni, nomor rumah, nomor WhatsApp, catatan iuran, mutasi kas, serta foto struk/QRIS tersimpan aman di Google Cloud Firestore milik pengurus Blok D1.</p>
        <p><strong>3. Kerahasiaan:</strong> Data tidak dijual atau dibagikan ke pihak ketiga di luar warga Blok D1.</p>
      </div>
      <div class="modal-actions">
        <button type="button" class="btn btn-primary" data-action="close-modal">Mengerti</button>
      </div>
    </div>
  `;
}

export function renderTransactionFormModal({ existingTx, selectedMonth, selectedYear }) {
  const isEdit = Boolean(existingTx);
  const type = existingTx?.type || "EXPENSE";
  const cats =
    type === "OTHER_INCOME" ? BlokD1Directory.otherIncomeCategories : BlokD1Directory.expenseCategories;
  const currentCat = existingTx?.category || cats[0];
  const monthName = BlokD1Directory.monthNamesFull[selectedMonth - 1];

  const catOptions = cats
    .map(
      (c) => `
      <button type="button" class="chip ${c === currentCat ? "is-active" : ""}" data-action="tx-pick-cat" data-cat="${escapeHtml(c)}">
        ${escapeHtml(c)}
      </button>
    `
    )
    .join("");

  return `
    <div class="modal-card">
      <div class="modal-head">
        <h3>${isEdit ? "Edit Transaksi Kas" : `Catat Transaksi · ${monthName} ${selectedYear}`}</h3>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>
      <form id="txForm" class="stack-12">
        <input type="hidden" name="txId" value="${escapeHtml(existingTx?.txId || "")}" />
        <input type="hidden" name="txMonth" value="${escapeHtml(existingTx?._month || selectedMonth)}" />
        <input type="hidden" name="type" id="txTypeInput" value="${escapeHtml(type)}" />
        <input type="hidden" name="category" id="txCatInput" value="${escapeHtml(currentCat)}" />

        ${
          !isEdit
            ? `
          <div class="field-group">
            <div class="field-label">Jenis Transaksi</div>
            <div class="segmented-2">
              <button type="button" class="seg-btn ${type === "EXPENSE" ? "is-active" : ""}" data-action="tx-pick-type" data-type="EXPENSE">Pengeluaran</button>
              <button type="button" class="seg-btn ${type === "OTHER_INCOME" ? "is-active" : ""}" data-action="tx-pick-type" data-type="OTHER_INCOME">Pemasukan Lain</button>
            </div>
          </div>
        `
            : ""
        }

        <div class="field-group">
          <div class="field-label">Kategori</div>
          <div class="chip-row" id="txCatRow">${catOptions}</div>
        </div>

        <label class="field-group">
          <span class="field-label">Nominal (Rp)</span>
          <input type="number" name="amount" class="input" min="1" step="500" required value="${escapeHtml(existingTx?.amount || "")}" placeholder="Contoh: 50000" />
        </label>

        <label class="field-group">
          <span class="field-label">Keterangan / Catatan</span>
          <input type="text" name="note" class="input" maxlength="120" value="${escapeHtml(existingTx?.note || "")}" placeholder="Misal: Beli sapu & plastik sampah" />
        </label>

        <label class="field-group">
          <span class="field-label">Foto Struk / Bukti (Opsional)</span>
          <input type="file" name="receiptFile" accept="image/*" class="input-file" />
          ${
            existingTx?.hasReceipt
              ? `
            <div class="row-between">
              <label class="checkbox-row"><input type="checkbox" name="removeReceipt" /> <span>Hapus lampiran foto struk lama</span></label>
              <button type="button" class="btn btn-outline btn-xs" data-action="view-receipt" data-txid="${escapeHtml(existingTx.txId)}">${icon("eye", "", 13)} Lihat Struk</button>
            </div>
          `
              : ""
          }
        </label>

        <div class="modal-actions">
          ${
            isEdit
              ? `<button type="button" class="btn btn-danger-outline" data-action="confirm-delete-tx" data-txid="${escapeHtml(existingTx.txId)}" data-month="${escapeHtml(existingTx._month || selectedMonth)}">${icon("trash-2", "", 14)} Hapus</button>`
              : ""
          }
          <button type="button" class="btn btn-outline" data-action="close-modal">Batal</button>
          <button type="submit" class="btn btn-primary">${isEdit ? "Simpan Perubahan" : "Simpan Transaksi"}</button>
        </div>
      </form>
    </div>
  `;
}

export function renderHouseDetailModal({
  houseId,
  ledgerConfig,
  yearSummary,
  tenantHistory,
  selectedYear,
  selectedMonth,
  isBendahara,
  currentUserId,
  myHouseRegistration = null,
  allRegistrations = []
}) {
  const name = ledgerConfig.residents?.[houseId] || BlokD1Directory.defaultResidentMap[houseId] || houseId;
  const phone = ledgerConfig.residentPhones?.[houseId] || "";
  const legacyEmail = ledgerConfig.houseOwnerEmails?.[houseId] || "";
  const houseRegs = (allRegistrations || []).filter((r) => r.houseId === houseId && r.status !== "blocked");
  const houseEmails = Array.from(
    new Set([
      ...houseRegs.map((r) => String(r.email || "").trim()).filter(Boolean),
      ...(legacyEmail ? [legacyEmail] : [])
    ])
  );
  const myActiveMatch = Boolean(
    myHouseRegistration && myHouseRegistration.status !== "blocked" && myHouseRegistration.houseId === houseId
  );
  const isOwnerSelf = myActiveMatch || Boolean(currentUserId && ledgerConfig.houseOwnerUids?.[houseId] === currentUserId);
  const fee = Number(ledgerConfig.monthlyFee || BlokD1Directory.MONTHLY_FEE_IDR);
  const paidThisMonth = isHousePaidInYear(yearSummary, houseId, selectedMonth);
  const monthName = BlokD1Directory.monthNamesFull[selectedMonth - 1];
  const waDigits = PhoneFormat.toWhatsAppDigits(phone);

  const monthCheckboxes = BlokD1Directory.monthNamesShort
    .map((mName, idx) => {
      const m = idx + 1;
      const paid = isHousePaidInYear(yearSummary, houseId, m);
      return `
        <label class="month-check ${paid ? "is-paid" : ""}">
          <input type="checkbox" name="payMonths" value="${m}" ${paid ? "checked disabled" : ""} />
          <span>${mName}</span>
        </label>
      `;
    })
    .join("");

  const houseHistory = (tenantHistory || []).filter((t) => t.houseId === houseId);
  const historyHtml =
    houseHistory.length > 0
      ? houseHistory
          .map(
            (h) => `
          <div class="history-item">
            <div>
              <div class="fw-semibold">${escapeHtml(h.residentName)}</div>
              <div class="muted-sub">${escapeHtml(h.periodLabel || "Riwayat lama")}${h.phone ? ` · ${escapeHtml(h.phone)}` : ""}</div>
              ${h.note ? `<div class="muted-sub">${escapeHtml(h.note)}</div>` : ""}
            </div>
            ${
              isBendahara
                ? `<button type="button" class="icon-btn-sm text-danger" data-action="confirm-delete-tenant" data-id="${escapeHtml(h.id || h.docId)}" title="Hapus riwayat">${icon("trash-2", "", 14)}</button>`
                : ""
            }
          </div>
        `
          )
          .join("")
      : `<div class="muted-note">Belum ada arsip penghuni/pengontrak sebelumnya.</div>`;

  const waReminderText = encodeURIComponent(
    `Assalamualaikum Bapak/Ibu ${name} (${houseId}), mohon izin mengingatkan iuran kas Blok D1 bulan ${monthName} ${selectedYear} sebesar ${CurrencyFormat.formatRupiah(fee)}. Terima kasih.`
  );

  return `
    <div class="modal-card">
      <div class="modal-head">
        <div>
          <span class="house-badge">${escapeHtml(houseId)}</span>
          <h3 style="margin-top:6px">${escapeHtml(name)}</h3>
          <div class="muted-sub">${phone ? `WA: ${escapeHtml(phone)}` : "Nomor HP belum diisi"}</div>
          ${
            houseEmails.length > 0 && (isBendahara || isOwnerSelf)
              ? `<div class="muted-xs" style="margin-top:2px">Email Terdaftar (${houseEmails.length}): ${escapeHtml(houseEmails.join(", "))}</div>`
              : ""
          }
        </div>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>

      <div class="status-box ${paidThisMonth ? "is-paid" : "is-unpaid"}">
        <div>
          <div class="muted-sub">Status ${monthName} ${selectedYear}</div>
          <div class="fw-bold">${paidThisMonth ? `Lunas (${CurrencyFormat.formatRupiah(fee)})` : `Belum Lunas (${CurrencyFormat.formatRupiah(fee)})`}</div>
        </div>
        ${
          isBendahara
            ? `<button type="button" class="btn btn-sm ${paidThisMonth ? "btn-outline" : "btn-success"}" data-action="toggle-dues-single" data-house="${escapeHtml(houseId)}" data-mark="${paidThisMonth ? "0" : "1"}">
                ${paidThisMonth ? "Batalkan" : "Tandai Lunas"}
              </button>`
            : ""
        }
      </div>

      ${
        waDigits
          ? `<a class="btn btn-outline btn-block" target="_blank" rel="noopener" href="https://wa.me/${waDigits}?text=${waReminderText}">${icon("message-circle", "", 16)} Chat / Tagih via WhatsApp</a>`
          : ""
      }

      ${
        isBendahara
          ? `
        <form id="multiMonthPayForm" class="stack-10 section-divider">
          <input type="hidden" name="houseId" value="${escapeHtml(houseId)}" />
          <div class="field-label">Bayar Sekaligus Beberapa Bulan (${selectedYear})</div>
          <div class="month-check-grid">${monthCheckboxes}</div>
          <button type="submit" class="btn btn-primary btn-block">Simpan Pembayaran Terpilih</button>
        </form>

        <form id="editResidentForm" class="stack-10 section-divider">
          <input type="hidden" name="houseId" value="${escapeHtml(houseId)}" />
          <div class="field-label">Edit Data Warga ${escapeHtml(houseId)}</div>
          <input type="text" name="name" class="input" required maxlength="40" value="${escapeHtml(name)}" placeholder="Nama warga" />
          <input type="tel" name="phone" class="input" maxlength="20" value="${escapeHtml(phone)}" placeholder="Nomor HP / WA (08...)" />
          <label class="checkbox-row"><input type="checkbox" name="resetLock" /> <span>Lepas ikatan akun Google pemilik rumah ini</span></label>
          <button type="submit" class="btn btn-primary btn-block">Simpan Data Warga</button>
        </form>

        <form id="switchTenantForm" class="stack-10 section-divider">
          <input type="hidden" name="houseId" value="${escapeHtml(houseId)}" />
          <div class="field-label">Ganti Penghuni / Pengontrak Baru (Arsipkan Lama)</div>
          <input type="text" name="newName" class="input" required maxlength="40" placeholder="Nama pengontrak baru" />
          <input type="tel" name="newPhone" class="input" maxlength="20" placeholder="No. WA pengontrak baru" />
          <input type="text" name="oldPeriodLabel" class="input" maxlength="60" placeholder="Periode lama (misal: Jan-Okt 2026)" />
          <input type="text" name="oldNote" class="input" maxlength="200" placeholder="Catatan arsip (opsional)" />
          <label class="checkbox-row"><input type="checkbox" name="resetLock" checked /> <span>Cabut akses Google penghuni lama</span></label>
          <button type="submit" class="btn btn-outline btn-block">Arsipkan & Ganti Pengontrak</button>
        </form>
      `
          : isOwnerSelf
            ? `
        <form id="selfPhoneForm" class="stack-10 section-divider">
          <input type="hidden" name="houseId" value="${escapeHtml(houseId)}" />
          <div class="field-label">Perbarui Nomor WhatsApp Rumah Saya</div>
          <input type="tel" name="phone" class="input" maxlength="20" value="${escapeHtml(phone)}" placeholder="08xxxxxxxxxx" />
          <button type="submit" class="btn btn-primary btn-block">Simpan Nomor HP</button>
        </form>
      `
            : ""
      }

      <div class="section-divider stack-8">
        <div class="field-label">Riwayat Penghuni / Pengontrak</div>
        ${historyHtml}
      </div>
    </div>
  `;
}

export function renderQrisModal({ paymentInfo, qrisBase64, monthlyFee, isBendahara }) {
  const hasInfo = paymentInfo.bankName || paymentInfo.accountNumber || paymentInfo.ewalletNote || qrisBase64;
  return `
    <div class="modal-card">
      <div class="modal-head">
        <div class="row-gap-8">
          <span class="icon-badge is-navy">${icon("qr-code", "", 16)}</span>
          <h3>Info Pembayaran Iuran</h3>
        </div>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>
      <div class="stack-12">
        <div class="info-banner">Nominal iuran wajib: <strong>${CurrencyFormat.formatRupiah(monthlyFee)} / bulan</strong></div>
        ${
          qrisBase64
            ? `<div class="qris-preview-box"><img src="data:image/jpeg;base64,${qrisBase64}" alt="Kode QRIS Blok D1" /></div>`
            : ""
        }
        ${
          hasInfo
            ? `
          <div class="kv-box">
            ${paymentInfo.bankName ? `<div><span>Bank / Tujuan</span><strong>${escapeHtml(paymentInfo.bankName)}</strong></div>` : ""}
            ${
              paymentInfo.accountNumber
                ? `<div><span>No. Rekening</span><strong>${escapeHtml(paymentInfo.accountNumber)} <button type="button" class="btn btn-outline btn-xs" data-action="copy-text" data-text="${escapeHtml(paymentInfo.accountNumber)}">${icon("copy", "", 12)} Salin</button></strong></div>`
                : ""
            }
            ${paymentInfo.accountHolder ? `<div><span>Atas Nama</span><strong>${escapeHtml(paymentInfo.accountHolder)}</strong></div>` : ""}
            ${paymentInfo.ewalletNote ? `<div><span>Catatan E-Wallet</span><strong>${escapeHtml(paymentInfo.ewalletNote)}</strong></div>` : ""}
          </div>
        `
            : `<div class="muted-note">Bendahara belum mengatur rekening atau QRIS transfer.</div>`
        }
        ${
          isBendahara
            ? `<button type="button" class="btn btn-primary btn-block" data-action="open-edit-payment">Ubah Rekening & QRIS</button>`
            : ""
        }
      </div>
    </div>
  `;
}

export function renderEditPaymentModal(paymentInfo, hasQris) {
  return `
    <div class="modal-card">
      <div class="modal-head">
        <h3>Atur Rekening & QRIS</h3>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>
      <form id="paymentInfoForm" class="stack-12">
        <label class="field-group">
          <span class="field-label">Nama Bank / E-Wallet</span>
          <input type="text" name="bankName" class="input" value="${escapeHtml(paymentInfo.bankName || "")}" placeholder="Contoh: BCA / Mandiri / DANA" />
        </label>
        <label class="field-group">
          <span class="field-label">Nomor Rekening / HP E-Wallet</span>
          <input type="text" name="accountNumber" class="input" value="${escapeHtml(paymentInfo.accountNumber || "")}" placeholder="Contoh: 1234567890" />
        </label>
        <label class="field-group">
          <span class="field-label">Atas Nama</span>
          <input type="text" name="accountHolder" class="input" value="${escapeHtml(paymentInfo.accountHolder || "")}" placeholder="Nama pemilik rekening" />
        </label>
        <label class="field-group">
          <span class="field-label">Catatan Tambahan</span>
          <input type="text" name="ewalletNote" class="input" value="${escapeHtml(paymentInfo.ewalletNote || "")}" placeholder="Misal: Sertakan No. Rumah di berita transfer" />
        </label>
        <label class="field-group">
          <span class="field-label">Unggah Gambar QRIS Baru (Opsional)</span>
          <input type="file" name="qrisFile" accept="image/*" class="input-file" />
          ${hasQris ? `<label class="checkbox-row"><input type="checkbox" name="removeQris" /> <span>Hapus gambar QRIS saat ini</span></label>` : ""}
        </label>
        <div class="modal-actions">
          <button type="button" class="btn btn-outline" data-action="close-modal">Batal</button>
          <button type="submit" class="btn btn-primary">Simpan</button>
        </div>
      </form>
    </div>
  `;
}

export function renderHouseRegistrationFormModal({ existing = null }) {
  const isEdit = Boolean(existing);
  const selectedHouse = existing?.houseId || "D1-01";
  const status = existing?.status === "blocked" ? "blocked" : "active";
  const houseOptions = BlokD1Directory.houseIds
    .map((h) => {
      const occupant = BlokD1Directory.defaultResidentMap[h] || h;
      return `<option value="${h}" ${h === selectedHouse ? "selected" : ""}>${h} — ${escapeHtml(occupant)}</option>`;
    })
    .join("");

  return `
    <div class="modal-card">
      <div class="modal-head">
        <div>
          <h3>${isEdit ? "Edit Data Akun Warga" : "Tambah Email Warga Terdaftar"}</h3>
          <div class="muted-sub">Bendahara dapat mengubah nomor rumah, email, nama, catatan, atau memblokir akun.</div>
        </div>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>
      <form id="houseRegForm" class="stack-12">
        <input type="hidden" name="docId" value="${escapeHtml(existing?.docId || existing?.id || "")}" />
        <input type="hidden" name="userId" value="${escapeHtml(existing?.userId || "")}" />

        <label class="field-group">
          <span class="field-label">Alamat Email Google</span>
          <input type="email" name="email" class="input" required maxlength="160" value="${escapeHtml(existing?.email || "")}" placeholder="contoh@gmail.com" />
        </label>

        <label class="field-group">
          <span class="field-label">Nama Warga / Anggota Keluarga</span>
          <input type="text" name="residentName" class="input" required minlength="2" maxlength="40" value="${escapeHtml(existing?.residentName || "")}" placeholder="Nama penghuni" />
        </label>

        <label class="field-group">
          <span class="field-label">Nomor Rumah (D1-01 s/d D1-21)</span>
          <select name="houseId" class="input">${houseOptions}</select>
        </label>

        <label class="field-group">
          <span class="field-label">Status Akses Akun</span>
          <select name="status" class="input">
            <option value="active" ${status === "active" ? "selected" : ""}>Aktif (Boleh Masuk Kas)</option>
            <option value="blocked" ${status === "blocked" ? "selected" : ""}>Diblokir (Cabut Akses)</option>
          </select>
        </label>

        <label class="field-group">
          <span class="field-label">Catatan Bendahara (Opsional)</span>
          <input type="text" name="note" class="input" maxlength="200" value="${escapeHtml(existing?.note || "")}" placeholder="Misal: Istri Pak Wahyu / Pengontrak" />
        </label>

        <div class="modal-actions">
          <button type="button" class="btn btn-outline" data-action="close-modal">Batal</button>
          <button type="submit" class="btn btn-primary">${isEdit ? "Simpan Perubahan" : "Tambahkan Email"}</button>
        </div>
      </form>
    </div>
  `;
}

export function renderAccessApprovalModal(pendingRequests) {
  const listHtml =
    pendingRequests.length === 0
      ? `<div class="muted-note">Semua permintaan akses warga sudah selesai ditinjau.</div>`
      : pendingRequests
          .map((req) => {
            const uid = req.userId || req.id;
            const houseOptions = BlokD1Directory.houseIds
              .map(
                (h) =>
                  `<option value="${h}" ${h === req.requestedHouseId ? "selected" : ""}>${h}</option>`
              )
              .join("");
            return `
              <div class="approval-item" data-req-uid="${escapeHtml(uid)}">
                <div class="fw-semibold">${escapeHtml(req.requesterName)} → ${escapeHtml(req.requestedHouseId)}</div>
                <div class="muted-sub">${escapeHtml(req.requesterEmail)}</div>
                <div class="approval-controls">
                  <select class="input" id="approveHouse_${escapeHtml(uid)}">${houseOptions}</select>
                  <label class="checkbox-row"><input type="checkbox" id="useReqName_${escapeHtml(uid)}" /> <span>Pakai nama pemohon</span></label>
                </div>
                <div class="row-gap-8">
                  <button type="button" class="btn btn-success flex-1" data-action="approve-req" data-uid="${escapeHtml(uid)}">${icon("check", "", 15)} Setujui</button>
                  <button type="button" class="btn btn-danger-outline flex-1" data-action="reject-req" data-uid="${escapeHtml(uid)}">Tolak</button>
                </div>
              </div>
            `;
          })
          .join("");

  return `
    <div class="modal-card">
      <div class="modal-head">
        <h3>Persetujuan Akses Warga (${pendingRequests.length})</h3>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>
      <div class="stack-12">${listHtml}</div>
    </div>
  `;
}

export function renderAnnouncementModal(existing) {
  const cat = existing?.category || "Info";
  const catOptions = BlokD1Directory.announcementCategories
    .map(
      (c) => `<option value="${c}" ${c === cat ? "selected" : ""}>${c}</option>`
    )
    .join("");
  return `
    <div class="modal-card">
      <div class="modal-head">
        <h3>${existing ? "Edit Pengumuman" : "Buat Pengumuman Blok D1"}</h3>
        <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
      </div>
      <form id="announcementForm" class="stack-12">
        <input type="hidden" name="id" value="${escapeHtml(existing?.id || existing?.docId || "")}" />
        <label class="field-group">
          <span class="field-label">Kategori</span>
          <select name="category" class="input">${catOptions}</select>
        </label>
        <label class="field-group">
          <span class="field-label">Judul</span>
          <input type="text" name="title" class="input" required maxlength="80" value="${escapeHtml(existing?.title || "")}" placeholder="Contoh: Kerja Bakti Minggu Pagi" />
        </label>
        <label class="field-group">
          <span class="field-label">Isi Pengumuman</span>
          <textarea name="body" class="input textarea" required maxlength="500" rows="4" placeholder="Tulis detail info untuk warga...">${escapeHtml(existing?.body || "")}</textarea>
        </label>
        <label class="checkbox-row">
          <input type="checkbox" name="pinned" ${existing?.pinned ? "checked" : ""} />
          <span>Sematkan di bagian paling atas</span>
        </label>
        <div class="modal-actions">
          <button type="button" class="btn btn-outline" data-action="close-modal">Batal</button>
          <button type="submit" class="btn btn-primary">Terbitkan</button>
        </div>
      </form>
    </div>
  `;
}

export function renderSimpleTreasurerModals(type, ctx) {
  if (type === "opening-balance") {
    return `
      <div class="modal-card modal-sm">
        <div class="modal-head">
          <h3>Saldo Awal Tahun ${ctx.selectedYear}</h3>
          <button type="button" class="icon-btn-sm" data-action="close-modal">${icon("x", "", 16)}</button>
        </div>
        <form id="openingBalanceForm" class="stack-12">
          <label class="field-group">
            <span class="field-label">Nominal Saldo Awal (Rp)</span>
            <input type="number" name="amount" id="openingBalanceInput" class="input" min="0" value="${Number(ctx.yearSummary?.openingBalance || 0)}" required />
          </label>
          <button type="button" class="btn btn-outline btn-block" data-action="fetch-prev-balance">Ambil dari Saldo Akhir ${ctx.selectedYear - 1}</button>
          <div class="modal-actions">
            <button type="button" class="btn btn-outline" data-action="close-modal">Batal</button>
            <button type="submit" class="btn btn-primary">Simpan</button>
          </div>
        </form>
      </div>
    `;
  }
  if (type === "monthly-fee") {
    return `
      <div class="modal-card modal-sm">
        <div class="modal-head">
          <h3>Ubah Nominal Iuran Bulanan</h3>
          <button type="button" class="icon-btn-sm" data-action="close-modal">${icon("x", "", 16)}</button>
        </div>
        <form id="monthlyFeeForm" class="stack-12">
          <label class="field-group">
            <span class="field-label">Tarif Iuran per Rumah (Rp)</span>
            <input type="number" name="fee" class="input" min="1000" max="10000000" step="1000" value="${Number(ctx.ledgerConfig?.monthlyFee || 10000)}" required />
          </label>
          <div class="modal-actions">
            <button type="button" class="btn btn-outline" data-action="close-modal">Batal</button>
            <button type="submit" class="btn btn-primary">Simpan</button>
          </div>
        </form>
      </div>
    `;
  }
  if (type === "change-pin") {
    return `
      <div class="modal-card modal-sm">
        <div class="modal-head">
          <h3>Ubah PIN Bendahara</h3>
          <button type="button" class="icon-btn-sm" data-action="close-modal">${icon("x", "", 16)}</button>
        </div>
        <form id="changePinForm" class="stack-12">
          <label class="field-group">
            <span class="field-label">PIN Lama (6 Angka)</span>
            <input type="password" name="oldPin" class="input" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" required />
          </label>
          <label class="field-group">
            <span class="field-label">PIN Baru (6 Angka)</span>
            <input type="password" name="newPin" class="input" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" required />
          </label>
          <div class="modal-actions">
            <button type="button" class="btn btn-outline" data-action="close-modal">Batal</button>
            <button type="submit" class="btn btn-primary">Simpan PIN</button>
          </div>
        </form>
      </div>
    `;
  }
  if (type === "treasurer-mgmt") {
    const emails = (ctx.ledgerConfig?.backupTreasurerEmails || []).join("\n");
    return `
      <div class="modal-card">
        <div class="modal-head">
          <h3>Bendahara & Cadangan</h3>
          <button type="button" class="icon-btn-sm" data-action="close-modal">${icon("x", "", 16)}</button>
        </div>
        <form id="treasurerMgmtForm" class="stack-12">
          <label class="field-group">
            <span class="field-label">Nama Penanda Tangan Laporan</span>
            <input type="text" name="treasurerName" class="input" required maxlength="60" value="${escapeHtml(ctx.ledgerConfig?.treasurerName || "Bendahara Blok D1")}" />
          </label>
          <label class="field-group">
            <span class="field-label">Email Bendahara Cadangan (Maks 5, pisahkan baris/koma)</span>
            <textarea name="backupEmails" class="input textarea" rows="3" placeholder="contoh1@gmail.com">${escapeHtml(emails)}</textarea>
          </label>
          <label class="checkbox-row">
            <input type="checkbox" name="claimPrimary" />
            <span>Tetapkan akun Google saya sebagai Bendahara Utama</span>
          </label>
          <div class="modal-actions">
            <button type="button" class="btn btn-outline" data-action="close-modal">Batal</button>
            <button type="submit" class="btn btn-primary">Simpan</button>
          </div>
        </form>
      </div>
    `;
  }
  if (type === "app-update") {
    const up = ctx.ledgerConfig?.appUpdate || {};
    const editableDownloadUrl = GithubReleaseHelper.isGithubReleasePageUrl(up.downloadUrl || "")
      ? ""
      : up.downloadUrl || "";
    return `
      <div class="modal-card">
        <div class="modal-head">
          <h3>Pengaturan Link APK & Rilis</h3>
          <button type="button" class="icon-btn-sm" data-action="close-modal">${icon("x", "", 16)}</button>
        </div>
        <form id="appUpdateForm" class="stack-12">
          <div class="info-banner">
            Agar warga bisa langsung mengunduh file <strong>.apk dalam 1 klik</strong> (tanpa masuk ke halaman rilis): tempel link langsung file <code>.apk</code> di kolom URL, <strong>atau</strong> isi Repo GitHub publik lalu kosongkan kolom URL.
          </div>
          <label class="field-group">
            <span class="field-label">Versi Terbaru (mis. 1.8)</span>
            <input type="text" name="latestVersionName" class="input" required maxlength="24" value="${escapeHtml(up.latestVersionName || "1.8")}" />
          </label>
          <label class="field-group">
            <span class="field-label">Kode Build (mis. 9)</span>
            <input type="number" name="latestVersionCode" class="input" required min="1" max="100000" value="${Number(up.latestVersionCode || 9)}" />
          </label>
          <label class="field-group">
            <span class="field-label">Repo GitHub Publik (pemilik/nama-repo, Opsional)</span>
            <input type="text" name="githubRepo" class="input" maxlength="100" value="${escapeHtml(up.githubRepo || "")}" placeholder="mis. namauser/kas-blok-d1" />
          </label>
          <label class="field-group">
            <span class="field-label">URL Unduhan Langsung File APK (.apk / Google Drive)</span>
            <input type="url" name="downloadUrl" class="input" maxlength="300" value="${escapeHtml(editableDownloadUrl)}" placeholder="https://.../Kas-Blok-D1-latest.apk" />
          </label>
          <label class="field-group">
            <span class="field-label">Catatan Rilis</span>
            <input type="text" name="releaseNotes" class="input" maxlength="300" value="${escapeHtml(up.releaseNotes || "")}" />
          </label>
          <div class="modal-actions">
            <button type="button" class="btn btn-outline" data-action="close-modal">Batal</button>
            <button type="submit" class="btn btn-primary">Simpan</button>
          </div>
        </form>
      </div>
    `;
  }
  if (type === "ntfy-settings") {
    const cfg = ctx.notificationSettings || {};
    const topic = cfg.ntfyTopic || NtfyHelper.generateDefaultTopic();
    const browserSupported = typeof Notification !== "undefined";
    const browserPerm = browserSupported ? Notification.permission : "unsupported";
    const browserLabel = !browserSupported
      ? "Browser tidak mendukung notifikasi"
      : browserPerm === "granted"
        ? "Notifikasi Browser aktif"
        : browserPerm === "denied"
          ? "Diblokir — izinkan lewat ikon gembok di address bar browser"
          : "Notifikasi Browser belum diizinkan";
    return `
      <div class="modal-card">
        <div class="modal-head">
          <h3>Notifikasi Warga Masuk</h3>
          <button type="button" class="icon-btn-sm" data-action="close-modal" aria-label="Tutup">${icon("x", "", 16)}</button>
        </div>
        <div class="stack-12">
          <div class="kv-box">
            <div>
              <span>Notifikasi Saat Website Dibuka</span>
              <strong>${escapeHtml(browserLabel)}</strong>
            </div>
            ${
              browserSupported && browserPerm !== "granted"
                ? `<div style="margin-top:8px"><button type="button" class="btn btn-outline btn-sm" data-action="request-browser-notif">${icon("bell", "", 14)} Aktifkan Notifikasi Browser</button></div>`
                : ""
            }
          </div>

          <form id="ntfySettingsForm" class="stack-12 section-divider">
            <label class="checkbox-row">
              <input type="checkbox" name="ntfyEnabled" ${cfg.ntfyEnabled ? "checked" : ""} />
              <span>Aktifkan notifikasi instan <strong>ntfy</strong> (1-2 detik ke HP Bendahara)</span>
            </label>

            <label class="field-group">
              <span class="field-label">Nama Topik Rahasia ntfy</span>
              <input type="text" name="ntfyTopic" id="ntfyTopicInput" class="input" maxlength="64" value="${escapeHtml(topic)}" placeholder="kas-blok-d1-xxxxxxxxxxxx" />
              <span class="muted-xs">8-64 karakter (huruf, angka, '-' atau '_'). Jangan bagikan nama topik ke warga.</span>
            </label>

            <div class="row-gap-8 flex-wrap">
              <button type="button" class="btn btn-outline btn-xs" data-action="gen-ntfy-topic">Buat Acak</button>
              <button type="button" class="btn btn-outline btn-xs" data-action="copy-ntfy-topic">${icon("copy", "", 13)} Salin Topik</button>
              <button type="button" class="btn btn-outline btn-xs" data-action="open-ntfy-link">Buka ntfy.sh</button>
              <button type="button" class="btn btn-outline btn-xs" data-action="test-ntfy">${icon("bell", "", 13)} Uji Kirim</button>
            </div>

            <div class="info-banner">
              <strong>Cara cepat di HP Bendahara:</strong><br/>
              1. Pasang aplikasi <strong>ntfy</strong> (Play Store / App Store) atau buka ntfy.sh.<br/>
              2. Tekan <strong>+</strong> (Subscribe) lalu tempel Nama Topik di atas.<br/>
              3. Centang aktifkan ntfy di atas lalu klik <strong>Simpan</strong>.
            </div>

            <div class="modal-actions">
              <button type="button" class="btn btn-outline" data-action="close-modal">Tutup</button>
              <button type="submit" class="btn btn-primary">Simpan</button>
            </div>
          </form>
        </div>
      </div>
    `;
  }
  return "";
}
