package com.example

import com.example.data.AccessRequest
import com.example.data.AppUpdateInfo
import com.example.data.BlokD1Directory
import com.example.data.GithubReleaseChecker
import com.example.data.HouseTenantRecord
import com.example.data.LedgerConfig
import com.example.data.PaymentInfo
import com.example.data.PhoneFormat
import com.example.data.PinSecurity
import com.example.data.RelationalCsvTable
import com.example.data.SpreadsheetMigrationParser
import com.example.data.SpreadsheetParseException
import com.example.data.TransactionType
import com.example.data.YearlyLedgerSummary
import com.example.util.AccessRequestNotifier
import com.example.util.CurrencyFormat
import com.example.util.DuesReminderScheduler
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun directory_has21BlokD1Residents() {
    assertEquals(21, BlokD1Directory.defaultResidents.size)
    assertEquals("D1-01", BlokD1Directory.houseIds.first())
    assertEquals("D1-21", BlokD1Directory.houseIds.last())
  }

  @Test
  fun pinSecurity_hashesAndVerifiesDeterministically() {
    val salt = PinSecurity.generateSalt()
    val hash = PinSecurity.hashPin("123456", salt)
    assertEquals(64, hash.length)
    assertTrue(PinSecurity.verifyPin("123456", salt, hash))
    assertFalse(PinSecurity.verifyPin("654321", salt, hash))
  }

  @Test
  fun phoneFormat_sanitizesAndConvertsToWhatsApp() {
    assertEquals("081234567890", PhoneFormat.sanitizeInput(" 0812-3456-7890 "))
    assertEquals("6281234567890", PhoneFormat.toWhatsAppDigits("081234567890"))
    assertTrue(PhoneFormat.isValidOrBlank("081234567890"))
    assertFalse(PhoneFormat.isValidOrBlank("123"))
  }

  @Test
  fun ledgerConfig_checksBackupTreasurerAndHouseOwnerLock() {
    val config =
      LedgerConfig(
        treasurerUid = "uid_primary",
        backupTreasurerEmails = listOf("cadangan@example.com"),
        houseOwnerUids = mapOf("D1-05" to "uid_owner_5"),
      )

    assertTrue(config.isUserAuthorizedTreasurer("uid_primary", "other@example.com"))
    assertTrue(config.isUserAuthorizedTreasurer("uid_backup", "CADANGAN@example.com"))
    assertFalse(config.isUserAuthorizedTreasurer("uid_warga", "warga@example.com"))

    assertFalse(config.canResidentEditHousePhone("D1-01", "uid_any"))
    assertTrue(config.canResidentEditHousePhone("D1-05", "uid_owner_5"))
    assertFalse(config.canResidentEditHousePhone("D1-05", "uid_other"))
    assertEquals("D1-05", config.ownedHouseIdFor("uid_owner_5"))
    assertEquals(null, config.ownedHouseIdFor("uid_other"))
  }

  @Test
  fun accessRequest_tracksPendingApprovedAndRejectedStatuses() {
    assertTrue(AccessRequest(status = "pending").isPending)
    assertTrue(AccessRequest(status = "approved").isApproved)
    assertTrue(AccessRequest(status = "rejected").isRejected)
  }

  @Test
  fun yearlySummary_computesCarryoverBalanceAccurately() {
    val summary =
      YearlyLedgerSummary(
        year = 2026L,
        openingBalance = 500_000L,
        totalDuesIncome = 210_000L,
        totalOtherIncome = 100_000L,
        totalExpense = 150_000L,
      )
    assertEquals(660_000L, summary.currentBalance)
    assertEquals("Rp 660.000", CurrencyFormat.formatRupiah(summary.currentBalance))
    assertTrue(PaymentInfo(bankName = "BCA", accountNumber = "123456").isConfigured)
    assertTrue(DuesReminderScheduler.computeNextTriggerMillis(5) > System.currentTimeMillis())
  }

  @Test
  fun appUpdate_detectsNewerVersionAndValidatesHttpsUrl() {
    val newer =
      AppUpdateInfo(
        latestVersionCode = 8L,
        latestVersionName = "1.7",
        downloadUrl = "https://github.com/warga/kas-blok-d1/releases/latest",
        githubRepo = "https://github.com/warga/kas-blok-d1.git",
      )
    assertTrue(newer.isUpdateAvailable(installedVersionCode = 7, installedVersionName = "1.6"))
    assertFalse(newer.isUpdateAvailable(installedVersionCode = 8, installedVersionName = "1.7"))
    assertTrue(
      newer.isUpdateAvailable(
        installedVersionCode = 8,
        installedVersionName = "1.7",
        installedCiBuildNumber = 4,
        remoteCiBuildNumber = 5,
      )
    )
    assertTrue(newer.isValidHttpsUrl())

    val badUrl = newer.copy(downloadUrl = "http://insecure.example.com/app.apk")
    assertFalse(badUrl.isValidHttpsUrl())

    val config = LedgerConfig(appUpdate = newer.toFirestoreMap())
    assertEquals("1.7", config.parsedAppUpdate().latestVersionName)
    assertEquals(8L, config.parsedAppUpdate().latestVersionCode)
    assertEquals("warga/kas-blok-d1", GithubReleaseChecker.normalizeRepo(newer.githubRepo))
    assertEquals("warga/kas-blok-d1", config.parsedAppUpdate().githubRepo)
  }

  @Test
  fun githubReleaseChecker_prefersDirectApkUrlOverReleaseHtmlPage() {
    assertTrue(GithubReleaseChecker.isGithubReleasePageUrl("https://github.com/warga/kas-blok-d1/releases/latest"))
    assertTrue(GithubReleaseChecker.isGithubReleasePageUrl("https://github.com/warga/kas-blok-d1/releases"))
    assertTrue(GithubReleaseChecker.isGithubReleasePageUrl("https://github.com/warga/kas-blok-d1/releases/tag/v1.7-b1"))
    assertFalse(GithubReleaseChecker.isDirectApkUrl("https://github.com/warga/kas-blok-d1/releases/latest"))

    val directAsset = "https://github.com/warga/kas-blok-d1/releases/download/v1.7-b2/Kas-Blok-D1-v1.7.apk"
    assertTrue(GithubReleaseChecker.isDirectApkUrl(directAsset))
    assertTrue(
      GithubReleaseChecker.isDirectApkUrl(
        "https://github.com/warga/kas-blok-d1/releases/latest/download/Kas-Blok-D1-latest.apk"
      )
    )
    assertEquals(
      "https://drive.google.com/uc?export=download&id=1AbCdEfGhIj",
      GithubReleaseChecker.normalizeDirectUrl("https://drive.google.com/file/d/1AbCdEfGhIj/view?usp=sharing"),
    )

    val parsed =
      GithubReleaseChecker.parseReleaseJson(
        """
        {
          "tag_name": "v1.7-b2",
          "html_url": "https://github.com/warga/kas-blok-d1/releases/tag/v1.7-b2",
          "body": "[kas-version-code:8] [kas-ci-build:2]",
          "assets": [
            { "name": "Kas-Blok-D1-latest.apk", "browser_download_url": "https://github.com/warga/kas-blok-d1/releases/download/v1.7-b2/Kas-Blok-D1-latest.apk" },
            { "name": "Kas-Blok-D1-v1.7.apk", "browser_download_url": "$directAsset" }
          ]
        }
        """.trimIndent(),
        "warga/kas-blok-d1",
      )
    assertEquals(directAsset, parsed.apkDownloadUrl)

    val cloudWithReleaseHtml =
      AppUpdateInfo(
        latestVersionCode = 8L,
        latestVersionName = "1.7",
        downloadUrl = "https://github.com/warga/kas-blok-d1/releases/latest",
        githubRepo = "warga/kas-blok-d1",
      )
    val mergedWithApi =
      GithubReleaseChecker.mergeUpdateSources(
        cloudInfo = cloudWithReleaseHtml,
        githubRelease = parsed,
        installedVersionCode = 8,
        installedVersionName = "1.7",
        installedCiBuild = 1,
        buildConfigRepo = "",
      )
    assertEquals(directAsset, mergedWithApi.downloadUrl)

    val mergedWithoutApi =
      GithubReleaseChecker.mergeUpdateSources(
        cloudInfo = cloudWithReleaseHtml,
        githubRelease = null,
        installedVersionCode = 8,
        installedVersionName = "1.7",
        installedCiBuild = 1,
        buildConfigRepo = "",
      )
    assertEquals(
      "https://github.com/warga/kas-blok-d1/releases/latest/download/Kas-Blok-D1-v1.7.apk",
      mergedWithoutApi.downloadUrl,
    )
  }

  @Test
  fun spreadsheetMigrationParser_parsesMultiYearAndIndonesianJson() {
    val json =
      """
      {
        "monthlyFee": 10000,
        "warga": [
          { "noRumah": "1", "nama": "Loyo Baru", "hp": "0812-3456-7890" },
          { "houseId": "D1-05", "name": "Vero", "phone": "08112233445" }
        ],
        "years": [
          {
            "tahun": 2025,
            "saldoAwal": "Rp 300.000",
            "duesMonths": { "D1-01": [10, 11, 12] },
            "mutasi": [
              { "tanggal": "2025-11-12", "jenis": "Pengeluaran", "kategori": "Keamanan", "nominal": "Rp 50.000", "keterangan": "Lampu pos" }
            ]
          },
          {
            "tahun": 2026,
            "saldoAwal": 280000,
            "warga": [
              { "noRumah": "D1-01", "bulanLunas": [1, "Feb", 3] },
              { "houseId": "D1-05", "jan": "Lunas", "apr": true }
            ],
            "mutasi": [
              { "tanggal": "2026-01-15", "jenis": "Pengeluaran", "kategori": "Kebersihan", "nominal": "Rp 75.000", "keterangan": "Iuran sampah Januari" },
              { "tanggal": "18/02/2026", "jenis": "Pemasukan", "kategori": "Sumbangan Warga", "nominal": 100000, "keterangan": "Donasi kerja bakti" }
            ]
          }
        ]
      }
      """.trimIndent()

    val bundle =
      SpreadsheetMigrationParser.parseRawPayload(
        rawInput = json,
        fallbackYear = 2026,
        sourceLabel = "Apps Script Test",
      )

    assertEquals(10_000L, bundle.monthlyFee)
    assertEquals("Loyo Baru", bundle.residents["D1-01"])
    assertEquals("081234567890", bundle.residentPhones["D1-01"])
    assertEquals("08112233445", bundle.residentPhones["D1-05"])
    assertEquals(2, bundle.years.size)

    val y2025 = bundle.years[0]
    assertEquals(2025, y2025.year)
    assertEquals(300_000L, y2025.openingBalance)
    assertEquals(listOf(10, 11, 12), y2025.duesMonths["D1-01"])
    assertEquals(50_000L, y2025.expenseTotal)
    assertEquals(280_000L, y2025.projectedEndingBalance(bundle.monthlyFee))

    val y2026 = bundle.years[1]
    assertEquals(2026, y2026.year)
    assertEquals(280_000L, y2026.openingBalance)
    assertEquals(listOf(1, 2, 3), y2026.duesMonths["D1-01"])
    assertEquals(listOf(1, 4), y2026.duesMonths["D1-05"])
    assertEquals(5, y2026.totalDuesCount)
    assertEquals(50_000L, y2026.duesTotal(bundle.monthlyFee))
    assertEquals(100_000L, y2026.otherIncomeTotal)
    assertEquals(75_000L, y2026.expenseTotal)
    assertEquals(355_000L, y2026.projectedEndingBalance(bundle.monthlyFee))
  }

  @Test
  fun spreadsheetMigrationParser_parsesCsvChecklistAndCashflowAcrossYears() {
    val checklistCsv =
      """
      No Rumah,Nama,No HP,Jan,Feb,Mar,Apr
      D1-01,Loyo Baru,08123456789,Lunas,✓,,1
      2,Wahyu,08198765432,Ya,v,false,
      """.trimIndent()

    val checklistBundle =
      SpreadsheetMigrationParser.parseRawPayload(
        rawInput = checklistCsv,
        fallbackYear = 2026,
        sourceLabel = "Checklist CSV",
      )
    assertEquals(1, checklistBundle.years.size)
    assertEquals(listOf(1, 2, 4), checklistBundle.years[0].duesMonths["D1-01"])
    assertEquals(listOf(1, 2), checklistBundle.years[0].duesMonths["D1-02"])
    assertEquals("08123456789", checklistBundle.residentPhones["D1-01"])

    val mutasiCsv =
      """
      Tanggal;Kategori;Keterangan;Masuk;Keluar
      2025-12-20;Sumbangan Warga;Kas akhir tahun;150.000;0
      05/01/2026;Kebersihan;Angkut sampah;0;Rp 60.000
      """.trimIndent()

    val mutasiBundle =
      SpreadsheetMigrationParser.parseRawPayload(
        rawInput = mutasiCsv,
        fallbackYear = 2026,
        sourceLabel = "Mutasi CSV",
      )
    assertEquals(2, mutasiBundle.years.size)
    assertEquals(150_000L, mutasiBundle.years[0].otherIncomeTotal)
    assertEquals(60_000L, mutasiBundle.years[1].expenseTotal)
  }

  @Test
  fun spreadsheetMigrationParser_detectsHtmlAndAppsScriptPingWithSnippetHint() {
    var htmlThrew = false
    try {
      SpreadsheetMigrationParser.parseRawPayload(
        rawInput = "<!DOCTYPE html><html><body>Web App HTML</body></html>",
        fallbackYear = 2026,
      )
    } catch (e: SpreadsheetParseException) {
      htmlThrew = e.showSnippetHint
    }
    assertTrue(htmlThrew)

    var pingThrew = false
    try {
      SpreadsheetMigrationParser.parseRawPayload(
        rawInput = """{"ok":true,"pesan":"API Kas Warga Blok D1 aktif."}""",
        fallbackYear = 2026,
      )
    } catch (e: SpreadsheetParseException) {
      pingThrew = e.showSnippetHint
    }
    assertTrue(pingThrew)
  }

  @Test
  fun spreadsheetMigrationParser_joinsRelationalCsvTablesAndPreservesPaidDates() {
    val housesCsv =
      """
      id,house_number,block_name,resident_name
      uuid-1,1,D1-01,Loyo
      uuid-3,3,D1-03,Pakde Qomar
      uuid-5,5,D1-05,Vero
      uuid-13,13,D1-13,Rasyid
      """.trimIndent()

    val contactsCsv =
      """
      id,house_id,phone,updated_at
      c1,uuid-1,,
      c13,uuid-13,+6289667867344,2026-10-28T01:56:35.073Z
      """.trimIndent()

    val paymentsCsv =
      """
      id,house_id,payment_year,payment_month,amount_due,amount_paid,status,paid_at
      p1,uuid-1,2026,10,10000,10000,lunas,2026-10-27
      p2,uuid-3,2026,10,10000,10000,lunas,2026-10-27
      p3,uuid-5,2026,10,10000,10000,lunas,2026-10-27
      p4,uuid-13,2026,10,10000,10000,lunas,2026-10-27
      p5,uuid-1,2026,11,10000,10000,lunas,2026-11-16
      p6,uuid-3,2026,11,10000,10000,lunas,2026-11-16
      p7,uuid-13,2026,11,10000,10000,lunas,2026-11-16
      """.trimIndent()

    val emptyExpensesCsv = "id,expense_date,description,amount,category,created_by"
    val feeCsv =
      """
      id,monthly_fee,effective_from
      f1,10000,2026-01-01
      """.trimIndent()
    val usersCsv = "username,full_name,role,salt,hash\nKETUA,Ketua Blok,ketua,s,h"

    assertEquals(RelationalCsvTable.HOUSES, SpreadsheetMigrationParser.detectRelationalTable(housesCsv))
    assertEquals(RelationalCsvTable.HOUSE_CONTACTS, SpreadsheetMigrationParser.detectRelationalTable(contactsCsv))
    assertEquals(RelationalCsvTable.PAYMENTS, SpreadsheetMigrationParser.detectRelationalTable(paymentsCsv))
    assertEquals(RelationalCsvTable.EXPENSES, SpreadsheetMigrationParser.detectRelationalTable(emptyExpensesCsv))
    assertEquals(RelationalCsvTable.FEE_SETTINGS, SpreadsheetMigrationParser.detectRelationalTable(feeCsv))
    assertEquals("users", SpreadsheetMigrationParser.detectUnsupportedAuthOrLogTable(usersCsv))

    val bundle =
      SpreadsheetMigrationParser.parseRelationalCsvTables(
        tables =
          mapOf(
            RelationalCsvTable.HOUSES to housesCsv,
            RelationalCsvTable.HOUSE_CONTACTS to contactsCsv,
            RelationalCsvTable.PAYMENTS to paymentsCsv,
            RelationalCsvTable.EXPENSES to emptyExpensesCsv,
            RelationalCsvTable.FEE_SETTINGS to feeCsv,
          ),
        fallbackYear = 2026,
      )

    assertEquals(10_000L, bundle.monthlyFee)
    assertEquals("Pakde Qomar", bundle.residents["D1-03"])
    assertEquals("+6289667867344", bundle.residentPhones["D1-13"])
    assertEquals(1, bundle.years.size)

    val y2026 = bundle.years.first()
    assertEquals(listOf(10, 11), y2026.duesMonths["D1-01"])
    assertEquals(listOf(10), y2026.duesMonths["D1-05"])
    assertEquals(7, y2026.totalDuesCount)
    assertEquals(70_000L, y2026.duesTotal(bundle.monthlyFee))
    assertEquals(0L, y2026.expenseTotal)

    val octMillis = y2026.duesPaidDates["D1-01_10"]!!
    val octCal = Calendar.getInstance().apply { timeInMillis = octMillis }
    assertEquals(2026, octCal.get(Calendar.YEAR))
    assertEquals(Calendar.OCTOBER, octCal.get(Calendar.MONTH))
    assertEquals(27, octCal.get(Calendar.DAY_OF_MONTH))

    val novMillis = y2026.duesPaidDates["D1-01_11"]!!
    val novCal = Calendar.getInstance().apply { timeInMillis = novMillis }
    assertEquals(2026, novCal.get(Calendar.YEAR))
    assertEquals(Calendar.NOVEMBER, novCal.get(Calendar.MONTH))
    assertEquals(16, novCal.get(Calendar.DAY_OF_MONTH))

    var missingHousesThrew = false
    try {
      SpreadsheetMigrationParser.parseRawPayload(paymentsCsv, fallbackYear = 2026)
    } catch (_: SpreadsheetParseException) {
      missingHousesThrew = true
    }
    assertTrue(missingHousesThrew)
  }

  @Test
  fun spreadsheetMigrationParser_parsesJsonDuesPaidDates() {
    val json =
      """
      {
        "monthlyFee": 10000,
        "years": [
          {
            "year": 2026,
            "openingBalance": 0,
            "duesMonths": { "D1-01": [10, 11], "D1-05": [10] },
            "duesPaidDates": { "D1-01_10": "2026-10-27", "D1-01_11": "2026-11-16" },
            "transactions": []
          }
        ]
      }
      """.trimIndent()
    val bundle = SpreadsheetMigrationParser.parseRawPayload(json, fallbackYear = 2026)
    val y2026 = bundle.years.single()
    assertEquals(3, y2026.totalDuesCount)
    assertTrue(y2026.duesPaidDates.containsKey("D1-01_10"))
    val cal = Calendar.getInstance().apply { timeInMillis = y2026.duesPaidDates["D1-01_11"]!! }
    assertEquals(Calendar.NOVEMBER, cal.get(Calendar.MONTH))
    assertEquals(16, cal.get(Calendar.DAY_OF_MONTH))
  }

  @Test
  fun houseTenantRecord_resolvesEffectiveIdAndMatchesSearchQuery() {
    val record =
      HouseTenantRecord(
        docId = "ten_fallback",
        id = "",
        houseId = "D1-07",
        residentName = "Budi Santoso",
        phone = "081298765432",
        previousEmail = "budi@example.com",
        periodLabel = "Jan–Sep 2026",
        note = "Pindah luar kota",
      )
    assertEquals("ten_fallback", record.effectiveId)
    assertTrue(record.matchesQuery("budi"))
    assertTrue(record.matchesQuery("08129876"))
    assertTrue(record.matchesQuery("sep 2026"))
    assertTrue(record.matchesQuery("luar kota"))
    assertFalse(record.matchesQuery("jakarta"))

    val explicitIdRecord = record.copy(id = "ten_explicit")
    assertEquals("ten_explicit", explicitIdRecord.effectiveId)
  }

  @Test
  fun directory_all21PhonesAndNamesAreValidWithinFirestoreRulesLimits() {
    assertEquals(21, BlokD1Directory.defaultResidentPhones.size)
    for ((houseId, name) in BlokD1Directory.defaultResidents) {
      assertTrue("$houseId name length must be 2..40: $name", name.length in 2..40)
      val phone = BlokD1Directory.defaultResidentPhoneMap[houseId].orEmpty()
      assertTrue("$houseId phone should be present", phone.isNotBlank())
      assertTrue("$houseId phone must pass validation: $phone", PhoneFormat.isValidOrBlank(phone))
      assertTrue("$houseId phone length <= 20: $phone", phone.length <= 20)
    }
  }

  @Test
  fun computeDirectorySyncPlan_fillsMissingPhonesAndMergesLegacyNamesWithoutClobberingCustomEdits() {
    val legacyConfig =
      LedgerConfig(
        residents =
          mapOf(
            "D1-01" to "Loyo",
            "D1-06" to "Rahes",
            "D1-07" to "Hafis",
            "D1-09" to "Rosul",
            "D1-10" to "Penghuni Baru Custom",
            "D1-13" to "Rasyid",
            "D1-17" to "Bapak Enggar",
            "D1-20" to "Saroh",
          ),
        residentPhones = mapOf("D1-13" to "+6289667867344", "D1-10" to "081200009999"),
      )

    val plan = BlokD1Directory.computeDirectorySyncPlan(legacyConfig)
    assertEquals(19, plan.missingPhonesFilledCount)
    assertEquals("081200009999", plan.updatedPhones["D1-10"])
    assertEquals("+6289667867344", plan.updatedPhones["D1-13"])
    assertEquals("0895345866700", plan.updatedPhones["D1-09"])
    assertEquals("Penghuni Baru Custom", plan.updatedResidents["D1-10"])
    assertEquals("Rahes / Tadi", plan.updatedResidents["D1-06"])
    assertEquals("Hafis / Hadi (Ayah Salma)", plan.updatedResidents["D1-07"])
    assertEquals("Rosul / Abah Sila", plan.updatedResidents["D1-09"])
    assertEquals("Pak Sigit / Bapak Enggar", plan.updatedResidents["D1-17"])
    assertEquals("Arif / Tante Saroh", plan.updatedResidents["D1-20"])

    val afterConfig =
      legacyConfig.copy(residents = plan.updatedResidents, residentPhones = plan.updatedPhones)
    val secondPass = BlokD1Directory.computeDirectorySyncPlan(afterConfig)
    assertEquals(0, secondPass.changedHousesCount)
  }

  @Test
  fun spreadsheetMigrationParser_parsesTwoColumnContactsCsvSafelyAsContactsOnly() {
    val contactsCsv =
      """
      Nama,Nomor
      Cbs Juned,6285718531044
      Cbs Loyo,6282226944009
      Cbs-hendri,6289612426372
      Cbs Abdul No8,6285694698042
      Cbs Ayah Tasya,6281386604430
      cbs tadi,6282310886790
      Cbs Pak De Qomar,62895615723729
      Cbs-abah Sila,62895345866700
      Cbs Maman,6285215142426
      "Cbs Abas, No 16",6283871999473
      Cbs Ayah Rey,628872394854
      "Cbs Irfan, No 19 Om Scoopy Merah",6283139979745
      "Cbs Arif, Tante Saroh",628972071877
      "Cbs Mblon, No 21",628990037276
      Cbs Pak Sigit Bapak Enggar,6281262192193
      cbs wahyu,6282298988375
      cbs wito,6285778842880
      Cbs Ardi🌠,6288808702645
      Cbs Vero No 5,6281251828041
      Hadi cbs ayah salma,6288223767874
      """.trimIndent()

    val legacyResidents =
      BlokD1Directory.defaultResidentMap.toMutableMap().apply {
        put("D1-06", "Rahes")
        put("D1-07", "Hafis")
        put("D1-09", "Rosul")
        put("D1-17", "Bapak Enggar")
        put("D1-20", "Saroh")
      }
    val bundle =
      SpreadsheetMigrationParser.parseRawPayload(
        rawInput = contactsCsv,
        fallbackYear = 2026,
        baseResidents = legacyResidents,
        basePhones = mapOf("D1-13" to "+6289667867344"),
        sourceLabel = "kontak_cbs-v2.csv",
      )

    assertTrue(bundle.contactsOnly)
    assertTrue(bundle.years.isEmpty())
    assertEquals(21, bundle.residentPhones.size)
    assertEquals("082310886790", bundle.residentPhones["D1-06"])
    assertEquals("088223767874", bundle.residentPhones["D1-07"])
    assertEquals("0895345866700", bundle.residentPhones["D1-09"])
    assertEquals("+6289667867344", bundle.residentPhones["D1-13"])
    assertEquals("Rahes / Tadi", bundle.residents["D1-06"])
    assertEquals("Hafis / Hadi (Ayah Salma)", bundle.residents["D1-07"])
    assertEquals("Rosul / Abah Sila", bundle.residents["D1-09"])
    assertEquals("Pak Sigit / Bapak Enggar", bundle.residents["D1-17"])
    assertEquals("Arif / Tante Saroh", bundle.residents["D1-20"])
    assertEquals("Irfan (Om Scoopy Merah)", bundle.residents["D1-19"])
    assertEquals("Rey (Ayah Rey)", bundle.residents["D1-12"])
  }

  @Test
  fun accessRequestNotifier_validatesAndNormalizesNtfyTopics() {
    assertEquals(
      "kas-blok-d1-rahasia1",
      AccessRequestNotifier.normalizeNtfyTopic("  https://ntfy.sh/kas-blok-d1-rahasia1/ "),
    )
    assertTrue(AccessRequestNotifier.isValidNtfyTopic("kas-blok-d1-rahasia1"))
    assertFalse(AccessRequestNotifier.isValidNtfyTopic("short"))
    assertFalse(AccessRequestNotifier.isValidNtfyTopic("ada spasi tidak valid"))

    val generated = AccessRequestNotifier.generateDefaultTopic()
    assertTrue(generated.startsWith("kas-blok-d1-"))
    assertTrue(AccessRequestNotifier.isValidNtfyTopic(generated))
  }
}
