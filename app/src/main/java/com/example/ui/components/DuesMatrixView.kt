package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BlokD1Directory
import com.example.data.YearlyLedgerSummary
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald900

@Composable
fun DuesAnnualMatrixCard(
  residents: List<Pair<String, String>>,
  yearSummary: YearlyLedgerSummary,
  selectedYear: Int,
  isBendahara: Boolean,
  isMutating: Boolean,
  onToggleCell: (month: Int, houseId: String, residentName: String, markPaid: Boolean) -> Unit,
  onHouseClick: (houseId: String, residentName: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()
  val leftColWidth = 112.dp
  val cellWidth = 44.dp
  val totalColWidth = 54.dp

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(18.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
        .testTag("dues_annual_matrix"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column {
        Text(
          text = "Matriks Iuran Tahun $selectedYear (21 Rumah × 12 Bulan)",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text =
            if (isBendahara) "Geser ke kanan untuk lihat Jan–Des. Ketuk sel bulan untuk ubah lunas/belum."
            else "Geser ke kanan untuk melihat rekap Jan–Des semua rumah.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(modifier = Modifier.fillMaxWidth()) {
        // Frozen left column (House ID + Name)
        Column(modifier = Modifier.width(leftColWidth)) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.CenterStart,
          ) {
            Text(
              text = "Rumah / Warga",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 6.dp),
            )
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          residents.forEachIndexed { idx, (houseId, name) ->
            val bg =
              if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
              else Color.Transparent
            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .height(38.dp)
                  .background(bg)
                  .clickable { onHouseClick(houseId, name) }
                  .padding(horizontal = 4.dp),
              contentAlignment = Alignment.CenterStart,
            ) {
              Column {
                Text(
                  text = houseId,
                  style = BankingNumberStyle.copy(fontSize = 11.sp),
                  color = Emerald900,
                )
                Text(
                  text = name,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
          }

          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(34.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            contentAlignment = Alignment.CenterStart,
          ) {
            Text(
              text = "Total Lunas",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 6.dp),
            )
          }
        }

        // Scrollable Jan..Des + Total columns
        Column(modifier = Modifier.weight(1f).horizontalScroll(scrollState)) {
          // Header
          Row(
            modifier = Modifier.height(36.dp).background(MaterialTheme.colorScheme.primaryContainer),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            BlokD1Directory.monthNamesShort.forEach { monthLabel ->
              Text(
                text = monthLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(cellWidth),
              )
            }
            Text(
              text = "Total",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              textAlign = TextAlign.Center,
              modifier = Modifier.width(totalColWidth),
            )
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          // Rows
          residents.forEachIndexed { idx, (houseId, name) ->
            val bg =
              if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
              else Color.Transparent
            val paidSet = yearSummary.paidMonthsForHouse(houseId)
            Row(
              modifier = Modifier.height(38.dp).background(bg),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              for (m in 1..12) {
                val paid = m in paidSet
                Box(
                  modifier =
                    Modifier
                      .width(cellWidth)
                      .height(38.dp)
                      .clickable(enabled = isBendahara && !isMutating) {
                        onToggleCell(m, houseId, name, !paid)
                      },
                  contentAlignment = Alignment.Center,
                ) {
                  Surface(
                    color = if (paid) Emerald600 else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.size(24.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      if (paid) {
                        Icon(
                          imageVector = Icons.Default.Check,
                          contentDescription = "Lunas",
                          tint = Color.White,
                          modifier = Modifier.size(14.dp),
                        )
                      } else {
                        Text(
                          text = "·",
                          style = MaterialTheme.typography.labelMedium,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }
              }
              Box(
                modifier = Modifier.width(totalColWidth),
                contentAlignment = Alignment.Center,
              ) {
                Surface(
                  color = if (paidSet.size == 12) Emerald100 else MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(50),
                ) {
                  Text(
                    text = "${paidSet.size}/12",
                    style = BankingNumberStyle.copy(fontSize = 11.sp),
                    color = if (paidSet.size == 12) Emerald900 else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                  )
                }
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
          }

          // Footer totals per month
          Row(
            modifier =
              Modifier
                .height(34.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            for (m in 1..12) {
              val count = yearSummary.paidHousesCountForMonth(m)
              Text(
                text = "$count",
                style = BankingNumberStyle.copy(fontSize = 11.sp),
                color = Emerald900,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(cellWidth),
              )
            }
            val grandCount = yearSummary.duesMonths.values.sumOf { it.size }
            Text(
              text = "$grandCount",
              style = BankingNumberStyle.copy(fontSize = 11.sp),
              fontWeight = FontWeight.Bold,
              color = Emerald900,
              textAlign = TextAlign.Center,
              modifier = Modifier.width(totalColWidth),
            )
          }
        }
      }
    }
  }
}
