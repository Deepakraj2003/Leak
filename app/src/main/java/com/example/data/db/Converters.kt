package com.example.data.db

import androidx.room.TypeConverter
import com.example.data.model.AlertStatus
import com.example.data.model.SpendTag
import com.example.data.model.TransactionSource
import com.example.data.model.WishlistStatus
import com.example.data.model.WorthItStatus

class Converters {
  @TypeConverter fun fromSpendTag(value: SpendTag): String = value.name

  @TypeConverter fun toSpendTag(value: String): SpendTag = SpendTag.valueOf(value)

  @TypeConverter fun fromTransactionSource(value: TransactionSource): String = value.name

  @TypeConverter
  fun toTransactionSource(value: String): TransactionSource = TransactionSource.valueOf(value)

  @TypeConverter fun fromWorthItStatus(value: WorthItStatus): String = value.name

  @TypeConverter fun toWorthItStatus(value: String): WorthItStatus = WorthItStatus.valueOf(value)

  @TypeConverter fun fromAlertStatus(value: AlertStatus): String = value.name

  @TypeConverter fun toAlertStatus(value: String): AlertStatus = AlertStatus.valueOf(value)

  @TypeConverter fun fromWishlistStatus(value: WishlistStatus): String = value.name

  @TypeConverter fun toWishlistStatus(value: String): WishlistStatus = WishlistStatus.valueOf(value)
}
