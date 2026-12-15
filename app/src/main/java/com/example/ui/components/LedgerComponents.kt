package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CategoryEntity
import com.example.data.model.SpendTag
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionSource
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors

fun iconForKey(key: String): ImageVector =
  when (key) {
    "home" -> Icons.Filled.Home
    "shopping_basket" -> Icons.Filled.ShoppingBasket
    "restaurant" -> Icons.Filled.Restaurant
    "directions_car" -> Icons.Filled.DirectionsCar
    "shopping_bag" -> Icons.Filled.ShoppingBag
    "favorite" -> Icons.Filled.Favorite
    "savings" -> Icons.Filled.Savings
    "wallet" -> Icons.Filled.Wallet
    else -> Icons.Filled.Category
  }

@Composable
fun LedgerCard(
  modifier: Modifier = Modifier,
  borderColor: Color = LocalLeakColors.current.border,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val cardModifier =
    if (onClick != null) modifier.clickable(onClick = onClick) else modifier
  Surface(
    modifier = cardModifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Column(modifier = Modifier.padding(16.dp), content = content)
  }
}

@Composable
fun TagPill(tag: SpendTag, modifier: Modifier = Modifier) {
  val leakColors = LocalLeakColors.current
  val (label, fg, bg) =
    when (tag) {
      SpendTag.NEED -> Triple("NEED", leakColors.mint, leakColors.mintContainer)
      SpendTag.WANT -> Triple("WANT", leakColors.amber, leakColors.amberContainer)
      SpendTag.WASTE -> Triple("WASTE", leakColors.coral, leakColors.coralContainer)
    }
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(6.dp))
        .background(bg)
        .padding(horizontal = 7.dp, vertical = 2.dp)
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      fontWeight = FontWeight.Bold,
    )
  }
}

@Composable
fun MonthSwitcherBar(
  yearMonth: String,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(
      onClick = onPrevious,
      modifier = Modifier.minimumInteractiveComponentSize().testTag("prev_month_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
        contentDescription = "Previous month",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Text(
      text = LedgerDateUtils.formatMonthLabel(yearMonth),
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    IconButton(
      onClick = onNext,
      modifier = Modifier.minimumInteractiveComponentSize().testTag("next_month_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = "Next month",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun TransactionRow(
  transaction: TransactionEntity,
  category: CategoryEntity?,
  incomePaise: Long,
  workHoursPerMonth: Int,
  onDelete: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val leakColors = LocalLeakColors.current
  val catColor = Color(category?.colorHex ?: 0xFF34D399L)
  val hoursText =
    if (transaction.tag != SpendTag.NEED && incomePaise > 0L && workHoursPerMonth > 0) {
      val hrs =
        BudgetMathEngine.computeHoursOfWork(
          transaction.amountPaise,
          incomePaise,
          workHoursPerMonth,
        )
      BudgetMathEngine.formatHoursOfWork(hrs)
    } else null

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = leakColors.surfaceRaised,
    border = BorderStroke(1.dp, leakColors.border),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(40.dp).clip(CircleShape).background(catColor.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = iconForKey(category?.iconKey ?: "wallet"),
          contentDescription = category?.name ?: "Category",
          tint = catColor,
          modifier = Modifier.size(20.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = transaction.merchantName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Spacer(modifier = Modifier.width(8.dp))
          TagPill(tag = transaction.tag)
        }
        Spacer(modifier = Modifier.height(3.dp))
        val sourceLabel =
          when (transaction.source) {
            TransactionSource.NOTIFICATION -> " · Alert"
            TransactionSource.RECURRING -> " · Recurring"
            TransactionSource.WISHLIST -> " · Wishlist"
            TransactionSource.MANUAL -> ""
          }
        Text(
          text =
            buildString {
              append(category?.name ?: "Category")
              append(" · ")
              append(LedgerDateUtils.formatDateTimeShort(transaction.timestampMillis))
              append(sourceLabel)
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (hoursText != null) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = hoursText,
            style = MaterialTheme.typography.labelSmall,
            color = if (transaction.tag == SpendTag.WASTE) leakColors.coral else leakColors.amber,
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = BudgetMathEngine.formatRupees(transaction.amountPaise),
          style = LedgerMonoAmountStyle,
          color =
            when (transaction.tag) {
              SpendTag.WASTE -> leakColors.coral
              SpendTag.WANT -> leakColors.amber
              SpendTag.NEED -> MaterialTheme.colorScheme.onSurface
            },
        )
        if (onDelete != null) {
          IconButton(
            onClick = onDelete,
            modifier = Modifier.size(32.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "Delete transaction",
              tint = leakColors.mutedText,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }
  }
}
