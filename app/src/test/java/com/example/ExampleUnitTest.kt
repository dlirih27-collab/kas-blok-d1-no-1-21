package com.example

import com.example.data.AccessRequest
import com.example.data.AppUpdateInfo
import com.example.data.BlokD1Directory
import com.example.data.LedgerConfig
import com.example.data.PaymentInfo
import com.example.data.PhoneFormat
import com.example.data.PinSecurity
import com.example.data.YearlyLedgerSummary
import com.example.util.CurrencyFormat
import com.example.util.DuesReminderScheduler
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
        latestVersionCode = 2L,
        latestVersionName = "1.1",
        downloadUrl = "https://drive.google.com/file/d/abc/view",
      )
    assertTrue(newer.isUpdateAvailable(installedVersionCode = 1))
    assertFalse(newer.isUpdateAvailable(installedVersionCode = 2))
    assertTrue(newer.isValidHttpsUrl())

    val badUrl = newer.copy(downloadUrl = "http://insecure.example.com/app.apk")
    assertFalse(badUrl.isValidHttpsUrl())

    val config = LedgerConfig(appUpdate = newer.toFirestoreMap())
    assertEquals("1.1", config.parsedAppUpdate().latestVersionName)
    assertEquals(2L, config.parsedAppUpdate().latestVersionCode)
  }
}
