package com.example.ui.charts

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.BudgetMathEngine
import com.example.domain.BurnDownSeries
import com.example.domain.CategoryBudgetSummary
import com.example.domain.LedgerDateUtils
import com.example.domain.MonthTrendPoint
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.marker.rememberDefaultCartesianMarker
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarker
import com.patrykandpatrick.vico.core.cartesian.marker.CartesianMarkerVisibilityListener
import com.patrykandpatrick.vico.core.cartesian.marker.ColumnCartesianLayerMarkerTarget
import com.patrykandpatrick.vico.core.cartesian.marker.LineCartesianLayerMarkerTarget
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

data class DonutSlice(
  val id: String,
  val label: String,
  val amountPaise: Long,
  val color: Color,
)

data class ChartLegendItem(
  val label: String,
  val color: Color,
  val isLine: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChartLegendRow(
  items: List<ChartLegendItem>,
  modifier: Modifier = Modifier,
) {
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    items.forEach { item ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (item.isLine) {
          Box(
            modifier =
              Modifier.width(14.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(item.color)
          )
        } else {
          Box(
            modifier = Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(item.color)
          )
        }
        Spacer(Modifier.width(6.dp))
        Text(
          text = item.label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

private fun formatCompactRupees(value: Double): String {
  val absVal = abs(value)
  val sign = if (value < 0) "-" else ""
  return when {
    absVal >= 100_000.0 -> String.format(java.util.Locale.US, "%s₹%.1fL", sign, absVal / 100_000.0)
    absVal >= 1_000.0 -> {
      val k = absVal / 1_000.0
      if (k >= 10.0) String.format(java.util.Locale.US, "%s₹%.0fk", sign, k)
      else String.format(java.util.Locale.US, "%s₹%.1fk", sign, k)
    }
    else -> String.format(java.util.Locale.US, "%s₹%.0f", sign, absVal)
  }
}

@Composable
fun SpendDonutChart(
  slices: List<DonutSlice>,
  centerTitle: String,
  centerSubtitle: String,
  onSliceTap: (DonutSlice) -> Unit,
  modifier: Modifier = Modifier,
) {
  val leakColors = LocalLeakColors.current
  val nonZero = remember(slices) { slices.filter { it.amountPaise > 0L }.sortedByDescending { it.amountPaise } }
  val total = remember(nonZero) { nonZero.sumOf { it.amountPaise }.coerceAtLeast(1L) }

  val sliceAngles = remember(nonZero) {
    var cursor = -90f
    nonZero.map { slice ->
      val sweep = (slice.amountPaise.toFloat() / total.toFloat()) * 360f
      val start = cursor
      cursor += sweep
      Triple(slice, start, sweep)
    }
  }

  Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(modifier = Modifier.size(204.dp), contentAlignment = Alignment.Center) {
      Canvas(
        modifier =
          Modifier.size(204.dp).pointerInput(sliceAngles) {
            detectTapGestures { offset ->
              val cx = size.width / 2f
              val cy = size.height / 2f
              val dx = offset.x - cx
              val dy = offset.y - cy
              val dist = hypot(dx, dy)
              val outerRadius = size.width.coerceAtMost(size.height) / 2f
              val innerRadius = outerRadius * 0.48f
              if (dist in innerRadius..outerRadius && sliceAngles.isNotEmpty()) {
                var angle = (atan2(dy, dx) * 180f / PI.toFloat())
                if (angle < -90f) angle += 360f
                val hit =
                  sliceAngles.firstOrNull { (_, start, sweep) ->
                    angle >= start && angle <= start + sweep
                  } ?: sliceAngles.firstOrNull()
                hit?.let { onSliceTap(it.first) }
              }
            }
          }
      ) {
        val strokeWidth = size.minDimension * 0.19f
        val diameter = size.minDimension - strokeWidth
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        val arcSize = Size(diameter, diameter)

        if (sliceAngles.isEmpty()) {
          drawArc(
            color = leakColors.surfaceHighest,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth),
          )
        } else {
          sliceAngles.forEach { (slice, start, sweep) ->
            val gap = if (sliceAngles.size > 1) 2.5f else 0f
            drawArc(
              color = slice.color,
              startAngle = start + gap / 2f,
              sweepAngle = (sweep - gap).coerceAtLeast(1f),
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
            )
          }
        }
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = centerTitle,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = centerSubtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (nonZero.isEmpty()) {
      Spacer(Modifier.height(10.dp))
      Text(
        "No expenses logged yet this month.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      Spacer(Modifier.height(14.dp))
      Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        nonZero.forEach { slice ->
          val pct = ((slice.amountPaise * 100.0) / total.toDouble()).roundToInt()
          Surface(
            onClick = { onSliceTap(slice) },
            shape = RoundedCornerShape(10.dp),
            color = leakColors.surfaceRaised,
            border = BorderStroke(1.dp, leakColors.border),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(slice.color))
              Spacer(Modifier.width(10.dp))
              Text(
                text = slice.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = BudgetMathEngine.formatRupees(slice.amountPaise),
                style = LedgerMonoAmountStyle,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun SpendingHeatmapCanvas(
  yearMonth: String,
  dailySpendPaise: Map<Int, Long>,
  dailyPaceTargetPaise: Long,
  onDayTap: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val leakColors = LocalLeakColors.current
  val density = LocalDensity.current
  val totalDays = remember(yearMonth) { LedgerDateUtils.daysInMonth(yearMonth) }
  val offset = remember(yearMonth) { LedgerDateUtils.firstDayOfWeekOffset(yearMonth) }
  val totalCells = offset + totalDays
  val rows = ceil(totalCells / 7f).toInt().coerceAtLeast(1)
  val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
  val activeTextArgb = Color.White.toArgb()
  val mutedTextArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

  Column(modifier = modifier.fillMaxWidth()) {
    ChartLegendRow(
      items =
        listOf(
          ChartLegendItem("No spend", leakColors.surfaceRaised),
          ChartLegendItem("On pace", leakColors.mint),
          ChartLegendItem("Warm", leakColors.amber),
          ChartLegendItem("Spike", leakColors.coral),
        )
    )
    Spacer(Modifier.height(10.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
      dayLabels.forEach { d ->
        Text(
          text = d,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Spacer(Modifier.height(6.dp))

    val cellHeightDp = 38.dp
    val gapDp = 6.dp
    val totalHeightDp = (cellHeightDp * rows) + (gapDp * (rows - 1))

    Canvas(
      modifier =
        Modifier.fillMaxWidth()
          .height(totalHeightDp)
          .pointerInput(yearMonth, totalDays, offset) {
            detectTapGestures { tap ->
              val gapPx = with(density) { gapDp.toPx() }
              val cellW = (size.width - gapPx * 6f) / 7f
              val cellH = (size.height - gapPx * (rows - 1)) / rows
              val col = (tap.x / (cellW + gapPx)).toInt().coerceIn(0, 6)
              val row = (tap.y / (cellH + gapPx)).toInt().coerceIn(0, rows - 1)
              val cellIndex = row * 7 + col
              val day = cellIndex - offset + 1
              if (day in 1..totalDays) {
                onDayTap(day)
              }
            }
          }
    ) {
      val gapPx = with(density) { gapDp.toPx() }
      val cellW = (size.width - gapPx * 6f) / 7f
      val cellH = (size.height - gapPx * (rows - 1)) / rows
      val radius = CornerRadius(with(density) { 8.dp.toPx() })
      val paint =
        Paint().apply {
          isAntiAlias = true
          textAlign = Paint.Align.CENTER
          textSize = with(density) { 12.dp.toPx() }
          typeface = Typeface.DEFAULT_BOLD
        }

      for (day in 1..totalDays) {
        val index = offset + day - 1
        val row = index / 7
        val col = index % 7
        val left = col * (cellW + gapPx)
        val top = row * (cellH + gapPx)

        val spent = dailySpendPaise[day] ?: 0L
        val pace = dailyPaceTargetPaise.coerceAtLeast(10_000L)
        val cellColor =
          when {
            spent <= 0L -> leakColors.surfaceRaised
            spent <= pace -> leakColors.mint.copy(alpha = if (leakColors.isDark) 0.55f else 0.85f)
            spent <= (pace * 1.5f).toLong() ->
              leakColors.amber.copy(alpha = if (leakColors.isDark) 0.6f else 0.88f)
            else -> leakColors.coral.copy(alpha = if (leakColors.isDark) 0.7f else 0.90f)
          }

        drawRoundRect(
          color = cellColor,
          topLeft = Offset(left, top),
          size = Size(cellW, cellH),
          cornerRadius = radius,
        )

        paint.color = if (spent > 0L) activeTextArgb else mutedTextArgb
        drawContext.canvas.nativeCanvas.drawText(
          day.toString(),
          left + cellW / 2f,
          top + cellH / 2f + paint.textSize / 3f,
          paint,
        )
      }
    }
  }
}

@Composable
fun BudgetVsActualMobileChart(
  summaries: List<CategoryBudgetSummary>,
  onCategoryTap: (CategoryBudgetSummary) -> Unit,
  modifier: Modifier = Modifier,
) {
  val leakColors = LocalLeakColors.current
  val maxPaise =
    remember(summaries) {
      summaries.maxOfOrNull { max(it.allocatedPaise, it.spentPaise) }?.coerceAtLeast(1L) ?: 1L
    }

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    ChartLegendRow(
      items =
        listOf(
          ChartLegendItem("Planned", leakColors.sky.copy(alpha = 0.45f)),
          ChartLegendItem("Actual (on plan)", leakColors.mint),
          ChartLegendItem("Over budget", leakColors.coral),
        )
    )

    if (summaries.isEmpty()) {
      Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
        Text("No categories configured", color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    } else {
      summaries.forEach { item ->
        val plannedRatio = (item.allocatedPaise.toFloat() / maxPaise.toFloat()).coerceIn(0f, 1f)
        val actualRatio = (item.spentPaise.toFloat() / maxPaise.toFloat()).coerceIn(0f, 1f)
        val isOver = item.allocatedPaise > 0L && item.spentPaise > item.allocatedPaise
        val actualColor = if (isOver) leakColors.coral else leakColors.mint
        val pctLabel =
          if (item.allocatedPaise > 0L) {
            "${((item.spentPaise * 100.0) / item.allocatedPaise.toDouble()).roundToInt()}%"
          } else if (item.spentPaise > 0L) "Unplanned" else "0%"

        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable { onCategoryTap(item) }
              .padding(vertical = 4.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = item.category.name,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text =
                "${BudgetMathEngine.formatRupees(item.spentPaise)} / ${BudgetMathEngine.formatRupees(item.allocatedPaise)} ($pctLabel)",
              style = MaterialTheme.typography.labelSmall,
              color = if (isOver) leakColors.coral else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(Modifier.height(5.dp))
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(leakColors.surfaceRaised)
          ) {
            if (plannedRatio > 0f) {
              Box(
                modifier =
                  Modifier.fillMaxWidth(plannedRatio)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(leakColors.sky.copy(alpha = 0.28f))
              )
            }
            if (actualRatio > 0f) {
              Box(
                modifier =
                  Modifier.fillMaxWidth(actualRatio)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(actualColor)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun BudgetVsActualVicoChart(
  labels: List<String>,
  budgetRupees: List<Float>,
  actualRupees: List<Float>,
  onBarTap: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val leakColors = LocalLeakColors.current
  val modelProducer = remember { CartesianChartModelProducer() }

  LaunchedEffect(labels, budgetRupees, actualRupees) {
    if (labels.isNotEmpty()) {
      modelProducer.runTransaction {
        columnSeries {
          series(budgetRupees.map { it.toDouble() })
          series(actualRupees.map { it.toDouble() })
        }
      }
    }
  }

  val axisText = rememberTextComponent(color = MaterialTheme.colorScheme.onSurfaceVariant)
  val budgetColumn = rememberLineComponent(fill = fill(leakColors.sky), thickness = 14.dp)
  val actualColumn = rememberLineComponent(fill = fill(leakColors.mint), thickness = 14.dp)
  val marker = rememberDefaultCartesianMarker(label = rememberTextComponent(color = MaterialTheme.colorScheme.onSurface))

  val markerListener =
    remember(labels, onBarTap) {
      object : CartesianMarkerVisibilityListener {
        override fun onShown(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
          val target = targets.firstOrNull() as? ColumnCartesianLayerMarkerTarget ?: return
          val idx = target.x.toInt()
          if (idx in labels.indices) onBarTap(idx)
        }
      }
    }

  val startFormatter = remember {
    CartesianValueFormatter { _, y, _ -> formatCompactRupees(y) }
  }
  val bottomFormatter =
    remember(labels) {
      CartesianValueFormatter { _, x, _ ->
        labels.getOrNull(x.toInt())?.take(10)?.takeIf { it.isNotBlank() } ?: " "
      }
    }

  Column(modifier = modifier.fillMaxWidth()) {
    ChartLegendRow(
      items =
        listOf(
          ChartLegendItem("Planned", leakColors.sky),
          ChartLegendItem("Actual", leakColors.mint),
        )
    )
    Spacer(Modifier.height(8.dp))
    if (labels.isEmpty()) {
      Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
        Text("No data yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    } else {
      CartesianChartHost(
        chart =
          rememberCartesianChart(
            rememberColumnCartesianLayer(
              columnProvider =
                ColumnCartesianLayer.ColumnProvider.series(budgetColumn, actualColumn)
            ),
            startAxis = VerticalAxis.rememberStart(label = axisText, valueFormatter = startFormatter),
            bottomAxis =
              HorizontalAxis.rememberBottom(
                label = axisText,
                valueFormatter = bottomFormatter,
              ),
            marker = marker,
            markerVisibilityListener = markerListener,
          ),
        modelProducer = modelProducer,
        modifier = Modifier.fillMaxWidth().height(200.dp),
      )
    }
  }
}

@Composable
fun BurnDownPaceVicoChart(
  burnDown: BurnDownSeries,
  onDayPointTap: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val leakColors = LocalLeakColors.current
  val modelProducer = remember { CartesianChartModelProducer() }

  LaunchedEffect(burnDown) {
    if (burnDown.days.isNotEmpty()) {
      modelProducer.runTransaction {
        lineSeries {
          series(
            x = burnDown.days.map { it.toDouble() },
            y = burnDown.idealRemainingRupees.map { it.toDouble() },
          )
          if (burnDown.actualRemainingRupees.isNotEmpty()) {
            series(
              x = burnDown.days.take(burnDown.actualRemainingRupees.size).map { it.toDouble() },
              y = burnDown.actualRemainingRupees.map { it.toDouble() },
            )
          }
        }
      }
    }
  }

  val axisText = rememberTextComponent(color = MaterialTheme.colorScheme.onSurfaceVariant)
  val marker = rememberDefaultCartesianMarker(label = rememberTextComponent(color = MaterialTheme.colorScheme.onSurface))
  val markerListener =
    remember(burnDown, onDayPointTap) {
      object : CartesianMarkerVisibilityListener {
        override fun onShown(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
          val target = targets.firstOrNull() as? LineCartesianLayerMarkerTarget ?: return
          onDayPointTap(target.x.toInt())
        }
      }
    }
  val startFormatter = remember {
    CartesianValueFormatter { _, y, _ -> formatCompactRupees(y) }
  }
  val dayFormatter = remember {
    CartesianValueFormatter { _, x, _ -> "D${x.toInt().coerceAtLeast(1)}" }
  }
  val dayPlacer = remember {
    HorizontalAxis.ItemPlacer.aligned(spacing = { 5 })
  }

  Column(modifier = modifier.fillMaxWidth()) {
    ChartLegendRow(
      items =
        listOf(
          ChartLegendItem("Ideal pace", leakColors.sky, isLine = true),
          ChartLegendItem("Actual remaining", leakColors.mint, isLine = true),
        )
    )
    Spacer(Modifier.height(8.dp))
    if (burnDown.days.isEmpty()) {
      Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
        Text("No pace data", color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    } else {
      CartesianChartHost(
        chart =
          rememberCartesianChart(
            rememberLineCartesianLayer(
              lineProvider =
                LineCartesianLayer.LineProvider.series(
                  LineCartesianLayer.rememberLine(
                    fill = LineCartesianLayer.LineFill.single(fill(leakColors.sky))
                  ),
                  LineCartesianLayer.rememberLine(
                    fill = LineCartesianLayer.LineFill.single(fill(leakColors.mint))
                  ),
                )
            ),
            startAxis = VerticalAxis.rememberStart(label = axisText, valueFormatter = startFormatter),
            bottomAxis =
              HorizontalAxis.rememberBottom(
                label = axisText,
                valueFormatter = dayFormatter,
                itemPlacer = dayPlacer,
              ),
            marker = marker,
            markerVisibilityListener = markerListener,
          ),
        modelProducer = modelProducer,
        modifier = Modifier.fillMaxWidth().height(200.dp),
      )
    }
  }
}

@Composable
fun SixMonthTrendVicoChart(
  points: List<MonthTrendPoint>,
  onMonthTap: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val leakColors = LocalLeakColors.current
  val modelProducer = remember { CartesianChartModelProducer() }

  LaunchedEffect(points) {
    if (points.isNotEmpty()) {
      modelProducer.runTransaction {
        columnSeries {
          series(points.map { it.budgetRupees.toDouble() })
          series(points.map { it.actualRupees.toDouble() })
        }
      }
    }
  }

  val axisText = rememberTextComponent(color = MaterialTheme.colorScheme.onSurfaceVariant)
  val budgetBar = rememberLineComponent(fill = fill(leakColors.sky), thickness = 11.dp)
  val actualBar = rememberLineComponent(fill = fill(leakColors.coral), thickness = 11.dp)
  val marker = rememberDefaultCartesianMarker(label = rememberTextComponent(color = MaterialTheme.colorScheme.onSurface))
  val markerListener =
    remember(points, onMonthTap) {
      object : CartesianMarkerVisibilityListener {
        override fun onShown(marker: CartesianMarker, targets: List<CartesianMarker.Target>) {
          val target = targets.firstOrNull() as? ColumnCartesianLayerMarkerTarget ?: return
          val idx = target.x.toInt()
          if (idx in points.indices) onMonthTap(idx)
        }
      }
    }
  val startFormatter = remember {
    CartesianValueFormatter { _, y, _ -> formatCompactRupees(y) }
  }
  val bottomFormatter =
    remember(points) {
      CartesianValueFormatter { _, x, _ ->
        points.getOrNull(x.toInt())?.label?.takeIf { it.isNotBlank() } ?: " "
      }
    }

  Column(modifier = modifier.fillMaxWidth()) {
    ChartLegendRow(
      items =
        listOf(
          ChartLegendItem("Planned", leakColors.sky),
          ChartLegendItem("Actual spend", leakColors.coral),
        )
    )
    Spacer(Modifier.height(8.dp))
    if (points.isEmpty()) {
      Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
        Text("No trend data yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    } else {
      CartesianChartHost(
        chart =
          rememberCartesianChart(
            rememberColumnCartesianLayer(
              columnProvider = ColumnCartesianLayer.ColumnProvider.series(budgetBar, actualBar)
            ),
            startAxis = VerticalAxis.rememberStart(label = axisText, valueFormatter = startFormatter),
            bottomAxis =
              HorizontalAxis.rememberBottom(label = axisText, valueFormatter = bottomFormatter),
            marker = marker,
            markerVisibilityListener = markerListener,
          ),
        modelProducer = modelProducer,
        modifier = Modifier.fillMaxWidth().height(205.dp),
      )
    }
  }
}
