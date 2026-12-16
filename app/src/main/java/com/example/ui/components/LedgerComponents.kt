package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.SpendTag
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionSource
import com.example.domain.BudgetMathEngine
import com.example.domain.LedgerDateUtils
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors
import kotlin.math.roundToLong

fun iconForKey(key: String): ImageVector =
  when (key) {
    "home" -> Icons.Filled.Home
    "shopping_basket" -> Icons.Filled.ShoppingBasket
    "restaurant" -> Icons.Filled.Restaurant
    "directions_car" -> Icons.Filled.DirectionsCar
    "shopping_bag" -> Icons.Filled.ShoppingBag
    "favorite" -> Icons.Filled.Favorite
    "savings" -> Icons.Filled.Savings
    "flight" -> Icons.Filled.Flight
    "pets" -> Icons.Filled.Pets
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
  val leakColors = LocalLeakColors.current
  val cardModifier =
    if (onClick != null) modifier.clickable(onClick = onClick) else modifier
  Surface(
    modifier = cardModifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = containerColor,
    shadowElevation = if (leakColors.isDark) 0.dp else 1.5.dp,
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
fun WrapRow(
  modifier: Modifier = Modifier,
  horizontalGap: Dp = 8.dp,
  verticalGap: Dp = 8.dp,
  content: @Composable () -> Unit,
) {
  Layout(content = content, modifier = modifier) { measurables, constraints ->
    val hGapPx = horizontalGap.roundToPx()
    val vGapPx = verticalGap.roundToPx()
    val maxWidth = constraints.maxWidth
    val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)

    val rows = mutableListOf<List<Placeable>>()
    val rowHeights = mutableListOf<Int>()
    var currentRow = mutableListOf<Placeable>()
    var currentRowWidth = 0
    var currentRowHeight = 0

    for (measurable in measurables) {
      val placeable = measurable.measure(childConstraints)
      val nextWidth =
        if (currentRow.isEmpty()) placeable.width else currentRowWidth + hGapPx + placeable.width
      if (currentRow.isNotEmpty() && maxWidth != Constraints.Infinity && nextWidth > maxWidth) {
        rows.add(currentRow)
        rowHeights.add(currentRowHeight)
        currentRow = mutableListOf(placeable)
        currentRowWidth = placeable.width
        currentRowHeight = placeable.height
      } else {
        currentRow.add(placeable)
        currentRowWidth = nextWidth
        currentRowHeight = maxOf(currentRowHeight, placeable.height)
      }
    }
    if (currentRow.isNotEmpty()) {
      rows.add(currentRow)
      rowHeights.add(currentRowHeight)
    }

    val totalHeight =
      if (rowHeights.isEmpty()) 0 else rowHeights.sum() + vGapPx * (rowHeights.size - 1)
    val layoutWidth =
      if (constraints.hasBoundedWidth) maxWidth
      else
        rows.maxOfOrNull { row ->
          row.sumOf { it.width } + hGapPx * (row.size - 1).coerceAtLeast(0)
        } ?: 0

    layout(
      width = layoutWidth.coerceIn(constraints.minWidth, constraints.maxWidth),
      height = totalHeight.coerceIn(constraints.minHeight, constraints.maxHeight),
    ) {
      var y = 0
      rows.forEachIndexed { rowIndex, row ->
        var x = 0
        val rHeight = rowHeights[rowIndex]
        row.forEach { placeable ->
          placeable.placeRelative(x, y + (rHeight - placeable.height) / 2)
          x += placeable.width + hGapPx
        }
        y += rHeight + vGapPx
      }
    }
  }
}

@Composable
fun AddCategoryDialog(
  onDismiss: () -> Unit,
  onConfirm: (name: String, iconKey: String, colorHex: Long, isSavings: Boolean) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var isSavings by remember { mutableStateOf(false) }
  var selectedIcon by remember { mutableStateOf("wallet") }
  var selectedColor by remember { mutableLongStateOf(0xFF059669L) }

  val iconOptions = listOf("wallet", "restaurant", "shopping_basket", "home", "directions_car", "shopping_bag", "favorite", "flight", "pets", "savings")
  val colorOptions = listOf(0xFF059669L, 0xFF0284C7L, 0xFFD97706L, 0xFFE11D48L, 0xFF7C3AEDL, 0xFF0D9488L, 0xFFEC4899L)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("New Category") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Category name (e.g., Snacks, Debt, Travel)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("Icon", style = MaterialTheme.typography.labelLarge)
        WrapRow(
          horizontalGap = 8.dp,
          verticalGap = 8.dp,
        ) {
          iconOptions.forEach { key ->
            val selected = selectedIcon == key
            Box(
              modifier =
                Modifier.size(38.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(
                    if (selected) Color(selectedColor).copy(alpha = 0.2f)
                    else MaterialTheme.colorScheme.surfaceVariant
                  )
                  .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) Color(selectedColor) else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(10.dp),
                  )
                  .clickable { selectedIcon = key },
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = iconForKey(key),
                contentDescription = key,
                tint = if (selected) Color(selectedColor) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
        Text("Color", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          colorOptions.forEach { hex ->
            val selected = selectedColor == hex
            Box(
              modifier =
                Modifier.size(28.dp)
                  .clip(CircleShape)
                  .background(Color(hex))
                  .border(
                    width = if (selected) 2.5.dp else 0.dp,
                    color = MaterialTheme.colorScheme.onSurface,
                    shape = CircleShape,
                  )
                  .clickable { selectedColor = hex }
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = isSavings, onCheckedChange = { isSavings = it })
          Text("Count as Savings / Emergency Fund")
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(name.trim(), selectedIcon, selectedColor, isSavings) },
        enabled = name.isNotBlank(),
      ) {
        Text("Add")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun AddBankAccountDialog(
  onDismiss: () -> Unit,
  onConfirm: (name: String, isPrimary: Boolean, openingBalancePaise: Long) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var balanceText by remember { mutableStateOf("") }
  var isPrimary by remember { mutableStateOf(false) }
  val balancePaise = ((balanceText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Bank Account") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Account name (e.g., HDFC Salary, SBI)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_bank_name_input"),
        )
        OutlinedTextField(
          value = balanceText,
          onValueChange = { v -> if (v.all { it.isDigit() || it == '.' }) balanceText = v },
          label = { Text("Current month start balance (₹)") },
          placeholder = { Text("0") },
          singleLine = true,
          textStyle = LedgerMonoAmountStyle,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("new_bank_balance_input"),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = isPrimary, onCheckedChange = { isPrimary = it })
          Text("Set as Primary Spend account")
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(name.trim(), isPrimary, balancePaise) },
        enabled = name.isNotBlank(),
        modifier = Modifier.testTag("confirm_add_bank_button"),
      ) {
        Text("Add Account")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun TransferMoneyDialog(
  bankAccounts: List<BankAccountEntity>,
  onDismiss: () -> Unit,
  onConfirm: (fromAccountId: Long, toAccountId: Long, amountPaise: Long, note: String) -> Unit,
) {
  val leakColors = LocalLeakColors.current
  var fromId by remember(bankAccounts) {
    mutableLongStateOf(bankAccounts.firstOrNull()?.id ?: 1L)
  }
  var toId by remember(bankAccounts) {
    mutableLongStateOf(bankAccounts.getOrNull(1)?.id ?: bankAccounts.firstOrNull()?.id ?: 1L)
  }
  var amountText by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }
  val amountPaise = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = leakColors.mint)
        Spacer(Modifier.width(8.dp))
        Text("Bank-to-Bank Transfer")
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("From Account", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(bankAccounts, key = { it.id }) { acc ->
            val selected = acc.id == fromId
            Surface(
              onClick = { fromId = acc.id },
              shape = RoundedCornerShape(10.dp),
              color = if (selected) leakColors.coralContainer else leakColors.surfaceRaised,
              border = BorderStroke(1.dp, if (selected) leakColors.coral else leakColors.border),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  Icons.Filled.AccountBalance,
                  contentDescription = acc.name,
                  tint = if (selected) leakColors.coral else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  acc.name,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) leakColors.coral else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        Text("To Account", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(bankAccounts, key = { it.id }) { acc ->
            val selected = acc.id == toId
            Surface(
              onClick = { toId = acc.id },
              shape = RoundedCornerShape(10.dp),
              color = if (selected) leakColors.mintContainer else leakColors.surfaceRaised,
              border = BorderStroke(1.dp, if (selected) leakColors.mint else leakColors.border),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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

        OutlinedTextField(
          value = amountText,
          onValueChange = { v -> if (v.all { it.isDigit() || it == '.' }) amountText = v },
          label = { Text("Transfer amount (₹)") },
          singleLine = true,
          textStyle = LedgerMonoAmountStyle,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("transfer_amount_input"),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note (e.g., Repaid Primary, UPI top-up)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("transfer_note_input"),
        )
        if (fromId == toId) {
          Text(
            "Select two different accounts to record a transfer.",
            style = MaterialTheme.typography.bodySmall,
            color = leakColors.coral,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(fromId, toId, amountPaise, note.trim()) },
        enabled = fromId != toId && amountPaise > 0L,
        modifier = Modifier.testTag("confirm_transfer_button"),
      ) {
        Text("Record Transfer")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun MonthSwitcherBar(
  yearMonth: String,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val leakColors = LocalLeakColors.current
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, leakColors.border),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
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
}

@Composable
fun TransactionRow(
  transaction: TransactionEntity,
  category: CategoryEntity?,
  account: BankAccountEntity? = null,
  incomePaise: Long,
  workHoursPerMonth: Int,
  onEdit: (() -> Unit)? = null,
  onDelete: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val leakColors = LocalLeakColors.current
  val catColor = Color(category?.colorHex ?: 0xFF059669L)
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
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = if (leakColors.isDark) 0.dp else 1.dp,
    border = BorderStroke(1.dp, leakColors.border),
    onClick = { onEdit?.invoke() },
    enabled = onEdit != null,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(40.dp).clip(CircleShape).background(catColor.copy(alpha = 0.14f)),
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
        val bankLabel =
          if (account != null) {
            if (transaction.paidForPrimary && !account.isPrimary) " · ${account.name} (for Primary)"
            else " · ${account.name}"
          } else ""
        Text(
          text =
            buildString {
              append(category?.name ?: "Category")
              append(bankLabel)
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
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (onEdit != null) {
            IconButton(
              onClick = onEdit,
              modifier = Modifier.size(32.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Edit transaction",
                tint = leakColors.mint,
                modifier = Modifier.size(16.dp),
              )
            }
          }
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
}
