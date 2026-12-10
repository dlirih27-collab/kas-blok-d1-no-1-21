package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald900
import com.example.ui.theme.JagoGold
import com.example.ui.theme.JagoGoldBright
import com.example.ui.theme.JagoGoldDark
import com.example.ui.theme.JagoGoldSoft
import com.example.ui.theme.JagoInk
import com.example.ui.theme.JagoInkElevated
import com.example.ui.theme.JagoPurple
import com.example.ui.theme.JagoSky
import com.example.util.CurrencyFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CompactAppHeader(
  selectedYear: Int,
  selectedMonth: Int,
  sessionRole: SessionRole,
  canSwitchRole: Boolean,
  onPrevMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onOpenPeriodPicker: () -> Unit,
  onSwitchRoleClick: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val monthShort = BlokD1Directory.monthNamesShort[(selectedMonth - 1).coerceIn(0, 11)]
  val roleChipLabel =
    when (sessionRole) {
      is SessionRole.Bendahara -> "Bendahara"
      is SessionRole.Warga -> sessionRole.houseId
      SessionRole.Unselected -> "Warga"
    }
  val isBendahara = sessionRole is SessionRole.Bendahara

  Surface(
    color = MaterialTheme.colorScheme.background,
    tonalElevation = 0.dp,
    modifier = modifier.fillMaxWidth().testTag("compact_app_header"),
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
          .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f),
      ) {
        Surface(
          color = Color.White,
          shape = CircleShape,
          modifier =
            Modifier
              .size(38.dp)
              .border(1.5.dp, JagoGold.copy(alpha = 0.65f), CircleShape),
        ) {
          Image(
            painter = painterResource(id = R.drawable.logo_blok_d1),
            contentDescription = "Logo Kas Blok D1",
            contentScale = ContentScale.Crop,
            modifier = Modifier.padding(2.dp).clip(CircleShape),
          )
        }
        Column {
          Text(
            text = "Kas Blok D1",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Surface(
            color =
              if (isBendahara) JagoGoldSoft
              else MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(50),
            modifier =
              Modifier
                .clip(RoundedCornerShape(50))
                .then(if (canSwitchRole) Modifier.clickable(onClick = onSwitchRoleClick) else Modifier)
                .testTag("hero_role_badge"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint =
                  if (isBendahara) JagoGoldDark
                  else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(10.dp),
              )
              Text(
                text = roleChipLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color =
                  if (isBendahara) JagoGoldDark
                  else MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(50),
          modifier =
            Modifier
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(40.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(width = 34.dp, height = 40.dp)
                  .clip(RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp))
                  .clickable(onClick = onPrevMonth)
                  .testTag("header_prev_month_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Bulan sebelumnya",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }

            Row(
              modifier =
                Modifier
                  .height(40.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .clickable(onClick = onOpenPeriodPicker)
                  .padding(horizontal = 6.dp)
                  .testTag("header_period_pill"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = JagoGold,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "$monthShort $selectedYear",
                style = BankingNumberStyle.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            Box(
              modifier =
                Modifier
                  .size(width = 34.dp, height = 40.dp)
                  .clip(RoundedCornerShape(topEnd = 50.dp, bottomEnd = 50.dp))
                  .clickable(onClick = onNextMonth)
                  .testTag("header_next_month_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Bulan berikutnya",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("header_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Settings,
            contentDescription = "Pengaturan & Akun",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PeriodPickerBottomSheet(
  selectedYear: Int,
  selectedMonth: Int,
  onSelectYear: (Int) -> Unit,
  onSelectMonth: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = "Pilih Periode Buku Kas",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Tahun",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          (2024..2028).forEach { yr ->
            val selected = yr == selectedYear
            FilterChip(
              selected = selected,
              onClick = { onSelectYear(yr) },
              label = {
                Text(
                  text = yr.toString(),
                  style = BankingNumberStyle.copy(fontSize = 13.sp),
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

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Bulan",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val rows = BlokD1Directory.monthNamesShort.chunked(4)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          rows.forEachIndexed { rowIdx, rowMonths ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              rowMonths.forEachIndexed { colIdx, label ->
                val monthNum = rowIdx * 4 + colIdx + 1
                val selected = monthNum == selectedMonth
                Surface(
                  color =
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(12.dp),
                  modifier =
                    Modifier
                      .weight(1f)
                      .height(48.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .clickable {
                        onSelectMonth(monthNum)
                        onDismiss()
                      },
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = label,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                      color =
                        if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}

/**
 * Bank Jago-inspired "Kantong Kas Utama" Balance Card.
 */
@Composable
fun BankingHeroBalanceCard(
  balance: Long,
  monthIncome: Long,
  monthExpense: Long,
  paidHousesCount: Int = 0,
  monthlyFee: Long = BlokD1Directory.MONTHLY_FEE_IDR,
  selectedMonth: Int,
  selectedYear: Int,
  sessionRole: SessionRole,
  canSwitchRole: Boolean = false,
  balanceHidden: Boolean = false,
  onToggleBalanceVisibility: () -> Unit = {},
  onShareClick: () -> Unit,
  onSwitchRoleClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val monthLabel = BlokD1Directory.monthNamesShort[(selectedMonth - 1).coerceIn(0, 11)]
  val netMonthly = monthIncome - monthExpense
  val paidRatio = (paidHousesCount / 21f).coerceIn(0f, 1f)
  val animatedRatio by
    animateFloatAsState(
      targetValue = paidRatio,
      animationSpec = spring(stiffness = Spring.StiffnessLow),
      label = "heroCollectionRing",
    )

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(26.dp))
        .background(
          brush =
            Brush.linearGradient(
              colors = listOf(JagoInk, JagoInkElevated, Color(0xFF282038)),
              start = Offset.Zero,
              end = Offset(1000f, 800f),
            )
        )
        .drawBehind {
          drawCircle(
            color = JagoGold.copy(alpha = 0.16f),
            radius = size.height * 0.62f,
            center = Offset(size.width * 0.94f, size.height * 0.10f),
          )
          drawCircle(
            color = Emerald500.copy(alpha = 0.12f),
            radius = size.height * 0.45f,
            center = Offset(size.width * 0.08f, size.height * 0.98f),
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
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              color = JagoGoldBright.copy(alpha = 0.18f),
              shape = RoundedCornerShape(50),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.AccountBalanceWallet,
                  contentDescription = null,
                  tint = JagoGoldBright,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = "Kantong Utama · $selectedYear",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = JagoGoldBright,
                )
              }
            }

            Box(
              modifier =
                Modifier
                  .size(30.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.12f))
                  .clickable(onClick = onToggleBalanceVisibility)
                  .testTag("toggle_balance_visibility_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector =
                  if (balanceHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription =
                  if (balanceHidden) "Tampilkan nominal saldo" else "Sembunyikan nominal saldo",
                tint = Color.White,
                modifier = Modifier.size(15.dp),
              )
            }
          }

          Text(
            text = if (balanceHidden) "Rp ••••••••" else CurrencyFormat.formatRupiah(balance),
            style = BankingNumberStyle.copy(fontSize = 31.sp, lineHeight = 36.sp),
            color = Color.White,
            modifier = Modifier.testTag("hero_balance_text"),
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              color =
                if (netMonthly >= 0L) Emerald500.copy(alpha = 0.22f)
                else Coral400.copy(alpha = 0.22f),
              shape = RoundedCornerShape(50),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector =
                    if (netMonthly >= 0L) Icons.AutoMirrored.Filled.TrendingUp
                    else Icons.AutoMirrored.Filled.TrendingDown,
                  contentDescription = null,
                  tint = if (netMonthly >= 0L) Emerald400 else Color(0xFFFCA5A5),
                  modifier = Modifier.size(13.dp),
                )
                val netStr =
                  when {
                    balanceHidden -> "•••"
                    netMonthly > 0L -> "+${CurrencyFormat.formatCompactRupiah(netMonthly)} $monthLabel"
                    netMonthly < 0L -> "${CurrencyFormat.formatCompactRupiah(netMonthly)} $monthLabel"
                    else -> "Impas $monthLabel"
                  }
                Text(
                  text = netStr,
                  style = BankingNumberStyle.copy(fontSize = 11.sp),
                  color = Color.White,
                )
              }
            }
            Text(
              text = "Iuran ${CurrencyFormat.formatCompactRupiah(monthlyFee)}/bln",
              style = MaterialTheme.typography.labelMedium,
              color = Color.White.copy(alpha = 0.72f),
            )
          }
        }

        // Bank Jago Golden Pocket Progress Ring (X/21 Lunas)
        Box(
          modifier = Modifier.size(76.dp),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.size(76.dp)) {
            val strokeW = 6.5.dp.toPx()
            drawArc(
              color = Color.White.copy(alpha = 0.14f),
              startAngle = 0f,
              sweepAngle = 360f,
              useCenter = false,
              style = Stroke(width = strokeW),
            )
            drawArc(
              color = JagoGoldBright,
              startAngle = -90f,
              sweepAngle = (animatedRatio * 360f).coerceAtLeast(if (paidHousesCount > 0) 6f else 0f),
              useCenter = false,
              style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "$paidHousesCount/21",
              style = BankingNumberStyle.copy(fontSize = 15.sp),
              color = Color.White,
            )
            Text(
              text = "Lunas",
              style = MaterialTheme.typography.labelSmall,
              fontSize = 9.sp,
              color = JagoGoldBright,
            )
          }
        }
      }

      // Bank Jago Mini-Kantong Strip (Masuk vs Keluar)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        HeroMetricPill(
          label = "Kantong Masuk ($monthLabel)",
          amountText = if (balanceHidden) "Rp •••••" else CurrencyFormat.formatRupiah(monthIncome),
          isPositive = true,
          modifier = Modifier.weight(1f),
        )
        HeroMetricPill(
          label = "Kantong Keluar ($monthLabel)",
          amountText = if (balanceHidden) "Rp •••••" else CurrencyFormat.formatRupiah(monthExpense),
          isPositive = false,
          modifier = Modifier.weight(1f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          color = JagoGoldBright,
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
              tint = JagoInk,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = "Bagikan Rekap",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = JagoInk,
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
                contentDescription = "Ganti Mode",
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

/**
 * Monarch Money-inspired 2-Column KPI Widget Row (Target Iuran + Arus Kas Bersih).
 */
@Composable
fun MonarchSummaryWidgetsRow(
  paidCount: Int,
  monthlyFee: Long,
  monthIncome: Long,
  monthExpense: Long,
  selectedMonth: Int,
  balanceHidden: Boolean,
  onDuesWidgetClick: () -> Unit,
  onCashflowWidgetClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val monthShort = BlokD1Directory.monthNamesShort[(selectedMonth - 1).coerceIn(0, 11)]
  val collectedDues = paidCount * monthlyFee
  val targetDues = 21L * monthlyFee
  val duesProgress = (paidCount / 21f).coerceIn(0f, 1f)
  val animDuesProgress by
    animateFloatAsState(
      targetValue = duesProgress,
      animationSpec = spring(stiffness = Spring.StiffnessLow),
      label = "monarchDuesProgress",
    )

  val netCashflow = monthIncome - monthExpense
  val totalFlow = (monthIncome + monthExpense).coerceAtLeast(1L)
  val incomeShare = (monthIncome.toFloat() / totalFlow.toFloat()).coerceIn(0f, 1f)
  val animIncomeShare by
    animateFloatAsState(
      targetValue = incomeShare,
      animationSpec = spring(stiffness = Spring.StiffnessLow),
      label = "monarchIncomeShare",
    )

  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Left Monarch Widget: Target Iuran
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      shape = RoundedCornerShape(18.dp),
      modifier =
        Modifier
          .weight(1f)
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
          .clip(RoundedCornerShape(18.dp))
          .clickable(onClick = onDuesWidgetClick)
          .testTag("monarch_dues_widget"),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Iuran $monthShort",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Emerald600,
            modifier = Modifier.size(16.dp),
          )
        }
        Text(
          text = "$paidCount / 21 Rumah",
          style = BankingNumberStyle.copy(fontSize = 16.sp),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(7.dp)
              .clip(RoundedCornerShape(50))
              .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth(animDuesProgress.coerceAtLeast(if (paidCount > 0) 0.06f else 0f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(if (paidCount == 21) Emerald600 else JagoGold),
          )
        }
        Text(
          text =
            if (balanceHidden) "•••• / ••••"
            else "${CurrencyFormat.formatCompactRupiah(collectedDues)} dr ${CurrencyFormat.formatCompactRupiah(targetDues)}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    // Right Monarch Widget: Arus Bersih
    Card(
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      shape = RoundedCornerShape(18.dp),
      modifier =
        Modifier
          .weight(1f)
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
          .clip(RoundedCornerShape(18.dp))
          .clickable(onClick = onCashflowWidgetClick)
          .testTag("monarch_cashflow_widget"),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Arus Kas $monthShort",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Icon(
            imageVector =
              if (netCashflow >= 0L) Icons.AutoMirrored.Filled.TrendingUp
              else Icons.AutoMirrored.Filled.TrendingDown,
            contentDescription = null,
            tint = if (netCashflow >= 0L) Emerald600 else Coral600,
            modifier = Modifier.size(16.dp),
          )
        }
        val netText =
          when {
            balanceHidden -> "Rp •••••"
            netCashflow > 0L -> "+${CurrencyFormat.formatRupiah(netCashflow)}"
            else -> CurrencyFormat.formatRupiah(netCashflow)
          }
        Text(
          text = netText,
          style = BankingNumberStyle.copy(fontSize = 15.sp),
          color = if (netCashflow >= 0L) Emerald600 else Coral600,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(7.dp)
              .clip(RoundedCornerShape(50))
              .background(if (monthExpense > 0L) Coral600.copy(alpha = 0.78f) else MaterialTheme.colorScheme.surfaceVariant),
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxWidth(if (monthIncome > 0L) animIncomeShare else 0f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(Emerald500),
          )
        }
        Text(
          text =
            if (balanceHidden) "Masuk • / Keluar •"
            else "+${CurrencyFormat.formatCompactRupiah(monthIncome)} · -${CurrencyFormat.formatCompactRupiah(monthExpense)}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

data class QuickActionItem(
  val label: String,
  val icon: ImageVector,
  val containerColor: Color,
  val contentColor: Color,
  val testTag: String,
  val onClick: () -> Unit,
)

@Composable
fun QuickActionsRow(
  actions: List<QuickActionItem>,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    actions.forEach { action ->
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = action.onClick)
            .padding(vertical = 6.dp)
            .testTag(action.testTag),
      ) {
        Surface(
          color = action.containerColor,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.size(50.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = action.icon,
              contentDescription = action.label,
              tint = action.contentColor,
              modifier = Modifier.size(23.dp),
            )
          }
        }
        Text(
          text = action.label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onBackground,
          textAlign = TextAlign.Center,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun HeroMetricPill(
  label: String,
  amountText: String,
  isPositive: Boolean,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = Color.White.copy(alpha = 0.08f),
    shape = RoundedCornerShape(14.dp),
    modifier =
      modifier.border(
        width = 1.dp,
        color = Color.White.copy(alpha = 0.09f),
        shape = RoundedCornerShape(14.dp),
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        color = if (isPositive) Emerald500.copy(alpha = 0.24f) else Coral400.copy(alpha = 0.24f),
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
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = amountText,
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

/**
 * Splitwise-inspired Transaction & Activity Row with Date Stamp Badge + Clear Settlement Impact.
 */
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
      else -> JagoSky
    }
  val stampBg =
    when {
      isExpense -> Coral600.copy(alpha = 0.11f)
      isDues -> Emerald600.copy(alpha = 0.11f)
      else -> JagoPurple.copy(alpha = 0.11f)
    }
  val idLocale = Locale.forLanguageTag("id-ID")
  val dayNumStr =
    if (tx.dateMillis > 0L) {
      SimpleDateFormat("dd", idLocale).format(Date(tx.dateMillis))
    } else {
      "••"
    }
  val monthAbbrevStr =
    if (tx.dateMillis > 0L) {
      SimpleDateFormat("MMM", idLocale).format(Date(tx.dateMillis)).uppercase(idLocale)
    } else {
      "BARU"
    }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
        .clip(RoundedCornerShape(16.dp))
        .clickable(enabled = canEdit || tx.hasReceipt, onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Splitwise Calendar Stamp Tile
      Surface(
        color = stampBg,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.size(width = 46.dp, height = 48.dp),
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Text(
            text = monthAbbrevStr.take(3),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor,
          )
          Text(
            text = dayNumStr,
            style = BankingNumberStyle.copy(fontSize = 15.sp),
            color = accentColor,
          )
        }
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
        val narrative =
          when {
            isDues -> tx.note.ifBlank { "Melunasi iuran warga" }
            tx.note.isNotBlank() -> tx.note
            else -> tx.parsedType.label
          }
        Text(
          text = narrative,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text =
            when {
              isExpense -> "Keluar"
              isDues -> "Iuran"
              else -> "Masuk"
            },
          style = MaterialTheme.typography.labelSmall,
          fontSize = 10.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
              text = "Edit",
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
