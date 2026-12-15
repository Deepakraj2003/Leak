package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.LeakAppGraph
import com.example.MainActivity
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.worker.LeakNotificationHelper
import kotlinx.coroutines.flow.first

class SafeToSpendGlanceWidget : GlanceAppWidget() {

  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val graph = LeakAppGraph.get(context)
    val dao = graph.database.leakDao()
    val ym = LedgerDateUtils.currentYearMonth()
    val prevYm = LedgerDateUtils.previousYearMonth(ym)

    val config = dao.observeMonthlyConfig(ym).first()
    val categories = dao.observeCategories().first()
    val allocs = dao.observeAllocations(ym).first()
    val txns = dao.getTransactionsForMonth(ym)
    val prevConfig = dao.observeMonthlyConfig(prevYm).first()
    val prevTxns = dao.getTransactionsForMonth(prevYm)

    val metrics =
      BudgetMathEngine.computeMonthMetrics(
        yearMonth = ym,
        config = config,
        categories = categories,
        allocations = allocs,
        monthTransactions = txns,
        prevMonthConfig = prevConfig,
        prevMonthTransactions = prevTxns,
      )

    val openDashboardIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(LeakNotificationHelper.EXTRA_NAV_TARGET, LeakNotificationHelper.TARGET_TODAY)
      }
    val openQuickLogIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(
          LeakNotificationHelper.EXTRA_NAV_TARGET,
          LeakNotificationHelper.TARGET_QUICK_LOG,
        )
      }

    val safeFormatted =
      if (config == null) "Set budget" else BudgetMathEngine.formatRupees(metrics.safeToSpendTodayPaise)
    val subtitle =
      if (config == null) {
        "Tap to start ${LedgerDateUtils.formatMonthLabel(ym)}"
      } else {
        "${metrics.daysLeft}d left · Today ${BudgetMathEngine.formatRupees(metrics.todaySpentPaise)}"
      }

    provideContent {
      val bgObsidian = ColorProvider(Color(0xFF0B0F14))
      val surfaceSlate = ColorProvider(Color(0xFF131920))
      val mint = ColorProvider(Color(0xFF34D399))
      val snow = ColorProvider(Color(0xFFF1F5F9))
      val slateText = ColorProvider(Color(0xFF94A3B8))
      val obsidianText = ColorProvider(Color(0xFF06281E))

      Column(
        modifier =
          GlanceModifier.fillMaxSize()
            .background(bgObsidian)
            .cornerRadius(20.dp)
            .padding(14.dp)
            .clickable(actionStartActivity(openDashboardIntent)),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = GlanceModifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
              text = "SAFE TO SPEND TODAY",
              style = TextStyle(color = slateText, fontSize = 10.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
              text = safeFormatted,
              style = TextStyle(color = mint, fontSize = 24.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
              text = subtitle,
              style = TextStyle(color = snow, fontSize = 11.sp),
            )
          }
          Box(
            modifier =
              GlanceModifier.background(mint)
                .cornerRadius(12.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clickable(actionStartActivity(openQuickLogIntent)),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "+ Log",
              style =
                TextStyle(
                  color = obsidianText,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                ),
            )
          }
        }
        Spacer(modifier = GlanceModifier.height(8.dp))
        Row(
          modifier =
            GlanceModifier.fillMaxWidth()
              .background(surfaceSlate)
              .cornerRadius(8.dp)
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(
            text =
              "Want+Waste: ${String.format("%.0f%%", metrics.wantPlusWasteSharePercent)} · Savings: ${String.format("%.0f%%", metrics.savingsRatePercent)}",
            style = TextStyle(color = slateText, fontSize = 11.sp),
          )
        }
      }
    }
  }

  companion object {
    suspend fun refreshAll(context: Context) {
      runCatching {
        val manager = GlanceAppWidgetManager(context)
        val ids = manager.getGlanceIds(SafeToSpendGlanceWidget::class.java)
        ids.forEach { SafeToSpendGlanceWidget().update(context, it) }
      }
    }
  }
}

class SafeToSpendGlanceReceiver : GlanceAppWidgetReceiver() {
  override val glanceAppWidget: GlanceAppWidget = SafeToSpendGlanceWidget()
}
