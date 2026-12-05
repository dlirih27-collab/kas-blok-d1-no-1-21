package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.BlokD1Directory
import com.example.data.CashTransaction
import com.example.data.LedgerConfig
import com.example.data.PhoneFormat
import com.example.data.TransactionType
import com.example.data.YearlyLedgerSummary
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CurrencyFormat {
  private val idLocale = Locale.forLanguageTag("id-ID")
  private val numberFormat: NumberFormat =
    NumberFormat.getNumberInstance(idLocale).apply { maximumFractionDigits = 0 }

  fun formatRupiah(amount: Long): String {
    val absFormatted = numberFormat.format(kotlin.math.abs(amount))
    return if (amount < 0) "-Rp $absFormatted" else "Rp $absFormatted"
  }

  fun formatCompactRupiah(amount: Long): String {
    val abs = kotlin.math.abs(amount)
    val prefix = if (amount < 0) "-" else ""
    return when {
      abs >= 1_000_000L -> "${prefix}${String.format(idLocale, "%.1fjt", abs / 1_000_000.0)}"
      abs >= 1_000L -> "${prefix}${abs / 1_000}rb"
      else -> "${prefix}$abs"
    }
  }
}

object ContactLauncher {
  fun dialResident(context: Context, phone: String): Result<Unit> {
    val clean = PhoneFormat.sanitizeInput(phone)
    if (clean.isBlank()) return Result.failure(IllegalArgumentException("Nomor telepon kosong."))
    return try {
      val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
      context.startActivity(intent)
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun openWhatsApp(
    context: Context,
    phone: String,
    houseId: String,
    residentName: String,
    monthName: String,
    year: Int,
    monthlyFee: Long,
    isBendaharaReminder: Boolean,
  ): Result<Unit> {
    val waDigits = PhoneFormat.toWhatsAppDigits(phone)
    if (waDigits.length < 8) {
      return Result.failure(IllegalArgumentException("Nomor WhatsApp tidak valid."))
    }
    val message =
      if (isBendaharaReminder) {
        "Halo Bapak/Ibu $residentName ($houseId), izin mengingatkan iuran kas warga Blok D1 bulan $monthName $year sebesar ${CurrencyFormat.formatRupiah(monthlyFee)}. Terima kasih."
      } else {
        "Halo Bapak/Ibu $residentName ($houseId), warga Blok D1."
      }
    val url = "https://wa.me/$waDigits?text=${Uri.encode(message)}"
    return try {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
      context.startActivity(intent)
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun sendPaymentConfirmation(
    context: Context,
    treasurerName: String,
    houseId: String?,
    residentName: String?,
    monthName: String,
    year: Int,
    monthlyFee: Long,
  ) {
    val houseLabel =
      if (!houseId.isNullOrBlank()) "$houseId (${residentName.orEmpty().ifBlank { houseId }})"
      else "warga Blok D1"
    val body =
      "Halo ${treasurerName.ifBlank { "Bendahara Blok D1" }}, saya dari rumah $houseLabel sudah transfer iuran kas Blok D1 bulan $monthName $year sebesar ${CurrencyFormat.formatRupiah(monthlyFee)}. Mohon dicek ya, terima kasih."
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Konfirmasi Transfer Iuran Kas Blok D1")
        putExtra(Intent.EXTRA_TEXT, body)
      }
    context.startActivity(Intent.createChooser(intent, "Kirim Konfirmasi ke WhatsApp"))
  }

  fun shareUnpaidSummaryToWhatsApp(
    context: Context,
    ledger: LedgerConfig,
    summary: YearlyLedgerSummary,
    month: Int,
  ) {
    val year = summary.year.toInt()
    val monthName = BlokD1Directory.monthNamesFull[(month - 1).coerceIn(0, 11)]
    val unpaid =
      ledger.orderedResidents().filter { (houseId, _) ->
        !summary.isHousePaid(houseId, month)
      }
    val text =
      if (unpaid.isEmpty()) {
        "Alhamdulillah, seluruh 21 rumah Blok D1 sudah lunas iuran bulan $monthName $year. Terima kasih atas partisipasinya!"
      } else {
        buildString {
          appendLine("Assalamu'alaikum / Selamat pagi Bapak/Ibu warga Blok D1.")
          appendLine("Izin mengingatkan iuran kas wajib bulan *$monthName $year* (${CurrencyFormat.formatRupiah(ledger.monthlyFee)}/rumah).")
          appendLine()
          appendLine("Rumah yang belum tercatat lunas (${unpaid.size} rumah):")
          unpaid.forEachIndexed { index, (houseId, name) ->
            appendLine("${index + 1}. $houseId — $name")
          }
          val payment = ledger.parsedPaymentInfo()
          if (payment.accountNumber.isNotBlank()) {
            appendLine()
            appendLine("Transfer: ${payment.bankName.ifBlank { "Rekening Kas" }} ${payment.accountNumber} a.n. ${payment.accountHolder}")
          }
          appendLine()
          append("Terima kasih 🙏")
        }
      }
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Pengingat Iuran $monthName $year")
        putExtra(Intent.EXTRA_TEXT, text)
      }
    context.startActivity(Intent.createChooser(intent, "Bagikan Pengingat ke WhatsApp"))
  }
}

object ReportGenerator {
  private val idLocale = Locale.forLanguageTag("id-ID")

  fun buildTextSummary(
    ledger: LedgerConfig,
    summary: YearlyLedgerSummary,
    month: Int,
    monthTransactions: List<CashTransaction>,
  ): String {
    val year = summary.year.toInt()
    val monthName = BlokD1Directory.monthNamesFull[month - 1]
    val paidHouses = mutableListOf<String>()
    val unpaidHouses = mutableListOf<String>()

    ledger.orderedResidents().forEach { (houseId, name) ->
      if (summary.isHousePaid(houseId, month)) {
        paidHouses.add("$houseId ($name)")
      } else {
        unpaidHouses.add("$houseId ($name)")
      }
    }

    val monthIncome = summary.monthlyIncome[month.toString()] ?: 0L
    val monthExpense = summary.monthlyExpense[month.toString()] ?: 0L
    val payment = ledger.parsedPaymentInfo()

    return buildString {
      appendLine("*LAPORAN KAS WARGA BLOK D1*")
      appendLine("Periode: $monthName $year")
      appendLine("Iuran Wajib: ${CurrencyFormat.formatRupiah(ledger.monthlyFee)}/bulan")
      appendLine("━━━━━━━━━━━━━━━━━━━━━━")
      appendLine("*SALDO KAS TERKINI:* ${CurrencyFormat.formatRupiah(summary.currentBalance)}")
      appendLine("• Pemasukan ($monthName): ${CurrencyFormat.formatRupiah(monthIncome)}")
      appendLine("• Pengeluaran ($monthName): ${CurrencyFormat.formatRupiah(monthExpense)}")
      appendLine("• Total Pemasukan $year: ${CurrencyFormat.formatRupiah(summary.totalIncome)}")
      appendLine("• Total Pengeluaran $year: ${CurrencyFormat.formatRupiah(summary.totalExpense)}")
      appendLine()
      appendLine("*STATUS IURAN $monthName (${paidHouses.size}/21 Lunas):*")
      if (paidHouses.isNotEmpty()) {
        appendLine("Sudah Bayar: ${paidHouses.joinToString(", ")}")
      }
      if (unpaidHouses.isNotEmpty()) {
        appendLine("Belum Bayar: ${unpaidHouses.joinToString(", ")}")
      }
      val nonDues = monthTransactions.filter { it.parsedType != TransactionType.DUES }
      if (nonDues.isNotEmpty()) {
        appendLine()
        appendLine("*MUTASI KAS NON-IURAN ($monthName):*")
        nonDues.take(15).forEach { tx ->
          val sign = if (tx.parsedType == TransactionType.EXPENSE) "-" else "+"
          val notePart = if (tx.note.isNotBlank()) " (${tx.note})" else ""
          val receiptTag = if (tx.hasReceipt) " [Nota]" else ""
          appendLine("• $sign${CurrencyFormat.formatRupiah(tx.amount)} · ${tx.category}$notePart$receiptTag")
        }
      }
      if (payment.isConfigured && (payment.bankName.isNotBlank() || payment.accountNumber.isNotBlank())) {
        appendLine()
        appendLine("*INFO PEMBAYARAN IURAN:*")
        if (payment.bankName.isNotBlank()) {
          appendLine("${payment.bankName}: ${payment.accountNumber} (a.n. ${payment.accountHolder.ifBlank { ledger.treasurerName }})")
        }
        if (payment.ewalletNote.isNotBlank()) {
          appendLine("E-Wallet / Catatan: ${payment.ewalletNote}")
        }
      }
    }.trim()
  }

  fun shareTextReport(
    context: Context,
    ledger: LedgerConfig,
    summary: YearlyLedgerSummary,
    month: Int,
    monthTransactions: List<CashTransaction>,
  ) {
    val text = buildTextSummary(ledger, summary, month, monthTransactions)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
          Intent.EXTRA_SUBJECT,
          "Laporan Kas Warga Blok D1 - ${BlokD1Directory.monthNamesFull[month - 1]} ${summary.year}",
        )
        putExtra(Intent.EXTRA_TEXT, text)
      }
    context.startActivity(Intent.createChooser(intent, "Bagikan Ringkasan Kas"))
  }

  fun sharePdfReport(
    context: Context,
    ledger: LedgerConfig,
    summary: YearlyLedgerSummary,
    month: Int,
    monthTransactions: List<CashTransaction>,
  ): Result<Unit> {
    return try {
      val year = summary.year.toInt()
      val monthName = BlokD1Directory.monthNamesFull[month - 1]
      val document = PdfDocument()
      val pageWidth = 595
      val pageHeight = 842
      val left = 36f
      val right = pageWidth - left
      val contentWidth = right - left

      var pageNumber = 1
      var page =
        document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
      var canvas = page.canvas

      val titlePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#064E3B")
          textSize = 16.5f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
      val subtitlePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#0F172A")
          textSize = 10.5f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
      val sectionPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#065F46")
          textSize = 12f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
      val headerTextPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#064E3B")
          textSize = 9.5f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
      val headerRightPaint =
        Paint(headerTextPaint).apply { textAlign = Paint.Align.RIGHT }
      val bodyPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#1E293B")
          textSize = 9.2f
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
      val bodyBoldPaint =
        Paint(bodyPaint).apply {
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
      val bodyRightPaint =
        Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
      val paidPaint =
        Paint(bodyBoldPaint).apply {
          color = Color.parseColor("#059669")
          textAlign = Paint.Align.RIGHT
        }
      val unpaidPaint =
        Paint(bodyBoldPaint).apply {
          color = Color.parseColor("#D97706")
          textAlign = Paint.Align.RIGHT
        }
      val expensePaint =
        Paint(bodyBoldPaint).apply {
          color = Color.parseColor("#E11D48")
          textAlign = Paint.Align.RIGHT
        }
      val mutedPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.parseColor("#64748B")
          textSize = 8.8f
        }
      val borderPaint =
        Paint().apply {
          color = Color.parseColor("#CBD5E1")
          strokeWidth = 0.8f
          style = Paint.Style.STROKE
        }
      val headerBgPaint =
        Paint().apply {
          color = Color.parseColor("#ECFDF5")
          style = Paint.Style.FILL
        }
      val zebraBgPaint =
        Paint().apply {
          color = Color.parseColor("#F8FAFC")
          style = Paint.Style.FILL
        }
      val accentLinePaint =
        Paint().apply {
          color = Color.parseColor("#059669")
          strokeWidth = 1.6f
        }

      var y = 34f

      fun newPage() {
        document.finishPage(page)
        pageNumber += 1
        page =
          document.startPage(
            PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
          )
        canvas = page.canvas
        y = 42f
      }

      fun ensureSpace(needed: Float) {
        if (y + needed > pageHeight - 44f) {
          newPage()
        }
      }

      // Official Blok D1 Letterhead (Kop Surat) with Logo
      val logoBitmap: Bitmap? =
        BitmapFactory.decodeResource(context.resources, R.drawable.logo_blok_d1)
      val headerTextLeft =
        if (logoBitmap != null) {
          val destRect = Rect(left.toInt(), 28, (left + 56).toInt(), 84)
          canvas.drawBitmap(logoBitmap, null, destRect, null)
          logoBitmap.recycle()
          left + 68f
        } else {
          left
        }

      canvas.drawText("KAS WARGA BLOK D1 · NO. 1–21", headerTextLeft, 45f, titlePaint)
      canvas.drawText("Paguyuban Warga — Rukun · Kompak · Guyub", headerTextLeft, 61f, subtitlePaint)
      val printedDate = SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale).format(Date())
      canvas.drawText("Periode: $monthName $year  |  Dicetak: $printedDate", headerTextLeft, 76f, mutedPaint)

      y = 94f
      canvas.drawLine(left, y, right, y, accentLinePaint)
      y += 18f

      // 1. Bordered Summary Table
      canvas.drawText("Ringkasan Saldo & Arus Kas", left, y, sectionPaint)
      y += 8f

      val rowHeight = 19f
      fun drawTwoColHeader(col1: String, col2: String) {
        ensureSpace(rowHeight + 4f)
        canvas.drawRect(left, y, right, y + rowHeight, headerBgPaint)
        canvas.drawRect(left, y, right, y + rowHeight, borderPaint)
        canvas.drawText(col1, left + 8f, y + 13f, headerTextPaint)
        canvas.drawText(col2, right - 8f, y + 13f, headerRightPaint)
        y += rowHeight
      }

      drawTwoColHeader("Keterangan", "Nominal")
      val monthIncome = summary.monthlyIncome[month.toString()] ?: 0L
      val monthExpense = summary.monthlyExpense[month.toString()] ?: 0L
      val summaryRows =
        listOf(
          "Saldo Awal Tahun $year" to CurrencyFormat.formatRupiah(summary.openingBalance),
          "Pemasukan Bulan $monthName" to CurrencyFormat.formatRupiah(monthIncome),
          "Pengeluaran Bulan $monthName" to CurrencyFormat.formatRupiah(monthExpense),
          "Total Iuran Wajib ($year)" to CurrencyFormat.formatRupiah(summary.totalDuesIncome),
          "Total Pemasukan Lain ($year)" to CurrencyFormat.formatRupiah(summary.totalOtherIncome),
          "Total Pengeluaran ($year)" to CurrencyFormat.formatRupiah(summary.totalExpense),
          "SALDO KAS TERKINI" to CurrencyFormat.formatRupiah(summary.currentBalance),
        )
      summaryRows.forEachIndexed { idx, (label, value) ->
        ensureSpace(rowHeight)
        if (idx % 2 == 1) {
          canvas.drawRect(left, y, right, y + rowHeight, zebraBgPaint)
        }
        canvas.drawRect(left, y, right, y + rowHeight, borderPaint)
        val isLast = idx == summaryRows.lastIndex
        canvas.drawText(label, left + 8f, y + 13f, if (isLast) bodyBoldPaint else bodyPaint)
        canvas.drawText(value, right - 8f, y + 13f, if (isLast) paidPaint else bodyRightPaint)
        y += rowHeight
      }

      // 2. Bordered 21-House Status Table
      y += 16f
      ensureSpace(44f)
      canvas.drawText(
        "Status Iuran $monthName $year (${summary.paidHousesCountForMonth(month)}/21 Lunas)",
        left,
        y,
        sectionPaint,
      )
      y += 8f

      val colHouseW = 58f
      val colNameW = 195f
      val colPhoneW = 145f
      val colStatusX = right

      fun drawDuesTableHeader() {
        ensureSpace(rowHeight)
        canvas.drawRect(left, y, right, y + rowHeight, headerBgPaint)
        canvas.drawRect(left, y, right, y + rowHeight, borderPaint)
        canvas.drawLine(left + colHouseW, y, left + colHouseW, y + rowHeight, borderPaint)
        canvas.drawLine(left + colHouseW + colNameW, y, left + colHouseW + colNameW, y + rowHeight, borderPaint)
        canvas.drawLine(left + colHouseW + colNameW + colPhoneW, y, left + colHouseW + colNameW + colPhoneW, y + rowHeight, borderPaint)

        canvas.drawText("Rumah", left + 8f, y + 13f, headerTextPaint)
        canvas.drawText("Nama Warga", left + colHouseW + 8f, y + 13f, headerTextPaint)
        canvas.drawText("No. Telp / WA", left + colHouseW + colNameW + 8f, y + 13f, headerTextPaint)
        canvas.drawText("Status", colStatusX - 8f, y + 13f, headerRightPaint)
        y += rowHeight
      }

      drawDuesTableHeader()
      val residentRowH = 17.5f
      ledger.orderedResidents().forEachIndexed { idx, (houseId, name) ->
        if (y + residentRowH > pageHeight - 44f) {
          newPage()
          drawDuesTableHeader()
        }
        val paid = summary.isHousePaid(houseId, month)
        val phone = ledger.phoneFor(houseId).ifBlank { "-" }
        if (idx % 2 == 1) {
          canvas.drawRect(left, y, right, y + residentRowH, zebraBgPaint)
        }
        canvas.drawRect(left, y, right, y + residentRowH, borderPaint)
        canvas.drawLine(left + colHouseW, y, left + colHouseW, y + residentRowH, borderPaint)
        canvas.drawLine(left + colHouseW + colNameW, y, left + colHouseW + colNameW, y + residentRowH, borderPaint)
        canvas.drawLine(left + colHouseW + colNameW + colPhoneW, y, left + colHouseW + colNameW + colPhoneW, y + residentRowH, borderPaint)

        canvas.drawText(houseId, left + 8f, y + 12f, bodyBoldPaint)
        canvas.drawText(name.take(26), left + colHouseW + 8f, y + 12f, bodyPaint)
        canvas.drawText(phone.take(18), left + colHouseW + colNameW + 8f, y + 12f, bodyPaint)
        val statusText =
          if (paid) "LUNAS (${CurrencyFormat.formatCompactRupiah(ledger.monthlyFee)})"
          else "BELUM"
        canvas.drawText(
          statusText,
          colStatusX - 8f,
          y + 12f,
          if (paid) paidPaint else unpaidPaint,
        )
        y += residentRowH
      }

      // 3. Bordered Monthly Transactions Table
      if (monthTransactions.isNotEmpty()) {
        y += 16f
        ensureSpace(44f)
        canvas.drawText("Rincian Mutasi Kas Bulan $monthName $year", left, y, sectionPaint)
        y += 8f

        val colDateW = 62f
        val colCatW = 140f
        val colNoteW = contentWidth - colDateW - colCatW - 105f

        fun drawTxTableHeader() {
          ensureSpace(rowHeight)
          canvas.drawRect(left, y, right, y + rowHeight, headerBgPaint)
          canvas.drawRect(left, y, right, y + rowHeight, borderPaint)
          canvas.drawLine(left + colDateW, y, left + colDateW, y + rowHeight, borderPaint)
          canvas.drawLine(left + colDateW + colCatW, y, left + colDateW + colCatW, y + rowHeight, borderPaint)
          canvas.drawLine(left + colDateW + colCatW + colNoteW, y, left + colDateW + colCatW + colNoteW, y + rowHeight, borderPaint)

          canvas.drawText("Tanggal", left + 6f, y + 13f, headerTextPaint)
          canvas.drawText("Kategori / Rumah", left + colDateW + 6f, y + 13f, headerTextPaint)
          canvas.drawText("Keterangan", left + colDateW + colCatW + 6f, y + 13f, headerTextPaint)
          canvas.drawText("Nominal", right - 6f, y + 13f, headerRightPaint)
          y += rowHeight
        }

        drawTxTableHeader()
        val dateFmt = SimpleDateFormat("dd/MM/yy", idLocale)
        monthTransactions.forEachIndexed { idx, tx ->
          if (y + residentRowH > pageHeight - 44f) {
            newPage()
            drawTxTableHeader()
          }
          if (idx % 2 == 1) {
            canvas.drawRect(left, y, right, y + residentRowH, zebraBgPaint)
          }
          canvas.drawRect(left, y, right, y + residentRowH, borderPaint)
          canvas.drawLine(left + colDateW, y, left + colDateW, y + residentRowH, borderPaint)
          canvas.drawLine(left + colDateW + colCatW, y, left + colDateW + colCatW, y + residentRowH, borderPaint)
          canvas.drawLine(left + colDateW + colCatW + colNoteW, y, left + colDateW + colCatW + colNoteW, y + residentRowH, borderPaint)

          val dateStr = if (tx.dateMillis > 0L) dateFmt.format(Date(tx.dateMillis)) else "-"
          val catLabel =
            if (tx.houseId.isNotBlank()) "${tx.houseId} · ${tx.residentName}" else tx.category
          val noteLabel =
            tx.note.ifBlank { tx.parsedType.label } + if (tx.hasReceipt) " [Nota]" else ""
          val sign = if (tx.parsedType == TransactionType.EXPENSE) "-" else "+"

          canvas.drawText(dateStr, left + 6f, y + 12f, bodyPaint)
          canvas.drawText(catLabel.take(22), left + colDateW + 6f, y + 12f, bodyPaint)
          canvas.drawText(noteLabel.take(32), left + colDateW + colCatW + 6f, y + 12f, bodyPaint)
          canvas.drawText(
            "$sign${CurrencyFormat.formatRupiah(tx.amount)}",
            right - 6f,
            y + 12f,
            if (tx.parsedType == TransactionType.EXPENSE) expensePaint else paidPaint,
          )
          y += residentRowH
        }
      }

      // 4. Formal Treasurer Signature Block (Tanda Tangan Bendahara)
      y += 22f
      ensureSpace(96f)
      val sigLeft = right - 195f
      val dateOnly = SimpleDateFormat("dd MMMM yyyy", idLocale).format(Date())
      canvas.drawText("Blok D1, $dateOnly", sigLeft, y, bodyPaint)
      y += 14f
      canvas.drawText("Bendahara Kas Warga Blok D1,", sigLeft, y, bodyBoldPaint)
      y += 42f
      canvas.drawLine(sigLeft, y, right - 10f, y, borderPaint)
      y += 14f
      val signerName = ledger.treasurerName.ifBlank { "Bendahara Blok D1" }
      canvas.drawText(signerName, sigLeft, y, bodyBoldPaint)
      if (!ledger.treasurerEmail.isNullOrBlank()) {
        y += 12f
        canvas.drawText(ledger.treasurerEmail, sigLeft, y, mutedPaint)
      }

      document.finishPage(page)

      val dir = File(context.cacheDir, "reports").apply { mkdirs() }
      val file = File(dir, "Laporan_Kas_Blok_D1_${year}_${month}.pdf")
      FileOutputStream(file).use { out -> document.writeTo(out) }
      document.close()

      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, "Laporan Kas Blok D1 - $monthName $year")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      context.startActivity(Intent.createChooser(intent, "Bagikan PDF Kas Blok D1"))
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}
