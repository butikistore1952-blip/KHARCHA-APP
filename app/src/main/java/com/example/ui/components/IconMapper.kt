package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.ui.graphics.vector.ImageVector

object IconMapper {
    val availableIcons: List<Pair<String, ImageVector>> = listOf(
        "restaurant" to Icons.Default.Restaurant,
        "directions_car" to Icons.Default.DirectionsCar,
        "bolt" to Icons.Default.Bolt,
        "water_drop" to Icons.Default.WaterDrop,
        "home" to Icons.Default.Home,
        "local_hospital" to Icons.Default.LocalHospital,
        "school" to Icons.Default.School,
        "menu_book" to Icons.Default.MenuBook,
        "checkroom" to Icons.Default.Checkroom,
        "shopping_bag" to Icons.Default.ShoppingBag,
        "family_restroom" to Icons.Default.FamilyRestroom,
        "child_care" to Icons.Default.ChildCare,
        "wifi" to Icons.Default.Wifi,
        "business_center" to Icons.Default.BusinessCenter,
        "groups" to Icons.Default.Groups,
        "local_shipping" to Icons.Default.LocalShipping,
        "handyman" to Icons.Default.Handyman,
        "build" to Icons.Default.Build,
        "flight" to Icons.Default.Flight,
        "volunteer_activism" to Icons.Default.VolunteerActivism,
        "movie" to Icons.Default.Movie,
        "shield" to Icons.Default.Shield,
        "payments" to Icons.Default.Payments,
        "trending_up" to Icons.Default.TrendingUp,
        "receipt_long" to Icons.Default.ReceiptLong,
        "account_balance_wallet" to Icons.Default.AccountBalanceWallet,
        "account_balance" to Icons.Default.AccountBalance,
        "home_work" to Icons.Default.HomeWork,
        "add_card" to Icons.Default.AddCard,
        "category" to Icons.Default.Category
    )

    fun iconFor(key: String?): ImageVector =
        availableIcons.firstOrNull { it.first == key }?.second ?: Icons.Default.Receipt
}
