package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BlokD1Directory
import com.example.data.HouseRegistration
import com.example.data.HouseTenantRecord
import com.example.data.LedgerConfig
import com.example.data.MonthlyTransactionsDoc
import com.example.data.PhoneFormat
import com.example.data.SessionRole
import com.example.data.YearlyLedgerSummary
import com.example.ui.components.DuesAnnualMatrixCard
import com.example.ui.components.DuesBlockGridCard
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald900
import com.example.ui.theme.JagoGold
import com.example.ui.theme.JagoGoldDark
import com.example.ui.theme.JagoGoldSoft
import com.example.ui.theme.JagoPurple
import com.example.ui.theme.JagoPurpleSoft
import com.example.util.ContactLauncher
import com.example.util.CurrencyFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class PastTenantEditTarget(
  val houseId: String,
  val existing: HouseTenantRecord? = null,
)

private data class MemberActivityEvent(
  val id: String,
  val houseId: String,
  val actorName: String,
  val description: String,
  val badgeText: String,
  val isPayment: Boolean,
  val timestampMillis: Long,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DuesTab(
  ledgerConfig: LedgerConfig,
  yearSummary: YearlyLedgerSummary,
  tenantHistory: List<HouseTenantRecord>,
  selectedYear: Int,
  selectedMonth: Int,
  sessionRole: SessionRole,
  currentUserId: String,
  isMutating: Boolean,
  onYearChange: (Int) -> Unit,
  onMonthChange: (Int) -> Unit,
  onTogglePaid: (houseId: String, residentName: String, markPaid: Boolean) -> Unit,
  onToggleCellForMonth: (month: Int, houseId: String, residentName: String, markPaid: Boolean) -> Unit,
  onPayMultipleMonths: (houseId: String, residentName: String, months: List<Int>) -> Unit,
  onUpdateResidentContact: (
    houseId: String,
    newName: String,
    newPhone: String,
    resetOwnerLock: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onSwitchHouseTenant: (
    houseId: String,
    newName: String,
    newPhone: String,
    oldPeriodLabel: String,
    oldNote: String,
    resetOwnerLock: Boolean,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onSavePastTenantRecord: (
    id: String?,
    houseId: String,
    residentName: String,
    phone: String,
    periodLabel: String,
    note: String,
    onDone: (Result<Unit>) -> Unit,
  ) -> Unit,
  onDeleteTenantHistoryRecord: (recordId: String) -> Unit,
  onUpdateSelfHousePhone: (houseId: String, newPhone: String, onDone: (Result<Unit>) -> Unit) -> Unit,
  onSyncDefaultDirectory: () -> Unit = {},
  monthDoc: MonthlyTransactionsDoc = MonthlyTransactionsDoc(),
  myHouseRegistration: HouseRegistration? = null,
  allRegistrations: List<HouseRegistration> = emptyList(),
) {
  val context = LocalContext.current
  val isBendahara = sessionRole is SessionRole.Bendahara
  val myWargaHouseId = (sessionRole as? SessionRole.Warga)?.houseId

  var viewMode by remember { mutableStateOf("LIST") } // LIST, MATRIX
  var filterStatus by remember { mutableStateOf("ALL") } // ALL, PAID, UNPAID
  var searchQuery by remember { mutableStateOf("") }
  var detailHouseId by remember { mutableStateOf<String?>(null) }
  var editContactHouse by remember { mutableStateOf<Triple<String, String, String>?>(null) }
  var switchTenantHouse by remember { mutableStateOf<Triple<String, String, String>?>(null) }
  var editPastTenantTarget by remember { mutableStateOf<PastTenantEditTarget?>(null) }
  var pendingDeleteHistory by remember { mutableStateOf<HouseTenantRecord?>(null) }
  var editSelfPhoneHouse by remember { mutableStateOf<Triple<String, String, String>?>(null) }

  val orderedResidents = remember(ledgerConfig) { ledgerConfig.orderedResidents() }
  val syncPlan = remember(ledgerConfig) { BlokD1Directory.computeDirectorySyncPlan(ledgerConfig) }
  val historyByHouse =
    remember(tenantHistory) {
      tenantHistory.groupBy { it.houseId }
    }
  val registrationsByHouse =
    remember(allRegistrations) {
      allRegistrations.filter { it.isActive }.groupBy { it.houseId }
    }

  val filteredResidents =
    remember(
      orderedResidents,
      ledgerConfig,
      yearSummary,
      historyByHouse,
      selectedMonth,
      filterStatus,
      searchQuery,
    ) {
      val q = searchQuery.trim().lowercase()
      orderedResidents.filter { (houseId, name) ->
        val phone = ledgerConfig.phoneFor(houseId)
        val paid = yearSummary.isHousePaid(houseId, selectedMonth)
        val houseHistory = historyByHouse[houseId].orEmpty()
        val matchesStatus =
          when (filterStatus) {
            "PAID" -> paid
            "UNPAID" -> !paid
            else -> true
          }
        val matchesSearch =
          q.isEmpty() ||
            houseId.lowercase().contains(q) ||
            name.lowercase().contains(q) ||
            phone.lowercase().contains(q) ||
            houseHistory.any { it.matchesQuery(q) }
        matchesStatus && matchesSearch
      }
    }

  val paidCount = yearSummary.paidHousesCountForMonth(selectedMonth)
  val totalCollected = paidCount * ledgerConfig.monthlyFee
  val monthNameFull = BlokD1Directory.monthNamesFull[selectedMonth - 1]

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("dues_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // View mode toggle (Daftar vs Denah 21 Rumah vs Matriks 12 Bln vs Aktivitas)
    item {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FilterChip(
          selected = viewMode == "LIST",
          onClick = { viewMode = "LIST" },
          leadingIcon = { Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text("Daftar") },
          modifier = Modifier.testTag("view_mode_list_chip"),
        )
        FilterChip(
          selected = viewMode == "GRID",
          onClick = { viewMode = "GRID" },
          leadingIcon = { Icon(Icons.Default.GridView, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text("Denah 21") },
          modifier = Modifier.testTag("view_mode_grid_chip"),
        )
        FilterChip(
          selected = viewMode == "MATRIX",
          onClick = { viewMode = "MATRIX" },
          leadingIcon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text("Matriks 12 Bln") },
          modifier = Modifier.testTag("view_mode_matrix_chip"),
        )
        FilterChip(
          selected = viewMode == "ACTIVITY",
          onClick = { viewMode = "ACTIVITY" },
          leadingIcon = { Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text("Aktivitas") },
          modifier = Modifier.testTag("view_mode_activity_chip"),
        )
      }
    }

    if (viewMode == "MATRIX") {
      item {
        DuesAnnualMatrixCard(
          residents = orderedResidents,
          yearSummary = yearSummary,
          selectedYear = selectedYear,
          isBendahara = isBendahara,
          isMutating = isMutating,
          onToggleCell = onToggleCellForMonth,
          onHouseClick = { hId, _ -> detailHouseId = hId },
        )
      }
    } else if (viewMode == "GRID") {
      item {
        DuesBlockGridCard(
          residents = orderedResidents,
          yearSummary = yearSummary,
          selectedYear = selectedYear,
          selectedMonth = selectedMonth,
          myHouseId = myWargaHouseId,
          isBendahara = isBendahara,
          isMutating = isMutating,
          onHouseClick = { hId, _ -> detailHouseId = hId },
          onTogglePaid = onTogglePaid,
        )
      }
    } else if (viewMode == "ACTIVITY") {
      item {
        val idLocale = Locale.forLanguageTag("id-ID")
        val dateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale)
        val memberActivities =
          remember(monthDoc, tenantHistory, monthNameFull, selectedYear) {
            val duesEvents =
              monthDoc.parsedTransactions()
                .filter { it.houseId.isNotBlank() }
                .map { tx ->
                  MemberActivityEvent(
                    id = "tx_${tx.txId}",
                    houseId = tx.houseId,
                    actorName = tx.residentName.ifBlank { tx.houseId },
                    description = "Melunasi iuran $monthNameFull $selectedYear",
                    badgeText = "+${CurrencyFormat.formatCompactRupiah(tx.amount)}",
                    isPayment = true,
                    timestampMillis = tx.dateMillis,
                  )
                }
            val tenantEvents =
              tenantHistory.map { rec ->
                val periodNote = rec.periodLabel.ifBlank { "Riwayat penghuni" }
                MemberActivityEvent(
                  id = "ten_${rec.effectiveId}",
                  houseId = rec.houseId,
                  actorName = rec.residentName,
                  description = "Arsip pengontrak · $periodNote",
                  badgeText = "Riwayat",
                  isPayment = false,
                  timestampMillis = rec.movedOutMillis,
                )
              }
            (duesEvents + tenantEvents).sortedByDescending { it.timestampMillis }
          }

        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
              .testTag("splitwise_member_activity_card"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Column {
              Text(
                text = "Aktivitas Anggota Blok D1",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Log setoran iuran $monthNameFull $selectedYear & riwayat pergantian penghuni.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            if (memberActivities.isEmpty()) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "Belum ada aktivitas pembayaran anggota pada bulan $monthNameFull $selectedYear.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(14.dp),
                )
              }
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                memberActivities.forEach { act ->
                  val badgeBg = if (act.isPayment) Emerald100 else JagoPurpleSoft
                  val badgeFg = if (act.isPayment) Emerald900 else JagoPurple
                  val shortNo = act.houseId.removePrefix("D1-")
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { detailHouseId = act.houseId }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Surface(
                      color = badgeBg,
                      shape = CircleShape,
                      modifier = Modifier.size(38.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Text(
                          text = shortNo,
                          style = BankingNumberStyle.copy(fontSize = 12.sp),
                          color = badgeFg,
                        )
                      }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "${act.houseId} · ${act.actorName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      val timeStr =
                        if (act.timestampMillis > 0L) dateFmt.format(Date(act.timestampMillis))
                        else "Tercatat"
                      Text(
                        text = "${act.description} · $timeStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                      Text(
                        text = act.badgeText,
                        style = BankingNumberStyle.copy(fontSize = 11.sp),
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    } else {
      item {
        val remainingDue = (21 - paidCount) * ledgerConfig.monthlyFee
        val duesProgress = (paidCount / 21f).coerceIn(0f, 1f)
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Iuran $monthNameFull $selectedYear",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "$paidCount dari 21 rumah sudah lunas",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = CurrencyFormat.formatRupiah(totalCollected),
                style = BankingNumberStyle.copy(fontSize = 18.sp),
                color = Emerald600,
              )
            }

            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .height(8.dp)
                  .clip(RoundedCornerShape(50))
                  .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth(duesProgress.coerceAtLeast(if (paidCount > 0) 0.05f else 0f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(if (paidCount == 21) Emerald600 else JagoGold),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                color = Emerald100.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  text = "Terkumpul: ${CurrencyFormat.formatCompactRupiah(totalCollected)}",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = Emerald900,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
              Surface(
                color = if (remainingDue == 0L) Emerald100.copy(alpha = 0.65f) else JagoGoldSoft,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  text =
                    if (remainingDue == 0L) "Semua Lunas"
                    else "Sisa tagihan: ${CurrencyFormat.formatCompactRupiah(remainingDue)}",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = if (remainingDue == 0L) Emerald900 else JagoGoldDark,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
            }

            if (isBendahara && paidCount < 21) {
              OutlinedButton(
                onClick = {
                  ContactLauncher.shareUnpaidSummaryToWhatsApp(
                    context = context,
                    ledger = ledgerConfig,
                    summary = yearSummary,
                    month = selectedMonth,
                  )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(44.dp).testTag("share_unpaid_wa_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Kirim Pengingat WA (${21 - paidCount} Belum Lunas)")
              }
            }
          }
        }
      }

      if (isBendahara && syncPlan.changedHousesCount > 0) {
        item {
          Card(
              colors = CardDefaults.cardColors(containerColor = Emerald100.copy(alpha = 0.72f)),
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier
                  .fillMaxWidth()
                  .border(1.dp, Emerald600.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                  .testTag("sync_directory_banner_card"),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.CloudSync,
                    contentDescription = null,
                    tint = Emerald600,
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text = "Direktori 21 Nomor Warga Siap Disinkronkan",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Emerald900,
                  )
                }
                Text(
                  text =
                    "Lengkapi ${syncPlan.missingPhonesFilledCount} no. HP & ${syncPlan.namesMergedCount} nama gabungan warga (D1-01 s.d. D1-21) dari rekap terbaru tanpa mengubah catatan iuran.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Button(
                  onClick = onSyncDefaultDirectory,
                  enabled = !isMutating,
                  colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sync_default_directory_button"),
                ) {
                  Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(8.dp))
                  Text("Terapkan ke Cloud (${syncPlan.changedHousesCount} Rumah)")
                }
            }
          }
        }
      }

      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          placeholder = { Text("Cari no rumah, pengontrak aktif/lama, atau no HP...") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = filterStatus == "ALL",
            onClick = { filterStatus = "ALL" },
            label = { Text("Semua (21)") },
          )
          FilterChip(
            selected = filterStatus == "PAID",
            onClick = { filterStatus = "PAID" },
            label = { Text("Lunas ($paidCount)") },
          )
          FilterChip(
            selected = filterStatus == "UNPAID",
            onClick = { filterStatus = "UNPAID" },
            label = { Text("Belum (${21 - paidCount})") },
          )
        }
      }

      items(filteredResidents, key = { it.first }) { (houseId, name) ->
        val isPaid = yearSummary.isHousePaid(houseId, selectedMonth)
        val paidMonthsTotal = yearSummary.paidMonthsForHouse(houseId).size
        val phone = ledgerConfig.phoneFor(houseId)
        val houseHistory = historyByHouse[houseId].orEmpty()
        val isMyHouse = myWargaHouseId == houseId
        val canSelfEdit =
          !isBendahara &&
            isMyHouse &&
            (ledgerConfig.canResidentEditHousePhone(houseId, currentUserId) ||
              (myHouseRegistration?.isActive == true && myHouseRegistration.houseId == houseId))

        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .border(
                width = if (isMyHouse) 1.5.dp else 1.dp,
                color = if (isMyHouse) Emerald600 else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp),
              )
              .clip(RoundedCornerShape(16.dp))
              .clickable { detailHouseId = houseId }
              .testTag("dues_row_$houseId"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              // Splitwise Circular House Monogram Avatar
              Surface(
                color = if (isPaid) Emerald100 else JagoGoldSoft,
                shape = CircleShape,
                modifier = Modifier.size(44.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = houseId.removePrefix("D1-"),
                    style = BankingNumberStyle.copy(fontSize = 14.sp),
                    color = if (isPaid) Emerald900 else JagoGoldDark,
                  )
                }
              }

              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  if (isMyHouse) {
                    Surface(color = Emerald100, shape = RoundedCornerShape(50)) {
                      Text(
                        text = "Rumah Saya",
                        style = MaterialTheme.typography.labelSmall,
                        color = Emerald900,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                }
                // Mini 12-dot Splitwise annual consistency indicator
                val paidSet = yearSummary.paidMonthsForHouse(houseId)
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  for (m in 1..12) {
                    Box(
                      modifier =
                        Modifier
                          .size(width = 7.dp, height = 5.dp)
                          .clip(RoundedCornerShape(2.dp))
                          .background(
                            if (m in paidSet) Emerald600
                            else MaterialTheme.colorScheme.surfaceVariant
                          )
                    )
                  }
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = "$paidMonthsTotal/12",
                    style = BankingNumberStyle.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (houseHistory.isNotEmpty()) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 1.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Default.History,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.secondary,
                      modifier = Modifier.size(13.dp),
                    )
                    Text(
                      text = "${houseHistory.size} riwayat pengontrak sebelumnya",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.secondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                val ownerEmail = ledgerConfig.ownerEmailFor(houseId)
                val houseEmails = registrationsByHouse[houseId].orEmpty().map { it.email }.distinct()
                val displayEmails =
                  if (ownerEmail.isNotBlank() && ownerEmail !in houseEmails) houseEmails + ownerEmail
                  else houseEmails
                if (isBendahara && displayEmails.isNotEmpty()) {
                  Text(
                    text =
                      if (displayEmails.size == 1) "Email terdaftar: ${displayEmails.first()}"
                      else "${displayEmails.size} email terdaftar: ${displayEmails.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              if (isBendahara) {
                Surface(
                  color = if (isPaid) Emerald600 else JagoGoldSoft,
                  shape = RoundedCornerShape(50),
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(50))
                      .clickable(enabled = !isMutating) {
                        onTogglePaid(houseId, name, !isPaid)
                      }
                      .testTag("toggle_dues_$houseId"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Icon(
                      imageVector =
                        if (isPaid) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                      contentDescription = if (isPaid) "Lunas" else "Tandai Lunas",
                      tint = if (isPaid) Color.White else JagoGoldDark,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = if (isPaid) "Lunas" else "Bayar ${CurrencyFormat.formatCompactRupiah(ledgerConfig.monthlyFee)}",
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.SemiBold,
                      color = if (isPaid) Color.White else JagoGoldDark,
                    )
                  }
                }
              } else {
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = if (isPaid) "Lunas" else "Belum bayar",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isPaid) Emerald600 else JagoGoldDark,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = CurrencyFormat.formatCompactRupiah(ledgerConfig.monthlyFee),
                    style = BankingNumberStyle.copy(fontSize = 12.sp),
                    color = if (isPaid) Emerald600 else JagoGoldDark,
                  )
                }
              }
            }

            if (phone.isNotBlank() || isBendahara || canSelfEdit) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Phone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = if (phone.isNotBlank()) phone else "Belum ada no. telpon",
                    style =
                      if (phone.isNotBlank()) BankingNumberStyle.copy(fontSize = 12.sp)
                      else MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  if (phone.isNotBlank()) {
                    Surface(
                      color = MaterialTheme.colorScheme.surfaceVariant,
                      shape = CircleShape,
                      modifier =
                        Modifier
                          .size(36.dp)
                          .clip(CircleShape)
                          .clickable {
                            ContactLauncher.dialResident(context, phone).onFailure {
                              Toast.makeText(context, "Tidak dapat membuka aplikasi telepon.", Toast.LENGTH_SHORT).show()
                            }
                          }
                          .testTag("call_button_$houseId"),
                    ) {
                      Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Telepon $name",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(8.dp),
                      )
                    }

                    Surface(
                      color = Emerald100,
                      shape = RoundedCornerShape(50),
                      modifier =
                        Modifier
                          .height(36.dp)
                          .clip(RoundedCornerShape(50))
                          .clickable {
                            ContactLauncher.openWhatsApp(
                              context = context,
                              phone = phone,
                              houseId = houseId,
                              residentName = name,
                              monthName = monthNameFull,
                              year = selectedYear,
                              monthlyFee = ledgerConfig.monthlyFee,
                              isBendaharaReminder = isBendahara && !isPaid,
                            ).onFailure {
                              Toast.makeText(context, "Gagal membuka WhatsApp.", Toast.LENGTH_SHORT).show()
                            }
                          }
                          .testTag("wa_button_$houseId"),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Icon(
                          imageVector = Icons.AutoMirrored.Filled.Chat,
                          contentDescription = "WhatsApp $name",
                          tint = Emerald900,
                          modifier = Modifier.size(15.dp),
                        )
                        Text(
                          text = if (isBendahara && !isPaid) "Tagih WA" else "WA",
                          style = MaterialTheme.typography.labelMedium,
                          color = Emerald900,
                          fontWeight = FontWeight.SemiBold,
                        )
                      }
                    }
                  }

                  if (canSelfEdit) {
                    TextButton(
                      onClick = { editSelfPhoneHouse = Triple(houseId, name, phone) },
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                      modifier = Modifier.testTag("self_edit_phone_$houseId"),
                    ) {
                      Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                      Spacer(Modifier.width(4.dp))
                      Text(if (phone.isBlank()) "Isi No HP" else "Ubah HP", style = MaterialTheme.typography.labelMedium)
                    }
                  } else if (phone.isBlank() && isBendahara) {
                    TextButton(
                      onClick = { editContactHouse = Triple(houseId, name, phone) },
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                      Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                      Spacer(Modifier.width(4.dp))
                      Text("Tambah No HP", style = MaterialTheme.typography.labelMedium)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // 12-Month House History, Contact & Riwayat Pengontrak Bottom Sheet
  detailHouseId?.let { houseId ->
    val name = ledgerConfig.residents[houseId] ?: BlokD1Directory.defaultResidentMap[houseId] ?: houseId
    val paidSet = yearSummary.paidMonthsForHouse(houseId)
    val phone = ledgerConfig.phoneFor(houseId)
    val houseHistory = historyByHouse[houseId].orEmpty()
    val isPaidSelected = yearSummary.isHousePaid(houseId, selectedMonth)
    val canSelfEdit =
      !isBendahara &&
        myWargaHouseId == houseId &&
        (ledgerConfig.canResidentEditHousePhone(houseId, currentUserId) ||
          (myHouseRegistration?.isActive == true && myHouseRegistration.houseId == houseId))

    ModalBottomSheet(onDismissRequest = { detailHouseId = null }) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(text = "$houseId · $name", style = MaterialTheme.typography.headlineSmall)
            Text(
              text =
                if (phone.isNotBlank()) "Pengontrak aktif · $phone"
                else "Pengontrak aktif · Nomor HP belum diatur",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "Rekap Iuran $selectedYear (${CurrencyFormat.formatRupiah(ledgerConfig.monthlyFee)}/bln)",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (isBendahara) {
            IconButton(
              onClick = { editContactHouse = Triple(houseId, name, phone) },
              modifier = Modifier.testTag("edit_contact_icon_button"),
            ) {
              Icon(Icons.Default.Edit, contentDescription = "Edit nama dan nomor telepon")
            }
          } else if (canSelfEdit) {
            IconButton(
              onClick = { editSelfPhoneHouse = Triple(houseId, name, phone) },
              modifier = Modifier.testTag("self_edit_contact_icon_button"),
            ) {
              Icon(Icons.Default.Edit, contentDescription = "Edit nomor telepon rumah saya")
            }
          }
        }

        if (isBendahara) {
          OutlinedButton(
            onClick = { switchTenantHouse = Triple(houseId, name, phone) },
            enabled = !isMutating,
            modifier = Modifier.fillMaxWidth().testTag("switch_tenant_button"),
          ) {
            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Ganti Pengontrak (Simpan Nama & No HP Lama)")
          }
        }

        if (phone.isNotBlank()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = {
                ContactLauncher.dialResident(context, phone).onFailure {
                  Toast.makeText(context, "Tidak dapat membuka dialer.", Toast.LENGTH_SHORT).show()
                }
              },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Telepon")
            }
            Button(
              onClick = {
                ContactLauncher.openWhatsApp(
                  context = context,
                  phone = phone,
                  houseId = houseId,
                  residentName = name,
                  monthName = monthNameFull,
                  year = selectedYear,
                  monthlyFee = ledgerConfig.monthlyFee,
                  isBendaharaReminder = isBendahara && !isPaidSelected,
                ).onFailure {
                  Toast.makeText(context, "Gagal membuka WhatsApp.", Toast.LENGTH_SHORT).show()
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (isBendahara && !isPaidSelected) "Ingatkan WA" else "WhatsApp")
            }
          }
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          BlokD1Directory.monthNamesShort.forEachIndexed { idx, label ->
            val m = idx + 1
            val paid = m in paidSet
            Surface(
              color = if (paid) Emerald100 else MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(12.dp),
              modifier =
                Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(enabled = isBendahara && !isMutating) {
                    onToggleCellForMonth(m, houseId, name, !paid)
                  },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                if (paid) {
                  Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Emerald900,
                    modifier = Modifier.size(14.dp),
                  )
                }
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (paid) Emerald900 else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        if (isBendahara) {
          val unpaidMonths = (1..12).filter { it !in paidSet }
          if (unpaidMonths.isNotEmpty()) {
            val nextThree = unpaidMonths.take(3)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = {
                  onPayMultipleMonths(houseId, name, nextThree)
                },
                enabled = !isMutating,
                modifier = Modifier.weight(1f),
              ) {
                Text("Bayar ${nextThree.size} Bln")
              }
              Button(
                onClick = {
                  onPayMultipleMonths(houseId, name, unpaidMonths)
                },
                enabled = !isMutating,
                modifier = Modifier.weight(1f),
              ) {
                Text("Lunasi 1 Tahun")
              }
            }
          }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Riwayat Pengontrak Section
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Default.History,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Riwayat Pengontrak (${houseHistory.size})",
              style = MaterialTheme.typography.titleMedium,
            )
          }
          if (isBendahara) {
            TextButton(
              onClick = { editPastTenantTarget = PastTenantEditTarget(houseId = houseId) },
              modifier = Modifier.testTag("add_past_tenant_button"),
            ) {
              Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Catat Terdahulu")
            }
          }
        }

        // Current active tenant card
        Surface(
          color = Emerald100.copy(alpha = 0.55f),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = Emerald900,
              )
              Text(
                text = if (phone.isNotBlank()) "No. HP: $phone" else "Nomor HP belum diisi",
                style = MaterialTheme.typography.bodySmall,
                color = Emerald900.copy(alpha = 0.85f),
              )
            }
            Surface(color = Emerald600, shape = RoundedCornerShape(50)) {
              Text(
                text = "Saat Ini",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
        }

        if (houseHistory.isEmpty()) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text =
                "Belum ada pengontrak sebelumnya tercatat untuk $houseId. " +
                  "Setiap kali penghuni diganti atau nama/nomor HP diubah, data pengontrak lama otomatis tersimpan di sini tanpa terhapus.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(14.dp),
            )
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            houseHistory.forEach { record ->
              TenantHistoryCard(
                record = record,
                isBendahara = isBendahara,
                isMutating = isMutating,
                onCall = {
                  ContactLauncher.dialResident(context, record.phone).onFailure {
                    Toast.makeText(context, "Tidak dapat membuka dialer.", Toast.LENGTH_SHORT).show()
                  }
                },
                onWhatsApp = {
                  ContactLauncher.openWhatsApp(
                    context = context,
                    phone = record.phone,
                    houseId = houseId,
                    residentName = record.residentName,
                    monthName = monthNameFull,
                    year = selectedYear,
                    monthlyFee = ledgerConfig.monthlyFee,
                    isBendaharaReminder = false,
                  ).onFailure {
                    Toast.makeText(context, "Gagal membuka WhatsApp.", Toast.LENGTH_SHORT).show()
                  }
                },
                onEdit = {
                  editPastTenantTarget = PastTenantEditTarget(houseId = houseId, existing = record)
                },
                onDelete = { pendingDeleteHistory = record },
              )
            }
          }
        }

        Spacer(Modifier.height(20.dp))
      }
    }
  }

  // Edit Resident Name & Phone Dialog (Bendahara only - preserves previous contact in history automatically)
  editContactHouse?.let { (houseId, currentName, currentPhone) ->
    var newName by remember(houseId, currentName) { mutableStateOf(currentName) }
    var newPhone by remember(houseId, currentPhone) { mutableStateOf(currentPhone) }
    var resetLock by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val hasOwnerLock = ledgerConfig.ownerUidFor(houseId).isNotBlank()
    val boundEmail = ledgerConfig.ownerEmailFor(houseId)

    AlertDialog(
      onDismissRequest = { editContactHouse = null },
      title = { Text("Edit Pengontrak $houseId") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Jika nama atau nomor HP berubah, data sebelumnya otomatis masuk ke Riwayat Pengontrak.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (boundEmail.isNotBlank()) {
            Text(
              text = "Akun Google terikat: $boundEmail",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          OutlinedTextField(
            value = newName,
            onValueChange = {
              newName = it
              err = null
            },
            label = { Text("Nama Pengontrak") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_resident_name_input"),
          )
          OutlinedTextField(
            value = newPhone,
            onValueChange = {
              newPhone = PhoneFormat.sanitizeInput(it)
              err = null
            },
            label = { Text("Nomor Telepon / WA") },
            placeholder = { Text("Contoh: 081234567890") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("edit_resident_phone_input"),
          )
          if (hasOwnerLock) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.clickable { resetLock = !resetLock },
            ) {
              Checkbox(checked = resetLock, onCheckedChange = { resetLock = it })
              Text(
                text = "Cabut akses & putuskan ikatan email pemilik rumah ini",
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
          if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (!PhoneFormat.isValidOrBlank(newPhone)) {
              err = "Nomor telepon harus 8–15 digit angka."
              return@Button
            }
            onUpdateResidentContact(houseId, newName, newPhone, resetLock) { res ->
              res.fold(
                onSuccess = { editContactHouse = null },
                onFailure = { err = it.localizedMessage ?: "Gagal memperbarui data warga." },
              )
            }
          },
          enabled = !isMutating,
          modifier = Modifier.testTag("save_resident_contact_button"),
        ) { Text("Simpan") }
      },
      dismissButton = {
        TextButton(onClick = { editContactHouse = null }) { Text("Batal") }
      },
    )
  }

  // Dedicated "Ganti Pengontrak" Dialog (archives current occupant cleanly without losing name/phone)
  switchTenantHouse?.let { (houseId, oldName, oldPhone) ->
    var newName by remember(houseId) { mutableStateOf("") }
    var newPhone by remember(houseId) { mutableStateOf("") }
    var oldPeriodLabel by remember(houseId) { mutableStateOf("") }
    var oldNote by remember(houseId) { mutableStateOf("") }
    val boundEmail = ledgerConfig.ownerEmailFor(houseId)
    val hasOwnerLock = ledgerConfig.ownerUidFor(houseId).isNotBlank()
    var resetLock by remember(houseId) { mutableStateOf(hasOwnerLock) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { switchTenantHouse = null },
      title = { Text("Ganti Pengontrak $houseId") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Pengontrak sebelumnya akan diarsipkan:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Text(
                text =
                  if (oldPhone.isNotBlank()) "$oldName · $oldPhone"
                  else "$oldName (tanpa no HP)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }

          OutlinedTextField(
            value = newName,
            onValueChange = {
              newName = it
              err = null
            },
            label = { Text("Nama Pengontrak Baru *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("switch_tenant_new_name_input"),
          )
          OutlinedTextField(
            value = newPhone,
            onValueChange = {
              newPhone = PhoneFormat.sanitizeInput(it)
              err = null
            },
            label = { Text("Nomor HP / WA Pengontrak Baru") },
            placeholder = { Text("Contoh: 081234567890") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("switch_tenant_new_phone_input"),
          )
          OutlinedTextField(
            value = oldPeriodLabel,
            onValueChange = { oldPeriodLabel = it.take(60) },
            label = { Text("Periode Pengontrak Lama (opsional)") },
            placeholder = { Text("Contoh: Jan–Nov 2026") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("switch_tenant_old_period_input"),
          )
          OutlinedTextField(
            value = oldNote,
            onValueChange = { oldNote = it.take(200) },
            label = { Text("Catatan (opsional)") },
            placeholder = { Text("Contoh: Pindah rumah / kontrak selesai") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("switch_tenant_old_note_input"),
          )

          if (hasOwnerLock) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.clickable { resetLock = !resetLock },
            ) {
              Checkbox(checked = resetLock, onCheckedChange = { resetLock = it })
              Text(
                text = "Putuskan ikatan email warga lama ($boundEmail) agar pengontrak baru bisa mendaftar",
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }

          if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (newName.trim().length < 2) {
              err = "Nama pengontrak baru minimal 2 karakter."
              return@Button
            }
            if (!PhoneFormat.isValidOrBlank(newPhone)) {
              err = "Nomor HP harus 8–15 digit angka."
              return@Button
            }
            onSwitchHouseTenant(
              houseId,
              newName,
              newPhone,
              oldPeriodLabel,
              oldNote,
              resetLock,
            ) { res ->
              res.fold(
                onSuccess = { switchTenantHouse = null },
                onFailure = { err = it.localizedMessage ?: "Gagal mengganti pengontrak." },
              )
            }
          },
          enabled = !isMutating,
          modifier = Modifier.testTag("confirm_switch_tenant_button"),
        ) { Text("Ganti & Arsipkan") }
      },
      dismissButton = {
        TextButton(onClick = { switchTenantHouse = null }) { Text("Batal") }
      },
    )
  }

  // Add or Edit Historical Tenant Record Dialog (Bendahara only)
  editPastTenantTarget?.let { target ->
    val existing = target.existing
    var pastName by remember(target) { mutableStateOf(existing?.residentName.orEmpty()) }
    var pastPhone by remember(target) { mutableStateOf(existing?.phone.orEmpty()) }
    var pastPeriod by remember(target) { mutableStateOf(existing?.periodLabel.orEmpty()) }
    var pastNote by remember(target) { mutableStateOf(existing?.note.orEmpty()) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { editPastTenantTarget = null },
      title = {
        Text(
          if (existing == null) "Catat Pengontrak Lama ${target.houseId}"
          else "Edit Riwayat ${target.houseId}"
        )
      },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Data ini tersimpan di arsip pengontrak ${target.houseId} tanpa mengubah penghuni aktif saat ini.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = pastName,
            onValueChange = {
              pastName = it
              err = null
            },
            label = { Text("Nama Pengontrak Sebelumnya *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("past_tenant_name_input"),
          )
          OutlinedTextField(
            value = pastPhone,
            onValueChange = {
              pastPhone = PhoneFormat.sanitizeInput(it)
              err = null
            },
            label = { Text("Nomor HP / WA") },
            placeholder = { Text("Contoh: 081234567890") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("past_tenant_phone_input"),
          )
          OutlinedTextField(
            value = pastPeriod,
            onValueChange = { pastPeriod = it.take(60) },
            label = { Text("Masa Huni / Periode") },
            placeholder = { Text("Contoh: Mar 2025 – Sep 2026") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("past_tenant_period_input"),
          )
          OutlinedTextField(
            value = pastNote,
            onValueChange = { pastNote = it.take(200) },
            label = { Text("Catatan (opsional)") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("past_tenant_note_input"),
          )
          if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (pastName.trim().length < 2) {
              err = "Nama pengontrak minimal 2 karakter."
              return@Button
            }
            if (!PhoneFormat.isValidOrBlank(pastPhone)) {
              err = "Nomor HP harus 8–15 digit angka."
              return@Button
            }
            onSavePastTenantRecord(
              existing?.effectiveId,
              target.houseId,
              pastName,
              pastPhone,
              pastPeriod,
              pastNote,
            ) { res ->
              res.fold(
                onSuccess = { editPastTenantTarget = null },
                onFailure = { err = it.localizedMessage ?: "Gagal menyimpan riwayat pengontrak." },
              )
            }
          },
          enabled = !isMutating,
          modifier = Modifier.testTag("save_past_tenant_button"),
        ) { Text("Simpan Riwayat") }
      },
      dismissButton = {
        TextButton(onClick = { editPastTenantTarget = null }) { Text("Batal") }
      },
    )
  }

  // Confirm delete history entry
  pendingDeleteHistory?.let { record ->
    AlertDialog(
      onDismissRequest = { pendingDeleteHistory = null },
      title = { Text("Hapus Catatan Riwayat?") },
      text = {
        Text(
          "Catatan pengontrak ${record.residentName} (${record.houseId}) akan dihapus dari daftar riwayat."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteTenantHistoryRecord(record.effectiveId)
            pendingDeleteHistory = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          enabled = !isMutating,
        ) { Text("Hapus") }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteHistory = null }) { Text("Batal") }
      },
    )
  }

  // Self-service phone edit dialog (Resident Owner only)
  editSelfPhoneHouse?.let { (houseId, name, currentPhone) ->
    var newPhone by remember { mutableStateOf(currentPhone) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { editSelfPhoneHouse = null },
      title = { Text("Perbarui No. HP $houseId ($name)") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Nomor ini akan terlihat oleh sesama warga Blok D1 untuk kontak darurat dan pengingat iuran, serta dikunci khusus untuk akun Google Anda.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = newPhone,
            onValueChange = {
              newPhone = PhoneFormat.sanitizeInput(it)
              err = null
            },
            label = { Text("Nomor Telepon / WA Anda") },
            placeholder = { Text("Contoh: 081234567890") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("self_phone_input"),
          )
          if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (!PhoneFormat.isValidOrBlank(newPhone)) {
              err = "Nomor telepon harus 8–15 digit angka."
              return@Button
            }
            onUpdateSelfHousePhone(houseId, newPhone) { res ->
              res.fold(
                onSuccess = { editSelfPhoneHouse = null },
                onFailure = { err = it.localizedMessage ?: "Gagal memperbarui nomor telepon." },
              )
            }
          },
          enabled = !isMutating,
          modifier = Modifier.testTag("save_self_phone_button"),
        ) { Text("Simpan") }
      },
      dismissButton = {
        TextButton(onClick = { editSelfPhoneHouse = null }) { Text("Batal") }
      },
    )
  }
}

@Composable
private fun TenantHistoryCard(
  record: HouseTenantRecord,
  isBendahara: Boolean,
  isMutating: Boolean,
  onCall: () -> Unit,
  onWhatsApp: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth().testTag("tenant_history_card_${record.effectiveId}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = record.residentName,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          val periodDisplay =
            record.periodLabel.ifBlank {
              if (record.movedOutMillis > 0L) "Tercatat hingga ${formatHistoryDate(record.movedOutMillis)}"
              else "Pengontrak sebelumnya"
            }
          Text(
            text = periodDisplay,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (isBendahara) {
          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(
              onClick = onEdit,
              enabled = !isMutating,
            ) {
              Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Edit riwayat ${record.residentName}",
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = onDelete,
              enabled = !isMutating,
            ) {
              Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Hapus riwayat ${record.residentName}",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      if (record.phone.isNotBlank()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Phone,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = record.phone,
              style = BankingNumberStyle.copy(fontSize = 13.sp),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
              onClick = onCall,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Call,
                contentDescription = "Telepon ${record.residentName}",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
            Surface(
              color = Emerald100,
              shape = RoundedCornerShape(50),
              modifier =
                Modifier
                  .height(36.dp)
                  .clip(RoundedCornerShape(50))
                  .clickable(onClick = onWhatsApp),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Chat,
                  contentDescription = "WhatsApp ${record.residentName}",
                  tint = Emerald900,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "WA",
                  style = MaterialTheme.typography.labelMedium,
                  color = Emerald900,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      } else {
        Text(
          text = "Nomor HP tidak tercatat",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (record.previousEmail.isNotBlank()) {
        Text(
          text = "Email terdahulu: ${record.previousEmail}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (record.note.isNotBlank()) {
        Text(
          text = record.note,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

private fun formatHistoryDate(epochMillis: Long): String {
  val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
  val day = cal.get(Calendar.DAY_OF_MONTH)
  val month = BlokD1Directory.monthNamesShort[cal.get(Calendar.MONTH)]
  val year = cal.get(Calendar.YEAR)
  return "$day $month $year"
}
