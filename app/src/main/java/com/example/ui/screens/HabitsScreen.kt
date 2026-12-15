package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BankAccountEntity
import com.example.data.model.SundayReviewEntity
import com.example.data.model.WishlistItemEntity
import com.example.data.model.WishlistStatus
import com.example.data.model.WorthItStatus
import com.example.domain.BudgetMathEngine
import com.example.ui.LeakUiState
import com.example.ui.components.LedgerCard
import com.example.ui.components.TagPill
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors
import kotlin.math.max

@Composable
fun HabitsScreen(
  state: LeakUiState,
  onRefreshSundayReview: () -> Unit,
  onApplySundayReviewAction: (SundayReviewEntity) -> Unit,
  onBuyWishlistItem: (WishlistItemEntity, Long, Boolean) -> Unit,
  onSkipWishlistItem: (WishlistItemEntity) -> Unit,
  onAnswerWorthIt: (Long, WorthItStatus) -> Unit,
) {
  val leakColors = LocalLeakColors.current
  val categoryMap = state.categories.associateBy { it.id }
  val incomePaise = state.currentMonthConfig?.incomePaise ?: 0L
  val workHours = state.currentMonthConfig?.workHoursPerMonth ?: 160
  var pendingBuyItem by remember { mutableStateOf<WishlistItemEntity?>(null) }

  LaunchedEffect(Unit) {
    if (state.latestSundayReview == null) {
      onRefreshSundayReview()
    }
  }

  val skippedSaved =
    state.wishlistItems.filter { it.status == WishlistStatus.SKIPPED }.sumOf { it.amountPaise }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Column {
          Text(
            text = "BEHAVIORAL TOOLS",
            style = MaterialTheme.typography.labelSmall,
            color = leakColors.mint,
          )
          Text("Habits & Reviews", style = MaterialTheme.typography.headlineMedium)
        }
      }

      // 2-Minute Sunday Review
      item {
        LedgerCard(borderColor = leakColors.mint.copy(alpha = 0.4f)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                "2-MINUTE SUNDAY REVIEW",
                style = MaterialTheme.typography.labelSmall,
                color = leakColors.mint,
              )
              Text("Weekly Reset", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(
              onClick = onRefreshSundayReview,
              modifier = Modifier.testTag("refresh_sunday_review_button"),
            ) {
              Icon(
                Icons.Filled.Refresh,
                contentDescription = "Refresh Sunday review",
                tint = leakColors.mint,
              )
            }
          }
          Spacer(Modifier.height(10.dp))
          val review = state.latestSundayReview
          if (review == null) {
            Text(
              "Generating your weekly review...",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              ReviewHighlightRow(
                icon = Icons.Filled.Warning,
                accent = leakColors.coral,
                title = "Biggest Leak",
                body = review.biggestLeakTitle,
              )
              ReviewHighlightRow(
                icon = Icons.Filled.AutoAwesome,
                accent = leakColors.mint,
                title = "One Win",
                body = review.winSummary,
              )
              ReviewHighlightRow(
                icon = Icons.Filled.CheckCircle,
                accent = leakColors.amber,
                title = "Next Month Action",
                body = review.recommendedActionText,
              )
              if (!review.applied && review.suggestedDeltaPaise != 0L) {
                Button(
                  onClick = { onApplySundayReviewAction(review) },
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = leakColors.mint,
                      contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                  modifier =
                    Modifier.fillMaxWidth().height(48.dp).testTag("apply_sunday_action_button"),
                ) {
                  Text("Apply to Next Month's Budget", fontWeight = FontWeight.Bold)
                }
              } else if (review.applied) {
                Text(
                  "Action applied to next month's envelopes",
                  style = MaterialTheme.typography.labelLarge,
                  color = leakColors.mint,
                )
              }
            }
          }
        }
      }

      // Cooling-off Wishlist
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = leakColors.amber)
            Spacer(Modifier.width(8.dp))
            Text("Cooling-Off Wishlist", style = MaterialTheme.typography.titleLarge)
          }
          if (skippedSaved > 0L) {
            Text(
              "Saved ${BudgetMathEngine.formatRupees(skippedSaved)}",
              style = MaterialTheme.typography.labelSmall,
              color = leakColors.mint,
            )
          }
        }
      }

      val activeWishlist =
        state.wishlistItems.filter {
          it.status == WishlistStatus.COOLING || it.status == WishlistStatus.READY
        }
      if (activeWishlist.isEmpty()) {
        item {
          LedgerCard {
            Text(
              "Impulse buys over ${BudgetMathEngine.formatRupees(state.settings.impulseThresholdPaise)} pause here for 24–72 hours before hitting your wallet.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        items(activeWishlist, key = { it.id }) { item ->
          val cat = categoryMap[item.categoryId]
          val now = System.currentTimeMillis()
          val remainingHrs =
            max(0L, (item.unlockAtMillis - now + 3_599_999L) / 3_600_000L)
          val isReady = item.status == WishlistStatus.READY || item.unlockAtMillis <= now
          val hrsWork =
            BudgetMathEngine.computeHoursOfWork(item.amountPaise, incomePaise, workHours)

          LedgerCard(
            borderColor = if (isReady) leakColors.mint else leakColors.amber.copy(alpha = 0.45f)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(item.title, style = MaterialTheme.typography.titleMedium)
                  Spacer(Modifier.width(8.dp))
                  TagPill(item.intendedTag)
                }
                Text(
                  text =
                    buildString {
                      append(cat?.name ?: "Category")
                      if (hrsWork > 0.0) {
                        append(" · ")
                        append(BudgetMathEngine.formatHoursOfWork(hrsWork))
                      }
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                BudgetMathEngine.formatRupees(item.amountPaise),
                style = LedgerMonoAmountStyle,
                color = leakColors.amber,
              )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { onSkipWishlistItem(item) },
                modifier = Modifier.weight(1f).testTag("wishlist_skip_${item.id}"),
              ) {
                Text("Skip & Save", color = leakColors.mint)
              }
              Button(
                onClick = {
                  if (state.bankAccounts.size > 1) {
                    pendingBuyItem = item
                  } else {
                    val primaryId = state.bankAccounts.firstOrNull()?.id ?: 1L
                    onBuyWishlistItem(item, primaryId, false)
                  }
                },
                enabled = isReady,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = leakColors.amber,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                  ),
                modifier = Modifier.weight(1f).testTag("wishlist_buy_${item.id}"),
              ) {
                Text(if (isReady) "Buy Now" else "Wait ${remainingHrs}h")
              }
            }
          }
        }
      }

      // 3-Day "Worth It?" Check-Ins
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Psychology, contentDescription = null, tint = leakColors.violet)
          Spacer(Modifier.width(8.dp))
          Text("3-Day \"Worth It?\" Check-Ins", style = MaterialTheme.typography.titleLarge)
        }
      }

      if (state.dueWorthItItems.isEmpty()) {
        item {
          LedgerCard {
            Text(
              "Three days after any Want or Waste purchase, Leak checks back in so you learn which buys actually brought joy.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        items(state.dueWorthItItems, key = { it.id }) { tx ->
          LedgerCard(borderColor = leakColors.violet.copy(alpha = 0.4f)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(tx.merchantName, style = MaterialTheme.typography.titleMedium)
              Text(BudgetMathEngine.formatRupees(tx.amountPaise), style = LedgerMonoAmountStyle)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              WorthItButton("Worth It", leakColors.mint, Modifier.weight(1f)) {
                onAnswerWorthIt(tx.id, WorthItStatus.YES)
              }
              WorthItButton("Mixed", leakColors.amber, Modifier.weight(1f)) {
                onAnswerWorthIt(tx.id, WorthItStatus.MIXED)
              }
              WorthItButton("Regret", leakColors.coral, Modifier.weight(1f)) {
                onAnswerWorthIt(tx.id, WorthItStatus.NO)
              }
            }
          }
        }
      }
    }
  }

  pendingBuyItem?.let { item ->
    WishlistBuyBankDialog(
      item = item,
      bankAccounts = state.bankAccounts,
      onDismiss = { pendingBuyItem = null },
      onConfirm = { accountId, paidForPrimary ->
        onBuyWishlistItem(item, accountId, paidForPrimary)
        pendingBuyItem = null
      },
    )
  }
}

@Composable
private fun WishlistBuyBankDialog(
  item: WishlistItemEntity,
  bankAccounts: List<BankAccountEntity>,
  onDismiss: () -> Unit,
  onConfirm: (Long, Boolean) -> Unit,
) {
  val leakColors = LocalLeakColors.current
  var selectedAccountId by remember {
    mutableStateOf(bankAccounts.firstOrNull { it.isPrimary }?.id ?: bankAccounts.first().id)
  }
  var paidForPrimary by remember { mutableStateOf(true) }
  val selectedAccount = bankAccounts.firstOrNull { it.id == selectedAccountId }
  val isNonPrimary = selectedAccount != null && !selectedAccount.isPrimary

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Choose Bank Account") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          "Log ${item.title} (${BudgetMathEngine.formatRupees(item.amountPaise)}) from:",
          style = MaterialTheme.typography.bodyMedium,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(bankAccounts, key = { it.id }) { acc ->
            val selected = acc.id == selectedAccountId
            Surface(
              onClick = { selectedAccountId = acc.id },
              shape = RoundedCornerShape(10.dp),
              color = if (selected) leakColors.mintContainer else leakColors.surfaceRaised,
              border = BorderStroke(1.dp, if (selected) leakColors.mint else leakColors.border),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  Icons.Filled.AccountBalance,
                  contentDescription = acc.name,
                  tint = if (selected) leakColors.mint else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  acc.name,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) leakColors.mint else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
        if (isNonPrimary) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = paidForPrimary, onCheckedChange = { paidForPrimary = it })
            Text(
              "Paid on behalf of Primary account",
              style = MaterialTheme.typography.bodyMedium,
              color = leakColors.amber,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(selectedAccountId, isNonPrimary && paidForPrimary) }) {
        Text("Log Purchase")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun ReviewHighlightRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accent: androidx.compose.ui.graphics.Color,
  title: String,
  body: String,
) {
  val leakColors = LocalLeakColors.current
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = leakColors.surfaceRaised,
    border = BorderStroke(1.dp, leakColors.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
      Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
      Spacer(Modifier.width(10.dp))
      Column {
        Text(title, style = MaterialTheme.typography.labelLarge, color = accent)
        Spacer(Modifier.height(2.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
      }
    }
  }
}

@Composable
private fun WorthItButton(
  label: String,
  accent: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = accent.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
    modifier = modifier,
  ) {
    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
      Text(label, style = MaterialTheme.typography.labelLarge, color = accent)
    }
  }
}
