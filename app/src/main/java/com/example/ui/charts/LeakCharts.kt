package com.example.ui.charts

import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.ui.unit.dp
import com.example.domain.BudgetMathEngine
import com.example.domain.BurnDownSeries
import com.example.domain.LedgerDateUtils
import com.example.domain.MonthTrendPoint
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
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.hypot

data class DonutSlice(
  val id: String,
  val label: String,
  val amountPaise: Long,
  val color: Color,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpendDonutChart(
  slices: List<DonutSlice>,
  centerTitle: String,
  centerSubtitle: String,
  onSliceTap: (DonutSlice) -> Unit,
  modifier: Modifier = Modifier,
) {
  val leakColors = LocalLeakColors.current
  val nonZero = remember(slices) { slices.filter { it.amountPaise > 0L } }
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
    Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.Center) {
      Canvas(
        modifier =
          Modifier.size(210.dp).pointerInput(sliceAngles) {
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
                // Normalize relative to -90 start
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

    if (nonZero.isNotEmpty()) {
      Spacer(Modifier.height(12.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        nonZero.forEach { slice ->
          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .background(leakColors.surfaceRaised)
                .clickable { onSliceTap(slice) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(slice.color))
            Spacer(Modifier.width(6.dp))
            Text(
              text = "${slice.label} · ${BudgetMathEngine.formatRupees(slice.amountPaise)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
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
  val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
  val textColorArgb = MaterialTheme.colorScheme.onSurface.toArgb()
  val mutedTextArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()

  Column(modifier = modifier.fillMaxWidth()) {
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
          textSize = with(density) { 11.dp.toPx() }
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
            spent <= pace -> leakColors.mint.copy(alpha = 0.45f)
            spent <= (pace * 1.5f).toLong() -> leakColors.amber.copy(alpha = 0.55f)
            else -> leakColors.coral.copy(alpha = 0.65f)
          }

        drawRoundRect(
          color = cellColor,
          topLeft = Offset(left, top),
          size = Size(cellW, cellH),
          cornerRadius = radius,
        )

        paint.color = if (spent > 0L) textColorArgb else mutedTextArgb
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
  val budgetColumn = rememberLineComponent(fill = fill(leakColors.mutedText), thickness = 10.dp)
  val actualColumn = rememberLineComponent(fill = fill(leakColors.mint), thickness = 10.dp)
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

  val bottomFormatter =
    remember(labels) {
      CartesianValueFormatter { _, x, _ -> labels.getOrNull(x.toInt())?.take(6) ?: "" }
    }

  if (labels.isEmpty()) {
    Box(modifier = modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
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
          startAxis = VerticalAxis.rememberStart(label = axisText),
          bottomAxis =
            HorizontalAxis.rememberBottom(
              label = axisText,
              valueFormatter = bottomFormatter,
            ),
          marker = marker,
          markerVisibilityListener = markerListener,
        ),
      modelProducer = modelProducer,
      modifier = modifier.fillMaxWidth().height(210.dp),
    )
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

  if (burnDown.days.isEmpty()) {
    Box(modifier = modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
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
                  fill = LineCartesianLayer.LineFill.single(fill(leakColors.mutedText))
                ),
                LineCartesianLayer.rememberLine(
                  fill = LineCartesianLayer.LineFill.single(fill(leakColors.mint))
                ),
              )
          ),
          startAxis = VerticalAxis.rememberStart(label = axisText),
          bottomAxis = HorizontalAxis.rememberBottom(label = axisText),
          marker = marker,
          markerVisibilityListener = markerListener,
        ),
      modelProducer = modelProducer,
      modifier = modifier.fillMaxWidth().height(210.dp),
    )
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
  val budgetBar = rememberLineComponent(fill = fill(leakColors.mutedText), thickness = 10.dp)
  val actualBar = rememberLineComponent(fill = fill(leakColors.coral), thickness = 10.dp)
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
  val bottomFormatter =
    remember(points) {
      CartesianValueFormatter { _, x, _ -> points.getOrNull(x.toInt())?.label ?: "" }
    }

  CartesianChartHost(
    chart =
      rememberCartesianChart(
        rememberColumnCartesianLayer(
          columnProvider = ColumnCartesianLayer.ColumnProvider.series(budgetBar, actualBar)
        ),
        startAxis = VerticalAxis.rememberStart(label = axisText),
        bottomAxis =
          HorizontalAxis.rememberBottom(label = axisText, valueFormatter = bottomFormatter),
        marker = marker,
        markerVisibilityListener = markerListener,
      ),
    modelProducer = modelProducer,
    modifier = modifier.fillMaxWidth().height(210.dp),
  )
}
