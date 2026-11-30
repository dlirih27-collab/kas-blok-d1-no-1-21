package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BlokD1Directory
import com.example.data.CashTransaction
import com.example.data.SessionRole
import com.example.data.TransactionType
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.Coral400
import com.example.ui.theme.Coral600
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald800
import com.example.ui.theme.Emerald900
import com.example.ui.theme.Teal600
import com.example.util.CurrencyFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BankingHeroBalanceCard(
  balance: Long,
  monthIncome: Long,
  monthExpense: Long,
  monthlyFee: Long = BlokD1Directory.MONTHLY_FEE_IDR,
  selectedMonth: Int,
  selectedYear: Int,
  sessionRole: SessionRole,
  canSwitchRole: Boolean = false,
  onShareClick: () -> Unit,
  onSwitchRoleClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val monthLabel = BlokD1Directory.monthNamesShort[selectedMonth - 1]
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(
          brush =
            Brush.linearGradient(
              colors = listOf(Emerald900, Emerald800, Color(0xFF0A4A43)),
              start = Offset.Zero,
              end = Offset(900f, 700f),
            )
        )
        .drawBehind {
          drawCircle(
            color = Color.White.copy(alpha = 0.06f),
            radius = size.height * 0.65f,
            center = Offset(size.width * 0.92f, size.height * 0.15f),
          )
          drawCircle(
            color = Emerald500.copy(alpha = 0.12f),
            radius = size.height * 0.45f,
            center = Offset(size.width * 0.12f, size.height * 0.98f),
          )
        }
        .padding(20.dp)
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            color = Color.White,
            shape = CircleShape,
            modifier = Modifier.size(44.dp).border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape),
          ) {
            Image(
              painter = painterResource(id = R.drawable.logo_blok_d1),
              contentDescription = "Logo Resmi Blok D1",
              contentScale = ContentScale.Crop,
              modifier = Modifier.padding(2.dp).clip(CircleShape),
            )
          }
          Column {
            Text(
              text = "KAS WARGA BLOK D1",
              style = MaterialTheme.typography.labelMedium,
              color = Emerald100.copy(alpha = 0.85f),
              letterSpacing = 0.8.sp,
            )
            Text(
              text = "No. 1–21 · Iuran ${CurrencyFormat.formatCompactRupiah(monthlyFee)}/bln",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.72f),
              fontSize = 11.sp,
            )
          }
        }

        // Role badge
        val (roleIcon, roleText, badgeBg) =
          when (sessionRole) {
            is SessionRole.Bendahara ->
              Triple(Icons.Default.Lock, "Bendahara", Color(0xFFD97706))
            is SessionRole.Warga ->
              Triple(Icons.Default.Lock, "${sessionRole.houseId} · Terverifikasi", Color.White.copy(alpha = 0.18f))
            SessionRole.Unselected ->
              Triple(Icons.Default.Visibility, "Lihat Saja", Color.White.copy(alpha = 0.18f))
          }

        Surface(
          color = badgeBg,
          shape = RoundedCornerShape(50),
          modifier =
            Modifier
              .then(if (canSwitchRole) Modifier.clickable(onClick = onSwitchRoleClick) else Modifier)
              .testTag("hero_role_badge"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = roleIcon,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(13.dp),
            )
            Text(
              text = roleText,
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Saldo Kas Tersedia ($selectedYear)",
          style = MaterialTheme.typography.bodyMedium,
          color = Emerald100.copy(alpha = 0.82f),
        )
        Text(
          text = CurrencyFormat.formatRupiah(balance),
          style = BankingNumberStyle.copy(fontSize = 31.sp, lineHeight = 36.sp),
          color = Color.White,
          modifier = Modifier.testTag("hero_balance_text"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        HeroMetricPill(
          label = "Masuk ($monthLabel)",
          amount = monthIncome,
          isPositive = true,
          modifier = Modifier.weight(1f),
        )
        HeroMetricPill(
          label = "Keluar ($monthLabel)",
          amount = monthExpense,
          isPositive = false,
          modifier = Modifier.weight(1f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          color = Color.White.copy(alpha = 0.14f),
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier
              .weight(1f)
              .height(48.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable(onClick = onShareClick)
              .testTag("hero_share_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = Icons.Default.Share,
              contentDescription = "Bagikan Laporan",
              tint = Color.White,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = "Bagikan Laporan",
              style = MaterialTheme.typography.labelLarge,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (canSwitchRole) {
          Surface(
            color = Color.White.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            modifier =
              Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onSwitchRoleClick)
                .testTag("hero_switch_access_button"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = "Ganti Akses",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = "Ganti Mode",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HeroMetricPill(
  label: String,
  amount: Long,
  isPositive: Boolean,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = Color.Black.copy(alpha = 0.22f),
    shape = RoundedCornerShape(14.dp),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        color = if (isPositive) Emerald500.copy(alpha = 0.25f) else Coral400.copy(alpha = 0.25f),
        shape = CircleShape,
        modifier = Modifier.size(26.dp),
      ) {
        Icon(
          imageVector = if (isPositive) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
          contentDescription = null,
          tint = if (isPositive) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
          modifier = Modifier.padding(5.dp),
        )
      }
      Column {
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          color = Color.White.copy(alpha = 0.72f),
          maxLines = 1,
        )
        Text(
          text = CurrencyFormat.formatRupiah(amount),
          style = BankingNumberStyle.copy(fontSize = 13.sp),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun MonthYearSelectorBar(
  selectedYear: Int,
  selectedMonth: Int,
  onYearChange: (Int) -> Unit,
  onMonthSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Periode Buku Kas",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(selectedYear - 1, selectedYear, selectedYear + 1)
          .distinct()
          .filter { it in 2024..2030 }
          .forEach { yearOption ->
            val selected = yearOption == selectedYear
            FilterChip(
              selected = selected,
              onClick = { onYearChange(yearOption) },
              label = {
                Text(
                  text = yearOption.toString(),
                  style = BankingNumberStyle.copy(fontSize = 12.sp),
                )
              },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primary,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
          }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      BlokD1Directory.monthNamesShort.forEachIndexed { idx, name ->
        val monthNum = idx + 1
        val selected = monthNum == selectedMonth
        FilterChip(
          selected = selected,
          onClick = { onMonthSelect(monthNum) },
          label = { Text(name) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            ),
        )
      }
    }
  }
}

@Composable
fun TransactionItemCard(
  tx: CashTransaction,
  canEdit: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isExpense = tx.parsedType == TransactionType.EXPENSE
  val isDues = tx.parsedType == TransactionType.DUES
  val accentColor =
    when {
      isExpense -> Coral600
      isDues -> Emerald600
      else -> Teal600
    }
  val dateStr =
    if (tx.dateMillis > 0L) {
      SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(tx.dateMillis))
    } else {
      "Baru tercatat"
    }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        .clip(RoundedCornerShape(16.dp))
        .clickable(enabled = canEdit || tx.hasReceipt, onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        color = accentColor.copy(alpha = 0.12f),
        shape = CircleShape,
        modifier = Modifier.size(42.dp),
      ) {
        Icon(
          imageVector =
            if (isExpense) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
          contentDescription = tx.parsedType.label,
          tint = accentColor,
          modifier = Modifier.padding(10.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text =
            if (tx.houseId.isNotBlank()) "${tx.houseId} · ${tx.residentName}"
            else tx.category,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val sub =
          if (tx.note.isNotBlank()) "${tx.note} · $dateStr"
          else "${tx.parsedType.label} · $dateStr"
        Text(
          text = sub,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        val sign = if (isExpense) "-" else "+"
        Text(
          text = "$sign${CurrencyFormat.formatRupiah(tx.amount)}",
          style = BankingNumberStyle.copy(fontSize = 14.sp),
          color = accentColor,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (tx.hasReceipt) {
            Surface(color = Emerald100, shape = RoundedCornerShape(50)) {
              Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Receipt,
                  contentDescription = "Ada bukti nota",
                  tint = Emerald900,
                  modifier = Modifier.size(10.dp),
                )
                Text(
                  text = "Nota",
                  style = MaterialTheme.typography.labelSmall,
                  color = Emerald900,
                  fontSize = 9.sp,
                )
              }
            }
          }
          if (canEdit && !isDues) {
            Text(
              text = "Ketuk edit",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 10.sp,
            )
          }
        }
      }
    }
  }
}

@Composable
fun SectionHeaderRow(
  title: String,
  actionLabel: String? = null,
  onActionClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onBackground,
    )
    if (actionLabel != null && onActionClick != null) {
      Row(
        modifier =
          Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onActionClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(15.dp),
        )
      }
    }
  }
}
