package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.SpendTag
import com.example.data.model.TransactionEntity
import com.example.domain.LedgerDateUtils
import com.example.ui.theme.LedgerMonoAmountStyle
import com.example.ui.theme.LocalLeakColors
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionDialog(
  transaction: TransactionEntity,
  categories: List<CategoryEntity>,
  bankAccounts: List<BankAccountEntity>,
  onDismiss: () -> Unit,
  onConfirm: (
    id: Long,
    amountPaise: Long,
    categoryId: Long,
    accountId: Long,
    paidForPrimary: Boolean,
    tag: SpendTag,
    merchantName: String,
    note: String,
    timestampMillis: Long,
  ) -> Unit,
  onDelete: (() -> Unit)? = null,
) {
  val leakColors = LocalLeakColors.current

  val initialRupees =
    if (transaction.amountPaise % 100L == 0L) {
      (transaction.amountPaise / 100L).toString()
    } else {
      String.format(Locale.US, "%.2f", transaction.amountPaise / 100.0)
    }

  var rawAmount by remember { mutableStateOf(initialRupees) }
  var merchant by remember { mutableStateOf(transaction.merchantName) }
  var note by remember { mutableStateOf(transaction.note) }
  var selectedCategoryId by remember { mutableStateOf(transaction.categoryId) }
  var selectedAccountId by remember { mutableStateOf(transaction.accountId) }
  var paidForPrimary by remember { mutableStateOf(transaction.paidForPrimary) }
  var selectedTag by remember { mutableStateOf(transaction.tag) }
  var selectedTimestamp by remember { mutableStateOf(transaction.timestampMillis) }
  var showDatePicker by remember { mutableStateOf(false) }

  val amountPaise =
    ((rawAmount.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong().coerceAtLeast(0L)
  val selectedAccount = bankAccounts.firstOrNull { it.id == selectedAccountId }
  val isNonPrimarySelected = selectedAccount != null && !selectedAccount.isPrimary
  val effectivePaidForPrimary = isNonPrimarySelected && paidForPrimary

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.fillMaxWidth().testTag("edit_transaction_dialog"),
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Edit,
          contentDescription = null,
          tint = leakColors.mint,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text("Edit Transaction", style = MaterialTheme.typography.titleLarge)
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Amount input
        OutlinedTextField(
          value = rawAmount,
          onValueChange = { v ->
            if (v.all { it.isDigit() || it == '.' }) {
              val dotIndex = v.indexOf('.')
              if (dotIndex == -1 || v.length - dotIndex <= 3) {
                rawAmount = v
              }
            }
          },
          label = { Text("Amount (₹)") },
          placeholder = { Text("0") },
          singleLine = true,
          textStyle = LedgerMonoAmountStyle,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("edit_tx_amount_input"),
        )

        // Merchant / Item
        OutlinedTextField(
          value = merchant,
          onValueChange = { merchant = it },
          label = { Text("Merchant / Item") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("edit_tx_merchant_input"),
        )

        // Category Picker
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "CATEGORY",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            items(categories, key = { it.id }) { cat ->
              val isSelected = cat.id == selectedCategoryId
              val catColor = Color(cat.colorHex)
              Surface(
                onClick = { selectedCategoryId = cat.id },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) catColor.copy(alpha = 0.22f) else leakColors.surfaceRaised,
                border = BorderStroke(1.dp, if (isSelected) catColor else leakColors.border),
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = iconForKey(cat.iconKey),
                    contentDescription = null,
                    tint = catColor,
                    modifier = Modifier.size(15.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = cat.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                  )
                }
              }
            }
          }
        }

        // Bank Account Picker
        if (bankAccounts.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "BANK ACCOUNT",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              items(bankAccounts, key = { it.id }) { acc ->
                val isSelected = acc.id == selectedAccountId
                Surface(
                  onClick = { selectedAccountId = acc.id },
                  shape = RoundedCornerShape(10.dp),
                  color = if (isSelected) leakColors.mintContainer else leakColors.surfaceRaised,
                  border = BorderStroke(1.dp, if (isSelected) leakColors.mint else leakColors.border),
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.AccountBalance,
                      contentDescription = null,
                      tint = if (isSelected) leakColors.mint else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                      text = acc.name,
                      style = MaterialTheme.typography.labelMedium,
                      color = if (isSelected) leakColors.mint else MaterialTheme.colorScheme.onSurfaceVariant,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    )
                  }
                }
              }
            }

            if (isNonPrimarySelected) {
              Surface(
                onClick = { paidForPrimary = !paidForPrimary },
                shape = RoundedCornerShape(10.dp),
                color = if (paidForPrimary) leakColors.amberContainer.copy(alpha = 0.45f) else leakColors.surfaceRaised,
                border = BorderStroke(1.dp, if (paidForPrimary) leakColors.amber else leakColors.border),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Checkbox(
                    checked = paidForPrimary,
                    onCheckedChange = { paidForPrimary = it },
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = "Paid on behalf of Primary account",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (paidForPrimary) leakColors.amber else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        // Spend Tag (Need / Want / Waste)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "SPEND TYPE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SpendTag.entries.forEach { tag ->
              val isSelected = tag == selectedTag
              val (fg, bg) =
                when (tag) {
                  SpendTag.NEED -> leakColors.mint to leakColors.mintContainer
                  SpendTag.WANT -> leakColors.amber to leakColors.amberContainer
                  SpendTag.WASTE -> leakColors.coral to leakColors.coralContainer
                }
              Surface(
                onClick = { selectedTag = tag },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) bg else leakColors.surfaceRaised,
                border = BorderStroke(1.dp, if (isSelected) fg else leakColors.border),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
              ) {
                Box(
                  modifier = Modifier.padding(vertical = 8.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = tag.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) fg else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        // Date Selector with Calendar icon
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "TRANSACTION DATE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(
            onClick = { showDatePicker = true },
            shape = RoundedCornerShape(10.dp),
            color = leakColors.surfaceRaised,
            border = BorderStroke(1.dp, leakColors.border),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.CalendarMonth,
                contentDescription = null,
                tint = leakColors.mint,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = LedgerDateUtils.formatDateTimeShort(selectedTimestamp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        // Note
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onConfirm(
            transaction.id,
            amountPaise,
            selectedCategoryId,
            selectedAccountId,
            effectivePaidForPrimary,
            selectedTag,
            merchant.trim().ifBlank { "Cash / UPI" },
            note.trim(),
            selectedTimestamp,
          )
        },
        enabled = amountPaise > 0L && selectedCategoryId > 0L,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = leakColors.mint,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        modifier = Modifier.testTag("edit_tx_save_button"),
      ) {
        Text("Save Changes", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (onDelete != null) {
          TextButton(
            onClick = onDelete,
            colors = ButtonDefaults.textButtonColors(contentColor = leakColors.coral),
          ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Delete")
          }
          Spacer(Modifier.width(4.dp))
        }
        TextButton(onClick = onDismiss) {
          Text("Cancel")
        }
      }
    },
  )

  if (showDatePicker) {
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedTimestamp)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              selectedTimestamp = millis
            }
            showDatePicker = false
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) {
          Text("Cancel")
        }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }
}
