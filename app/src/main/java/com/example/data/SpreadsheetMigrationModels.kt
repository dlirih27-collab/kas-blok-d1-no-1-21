package com.example.data

import com.example.util.CurrencyFormat

enum class RelationalCsvTable(
  val tableName: String,
  val label: String,
) {
  HOUSES("houses", "Rumah & Warga"),
  HOUSE_CONTACTS("house_contacts", "Kontak HP"),
  PAYMENTS("payments", "Riwayat Iuran"),
  EXPENSES("expenses", "Pengeluaran"),
  FEE_SETTINGS("fee_settings", "Tarif Iuran"),
}

data class SpreadsheetYearImport(
  val year: Int,
  val openingBalance: Long,
  val duesMonths: Map<String, List<Int>>,
  val extraTransactionsByMonth: Map<Int, List<CashTransaction>>,
  val explicitMonthlyFee: Long? = null,
  val duesPaidDates: Map<String, Long> = emptyMap(),
) {
  val totalDuesCount: Int
    get() = duesMonths.values.sumOf { it.size }

  fun duesTotal(effectiveMonthlyFee: Long): Long = totalDuesCount.toLong() * effectiveMonthlyFee

  val otherIncomeCount: Int
    get() =
      extraTransactionsByMonth.values.flatten().count { it.parsedType == TransactionType.OTHER_INCOME }

  val otherIncomeTotal: Long
    get() =
      extraTransactionsByMonth.values
        .flatten()
        .filter { it.parsedType == TransactionType.OTHER_INCOME }
        .sumOf { it.amount }

  val expenseCount: Int
    get() =
      extraTransactionsByMonth.values.flatten().count { it.parsedType == TransactionType.EXPENSE }

  val expenseTotal: Long
    get() =
      extraTransactionsByMonth.values
        .flatten()
        .filter { it.parsedType == TransactionType.EXPENSE }
        .sumOf { it.amount }

  fun projectedEndingBalance(effectiveMonthlyFee: Long): Long =
    openingBalance + duesTotal(effectiveMonthlyFee) + otherIncomeTotal - expenseTotal

  fun toSummaryPreviewText(effectiveMonthlyFee: Long): String =
    "$year: Saldo Akhir ${CurrencyFormat.formatRupiah(projectedEndingBalance(effectiveMonthlyFee))}"
}

data class SpreadsheetMigrationBundle(
  val sourceLabel: String,
  val monthlyFee: Long,
  val residents: Map<String, String>,
  val residentPhones: Map<String, String>,
  val updatedNamesCount: Int,
  val updatedPhonesCount: Int,
  val years: List<SpreadsheetYearImport>,
  val contactsOnly: Boolean = false,
) {
  val totalTransactionsCount: Int
    get() = years.sumOf { it.totalDuesCount + it.otherIncomeCount + it.expenseCount }
}

sealed interface MigrationUiState {
  data object Idle : MigrationUiState
  data class Fetching(val message: String) : MigrationUiState
  data class PreviewReady(val bundle: SpreadsheetMigrationBundle) : MigrationUiState
  data class Applying(val message: String) : MigrationUiState
  data class Error(val message: String, val showSnippetHint: Boolean = false) : MigrationUiState
}
