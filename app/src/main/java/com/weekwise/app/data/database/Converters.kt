package com.weekwise.app.data.database

import androidx.room.TypeConverter
import com.weekwise.app.data.entity.CycleStatus
import com.weekwise.app.data.entity.IncomeAllocation
import com.weekwise.app.data.entity.SavingsTransactionType
import com.weekwise.app.data.entity.TransactionType

class Converters {
    @TypeConverter
    fun fromCycleStatus(value: CycleStatus): String = value.name

    @TypeConverter
    fun toCycleStatus(value: String): CycleStatus = CycleStatus.valueOf(value)

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType = TransactionType.valueOf(value)

    @TypeConverter
    fun fromIncomeAllocation(value: IncomeAllocation?): String? = value?.name

    @TypeConverter
    fun toIncomeAllocation(value: String?): IncomeAllocation? =
        value?.let { IncomeAllocation.valueOf(it) }

    @TypeConverter
    fun fromSavingsTransactionType(value: SavingsTransactionType): String = value.name

    @TypeConverter
    fun toSavingsTransactionType(value: String): SavingsTransactionType =
        SavingsTransactionType.valueOf(value)
}
