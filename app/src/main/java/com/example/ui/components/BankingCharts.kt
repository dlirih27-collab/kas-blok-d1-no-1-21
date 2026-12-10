package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BlokD1Directory
import com.example.ui.theme.BankingNumberStyle
import com.example.ui.theme.ChartCoral
import com.example.ui.theme.ChartEmerald
import com.example.ui.theme.ChartGold
import com.example.ui.theme.ChartIndigo
import com.example.ui.theme.ChartSky
import com.example.ui.theme.ChartTeal
import com.example.ui.theme.JagoGold
import com.example.util.CurrencyFormat
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max

/**
 * Bank Jago-inspired Grouped Bar Chart for Monthly Cashflow (Jan - Dec).
 */
@Composable
fun MonthlyCashflowBarChart(
  monthlyIncome: Map<String, Long>,
  monthlyExpense: Map<String, Long>,
  selectedMonth: Int,
  onMonthTapped: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val incomes = remember(monthlyIncome) { (1..12).map { monthlyIncome[it.toString()] ?: 0L } }
  val expenses = remember(monthlyExpense) { (1..12).map { monthlyExpense[it.toString()] ?: 0L } }
  val maxVal = remember(incomes, expenses) { max(10_000L, (incomes + expenses).maxOrNull() ?: 10_000L) }

  val animProgress by
    animateFloatAsState(
      targetValue = 1f,
      animationSpec = spring(stiffness = Spring.StiffnessLow),
      label = "barChartProgress",
    )

  var inspectedMonth by remember(selectedMonth) { mutableIntStateOf(selectedMonth) }
  val gridColor = MaterialTheme.colorScheme.outlineVariant
  val highlightBg = JagoGold.copy(alpha = 0.14f)

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(20.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        .testTag("monthly_bar_chart_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
            color = JagoGold.copy(alpha = 0.16f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.size(28.dp),
          ) {
            Icon(
              imageVector = Icons.Default.BarChart,
              contentDescription = null,
              tint = JagoGold,
              modifier = Modifier.padding(5.dp),
            )
          }
          Text(
            text = "Arus Kas Kantong (12 Bln)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          LegendDot(color = ChartEmerald, label = "Masuk")
          LegendDot(color = ChartCoral, label = "Keluar")
        }
      }

      // Inspected month Bank Jago floating detail banner
      val mIdx = (inspectedMonth - 1).coerceIn(0, 11)
      val mIncome = incomes[mIdx]
      val mExpense = expenses[mIdx]
      val mNet = mIncome - mExpense
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = BlokD1Directory.monthNamesFull[mIdx],
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (mNet >= 0L) "Surplus +${CurrencyFormat.formatCompactRupiah(mNet)}"
                else "Defisit ${CurrencyFormat.formatCompactRupiah(mNet)}",
              style = MaterialTheme.typography.labelSmall,
              color = if (mNet >= 0L) ChartEmerald else ChartCoral,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = "+${CurrencyFormat.formatCompactRupiah(mIncome)}",
              style = BankingNumberStyle.copy(fontSize = 12.sp),
              color = ChartEmerald,
            )
            Text(
              text = "-${CurrencyFormat.formatCompactRupiah(mExpense)}",
              style = BankingNumberStyle.copy(fontSize = 12.sp),
              color = ChartCoral,
            )
          }
        }
      }

      // Canvas grouped bar chart
      Box(modifier = Modifier.fillMaxWidth()) {
        Column {
          Canvas(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(172.dp)
                .pointerInput(Unit) {
                  detectTapGestures { offset ->
                    val slotWidth = size.width / 12f
                    val tappedIndex = (offset.x / slotWidth).toInt().coerceIn(0, 11)
                    inspectedMonth = tappedIndex + 1
                    onMonthTapped(tappedIndex + 1)
                  }
                }
          ) {
            val slotW = size.width / 12f
            val chartH = size.height - 8.dp.toPx()

            for (i in 0..3) {
              val y = chartH * (i / 3f) + 4.dp.toPx()
              drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
              )
            }

            for (i in 0 until 12) {
              val slotLeft = i * slotW
              if (i + 1 == inspectedMonth) {
                drawRoundRect(
                  color = highlightBg,
                  topLeft = Offset(slotLeft + 2.dp.toPx(), 0f),
                  size = Size(slotW - 4.dp.toPx(), size.height),
                  cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                )
              }

              val barW = (slotW * 0.28f).coerceAtLeast(5.dp.toPx())
              val gap = 2.dp.toPx()
              val centerX = slotLeft + slotW / 2f

              val incomeRatio = (incomes[i].toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
              val expenseRatio = (expenses[i].toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)

              val inHeight = (chartH * incomeRatio * animProgress).coerceAtLeast(if (incomes[i] > 0) 4.dp.toPx() else 2.dp.toPx())
              val exHeight = (chartH * expenseRatio * animProgress).coerceAtLeast(if (expenses[i] > 0) 4.dp.toPx() else 2.dp.toPx())

              drawRoundRect(
                color = if (incomes[i] > 0) ChartEmerald else ChartEmerald.copy(alpha = 0.18f),
                topLeft = Offset(centerX - barW - gap / 2f, chartH - inHeight + 4.dp.toPx()),
                size = Size(barW, inHeight),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
              )

              drawRoundRect(
                color = if (expenses[i] > 0) ChartCoral else ChartCoral.copy(alpha = 0.18f),
                topLeft = Offset(centerX + gap / 2f, chartH - exHeight + 4.dp.toPx()),
                size = Size(barW, exHeight),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
              )
            }
          }

          Spacer(Modifier.height(6.dp))
          Row(modifier = Modifier.fillMaxWidth()) {
            BlokD1Directory.monthNamesShort.forEachIndexed { idx, label ->
              val active = idx + 1 == inspectedMonth
              Box(
                modifier =
                  Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                      inspectedMonth = idx + 1
                      onMonthTapped(idx + 1)
                    },
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = label.take(3),
                  style = MaterialTheme.typography.labelMedium,
                  fontSize = 10.sp,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                  color =
                    if (active) JagoGold
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

data class DonutSlice(
  val label: String,
  val amount: Long,
  val color: Color,
)

/**
 * Bank Jago Pocket-style Donut Chart showing Expense & Fund Distribution.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TreasuryDonutChartCard(
  totalDuesIncome: Long,
  totalOtherIncome: Long,
  categoryExpenses: Map<String, Long>,
  modifier: Modifier = Modifier,
) {
  var showExpenseBreakdown by remember { mutableStateOf(true) }

  val palette = remember {
    listOf(ChartGold, ChartIndigo, ChartEmerald, ChartSky, ChartTeal, ChartCoral)
  }

  val slices =
    remember(showExpenseBreakdown, totalDuesIncome, totalOtherIncome, categoryExpenses) {
      if (showExpenseBreakdown) {
        val entries = categoryExpenses.entries.filter { it.value > 0L }.sortedByDescending { it.value }
        entries.mapIndexed { idx, entry ->
          DonutSlice(
            label = entry.key,
            amount = entry.value,
            color = palette[idx % palette.size],
          )
        }
      } else {
        buildList {
          if (totalDuesIncome > 0L) add(DonutSlice("Iuran Wajib", totalDuesIncome, ChartEmerald))
          if (totalOtherIncome > 0L) add(DonutSlice("Pemasukan Lain", totalOtherIncome, ChartGold))
          val totalExp = categoryExpenses.values.sum()
          if (totalExp > 0L) add(DonutSlice("Total Pengeluaran", totalExp, ChartCoral))
        }
      }
    }

  val totalAmount = remember(slices) { slices.sumOf { it.amount } }
  var selectedSliceIndex by remember(showExpenseBreakdown, slices) { mutableIntStateOf(-1) }

  val animSweep by
    animateFloatAsState(
      targetValue = 1f,
      animationSpec = spring(stiffness = Spring.StiffnessLow),
      label = "donutSweep",
    )

  val emptyTrackColor = MaterialTheme.colorScheme.surfaceVariant

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(20.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        .testTag("donut_chart_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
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
            color = ChartIndigo.copy(alpha = 0.14f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.size(28.dp),
          ) {
            Icon(
              imageVector = Icons.Default.DonutLarge,
              contentDescription = null,
              tint = ChartIndigo,
              modifier = Modifier.padding(5.dp),
            )
          }
          Text(
            text = "Komposisi Kantong",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Row(
          modifier =
            Modifier
              .clip(RoundedCornerShape(50))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .padding(3.dp),
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          ChartTogglePill(
            text = "Keluar",
            selected = showExpenseBreakdown,
            onClick = { showExpenseBreakdown = true },
          )
          ChartTogglePill(
            text = "Dana",
            selected = !showExpenseBreakdown,
            onClick = { showExpenseBreakdown = false },
          )
        }
      }

      if (slices.isEmpty() || totalAmount <= 0L) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Canvas(modifier = Modifier.size(110.dp)) {
              drawArc(
                color = emptyTrackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 20.dp.toPx()),
              )
            }
            Text(
              text =
                if (showExpenseBreakdown) "Belum ada data pengeluaran pada tahun ini."
                else "Belum ada transaksi pemasukan atau pengeluaran.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Box(
            modifier = Modifier.size(152.dp),
            contentAlignment = Alignment.Center,
          ) {
            Canvas(
              modifier =
                Modifier
                  .size(152.dp)
                  .pointerInput(slices) {
                    detectTapGestures { offset ->
                      val cx = size.width / 2f
                      val cy = size.height / 2f
                      val dx = offset.x - cx
                      val dy = offset.y - cy
                      val dist = hypot(dx, dy)
                      if (dist < size.width * 0.22f || dist > size.width * 0.52f) {
                        selectedSliceIndex = -1
                        return@detectTapGestures
                      }
                      var angle = (atan2(dy, dx) * 180f / PI.toFloat()) + 90f
                      if (angle < 0f) angle += 360f
                      var acc = 0f
                      slices.forEachIndexed { idx, slice ->
                        val sweep = (slice.amount.toFloat() / totalAmount.toFloat()) * 360f
                        if (angle >= acc && angle <= acc + sweep) {
                          selectedSliceIndex = if (selectedSliceIndex == idx) -1 else idx
                          return@detectTapGestures
                        }
                        acc += sweep
                      }
                    }
                  }
            ) {
              val strokeBase = 24.dp.toPx()
              val inset = strokeBase / 2f + 4.dp.toPx()
              val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
              var startAngle = -90f

              slices.forEachIndexed { idx, slice ->
                val rawSweep = (slice.amount.toFloat() / totalAmount.toFloat()) * 360f
                val gap = if (slices.size > 1) 3f else 0f
                val sweep = ((rawSweep - gap) * animSweep).coerceAtLeast(1f)
                val isSelected = idx == selectedSliceIndex
                drawArc(
                  color = slice.color,
                  startAngle = startAngle + gap / 2f,
                  sweepAngle = sweep,
                  useCenter = false,
                  topLeft = Offset(inset, inset),
                  size = arcSize,
                  style =
                    Stroke(
                      width = if (isSelected) strokeBase + 5.dp.toPx() else strokeBase,
                      cap = StrokeCap.Butt,
                    ),
                )
                startAngle += rawSweep
              }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              val activeSlice = slices.getOrNull(selectedSliceIndex)
              Text(
                text = activeSlice?.label ?: if (showExpenseBreakdown) "Total Keluar" else "Total Arus",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp),
              )
              Text(
                text = CurrencyFormat.formatCompactRupiah(activeSlice?.amount ?: totalAmount),
                style = BankingNumberStyle.copy(fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            slices.forEachIndexed { idx, slice ->
              val pct = ((slice.amount * 100.0) / totalAmount.toDouble()).toInt()
              val isSelected = idx == selectedSliceIndex
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                      if (isSelected) slice.color.copy(alpha = 0.14f) else Color.Transparent
                    )
                    .clickable { selectedSliceIndex = if (isSelected) -1 else idx }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(7.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Box(
                    modifier = Modifier.size(10.dp).clip(CircleShape).background(slice.color)
                  )
                  Text(
                    text = slice.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = "$pct%",
                  style = BankingNumberStyle.copy(fontSize = 12.sp),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ChartTogglePill(
  text: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
    shape = RoundedCornerShape(50),
    modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color =
        if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    )
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
fun CombinedAnalyticsCard(
  monthlyIncome: Map<String, Long>,
  monthlyExpense: Map<String, Long>,
  selectedMonth: Int,
  totalDuesIncome: Long,
  totalOtherIncome: Long,
  categoryExpenses: Map<String, Long>,
  onMonthTapped: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  var activeChartTab by remember { mutableIntStateOf(0) } // 0 = Arus Kas, 1 = Komposisi

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Analisis Keuangan",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Row(
        modifier =
          Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        ChartTogglePill(
          text = "Arus Kas",
          selected = activeChartTab == 0,
          onClick = { activeChartTab = 0 },
        )
        ChartTogglePill(
          text = "Komposisi",
          selected = activeChartTab == 1,
          onClick = { activeChartTab = 1 },
        )
      }
    }

    if (activeChartTab == 0) {
      MonthlyCashflowBarChart(
        monthlyIncome = monthlyIncome,
        monthlyExpense = monthlyExpense,
        selectedMonth = selectedMonth,
        onMonthTapped = onMonthTapped,
      )
    } else {
      TreasuryDonutChartCard(
        totalDuesIncome = totalDuesIncome,
        totalOtherIncome = totalOtherIncome,
        categoryExpenses = categoryExpenses,
      )
    }
  }
}
