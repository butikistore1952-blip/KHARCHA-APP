package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.StaffMemberEntity
import com.example.data.model.AccountType
import com.example.data.model.FinanceScope
import com.example.data.model.StaffRole
import com.example.data.prefs.AppPreferences
import com.example.data.repo.AccountBalance
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MoneyStyleMedium
import com.example.util.MoneyFormatter

@Composable
fun AccountsScreen(
    staff: StaffMemberEntity,
    accountBalances: List<AccountBalance>,
    prefs: AppPreferences,
    onSaveAccount: (FinancialAccountEntity) -> Unit,
    onToggleArchive: (FinancialAccountEntity) -> Unit,
    onOpenTransfer: () -> Unit,
    onViewAccountHistory: (FinancialAccountEntity) -> Unit
) {
    val canManage = staff.role == StaffRole.ADMIN.name || staff.canManageAccounts
    var showArchived by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<FinancialAccountEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val personal = accountBalances.filter {
        it.account.scope == FinanceScope.PERSONAL.name && (showArchived || !it.account.isArchived)
    }
    val business = accountBalances.filter {
        it.account.scope == FinanceScope.BUSINESS.name && (showArchived || !it.account.isArchived)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Accounts & Wallets", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Cash, banks, savings & credit cards", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = onOpenTransfer, modifier = Modifier.testTag("accounts_transfer_btn")) {
                        Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Transfer")
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = showArchived,
                    onClick = { showArchived = !showArchived },
                    label = { Text(if (showArchived) "Showing Archived" else "Show Archived") }
                )
                if (canManage) {
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("add_account_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Account")
                    }
                }
            }
        }

        if (staff.role == StaffRole.ADMIN.name || staff.canAccessPersonal) {
            item { SectionHeader("Personal Accounts") }
            if (personal.isEmpty()) {
                item { EmptyStateCard("No personal accounts", "Add a cash wallet or bank account to track personal funds.") }
            } else {
                items(personal, key = { it.account.id }) { ab ->
                    AccountCard(
                        item = ab,
                        prefs = prefs,
                        canManage = canManage,
                        onEdit = { editingAccount = ab.account },
                        onToggleArchive = { onToggleArchive(ab.account) },
                        onClick = { onViewAccountHistory(ab.account) }
                    )
                }
            }
        }

        if (staff.role == StaffRole.ADMIN.name || staff.canAccessBusiness) {
            item { SectionHeader("Business Accounts") }
            if (business.isEmpty()) {
                item { EmptyStateCard("No business accounts", "Add a business till or bank account for company cash flow.") }
            } else {
                items(business, key = { it.account.id }) { ab ->
                    AccountCard(
                        item = ab,
                        prefs = prefs,
                        canManage = canManage,
                        onEdit = { editingAccount = ab.account },
                        onToggleArchive = { onToggleArchive(ab.account) },
                        onClick = { onViewAccountHistory(ab.account) }
                    )
                }
            }
        }
    }

    if (showAddDialog || editingAccount != null) {
        AccountFormDialog(
            existing = editingAccount,
            onDismiss = { showAddDialog = false; editingAccount = null },
            onSave = { acc ->
                onSaveAccount(acc)
                showAddDialog = false
                editingAccount = null
            }
        )
    }
}

@Composable
private fun AccountCard(
    item: AccountBalance,
    prefs: AppPreferences,
    canManage: Boolean,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
    onClick: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val acc = item.account
    val icon = when (acc.accountType) {
        AccountType.CASH.name, AccountType.WALLET.name -> Icons.Default.AccountBalanceWallet
        AccountType.SAVINGS.name -> Icons.Default.Savings
        AccountType.CREDIT_CARD.name -> Icons.Default.CreditCard
        else -> Icons.Default.AccountBalance
    }
    val typeLabel = runCatching { AccountType.valueOf(acc.accountType).label }.getOrDefault(acc.accountType)
    val accent = Color(acc.colorHex)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (acc.isArchived)
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = acc.name, tint = accent, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = acc.name + if (acc.isArchived) " (Archived)" else "",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append(typeLabel)
                            if (acc.institutionName.isNotBlank()) append(" • ${acc.institutionName}")
                            if (acc.accountLastFour.isNotBlank()) append(" •••• ${acc.accountLastFour}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = MoneyFormatter.formatCents(item.balanceCents, prefs.currency),
                    style = MoneyStyleMedium,
                    color = if (item.balanceCents >= 0) financeColors.income else financeColors.expense
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Opening: ${MoneyFormatter.formatCents(acc.openingBalanceCents, prefs.currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "${item.transactionCount} transaction(s) • In ${MoneyFormatter.formatCentsCompact(item.totalIncomeCents, prefs.currency)} / Out ${MoneyFormatter.formatCentsCompact(item.totalExpenseCents, prefs.currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canManage) {
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit account", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onToggleArchive) {
                            Icon(
                                if (acc.isArchived) Icons.Default.Unarchive else Icons.Default.Archive,
                                contentDescription = if (acc.isArchived) "Restore account" else "Archive account",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountFormDialog(
    existing: FinancialAccountEntity?,
    onDismiss: () -> Unit,
    onSave: (FinancialAccountEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var institution by remember { mutableStateOf(existing?.institutionName.orEmpty()) }
    var lastFour by remember { mutableStateOf(existing?.accountLastFour.orEmpty()) }
    var openingText by remember { mutableStateOf(existing?.let { MoneyFormatter.centsToInputString(it.openingBalanceCents) }.orEmpty()) }
    var scope by remember { mutableStateOf(runCatching { FinanceScope.valueOf(existing?.scope ?: "PERSONAL") }.getOrDefault(FinanceScope.PERSONAL)) }
    var type by remember { mutableStateOf(runCatching { AccountType.valueOf(existing?.accountType ?: "BANK") }.getOrDefault(AccountType.BANK)) }
    var typeExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Financial Account" else "Edit Account", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FinanceScope.entries.forEach { s ->
                        FilterChip(
                            selected = scope == s,
                            onClick = { scope = s },
                            label = { Text(s.label) }
                        )
                    }
                }
                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                    OutlinedTextField(
                        value = type.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Account Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        AccountType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.label) },
                                onClick = { type = t; typeExpanded = false }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text("Opening Balance") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = institution,
                    onValueChange = { institution = it },
                    label = { Text("Bank / Institution (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lastFour,
                    onValueChange = { if (it.length <= 4) lastFour = it.filter(Char::isDigit) },
                    label = { Text("Last 4 Digits (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = if (openingText.isBlank()) 0L else MoneyFormatter.parseToCents(openingText) ?: 0L
                    val color = if (scope == FinanceScope.BUSINESS) 0xFF1B3B5F else if (type == AccountType.SAVINGS) 0xFFC59B27 else 0xFF0B4F3E
                    onSave(
                        (existing ?: FinancialAccountEntity(
                            name = name, accountType = type.name, scope = scope.name
                        )).copy(
                            name = name.trim(),
                            accountType = type.name,
                            scope = scope.name,
                            openingBalanceCents = cents,
                            institutionName = institution.trim(),
                            accountLastFour = lastFour.trim(),
                            colorHex = color
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
