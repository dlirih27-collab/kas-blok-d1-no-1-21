package com.example.data

import java.util.Calendar
import java.util.Locale

class SpreadsheetParseException(
  message: String,
  val showSnippetHint: Boolean = false,
) : IllegalArgumentException(message)

/**
 * Pure-Kotlin JSON + CSV parser for Blok D1 spreadsheets and Apps Script exports.
 * Supports multi-year bundles, single-year JSON objects (Indonesian/English keys),
 * and CSV exports for dues checklists or cashflow tables without requiring Android org.json stubs.
 */
object SpreadsheetMigrationParser {

  private sealed interface JsonVal {
    data class Obj(val map: Map<String, JsonVal>) : JsonVal
    data class Arr(val list: List<JsonVal>) : JsonVal
    data class Str(val value: String) : JsonVal
    data class Num(val value: Double, val raw: String) : JsonVal
    data class Bool(val value: Boolean) : JsonVal
    data object Null : JsonVal
  }

  private class JsonReader(private val src: String) {
    private var idx = 0

    fun parse(): JsonVal {
      skipWs()
      if (idx >= src.length) throw SpreadsheetParseException("Respons kosong.")
      val v = readValue()
      skipWs()
      return v
    }

    private fun skipWs() {
      while (idx < src.length && src[idx].isWhitespace()) idx++
    }

    private fun readValue(): JsonVal {
      skipWs()
      if (idx >= src.length) throw SpreadsheetParseException("JSON tidak lengkap.")
      return when (val ch = src[idx]) {
        '{' -> readObject()
        '[' -> readArray()
        '"' -> JsonVal.Str(readString())
        't', 'f' -> readBool()
        'n' -> readNull()
        '-', in '0'..'9' -> readNumber()
        else -> throw SpreadsheetParseException("Karakter JSON tidak dikenali: '$ch'")
      }
    }

    private fun readObject(): JsonVal.Obj {
      idx++ // '{'
      skipWs()
      val out = linkedMapOf<String, JsonVal>()
      if (idx < src.length && src[idx] == '}') {
        idx++
        return JsonVal.Obj(out)
      }
      while (idx < src.length) {
        skipWs()
        if (idx >= src.length || src[idx] != '"') {
          throw SpreadsheetParseException("Format kunci JSON tidak valid.")
        }
        val key = readString()
        skipWs()
        if (idx >= src.length || src[idx] != ':') {
          throw SpreadsheetParseException("Tanda ':' diharapkan setelah kunci '$key'.")
        }
        idx++
        val value = readValue()
        out[key] = value
        skipWs()
        if (idx < src.length && src[idx] == ',') {
          idx++
          continue
        }
        if (idx < src.length && src[idx] == '}') {
          idx++
          return JsonVal.Obj(out)
        }
        throw SpreadsheetParseException("Format objek JSON tidak valid.")
      }
      throw SpreadsheetParseException("Objek JSON tidak ditutup.")
    }

    private fun readArray(): JsonVal.Arr {
      idx++ // '['
      skipWs()
      val out = mutableListOf<JsonVal>()
      if (idx < src.length && src[idx] == ']') {
        idx++
        return JsonVal.Arr(out)
      }
      while (idx < src.length) {
        out.add(readValue())
        skipWs()
        if (idx < src.length && src[idx] == ',') {
          idx++
          continue
        }
        if (idx < src.length && src[idx] == ']') {
          idx++
          return JsonVal.Arr(out)
        }
        throw SpreadsheetParseException("Format array JSON tidak valid.")
      }
      throw SpreadsheetParseException("Array JSON tidak ditutup.")
    }

    private fun readString(): String {
      idx++ // '"'
      val sb = StringBuilder()
      while (idx < src.length) {
        val c = src[idx++]
        if (c == '"') return sb.toString()
        if (c == '\\') {
          if (idx >= src.length) throw SpreadsheetParseException("Escape JSON terpotong.")
          when (val esc = src[idx++]) {
            '"' -> sb.append('"')
            '\\' -> sb.append('\\')
            '/' -> sb.append('/')
            'b' -> sb.append('\b')
            'f' -> sb.append('\u000C')
            'n' -> sb.append('\n')
            'r' -> sb.append('\r')
            't' -> sb.append('\t')
            'u' -> {
              if (idx + 4 > src.length) throw SpreadsheetParseException("Kode unicode JSON tidak valid.")
              val hex = src.substring(idx, idx + 4)
              sb.append(hex.toInt(16).toChar())
              idx += 4
            }
            else -> sb.append(esc)
          }
        } else {
          sb.append(c)
        }
      }
      throw SpreadsheetParseException("String JSON tidak ditutup.")
    }

    private fun readBool(): JsonVal.Bool {
      return if (src.startsWith("true", idx)) {
        idx += 4
        JsonVal.Bool(true)
      } else if (src.startsWith("false", idx)) {
        idx += 5
        JsonVal.Bool(false)
      } else {
        throw SpreadsheetParseException("Boolean JSON tidak valid.")
      }
    }

    private fun readNull(): JsonVal.Null {
      if (src.startsWith("null", idx)) {
        idx += 4
        return JsonVal.Null
      }
      throw SpreadsheetParseException("Literal JSON tidak dikenal.")
    }

    private fun readNumber(): JsonVal.Num {
      val start = idx
      if (src[idx] == '-') idx++
      while (idx < src.length && (src[idx].isDigit() || src[idx] in ".eE+-")) {
        idx++
      }
      val raw = src.substring(start, idx)
      val num = raw.toDoubleOrNull() ?: throw SpreadsheetParseException("Angka JSON tidak valid: $raw")
      return JsonVal.Num(num, raw)
    }
  }

  fun parseRawPayload(
    rawInput: String,
    fallbackYear: Int,
    baseResidents: Map<String, String> = BlokD1Directory.defaultResidentMap,
    basePhones: Map<String, String> = emptyMap(),
    defaultMonthlyFee: Long = BlokD1Directory.MONTHLY_FEE_IDR,
    sourceLabel: String = "Spreadsheet",
  ): SpreadsheetMigrationBundle {
    val clean = rawInput.trim().removePrefix("\uFEFF")
    if (clean.isBlank()) {
      throw SpreadsheetParseException("Data kosong. Pastikan URL atau file berisi data kas.")
    }

    val lowerPrefix = clean.take(300).lowercase(Locale.ROOT)
    if (lowerPrefix.startsWith("<!doctype") || lowerPrefix.startsWith("<html") || "<html" in lowerPrefix) {
      throw SpreadsheetParseException(
        message =
          "Link Web App masih mengembalikan halaman HTML, bukan data JSON. Tempelkan kode ekspor ?kasblokd1=1 pada fungsi doGet di Apps Script Anda lalu Deploy New Version.",
        showSnippetHint = true,
      )
    }

    if (clean.startsWith("{") || clean.startsWith("[")) {
      return parseJsonPayload(
        jsonText = clean,
        fallbackYear = fallbackYear,
        baseResidents = baseResidents,
        basePhones = basePhones,
        defaultMonthlyFee = defaultMonthlyFee,
        sourceLabel = sourceLabel,
      )
    }

    return parseCsvPayload(
      csvText = clean,
      fallbackYear = fallbackYear,
      baseResidents = baseResidents,
      basePhones = basePhones,
      defaultMonthlyFee = defaultMonthlyFee,
      sourceLabel = sourceLabel,
    )
  }

  private fun parseJsonPayload(
    jsonText: String,
    fallbackYear: Int,
    baseResidents: Map<String, String>,
    basePhones: Map<String, String>,
    defaultMonthlyFee: Long,
    sourceLabel: String,
  ): SpreadsheetMigrationBundle {
    val root = JsonReader(jsonText).parse()

    // Check Apps Script error or healthcheck ping
    if (root is JsonVal.Obj) {
      val errObj = root.obj("error")
      if (errObj != null) {
        val msg = errObj.str("message").orEmpty().ifBlank { "Apps Script mengembalikan error." }
        throw SpreadsheetParseException(
          message = "Apps Script membalas: \"$msg\". Gunakan kode ekspor JSON ?kasblokd1=1 agar aplikasi bisa membaca seluruh data tanpa login.",
          showSnippetHint = true,
        )
      }
      val okFlag = root.bool("ok")
      val pesan = root.str("pesan") ?: root.str("message")
      val hasDataKeys =
        root.getAny("years", "tahunList", "residents", "warga", "anggota", "transactions", "mutasi", "transaksi", "duesMonths", "iuran", "data") != null
      if (okFlag == false) {
        throw SpreadsheetParseException(
          message = pesan ?: "Apps Script menolak permintaan.",
          showSnippetHint = true,
        )
      }
      if (!hasDataKeys && pesan != null) {
        throw SpreadsheetParseException(
          message =
            "Link Web App Anda baru membalas status \"$pesan\" dan belum mengeluarkan data kas. Tambahkan blok kode ?kasblokd1=1 pada doGet Apps Script Anda (lihat panduan di bawah).",
          showSnippetHint = true,
        )
      }
    }

    val payloadObj: JsonVal.Obj =
      when (root) {
        is JsonVal.Obj -> {
          val nested = root.obj("data")
          if (nested != null && root.getAny("years", "residents", "warga", "transactions", "mutasi") == null) {
            nested
          } else {
            root
          }
        }
        is JsonVal.Arr -> JsonVal.Obj(mapOf("transactions" to root))
        else -> throw SpreadsheetParseException("Format JSON tidak dapat dibaca.")
      }

    val monthlyFee =
      (payloadObj.long("monthlyFee", "iuranBulanan", "nominalIuran", "tarifIuran") ?: defaultMonthlyFee)
        .coerceIn(1_000L, 10_000_000L)

    val mergedResidents =
      LinkedHashMap<String, String>().apply {
        BlokD1Directory.houseIds.forEach { houseId ->
          put(houseId, baseResidents[houseId] ?: BlokD1Directory.defaultResidentMap[houseId] ?: houseId)
        }
      }
    val mergedPhones = LinkedHashMap<String, String>(basePhones)
    var updatedNamesCount = 0
    var updatedPhonesCount = 0

    fun applyResidentInfo(houseId: String, name: String?, phone: String?) {
      val cleanName = name?.trim()?.take(40).orEmpty()
      if (cleanName.length >= 2 && mergedResidents[houseId] != cleanName) {
        mergedResidents[houseId] = cleanName
        updatedNamesCount++
      }
      if (phone != null) {
        val cleanPhone = PhoneFormat.sanitizeInput(phone)
        if (cleanPhone.isBlank()) {
          if (mergedPhones.remove(houseId) != null) updatedPhonesCount++
        } else if (PhoneFormat.isValidOrBlank(cleanPhone) && mergedPhones[houseId] != cleanPhone) {
          mergedPhones[houseId] = cleanPhone
          updatedPhonesCount++
        }
      }
    }

    // Parse top-level residents directory (array or object map)
    val rootDuesTop = mutableMapOf<String, MutableSet<Int>>()
    extractResidentsAndDues(
      rawResidents = payloadObj.getAny("residents", "warga", "anggota", "daftarWarga"),
      rawPhones = payloadObj.obj("residentPhones", "teleponWarga", "noHpWarga"),
      onResident = ::applyResidentInfo,
      onPaidMonth = { houseId, month -> rootDuesTop.getOrPut(houseId) { mutableSetOf() }.add(month) },
    )

    val rawYearsArr = payloadObj.arr("years", "tahunList", "multiYear", "daftarTahun")
    val parsedYears = mutableListOf<SpreadsheetYearImport>()

    if (rawYearsArr != null && rawYearsArr.isNotEmpty()) {
      for (item in rawYearsArr) {
        val yearObj = item as? JsonVal.Obj ?: continue
        parsedYears.add(
          parseSingleYearJson(
            yearObj = yearObj,
            fallbackYear = fallbackYear,
            defaultMonthlyFee = monthlyFee,
            fallbackDues = emptyMap(),
            onResident = ::applyResidentInfo,
          )
        )
      }
    } else {
      parsedYears.add(
        parseSingleYearJson(
          yearObj = payloadObj,
          fallbackYear = fallbackYear,
          defaultMonthlyFee = monthlyFee,
          fallbackDues = rootDuesTop,
          onResident = ::applyResidentInfo,
        )
      )
    }

    if (parsedYears.isEmpty()) {
      throw SpreadsheetParseException("Tidak ditemukan data tahun kas yang valid.", showSnippetHint = true)
    }

    val dedupedYears =
      parsedYears
        .groupBy { it.year }
        .values
        .map { it.last() }
        .sortedBy { it.year }

    return SpreadsheetMigrationBundle(
      sourceLabel = sourceLabel,
      monthlyFee = monthlyFee,
      residents = mergedResidents,
      residentPhones = mergedPhones,
      updatedNamesCount = updatedNamesCount,
      updatedPhonesCount = updatedPhonesCount,
      years = dedupedYears,
    )
  }

  private fun parseSingleYearJson(
    yearObj: JsonVal.Obj,
    fallbackYear: Int,
    defaultMonthlyFee: Long,
    fallbackDues: Map<String, Set<Int>>,
    onResident: (houseId: String, name: String?, phone: String?) -> Unit,
  ): SpreadsheetYearImport {
    val year = (yearObj.long("year", "tahun")?.toInt() ?: fallbackYear).coerceIn(2020, 2100)
    val openingBalance =
      (yearObj.long("openingBalance", "saldoAwal", "saldo_awal") ?: 0L).coerceAtLeast(0L)
    val yearFee = yearObj.long("monthlyFee", "iuranBulanan") ?: defaultMonthlyFee

    val duesSets = LinkedHashMap<String, MutableSet<Int>>()
    fallbackDues.forEach { (h, set) -> duesSets.getOrPut(h) { mutableSetOf() }.addAll(set) }

    extractResidentsAndDues(
      rawResidents = yearObj.getAny("residents", "warga", "anggota", "daftarWarga"),
      rawPhones = yearObj.obj("residentPhones", "teleponWarga"),
      onResident = onResident,
      onPaidMonth = { h, m -> duesSets.getOrPut(h) { mutableSetOf() }.add(m) },
    )

    // Parse duesMonths / iuran object: { "D1-01": [1,2], ... } or { "D1-01": { "1": true } }
    val duesMapObj = yearObj.obj("duesMonths", "iuran", "iuranBulananWarga", "rekapIuran")
    if (duesMapObj != null) {
      duesMapObj.map.forEach { (rawKey, valNode) ->
        val houseId = normalizeHouseId(rawKey) ?: return@forEach
        extractPaidMonthsFromNode(valNode).forEach { m ->
          duesSets.getOrPut(houseId) { mutableSetOf() }.add(m)
        }
      }
    }

    val duesPaidDates = LinkedHashMap<String, Long>()
    val duesPaidDatesObj = yearObj.obj("duesPaidDates", "tanggalIuran", "paidDates")
    if (duesPaidDatesObj != null) {
      duesPaidDatesObj.map.forEach { (rawKey, valNode) ->
        val match = Regex("""^(.+?)[_-](\d{1,2})$""").find(rawKey.trim()) ?: return@forEach
        val houseId = normalizeHouseId(match.groupValues[1]) ?: return@forEach
        val month = match.groupValues[2].toIntOrNull()?.takeIf { it in 1..12 } ?: return@forEach
        val rawDateStr = (valNode as? JsonVal.Str)?.value
        val rawMillisNum = (valNode as? JsonVal.Num)?.value?.toLong()
        val (_, _, resolvedMillis) = resolveDate(rawDateStr, rawMillisNum, year, month)
        duesPaidDates["${houseId}_$month"] = resolvedMillis
      }
    }

    val txList =
      yearObj.arr("transactions", "mutasi", "transaksi", "kas", "rows") ?: emptyList()
    val groupedExtras = LinkedHashMap<Int, MutableList<CashTransaction>>()
    var txSeq = 1

    for (node in txList) {
      val txObj = node as? JsonVal.Obj ?: continue
      val rawType = txObj.str("type", "jenis", "tipe", "arah")
      val rawIn = txObj.long("masuk", "pemasukan", "kredit", "in") ?: 0L
      val rawOut = txObj.long("keluar", "pengeluaran", "debit", "out") ?: 0L
      var amount = txObj.long("amount", "nominal", "jumlah", "nilai") ?: 0L
      val txType =
        when {
          rawOut > 0L && rawIn == 0L -> {
            if (amount <= 0L) amount = rawOut
            TransactionType.EXPENSE
          }
          rawIn > 0L && rawOut == 0L -> {
            if (amount <= 0L) amount = rawIn
            if (isDuesKeyword(rawType, txObj.str("category", "kategori"))) TransactionType.DUES
            else TransactionType.OTHER_INCOME
          }
          else -> parseTransactionType(rawType, txObj.str("category", "kategori"))
        }

      if (amount <= 0L) continue

      val rawDate = txObj.str("date", "tanggal", "tgl")
      val rawMillis = txObj.long("dateMillis", "timestamp")
      val rawMonth = txObj.long("month", "bulan")?.toInt()
      val (txYear, month, dateMillis) = resolveDate(rawDate, rawMillis, year, rawMonth ?: 1)
      if (txYear != year) continue

      if (txType == TransactionType.DUES) {
        val hId = normalizeHouseId(txObj.str("houseId", "noRumah", "rumah"))
        if (hId != null) {
          duesSets.getOrPut(hId) { mutableSetOf() }.add(month)
          if (!rawDate.isNullOrBlank() || (rawMillis != null && rawMillis > 1_000_000_000_000L)) {
            duesPaidDates["${hId}_$month"] = dateMillis
          }
        }
        continue
      }

      val defaultCat =
        if (txType == TransactionType.OTHER_INCOME) "Sumbangan Warga" else "Operasional"
      val category =
        txObj.str("category", "kategori")?.trim()?.takeIf { it.isNotBlank() }?.take(40)
          ?: defaultCat
      val note =
        txObj.str("note", "keterangan", "catatan", "uraian", "deskripsi")?.trim()?.take(120)
          ?: category

      val tx =
        CashTransaction(
          txId = "imp_${year}_${month}_${txSeq++}",
          type = txType.name,
          category = category,
          amount = amount,
          houseId = "",
          residentName = "",
          note = note,
          hasReceipt = false,
          dateMillis = dateMillis,
          createdBy = "",
        )
      groupedExtras.getOrPut(month) { mutableListOf() }.add(tx)
    }

    // Validate <= 250 transactions per month (Firestore rules limit)
    for (m in 1..12) {
      val duesCount = duesSets.values.count { m in it }
      val extrasCount = groupedExtras[m]?.size ?: 0
      if (duesCount + extrasCount > 250) {
        throw SpreadsheetParseException(
          "Bulan ${BlokD1Directory.monthNamesFull[m - 1]} $year melebihi batas maksimal 250 mutasi per bulan."
        )
      }
    }

    val cleanDues =
      duesSets
        .filter { it.key in BlokD1Directory.houseIds && it.value.isNotEmpty() }
        .mapValues { (_, set) -> set.filter { it in 1..12 }.distinct().sorted() }

    return SpreadsheetYearImport(
      year = year,
      openingBalance = openingBalance,
      duesMonths = cleanDues,
      extraTransactionsByMonth = groupedExtras,
      explicitMonthlyFee = yearFee,
      duesPaidDates = duesPaidDates,
    )
  }

  private fun extractResidentsAndDues(
    rawResidents: JsonVal?,
    rawPhones: JsonVal.Obj?,
    onResident: (houseId: String, name: String?, phone: String?) -> Unit,
    onPaidMonth: (houseId: String, month: Int) -> Unit,
  ) {
    when (rawResidents) {
      is JsonVal.Arr -> {
        for (item in rawResidents.list) {
          val obj = item as? JsonVal.Obj ?: continue
          val houseId =
            normalizeHouseId(obj.str("houseId", "id", "noRumah", "rumah", "nomor")) ?: continue
          val name = obj.str("name", "nama", "residentName", "penghuni")
          val phone = obj.str("phone", "noHp", "hp", "telepon", "wa")
          onResident(houseId, name, phone)

          val paidNode = obj.getAny("paidMonths", "bulanLunas", "iuran", "months")
          if (paidNode != null) {
            extractPaidMonthsFromNode(paidNode).forEach { m -> onPaidMonth(houseId, m) }
          }
          // Check direct Jan..Des / 1..12 columns inside resident row object
          obj.map.forEach { (k, v) ->
            val month = parseMonthToken(k)
            if (month != null && isTruthfulPaid(v)) {
              onPaidMonth(houseId, month)
            }
          }
        }
      }
      is JsonVal.Obj -> {
        rawResidents.map.forEach { (k, v) ->
          val houseId = normalizeHouseId(k) ?: return@forEach
          when (v) {
            is JsonVal.Str -> onResident(houseId, v.value, null)
            is JsonVal.Obj -> {
              val name = v.str("name", "nama", "residentName", "penghuni")
              val phone = v.str("phone", "noHp", "hp", "telepon", "wa")
              onResident(houseId, name, phone)
              val paidNode = v.getAny("paidMonths", "bulanLunas", "iuran", "months")
              if (paidNode != null) {
                extractPaidMonthsFromNode(paidNode).forEach { m -> onPaidMonth(houseId, m) }
              }
            }
            else -> Unit
          }
        }
      }
      else -> Unit
    }

    rawPhones?.map?.forEach { (k, v) ->
      val houseId = normalizeHouseId(k) ?: return@forEach
      val phone = (v as? JsonVal.Str)?.value ?: (v as? JsonVal.Num)?.raw
      if (phone != null) onResident(houseId, null, phone)
    }
  }

  fun detectRelationalTable(csvText: String): RelationalCsvTable? {
    val clean = csvText.trim().removePrefix("\uFEFF")
    if (clean.isEmpty() || clean.startsWith("{") || clean.startsWith("[") || "<html" in clean.take(200).lowercase(Locale.ROOT)) {
      return null
    }
    val headerLine = clean.lineSequence().firstOrNull { it.isNotBlank() } ?: return null
    val delimiter = detectCsvDelimiter(headerLine)
    val headers = splitCsvLine(headerLine, delimiter).map { it.trim().lowercase(Locale.ROOT) }.toSet()
    return when {
      "block_name" in headers && ("resident_name" in headers || "house_number" in headers) ->
        RelationalCsvTable.HOUSES
      "house_id" in headers && "phone" in headers ->
        RelationalCsvTable.HOUSE_CONTACTS
      "house_id" in headers && "payment_year" in headers && "payment_month" in headers ->
        RelationalCsvTable.PAYMENTS
      "expense_date" in headers && "amount" in headers ->
        RelationalCsvTable.EXPENSES
      "monthly_fee" in headers ->
        RelationalCsvTable.FEE_SETTINGS
      else -> null
    }
  }

  fun detectUnsupportedAuthOrLogTable(csvText: String): String? {
    val clean = csvText.trim().removePrefix("\uFEFF")
    if (clean.isEmpty() || clean.startsWith("{") || clean.startsWith("[")) return null
    val headerLine = clean.lineSequence().firstOrNull { it.isNotBlank() } ?: return null
    val delimiter = detectCsvDelimiter(headerLine)
    val headers = splitCsvLine(headerLine, delimiter).map { it.trim().lowercase(Locale.ROOT) }.toSet()
    return when {
      "kata_sandi_awal" in headers -> "kata_sandi_awal"
      "username" in headers && "hash" in headers && "salt" in headers -> "users"
      "waktu" in headers && "aksi" in headers && "tabel" in headers -> "log"
      else -> null
    }
  }

  fun parseRelationalCsvTables(
    tables: Map<RelationalCsvTable, String>,
    fallbackYear: Int,
    baseResidents: Map<String, String> = BlokD1Directory.defaultResidentMap,
    basePhones: Map<String, String> = emptyMap(),
    defaultMonthlyFee: Long = BlokD1Directory.MONTHLY_FEE_IDR,
    sourceLabel: String = "Multi-File CSV",
  ): SpreadsheetMigrationBundle {
    if (tables.isEmpty()) {
      throw SpreadsheetParseException("Belum ada file tabel CSV yang dipilih.")
    }
    if ((RelationalCsvTable.PAYMENTS in tables || RelationalCsvTable.HOUSE_CONTACTS in tables) &&
      RelationalCsvTable.HOUSES !in tables
    ) {
      throw SpreadsheetParseException(
        "Sertakan file houses.csv agar ID rumah pada tabel payments/house_contacts bisa dicocokkan ke D1-01 s.d. D1-21."
      )
    }

    val mergedResidents =
      LinkedHashMap<String, String>().apply {
        BlokD1Directory.houseIds.forEach { houseId ->
          put(houseId, baseResidents[houseId] ?: BlokD1Directory.defaultResidentMap[houseId] ?: houseId)
        }
      }
    val mergedPhones = LinkedHashMap<String, String>(basePhones)
    var updatedNamesCount = 0
    var updatedPhonesCount = 0

    val uuidToHouseId = LinkedHashMap<String, String>()

    // 1. Parse houses.csv
    tables[RelationalCsvTable.HOUSES]?.let { housesCsv ->
      val (headers, dataRows) = parseCsvTableRows(housesCsv, allowEmptyData = false, tableLabel = "houses")
      val idIdx = headers.indexOf("id")
      val blockIdx = headers.indexOfFirst { it in listOf("block_name", "no_rumah", "house_id") }
      val numIdx = headers.indexOf("house_number")
      val nameIdx = headers.indexOfFirst { it in listOf("resident_name", "nama", "name") }

      for (r in dataRows) {
        val rawBlock = if (blockIdx >= 0) r.getOrNull(blockIdx) else null
        val rawNum = if (numIdx >= 0) r.getOrNull(numIdx) else null
        val houseId = normalizeHouseId(rawBlock) ?: normalizeHouseId(rawNum) ?: continue
        val uuid = if (idIdx >= 0) r.getOrNull(idIdx)?.trim().orEmpty() else ""
        if (uuid.isNotEmpty()) {
          uuidToHouseId[uuid] = houseId
        }
        if (nameIdx >= 0) {
          val nm = r.getOrNull(nameIdx)?.trim()?.take(40).orEmpty()
          if (nm.length >= 2 && mergedResidents[houseId] != nm) {
            mergedResidents[houseId] = nm
            updatedNamesCount++
          }
        }
      }
    }

    // 2. Parse fee_settings.csv
    var resolvedFee = defaultMonthlyFee.coerceIn(1_000L, 10_000_000L)
    tables[RelationalCsvTable.FEE_SETTINGS]?.let { feeCsv ->
      val (headers, dataRows) = parseCsvTableRows(feeCsv, allowEmptyData = true, tableLabel = "fee_settings")
      val feeIdx = headers.indexOf("monthly_fee")
      val effectiveIdx = headers.indexOf("effective_from")
      if (feeIdx >= 0 && dataRows.isNotEmpty()) {
        val latestRow =
          if (effectiveIdx >= 0) {
            dataRows.maxByOrNull { it.getOrNull(effectiveIdx).orEmpty() }
          } else {
            dataRows.lastOrNull()
          }
        val parsedFee = latestRow?.getOrNull(feeIdx)?.let { parseRupiahString(it) } ?: 0L
        if (parsedFee in 1_000L..10_000_000L) {
          resolvedFee = parsedFee
        }
      }
    }

    // 3. Parse house_contacts.csv
    tables[RelationalCsvTable.HOUSE_CONTACTS]?.let { contactsCsv ->
      val (headers, dataRows) =
        parseCsvTableRows(contactsCsv, allowEmptyData = true, tableLabel = "house_contacts")
      val houseRefIdx = headers.indexOf("house_id")
      val phoneIdx = headers.indexOf("phone")
      if (houseRefIdx >= 0 && phoneIdx >= 0) {
        for (r in dataRows) {
          val rawRef = r.getOrNull(houseRefIdx)?.trim().orEmpty()
          val houseId = uuidToHouseId[rawRef] ?: normalizeHouseId(rawRef) ?: continue
          val rawPhone = r.getOrNull(phoneIdx).orEmpty()
          val cleanPhone = PhoneFormat.sanitizeInput(rawPhone)
          if (cleanPhone.isBlank()) {
            if (mergedPhones.remove(houseId) != null) updatedPhonesCount++
          } else if (PhoneFormat.isValidOrBlank(cleanPhone) && mergedPhones[houseId] != cleanPhone) {
            mergedPhones[houseId] = cleanPhone
            updatedPhonesCount++
          }
        }
      }
    }

    val duesByYear = LinkedHashMap<Int, LinkedHashMap<String, MutableSet<Int>>>()
    val duesPaidDatesByYear = LinkedHashMap<Int, LinkedHashMap<String, Long>>()
    val expensesByYear = LinkedHashMap<Int, LinkedHashMap<Int, MutableList<CashTransaction>>>()

    // 4. Parse payments.csv
    tables[RelationalCsvTable.PAYMENTS]?.let { paymentsCsv ->
      val (headers, dataRows) = parseCsvTableRows(paymentsCsv, allowEmptyData = true, tableLabel = "payments")
      val houseRefIdx = headers.indexOf("house_id")
      val yearIdx = headers.indexOf("payment_year")
      val monthIdx = headers.indexOf("payment_month")
      val statusIdx = headers.indexOf("status")
      val paidAtIdx = headers.indexOf("paid_at")

      if (houseRefIdx >= 0 && monthIdx >= 0 && statusIdx >= 0) {
        for (r in dataRows) {
          val statusVal = r.getOrNull(statusIdx)?.trim().orEmpty()
          if (!isTruthfulPaidString(statusVal)) continue

          val rawRef = r.getOrNull(houseRefIdx)?.trim().orEmpty()
          val houseId = uuidToHouseId[rawRef] ?: normalizeHouseId(rawRef) ?: continue
          val payYear =
            (if (yearIdx >= 0) r.getOrNull(yearIdx)?.trim()?.toIntOrNull() else null)
              ?.takeIf { it in 2020..2100 } ?: fallbackYear
          val payMonth =
            r.getOrNull(monthIdx)?.let { parseMonthToken(it) } ?: continue

          duesByYear
            .getOrPut(payYear) { linkedMapOf() }
            .getOrPut(houseId) { mutableSetOf() }
            .add(payMonth)

          val rawPaidAt = if (paidAtIdx >= 0) r.getOrNull(paidAtIdx)?.trim().orEmpty() else ""
          if (rawPaidAt.isNotEmpty()) {
            val (_, _, paidMillis) = resolveDate(rawPaidAt, null, payYear, payMonth)
            duesPaidDatesByYear
              .getOrPut(payYear) { linkedMapOf() }["${houseId}_$payMonth"] = paidMillis
          }
        }
      }
    }

    // 5. Parse expenses.csv (0 data rows is completely valid)
    tables[RelationalCsvTable.EXPENSES]?.let { expensesCsv ->
      val (headers, dataRows) = parseCsvTableRows(expensesCsv, allowEmptyData = true, tableLabel = "expenses")
      val dateIdx = headers.indexOfFirst { it in listOf("expense_date", "tanggal", "date") }
      val descIdx = headers.indexOfFirst { it in listOf("description", "keterangan", "uraian", "note") }
      val amountIdx = headers.indexOfFirst { it in listOf("amount", "nominal", "jumlah") }
      val catIdx = headers.indexOfFirst { it in listOf("category", "kategori") }

      var seq = 1
      if (amountIdx >= 0) {
        for (r in dataRows) {
          val amt = parseRupiahString(r.getOrNull(amountIdx).orEmpty())
          if (amt <= 0L) continue
          val rawDate = if (dateIdx >= 0) r.getOrNull(dateIdx) else null
          val (txYear, month, dateMillis) = resolveDate(rawDate, null, fallbackYear, 1)
          val category =
            (if (catIdx >= 0) r.getOrNull(catIdx)?.trim() else null)
              ?.takeIf { it.isNotBlank() }
              ?.take(40) ?: "Operasional"
          val note =
            (if (descIdx >= 0) r.getOrNull(descIdx)?.trim() else null)
              ?.takeIf { it.isNotBlank() }
              ?.take(120) ?: category

          val tx =
            CashTransaction(
              txId = "exp_${txYear}_${month}_${seq++}",
              type = TransactionType.EXPENSE.name,
              category = category,
              amount = amt,
              note = note,
              dateMillis = dateMillis,
            )
          expensesByYear
            .getOrPut(txYear) { linkedMapOf() }
            .getOrPut(month) { mutableListOf() }
            .add(tx)
        }
      }
    }

    val allYears = (duesByYear.keys + expensesByYear.keys).ifEmpty { setOf(fallbackYear) }.sorted()
    val yearImports =
      allYears.map { y ->
        val yearDues = duesByYear[y]?.mapValues { it.value.sorted() } ?: emptyMap()
        val yearExtras = expensesByYear[y] ?: emptyMap()
        for (m in 1..12) {
          val duesCount = yearDues.values.count { m in it }
          val extrasCount = yearExtras[m]?.size ?: 0
          if (duesCount + extrasCount > 250) {
            throw SpreadsheetParseException(
              "Bulan ${BlokD1Directory.monthNamesFull[m - 1]} $y melebihi batas maksimal 250 mutasi per bulan."
            )
          }
        }
        SpreadsheetYearImport(
          year = y,
          openingBalance = 0L,
          duesMonths = yearDues,
          extraTransactionsByMonth = yearExtras,
          explicitMonthlyFee = resolvedFee,
          duesPaidDates = duesPaidDatesByYear[y] ?: emptyMap(),
        )
      }

    return SpreadsheetMigrationBundle(
      sourceLabel = sourceLabel,
      monthlyFee = resolvedFee,
      residents = mergedResidents,
      residentPhones = mergedPhones,
      updatedNamesCount = updatedNamesCount,
      updatedPhonesCount = updatedPhonesCount,
      years = yearImports,
    )
  }

  private fun parseCsvTableRows(
    csvText: String,
    allowEmptyData: Boolean,
    tableLabel: String,
  ): Pair<List<String>, List<List<String>>> {
    val lines =
      csvText
        .trim()
        .removePrefix("\uFEFF")
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .lines()
        .filter { it.isNotBlank() }
    if (lines.isEmpty() || (!allowEmptyData && lines.size < 2)) {
      throw SpreadsheetParseException("Tabel CSV '$tableLabel' harus memiliki baris judul kolom dan data.")
    }
    val delimiter = detectCsvDelimiter(lines.first())
    val rows = lines.map { splitCsvLine(it, delimiter) }
    val headers = rows.first().map { it.trim().lowercase(Locale.ROOT) }
    return headers to rows.drop(1)
  }

  private fun parseCsvPayload(
    csvText: String,
    fallbackYear: Int,
    baseResidents: Map<String, String>,
    basePhones: Map<String, String>,
    defaultMonthlyFee: Long,
    sourceLabel: String,
  ): SpreadsheetMigrationBundle {
    detectUnsupportedAuthOrLogTable(csvText)?.let { ignoredTable ->
      throw SpreadsheetParseException(
        "Tabel '$ignoredTable' berisi data login/log web lama dan tidak perlu diimpor ke Kas Blok D1."
      )
    }
    detectRelationalTable(csvText)?.let { relTable ->
      return parseRelationalCsvTables(
        tables = mapOf(relTable to csvText),
        fallbackYear = fallbackYear,
        baseResidents = baseResidents,
        basePhones = basePhones,
        defaultMonthlyFee = defaultMonthlyFee,
        sourceLabel = sourceLabel,
      )
    }

    val lines =
      csvText
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .lines()
        .filter { it.isNotBlank() }
    if (lines.size < 2) {
      throw SpreadsheetParseException("Data CSV harus memiliki baris judul kolom dan minimal 1 baris isi.")
    }

    val delimiter = detectCsvDelimiter(lines.first())
    val rows = lines.map { splitCsvLine(it, delimiter) }
    val headers = rows.first().map { it.trim().lowercase(Locale.ROOT) }

    val houseCol = headers.indexOfFirst { it in listOf("houseid", "rumah", "no rumah", "no_rumah", "norumah", "nomor rumah", "id") }
    val nameCol = headers.indexOfFirst { it in listOf("nama", "name", "warga", "penghuni", "nama warga", "kontak") }
    val phoneCol = headers.indexOfFirst {
      it in listOf("hp", "no hp", "no_hp", "nohp", "telepon", "telp", "phone", "wa", "whatsapp", "nomor", "no telp", "no_telp")
    }
    val monthColumns = headers.mapIndexedNotNull { idx, h -> parseMonthToken(h)?.let { idx to it } }

    val mergedResidents =
      LinkedHashMap<String, String>().apply {
        BlokD1Directory.houseIds.forEach { houseId ->
          put(houseId, baseResidents[houseId] ?: BlokD1Directory.defaultResidentMap[houseId] ?: houseId)
        }
      }
    val mergedPhones = LinkedHashMap<String, String>(basePhones)
    var updatedNamesCount = 0
    var updatedPhonesCount = 0

    if (houseCol >= 0 && monthColumns.isNotEmpty()) {
      // Checklist Warga / Iuran CSV
      val duesSets = LinkedHashMap<String, MutableSet<Int>>()
      for (r in rows.drop(1)) {
        val rawHouse = r.getOrNull(houseCol).orEmpty()
        val houseId = normalizeHouseId(rawHouse) ?: continue
        if (nameCol >= 0) {
          val nm = r.getOrNull(nameCol)?.trim()?.take(40).orEmpty()
          if (nm.length >= 2 && mergedResidents[houseId] != nm) {
            mergedResidents[houseId] = nm
            updatedNamesCount++
          }
        }
        if (phoneCol >= 0) {
          val rawPh = r.getOrNull(phoneCol).orEmpty()
          val cleanPh = PhoneFormat.sanitizeInput(rawPh)
          if (PhoneFormat.isValidOrBlank(cleanPh) && cleanPh.isNotBlank() && mergedPhones[houseId] != cleanPh) {
            mergedPhones[houseId] = cleanPh
            updatedPhonesCount++
          }
        }
        for ((colIdx, monthNum) in monthColumns) {
          val cell = r.getOrNull(colIdx)?.trim().orEmpty()
          if (isTruthfulPaidString(cell)) {
            duesSets.getOrPut(houseId) { mutableSetOf() }.add(monthNum)
          }
        }
      }

      val cleanDues = duesSets.mapValues { it.value.sorted() }
      return SpreadsheetMigrationBundle(
        sourceLabel = sourceLabel,
        monthlyFee = defaultMonthlyFee,
        residents = mergedResidents,
        residentPhones = mergedPhones,
        updatedNamesCount = updatedNamesCount,
        updatedPhonesCount = updatedPhonesCount,
        years =
          listOf(
            SpreadsheetYearImport(
              year = fallbackYear,
              openingBalance = 0L,
              duesMonths = cleanDues,
              extraTransactionsByMonth = emptyMap(),
            )
          ),
      )
    }

    // Mutasi Kas CSV column detection
    val dateCol = headers.indexOfFirst { it in listOf("tanggal", "tgl", "date") }
    val typeCol = headers.indexOfFirst { it in listOf("jenis", "tipe", "type") }
    val catCol = headers.indexOfFirst { it in listOf("kategori", "category") }
    val noteCol = headers.indexOfFirst { it in listOf("keterangan", "catatan", "uraian", "deskripsi", "note") }
    val amountCol = headers.indexOfFirst { it in listOf("nominal", "jumlah", "amount", "nilai") }
    val inCol = headers.indexOfFirst { it in listOf("masuk", "pemasukan", "kredit", "in") }
    val outCol = headers.indexOfFirst { it in listOf("keluar", "pengeluaran", "debit", "out") }

    if (nameCol >= 0 && phoneCol >= 0 && monthColumns.isEmpty() && amountCol < 0 && inCol < 0 && outCol < 0) {
      return parseContactsOnlyCsv(
        dataRows = rows.drop(1),
        houseCol = houseCol,
        nameCol = nameCol,
        phoneCol = phoneCol,
        baseResidents = mergedResidents,
        basePhones = mergedPhones,
        defaultMonthlyFee = defaultMonthlyFee,
        sourceLabel = sourceLabel,
      )
    }

    if (amountCol < 0 && inCol < 0 && outCol < 0) {
      throw SpreadsheetParseException(
        "Format CSV tidak dikenali. Sertakan kolom Rumah+Bulan (Jan..Des), Nama+Nomor, atau Tanggal+Nominal/Masuk/Keluar."
      )
    }

    val byYear = LinkedHashMap<Int, LinkedHashMap<Int, MutableList<CashTransaction>>>()
    val duesByYear = LinkedHashMap<Int, LinkedHashMap<String, MutableSet<Int>>>()
    var seq = 1

    for (r in rows.drop(1)) {
      val inAmt = if (inCol >= 0) parseRupiahString(r.getOrNull(inCol).orEmpty()) else 0L
      val outAmt = if (outCol >= 0) parseRupiahString(r.getOrNull(outCol).orEmpty()) else 0L
      var amt = if (amountCol >= 0) parseRupiahString(r.getOrNull(amountCol).orEmpty()) else 0L

      val rawType = if (typeCol >= 0) r.getOrNull(typeCol) else null
      val rawCat = if (catCol >= 0) r.getOrNull(catCol) else null
      val txType =
        when {
          outAmt > 0L && inAmt == 0L -> {
            if (amt <= 0L) amt = outAmt
            TransactionType.EXPENSE
          }
          inAmt > 0L && outAmt == 0L -> {
            if (amt <= 0L) amt = inAmt
            if (isDuesKeyword(rawType, rawCat)) TransactionType.DUES else TransactionType.OTHER_INCOME
          }
          else -> parseTransactionType(rawType, rawCat)
        }
      if (amt <= 0L) continue

      val rawDate = if (dateCol >= 0) r.getOrNull(dateCol) else null
      val (txYear, month, dateMillis) = resolveDate(rawDate, null, fallbackYear, 1)

      if (txType == TransactionType.DUES && houseCol >= 0) {
        val hId = normalizeHouseId(r.getOrNull(houseCol).orEmpty())
        if (hId != null) {
          duesByYear.getOrPut(txYear) { linkedMapOf() }.getOrPut(hId) { mutableSetOf() }.add(month)
          continue
        }
      }

      val finalType = if (txType == TransactionType.DUES) TransactionType.OTHER_INCOME else txType
      val category =
        rawCat?.trim()?.takeIf { it.isNotBlank() }?.take(40)
          ?: if (finalType == TransactionType.OTHER_INCOME) "Sumbangan Warga" else "Operasional"
      val note =
        (if (noteCol >= 0) r.getOrNull(noteCol)?.trim() else null)?.takeIf { it.isNotBlank() }?.take(120)
          ?: category

      val tx =
        CashTransaction(
          txId = "csv_${txYear}_${month}_${seq++}",
          type = finalType.name,
          category = category,
          amount = amt,
          note = note,
          dateMillis = dateMillis,
        )
      byYear.getOrPut(txYear) { linkedMapOf() }.getOrPut(month) { mutableListOf() }.add(tx)
    }

    val allYears = (byYear.keys + duesByYear.keys).ifEmpty { setOf(fallbackYear) }.sorted()
    val yearImports =
      allYears.map { y ->
        SpreadsheetYearImport(
          year = y,
          openingBalance = 0L,
          duesMonths = duesByYear[y]?.mapValues { it.value.sorted() } ?: emptyMap(),
          extraTransactionsByMonth = byYear[y] ?: emptyMap(),
        )
      }

    return SpreadsheetMigrationBundle(
      sourceLabel = sourceLabel,
      monthlyFee = defaultMonthlyFee,
      residents = mergedResidents,
      residentPhones = mergedPhones,
      updatedNamesCount = updatedNamesCount,
      updatedPhonesCount = updatedPhonesCount,
      years = yearImports,
    )
  }

  private fun parseContactsOnlyCsv(
    dataRows: List<List<String>>,
    houseCol: Int,
    nameCol: Int,
    phoneCol: Int,
    baseResidents: LinkedHashMap<String, String>,
    basePhones: LinkedHashMap<String, String>,
    defaultMonthlyFee: Long,
    sourceLabel: String,
  ): SpreadsheetMigrationBundle {
    var updatedNamesCount = 0
    var updatedPhonesCount = 0
    var matchedRows = 0

    for (r in dataRows) {
      val rawName = r.getOrNull(nameCol)?.trim().orEmpty()
      val rawPhone = r.getOrNull(phoneCol)?.trim().orEmpty()
      if (rawName.isBlank() && rawPhone.isBlank()) continue

      val rawHouse = if (houseCol >= 0) r.getOrNull(houseCol) else null
      val houseId = matchHouseIdForContact(rawName, rawHouse, baseResidents) ?: continue
      matchedRows++

      val normalizedPhone = normalizeContactPhone(rawPhone)
      if (normalizedPhone.isNotBlank() && PhoneFormat.isValidOrBlank(normalizedPhone)) {
        if (basePhones[houseId] != normalizedPhone) {
          basePhones[houseId] = normalizedPhone
          updatedPhonesCount++
        }
      }

      val cleanedName = cleanContactNameLabel(rawName)
      if (cleanedName.length >= 2) {
        val currentName = baseResidents[houseId].orEmpty().trim()
        val canonicalMerged = BlokD1Directory.defaultResidentMap[houseId].orEmpty()
        val canonicalTokens =
          canonicalMerged
            .lowercase(Locale.ROOT)
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.isNotBlank() }
            .toSet()
        val cleanedTokens =
          cleanedName
            .lowercase(Locale.ROOT)
            .split(Regex("""[^a-z0-9]+"""))
            .filter { it.isNotBlank() }
        val canonicalCoversCleaned =
          canonicalMerged.contains(cleanedName, ignoreCase = true) ||
            (cleanedTokens.isNotEmpty() && cleanedTokens.all { it in canonicalTokens })
        val canonicalMatchesCurrent =
          currentName.isBlank() ||
            currentName == houseId ||
            canonicalMerged.contains(currentName, ignoreCase = true) ||
            currentName
              .lowercase(Locale.ROOT)
              .split(Regex("""[^a-z0-9]+"""))
              .filter { it.isNotBlank() }
              .let { curTokens -> curTokens.isNotEmpty() && curTokens.all { it in canonicalTokens } }
        val nextName =
          when {
            canonicalCoversCleaned && canonicalMatchesCurrent -> canonicalMerged
            currentName.isBlank() || currentName == houseId -> cleanedName
            currentName.contains(cleanedName, ignoreCase = true) -> currentName
            cleanedName.contains(currentName, ignoreCase = true) -> cleanedName.take(40)
            else -> {
              val combined = "$currentName / $cleanedName"
              if (combined.length <= 40) combined else currentName
            }
          }
        if (nextName.length >= 2 && baseResidents[houseId] != nextName) {
          baseResidents[houseId] = nextName
          updatedNamesCount++
        }
      }
    }

    if (matchedRows == 0) {
      throw SpreadsheetParseException(
        "Tidak ada baris kontak yang cocok dengan rumah Blok D1 (D1-01 s.d. D1-21)."
      )
    }

    return SpreadsheetMigrationBundle(
      sourceLabel = sourceLabel,
      monthlyFee = defaultMonthlyFee,
      residents = baseResidents,
      residentPhones = basePhones,
      updatedNamesCount = updatedNamesCount,
      updatedPhonesCount = updatedPhonesCount,
      years = emptyList(),
      contactsOnly = true,
    )
  }

  private fun normalizeContactPhone(raw: String): String {
    val sanitized = PhoneFormat.sanitizeInput(raw)
    if (sanitized.isBlank()) return ""
    return if (!sanitized.startsWith("+") && sanitized.startsWith("628") && sanitized.length in 10..15) {
      "0${sanitized.drop(2)}"
    } else {
      sanitized
    }
  }

  private fun cleanContactNameLabel(raw: String): String {
    var s =
      raw
        .replace(Regex("""[^\p{L}\p{N}\s.,/()\-]"""), " ")
        .replace(Regex("""\bcbs\b""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""\bno\.?\s*0*(?:[1-9]|1[0-9]|2[01])\b""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""\s*,\s*"""), " ")
        .replace(Regex("""^[\s,\-/]+|[\s,\-/]+$"""), "")
        .replace(Regex("""\s+"""), " ")
        .trim()
    if (s.equals("Pak De Qomar", ignoreCase = true)) {
      s = "Pakde Qomar"
    }
    return s.take(40)
  }

  private fun matchHouseIdForContact(
    rawName: String,
    rawHouse: String?,
    baseResidents: Map<String, String>,
  ): String? {
    normalizeHouseId(rawHouse)?.let { return it }

    Regex("""\b(?:D1[-\s]*|NO\.?\s*)0*([1-9]|1[0-9]|2[01])\b""", RegexOption.IGNORE_CASE)
      .find(rawName)
      ?.groupValues
      ?.getOrNull(1)
      ?.toIntOrNull()
      ?.let { num -> return "D1-%02d".format(num) }

    val lower =
      rawName
        .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
        .lowercase(Locale.ROOT)
        .replace(Regex("""\s+"""), " ")
        .trim()

    val aliasMatchers =
      listOf(
        "tadi" to "D1-06",
        "hadi" to "D1-07",
        "salma" to "D1-07",
        "abah sila" to "D1-09",
        "sila" to "D1-09",
        "sigit" to "D1-17",
        "enggar" to "D1-17",
        "arif" to "D1-20",
        "saroh" to "D1-20",
        "qomar" to "D1-03",
        "rey" to "D1-12",
        "tasya" to "D1-18",
        "irfan" to "D1-19",
        "scoopy" to "D1-19",
        "abas" to "D1-16",
        "mblon" to "D1-21",
      )
    for ((keyword, houseId) in aliasMatchers) {
      if (Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(lower)) {
        return houseId
      }
    }

    val inputTokens = lower.split(" ").filter { it.length >= 3 && it != "cbs" && it != "pak" && it != "ayah" && it != "tante" && it != "bapak" }
    for (houseId in BlokD1Directory.houseIds) {
      val candidates =
        listOfNotNull(baseResidents[houseId], BlokD1Directory.defaultResidentMap[houseId])
          .flatMap { it.lowercase(Locale.ROOT).split(Regex("""[\s/(),]+""")) }
          .filter { it.length >= 3 && it !in setOf("pak", "ayah", "tante", "bapak", "merah", "scoopy") }
          .toSet()
      if (inputTokens.any { it in candidates }) {
        return houseId
      }
    }
    return null
  }

  fun normalizeHouseId(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val clean = raw.trim().uppercase(Locale.ROOT)
    if (clean in BlokD1Directory.houseIds) return clean

    val digits = Regex("""(?:D1[-\s]*)?0*([1-9]|1[0-9]|2[01])\b""").find(clean)?.groupValues?.get(1)
    val num = digits?.toIntOrNull() ?: return null
    if (num !in 1..21) return null
    val formatted = "D1-%02d".format(num)
    return if (formatted in BlokD1Directory.houseIds) formatted else null
  }

  private fun parseMonthToken(raw: String): Int? {
    val clean = raw.trim().lowercase(Locale.ROOT)
    clean.toIntOrNull()?.let { if (it in 1..12) return it }
    return when {
      clean.startsWith("jan") -> 1
      clean.startsWith("feb") -> 2
      clean.startsWith("mar") -> 3
      clean.startsWith("apr") -> 4
      clean == "mei" || clean == "may" -> 5
      clean.startsWith("jun") -> 6
      clean.startsWith("jul") -> 7
      clean.startsWith("agt") || clean.startsWith("agu") || clean.startsWith("aug") -> 8
      clean.startsWith("sep") -> 9
      clean.startsWith("okt") || clean.startsWith("oct") -> 10
      clean.startsWith("nov") -> 11
      clean.startsWith("des") || clean.startsWith("dec") -> 12
      else -> null
    }
  }

  private fun extractPaidMonthsFromNode(node: JsonVal): List<Int> {
    return when (node) {
      is JsonVal.Arr ->
        node.list.mapNotNull { item ->
          when (item) {
            is JsonVal.Num -> item.value.toInt().takeIf { it in 1..12 }
            is JsonVal.Str -> parseMonthToken(item.value)
            else -> null
          }
        }
      is JsonVal.Obj ->
        node.map.mapNotNull { (k, v) ->
          val m = parseMonthToken(k) ?: return@mapNotNull null
          if (isTruthfulPaid(v)) m else null
        }
      else -> emptyList()
    }
  }

  private fun isTruthfulPaid(v: JsonVal): Boolean =
    when (v) {
      is JsonVal.Bool -> v.value
      is JsonVal.Num -> v.value > 0.0
      is JsonVal.Str -> isTruthfulPaidString(v.value)
      else -> false
    }

  private fun isTruthfulPaidString(raw: String): Boolean {
    val s = raw.trim().lowercase(Locale.ROOT)
    if (s.isEmpty() || s in setOf("0", "false", "tidak", "belum", "no", "-", "n")) return false
    return s in setOf("1", "true", "ya", "yes", "v", "✓", "✔", "x", "lunas", "paid", "ok") ||
      (parseRupiahString(s) >= 1_000L)
  }

  private fun isDuesKeyword(rawType: String?, rawCategory: String?): Boolean {
    val t = rawType.orEmpty().trim().lowercase(Locale.ROOT)
    val c = rawCategory.orEmpty().trim().lowercase(Locale.ROOT)
    return t in setOf("dues", "iuran", "iuran wajib", "iuran warga") ||
      c in setOf("iuran", "iuran wajib", "iuran warga")
  }

  private fun parseTransactionType(rawType: String?, rawCategory: String?): TransactionType {
    val t = rawType.orEmpty().trim().lowercase(Locale.ROOT)
    if (isDuesKeyword(rawType, rawCategory)) return TransactionType.DUES
    return when {
      t in setOf("other_income", "income", "pemasukan", "pemasukan lain", "masuk", "kredit", "in") ->
        TransactionType.OTHER_INCOME
      t in setOf("expense", "pengeluaran", "keluar", "debit", "out") ->
        TransactionType.EXPENSE
      t.contains("masuk") || t.contains("terima") || t.contains("sumbangan") ->
        TransactionType.OTHER_INCOME
      else -> TransactionType.EXPENSE
    }
  }

  private fun parseRupiahString(raw: String): Long {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return 0L
    // Indonesian sheets commonly format "Rp 50.000" or "50.000,00"
    val withoutDecimals = trimmed.substringBeforeLast(',')
    val digits = withoutDecimals.filter { it.isDigit() }
    return digits.toLongOrNull() ?: 0L
  }

  private fun resolveDate(
    rawDate: String?,
    rawMillis: Long?,
    fallbackYear: Int,
    fallbackMonth: Int,
  ): Triple<Int, Int, Long> {
    if (rawMillis != null && rawMillis > 1_000_000_000_000L) {
      val cal = Calendar.getInstance().apply { timeInMillis = rawMillis }
      return Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, rawMillis)
    }

    val clean = rawDate?.trim().orEmpty()
    if (clean.isNotEmpty()) {
      // YYYY-MM-DD or YYYY/MM/DD
      Regex("""^(\d{4})[-/](\d{1,2})[-/](\d{1,2})""").find(clean)?.let { m ->
        val y = m.groupValues[1].toInt()
        val mo = m.groupValues[2].toInt().coerceIn(1, 12)
        val d = m.groupValues[3].toInt().coerceIn(1, 28)
        return Triple(y, mo, millisFor(y, mo, d))
      }
      // DD/MM/YYYY or DD-MM-YYYY
      Regex("""^(\d{1,2})[-/](\d{1,2})[-/](\d{4})""").find(clean)?.let { m ->
        val d = m.groupValues[1].toInt().coerceIn(1, 28)
        val mo = m.groupValues[2].toInt().coerceIn(1, 12)
        val y = m.groupValues[3].toInt()
        return Triple(y, mo, millisFor(y, mo, d))
      }
    }

    val safeMonth = fallbackMonth.coerceIn(1, 12)
    return Triple(fallbackYear, safeMonth, millisFor(fallbackYear, safeMonth, 1))
  }

  private fun millisFor(year: Int, month: Int, day: Int): Long =
    Calendar.getInstance().apply {
      set(year, month - 1, day, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

  private fun detectCsvDelimiter(headerLine: String): Char {
    val semicolons = headerLine.count { it == ';' }
    val tabs = headerLine.count { it == '\t' }
    val commas = headerLine.count { it == ',' }
    return when {
      tabs >= commas && tabs >= semicolons && tabs > 0 -> '\t'
      semicolons > commas -> ';'
      else -> ','
    }
  }

  private fun splitCsvLine(line: String, delimiter: Char): List<String> {
    val result = mutableListOf<String>()
    val cur = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
      val c = line[i]
      if (c == '"') {
        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
          cur.append('"')
          i += 2
          continue
        }
        inQuotes = !inQuotes
      } else if (c == delimiter && !inQuotes) {
        result.add(cur.toString())
        cur.clear()
      } else {
        cur.append(c)
      }
      i++
    }
    result.add(cur.toString())
    return result
  }

  // Convenience accessors on JsonVal.Obj
  private fun JsonVal.Obj.getAny(vararg keys: String): JsonVal? =
    keys.firstNotNullOfOrNull { key ->
      map[key] ?: map.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value
    }

  private fun JsonVal.Obj.obj(vararg keys: String): JsonVal.Obj? = getAny(*keys) as? JsonVal.Obj

  private fun JsonVal.Obj.arr(vararg keys: String): List<JsonVal>? =
    (getAny(*keys) as? JsonVal.Arr)?.list

  private fun JsonVal.Obj.str(vararg keys: String): String? =
    when (val v = getAny(*keys)) {
      is JsonVal.Str -> v.value
      is JsonVal.Num -> v.raw
      else -> null
    }

  private fun JsonVal.Obj.bool(vararg keys: String): Boolean? = (getAny(*keys) as? JsonVal.Bool)?.value

  private fun JsonVal.Obj.long(vararg keys: String): Long? =
    when (val v = getAny(*keys)) {
      is JsonVal.Num -> v.value.toLong()
      is JsonVal.Str -> parseRupiahString(v.value).takeIf { v.value.any { ch -> ch.isDigit() } }
      else -> null
    }
}
