package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.SpendTag
import com.example.domain.BudgetMathEngine
import com.example.ui.LeakUiState
import com.example.ui.components.LedgerCard
import com.example.ui.components.MonthSwitcherBar
import com.example.ui.components.TagPill
import com.example.ui.components.iconForKey
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors

@Composable
fun BudgetScreen(
  state: LeakUiState,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onSaveBudget: (incomePaise: Long, workHours: Int, allocations: Map<Long, Long>) -> Unit,
  onCopyPreviousMonth: () -> Unit,
  onAddCategory: (name: String, iconKey: String, colorHex: Long, isSavings: Boolean) -> Unit,
  onOpenCategoryDetail: (Long) -> Unit,
  onSaveRecurringRule: (title: String, amountPaise: Long, catId: Long, tag: SpendTag, day: Int) -> Unit,
  onDeleteRecurringRule: (Long) -> Unit,
) {
  val leakColors = LocalLeakColors.current

  var incomeText by remember(state.selectedYearMonth, state.currentMonthConfig) {
    mutableStateOf(
      state.currentMonthConfig?.incomePaise?.let {
        if (it > 0L) (it / 100L).toString() else ""
      }.orEmpty()
    )
  }
  var workHoursText by remember(state.selectedYearMonth, state.currentMonthConfig) {
    mutableStateOf((state.currentMonthConfig?.workHoursPerMonth ?: 160).toString())
  }

  val allocInputs = remember(state.selectedYearMonth) { mutableStateMapOf<Long, String>() }
  LaunchedEffect(state.selectedYearMonth, state.allocations, state.categories) {
    val map = state.allocations.associateBy { it.categoryId }
    state.categories.forEach { cat ->
      val paise = map[cat.id]?.allocatedPaise ?: 0L
      if (!allocInputs.containsKey(cat.id) || state.allocations.isNotEmpty()) {
        allocInputs[cat.id] = if (paise > 0L) (paise / 100L).toString() else ""
      }
    }
  }

  var showAddCategoryDialog by remember { mutableStateOf(false) }
  var showAddRecurringDialog by remember { mutableStateOf(false) }

  val incomePaise = ((incomeText.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L)
  val workHours = workHoursText.toIntOrNull()?.coerceIn(20, 400) ?: 160
  val allocMapPaise =
    state.categories.associate { cat ->
      val r = allocInputs[cat.id]?.toDoubleOrNull() ?: 0.0
      cat.id to (r * 100.0).toLong().coerceAtLeast(0L)
    }
  val totalAllocated = allocMapPaise.values.sum()
  val unassignedPaise = incomePaise - totalAllocated
  val summaryMap = state.categorySummaries.associateBy { it.category.id }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Column {
          Text(
            text = "ZERO-BASED PLANNER",
            style = MaterialTheme.typography.labelSmall,
            color = leakColors.mint,
          )
          Text(
            text = "Monthly Envelopes",
            style = MaterialTheme.typography.headlineMedium,
          )
        }
      }

      item {
        MonthSwitcherBar(
          yearMonth = state.selectedYearMonth,
          onPrevious = onPreviousMonth,
          onNext = onNextMonth,
        )
      }

      // Monthly Income & Work Hours Card
      item {
        LedgerCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Monthly Income & Wage", style = MaterialTheme.typography.titleMedium)
            if (state.currentMonthConfig == null) {
              TextButton(
                onClick = onCopyPreviousMonth,
                modifier = Modifier.testTag("copy_prev_month_button"),
              ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy Last Month", color = leakColors.mint)
              }
            }
          }
          Spacer(Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = incomeText,
              onValueChange = { v -> if (v.all { it.isDigit() || it == '.' }) incomeText = v },
              label = { Text("Income (₹)") },
              singleLine = true,
              textStyle = LedgerMonoAmountStyle,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1.4f).testTag("budget_income_input"),
            )
            OutlinedTextField(
              value = workHoursText,
              onValueChange = { v -> if (v.all { it.isDigit() }) workHoursText = v },
              label = { Text("Hrs / mo") },
              singleLine = true,
              textStyle = LedgerMonoAmountStyle,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f).testTag("budget_hours_input"),
            )
          }
        }
      }

      // Unassigned Banner
      item {
        val isZero = incomePaise > 0L && unassignedPaise == 0L
        val isOver = unassignedPaise < 0L
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color =
            when {
              isZero -> leakColors.mintContainer
              isOver -> leakColors.coralContainer
              else -> leakColors.surfaceRaised
            },
          border =
            BorderStroke(
              1.dp,
              when {
                isZero -> leakColors.mint
                isOver -> leakColors.coral
                else -> leakColors.border
              },
            ),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text =
                  when {
                    isZero -> "EVERY RUPEE ASSIGNED"
                    isOver -> "OVER-ASSIGNED"
                    else -> "UNASSIGNED RUPEES"
                  },
                style = MaterialTheme.typography.labelSmall,
                color =
                  when {
                    isZero -> leakColors.mint
                    isOver -> leakColors.coral
                    else -> leakColors.amber
                  },
              )
              Text(
                text = BudgetMathEngine.formatRupees(unassignedPaise),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            if (unassignedPaise > 0L) {
              val savingsCat = state.categories.firstOrNull { it.isSavingsEnvelope }
              if (savingsCat != null) {
                TextButton(
                  onClick = {
                    val cur = allocInputs[savingsCat.id]?.toDoubleOrNull() ?: 0.0
                    val next = cur + (unassignedPaise / 100.0)
                    allocInputs[savingsCat.id] = String.format(java.util.Locale.US, "%.0f", next)
                  }
                ) {
                  Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = leakColors.mint, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("To Savings", color = leakColors.mint)
                }
              }
            }
          }
        }
      }

      // Category Envelopes
      items(state.categories, key = { it.id }) { cat ->
        val summary = summaryMap[cat.id]
        val spent = summary?.spentPaise ?: 0L
        val allocated = allocMapPaise[cat.id] ?: 0L
        val ratio = if (allocated > 0L) (spent.toFloat() / allocated.toFloat()).coerceIn(0f, 1f) else 0f
        val over = allocated > 0L && spent > allocated
        val catColor = Color(cat.colorHex)

        LedgerCard(
          onClick = { onOpenCategoryDetail(cat.id) },
          modifier = Modifier.testTag("budget_category_card_${cat.id}"),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier =
                Modifier.size(36.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(catColor.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = iconForKey(cat.iconKey),
                contentDescription = cat.name,
                tint = catColor,
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(cat.name, style = MaterialTheme.typography.titleMedium)
              Text(
                text =
                  "Spent ${BudgetMathEngine.formatRupees(spent)} · Tap for charts",
                style = MaterialTheme.typography.bodyMedium,
                color = if (over) leakColors.coral else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedTextField(
              value = allocInputs[cat.id].orEmpty(),
              onValueChange = { v -> if (v.all { it.isDigit() || it == '.' }) allocInputs[cat.id] = v },
              prefix = { Text("₹") },
              placeholder = { Text("0") },
              singleLine = true,
              textStyle = LedgerMonoAmountStyle,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.width(120.dp),
            )
          }
          if (allocated > 0L) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
              progress = { ratio },
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
              color = if (over) leakColors.coral else catColor,
              trackColor = leakColors.surfaceHighest,
              strokeCap = StrokeCap.Round,
            )
          }
        }
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedButton(
            onClick = { showAddCategoryDialog = true },
            modifier = Modifier.weight(1f).height(48.dp).testTag("add_category_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("New Category")
          }
          Button(
            onClick = { onSaveBudget(incomePaise, workHours, allocMapPaise) },
            enabled = incomePaise > 0L && unassignedPaise == 0L,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = leakColors.mint,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier = Modifier.weight(1.3f).height(48.dp).testTag("save_budget_button"),
          ) {
            Text(
              if (unassignedPaise == 0L && incomePaise > 0L) "Save Plan" else "Balance to ₹0",
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      // Recurring Entries Section
      item {
        Spacer(Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Repeat, contentDescription = null, tint = leakColors.mint)
            Spacer(Modifier.width(8.dp))
            Text("Recurring Monthly Entries", style = MaterialTheme.typography.titleLarge)
          }
          TextButton(
            onClick = { showAddRecurringDialog = true },
            modifier = Modifier.testTag("add_recurring_button"),
          ) {
            Text("+ Add", color = leakColors.mint)
          }
        }
      }

      if (state.recurringRules.isEmpty()) {
        item {
          LedgerCard {
            Text(
              text = "Automate fixed bills like Rent, Wi-Fi, or SIPs so they post automatically on their due day.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        items(state.recurringRules, key = { it.id }) { rule ->
          val cat = state.categories.firstOrNull { it.id == rule.categoryId }
          LedgerCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Text(rule.title, style = MaterialTheme.typography.titleMedium)
                  Spacer(Modifier.width(8.dp))
                  TagPill(rule.tag)
                }
                Text(
                  text = "Day ${rule.dayOfMonth} of month · ${cat?.name ?: "Category"}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = BudgetMathEngine.formatRupees(rule.amountPaise),
                style = LedgerMonoAmountStyle,
                color = MaterialTheme.colorScheme.onSurface,
              )
              IconButton(onClick = { onDeleteRecurringRule(rule.id) }) {
                Icon(
                  Icons.Filled.DeleteOutline,
                  contentDescription = "Delete recurring rule",
                  tint = leakColors.mutedText,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showAddCategoryDialog) {
    AddCategoryDialog(
      onDismiss = { showAddCategoryDialog = false },
      onConfirm = { name, isSavings ->
        onAddCategory(name, if (isSavings) "savings" else "wallet", 0xFF34D399L, isSavings)
        showAddCategoryDialog = false
      },
    )
  }

  if (showAddRecurringDialog && state.categories.isNotEmpty()) {
    AddRecurringDialog(
      categories = state.categories,
      onDismiss = { showAddRecurringDialog = false },
      onConfirm = { title, amountPaise, catId, tag, day ->
        onSaveRecurringRule(title, amountPaise, catId, tag, day)
        showAddRecurringDialog = false
      },
    )
  }
}

@Composable
private fun AddCategoryDialog(
  onDismiss: () -> Unit,
  onConfirm: (String, Boolean) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var isSavings by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("New Category") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Category name") },
          singleLine = true,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = isSavings, onCheckedChange = { isSavings = it })
          Text("Count as Savings / Investment envelope")
        }
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(name, isSavings) }, enabled = name.isNotBlank()) {
        Text("Add")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun AddRecurringDialog(
  categories: List<com.example.data.model.CategoryEntity>,
  onDismiss: () -> Unit,
  onConfirm: (String, Long, Long, SpendTag, Int) -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var amountText by remember { mutableStateOf("") }
  var dayText by remember { mutableStateOf("1") }
  var selectedCatId by remember { mutableStateOf(categories.first().id) }
  var selectedTag by remember { mutableStateOf(SpendTag.NEED) }

  val amountPaise = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).toLong()
  val day = dayText.toIntOrNull()?.coerceIn(1, 28) ?: 1

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("New Recurring Entry") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Title (e.g., Rent, SIP)") },
          singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = amountText,
            onValueChange = { v -> if (v.all { it.isDigit() || it == '.' }) amountText = v },
            label = { Text("Amount (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1.4f),
          )
          OutlinedTextField(
            value = dayText,
            onValueChange = { v -> if (v.all { it.isDigit() }) dayText = v },
            label = { Text("Day (1-28)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Text("Category", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          categories.take(3).forEach { cat ->
            val selected = cat.id == selectedCatId
            Surface(
              onClick = { selectedCatId = cat.id },
              shape = RoundedCornerShape(8.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Text(
                cat.name.take(10),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
              )
            }
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          SpendTag.entries.forEach { tag ->
            val selected = tag == selectedTag
            Surface(
              onClick = { selectedTag = tag },
              shape = RoundedCornerShape(8.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Text(
                tag.name,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(title, amountPaise, selectedCatId, selectedTag, day) },
        enabled = title.isNotBlank() && amountPaise > 0L,
      ) {
        Text("Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
