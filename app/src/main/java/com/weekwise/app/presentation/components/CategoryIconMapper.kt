package com.weekwise.app.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.concurrent.ConcurrentHashMap

object CategoryIconMapper {
    private val colorCache = ConcurrentHashMap<String, Color>()
    val availableIcons = listOf(
        "restaurant" to "Food",
        "directions_bus" to "Transport",
        "school" to "Education",
        "shopping_bag" to "Shopping",
        "movie" to "Entertainment",
        "receipt_long" to "Bills",
        "medical_services" to "Health",
        "spa" to "Personal Care",
        "account_balance_wallet" to "Wallet",
        "laptop_mac" to "Freelance",
        "work" to "Work",
        "card_giftcard" to "Gifts",
        "payments" to "Payments",
        "savings" to "Savings",
        "shield" to "Emergency",
        "category" to "Other"
    )

    fun iconFor(key: String): ImageVector = when (key) {
        "restaurant" -> Icons.Rounded.Restaurant
        "directions_bus" -> Icons.Rounded.DirectionsBus
        "school" -> Icons.Rounded.School
        "shopping_bag" -> Icons.Rounded.ShoppingBag
        "movie" -> Icons.Rounded.Movie
        "receipt_long" -> Icons.AutoMirrored.Rounded.ReceiptLong
        "medical_services" -> Icons.Rounded.MedicalServices
        "spa" -> Icons.Rounded.Spa
        "account_balance_wallet" -> Icons.Rounded.AccountBalanceWallet
        "laptop_mac" -> Icons.Rounded.LaptopMac
        "work" -> Icons.Rounded.Work
        "card_giftcard" -> Icons.Rounded.CardGiftcard
        "payments" -> Icons.Rounded.Payments
        "savings" -> Icons.Rounded.Savings
        "shield" -> Icons.Rounded.Shield
        else -> Icons.Rounded.Category
    }

    fun colorFor(hex: String, fallback: Color = Color(0xFF2563EB)): Color {
        return colorCache.getOrPut(hex) {
            try {
                Color(android.graphics.Color.parseColor(hex))
            } catch (_: Exception) {
                fallback
            }
        }
    }
}
