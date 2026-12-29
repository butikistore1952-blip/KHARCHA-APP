package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.ActivityLogEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.StaffMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.CategoryScope
import com.example.data.model.CurrencyOption
import com.example.data.model.DateFormatOption
import com.example.data.model.StaffRole
import com.example.data.prefs.AppPreferences
import com.example.ui.components.IconMapper
import com.example.ui.theme.ThemeMode
import com.example.util.MoneyFormatter
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun MoreAndSettingsScreen(
    staff: StaffMemberEntity,
    staffList: List<StaffMemberEntity>,
    categories: List<CategoryEntity>,
    activityLogs: List<ActivityLogEntity>,
    transactions: List<TransactionEntity>,
    prefs: AppPreferences,
    onUpdatePrefs: ((AppPreferences) -> AppPreferences) -> Unit,
    onSaveCategory: (CategoryEntity) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onAddStaff: (StaffMemberEntity, String, String) -> Unit,
    onUpdateStaff: (StaffMemberEntity, String?, String?) -> Unit,
    onDeleteStaff: (StaffMemberEntity) -> Unit,
    onBuildBackup: suspend (String?) -> String?,
    onRestoreBackup: (String, String?) -> Unit,
    onLockSession: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = staff.role == StaffRole.ADMIN.name

    var showStaffDialog by remember { mutableStateOf(false) }
    var showCategoriesDialog by remember { mutableStateOf(false) }
    var showBusinessDialog by remember { mutableStateOf(false) }
    var showAuditDialog by remember { mutableStateOf(false) }
    var showGalleryDialog by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showRestorePassDialog by remember { mutableStateOf<String?>(null) }
    var pendingBackupPassphrase by remember { mutableStateOf<String?>(null) }
    var showReportPrefsDialog by remember { mutableStateOf(false) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val payload = onBuildBackup(pendingBackupPassphrase)
                pendingBackupPassphrase = null
                if (payload != null) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(payload.toByteArray(Charsets.UTF_8))
                        }
                        onMessage("Backup saved successfully.")
                    }.onFailure { onMessage("Failed to save backup: ${it.message}") }
                }
            }
        }
    }

    val openRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (text.trim().startsWith("SEP_ENC_V1:")) {
                    showRestorePassDialog = text
                } else {
                    onRestoreBackup(text, null)
                }
            }.onFailure { onMessage("Could not read backup file: ${it.message}") }
        }
    }

    val allReceiptPaths = remember(transactions) {
        transactions.flatMap { tx -> tx.attachmentsList().map { it to tx.title } }.filter { File(it.first).exists() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings & Vault", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(staff.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            "@${staff.username} • ${if (isAdmin) "Administrator" else "Staff Member"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    OutlinedButton(onClick = onLockSession, modifier = Modifier.testTag("settings_lock_btn")) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lock")
                    }
                }
            }
        }

        // Management Section
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column {
                    if (isAdmin) {
                        SettingsRow(Icons.Default.Groups, "Staff Management & Permissions", "${staffList.size} account(s)") { showStaffDialog = true }
                        SettingsRow(Icons.Default.Business, "Business Information", prefs.businessName.ifBlank { "Set name, tax #, address" }) { showBusinessDialog = true }
                    }
                    SettingsRow(Icons.Default.Category, "Categories & Subcategories", "${categories.size} categories") { showCategoriesDialog = true }
                    SettingsRow(Icons.Default.PhotoLibrary, "Receipt Gallery", "${allReceiptPaths.size} saved receipt(s)") { showGalleryDialog = true }
                    SettingsRow(Icons.Default.History, "Activity & Audit Log", "${activityLogs.size} recorded event(s)") { showAuditDialog = true }
                }
            }
        }

        // Appearance, Regional & Report Defaults
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Theme & Display", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { onUpdatePrefs { it.copy(themeMode = mode) } },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    SettingsToggleRow("Show 6-month chart on Dashboard", prefs.showAnalyticsCard) { v -> onUpdatePrefs { it.copy(showAnalyticsCard = v) } }
                    SettingsToggleRow("Show category donut on Dashboard", prefs.showCategoryCard) { v -> onUpdatePrefs { it.copy(showCategoryCard = v) } }
                    SettingsToggleRow("Show recent entries on Dashboard", prefs.showRecentCard) { v -> onUpdatePrefs { it.copy(showRecentCard = v) } }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column {
                    SettingsRow(Icons.Default.Settings, "Currency, Date & Time", "${prefs.currency.code} (${prefs.currency.symbol}) • ${prefs.dateFormat.example}") { showCurrencyDialog = true }
                    SettingsRow(Icons.Default.Share, "Report, WhatsApp, Email & Print", "Default recipients & footer") { showReportPrefsDialog = true }
                }
            }
        }

        // Security & Backup
        item {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Security", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    SettingsToggleRow("Enable Biometric Unlock", prefs.biometricEnabled) { v -> onUpdatePrefs { it.copy(biometricEnabled = v) } }
                    SettingsToggleRow("Auto-Lock After Inactivity (5 min)", prefs.autoLockTimeoutMinutes > 0) { v ->
                        onUpdatePrefs { it.copy(autoLockTimeoutMinutes = if (v) 5 else 0) }
                    }
                    SettingsToggleRow("Budget & Recurring Notifications", prefs.notificationsEnabled) { v ->
                        onUpdatePrefs { it.copy(notificationsEnabled = v) }
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Backup & Restore (Offline Vault)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            if (prefs.lastBackupMillis > 0L)
                                "Last backup: ${MoneyFormatter.formatDateTime(prefs.lastBackupMillis, prefs.dateFormatPattern, prefs.use24HourTime)}"
                            else "No backup created yet. Export an encrypted backup regularly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showBackupDialog = true },
                                modifier = Modifier.weight(1f).testTag("create_backup_btn")
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Backup")
                            }
                            OutlinedButton(
                                onClick = { openRestoreLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                                modifier = Modifier.weight(1f).testTag("restore_backup_btn")
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Restore")
                            }
                        }
                        Text(
                            "Cloud sync is disabled because Firebase setup was declined. All data stays safely stored locally on this device.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showStaffDialog) {
        StaffManagementDialog(
            staffList = staffList,
            currentStaffId = staff.id,
            onDismiss = { showStaffDialog = false },
            onAddStaff = onAddStaff,
            onUpdateStaff = onUpdateStaff,
            onDeleteStaff = onDeleteStaff
        )
    }

    if (showCategoriesDialog) {
        CategoriesDialog(
            categories = categories,
            onDismiss = { showCategoriesDialog = false },
            onSave = onSaveCategory,
            onDelete = onDeleteCategory
        )
    }

    if (showBusinessDialog) {
        BusinessInfoDialog(
            prefs = prefs,
            onDismiss = { showBusinessDialog = false },
            onSave = { name, addr, phone, email, tax ->
                onUpdatePrefs {
                    it.copy(
                        businessName = name,
                        businessAddress = addr,
                        businessPhone = phone,
                        businessEmail = email,
                        businessTaxNumber = tax
                    )
                }
                showBusinessDialog = false
                onMessage("Business profile saved.")
            }
        )
    }

    if (showAuditDialog) {
        AlertDialog(
            onDismissRequest = { showAuditDialog = false },
            title = { Text("Activity & Audit Log", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(activityLogs, key = { it.id }) { log ->
                        Column {
                            Text("${log.action} • ${log.staffName}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            Text(
                                MoneyFormatter.formatDateTime(log.timestampMillis, prefs.dateFormatPattern, prefs.use24HourTime),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAuditDialog = false }) { Text("Close") } }
        )
    }

    if (showGalleryDialog) {
        AlertDialog(
            onDismissRequest = { showGalleryDialog = false },
            title = { Text("Receipt Gallery (${allReceiptPaths.size})", fontWeight = FontWeight.Bold) },
            text = {
                if (allReceiptPaths.isEmpty()) {
                    Text("No receipt photos attached yet.")
                } else {
                    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(allReceiptPaths) { (path, txTitle) ->
                            Column {
                                AsyncImage(
                                    model = File(path),
                                    contentDescription = txTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp))
                                )
                                Text(txTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showGalleryDialog = false }) { Text("Close") } }
        )
    }

    if (showCurrencyDialog) {
        CurrencyRegionalDialog(
            prefs = prefs,
            onDismiss = { showCurrencyDialog = false },
            onSave = { code, pattern, use24h ->
                onUpdatePrefs { it.copy(currencyCode = code, dateFormatPattern = pattern, use24HourTime = use24h) }
                showCurrencyDialog = false
                onMessage("Regional settings updated.")
            }
        )
    }

    if (showReportPrefsDialog) {
        ReportPrefsDialog(
            prefs = prefs,
            onDismiss = { showReportPrefsDialog = false },
            onSave = { emails, waSig, footer, showChart ->
                onUpdatePrefs {
                    it.copy(
                        defaultEmailRecipients = emails,
                        whatsappSignature = waSig,
                        reportFooterNote = footer,
                        showChartInPdf = showChart
                    )
                }
                showReportPrefsDialog = false
                onMessage("Report defaults updated.")
            }
        )
    }

    if (showBackupDialog) {
        var passphrase by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Create Database Backup", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Leave passphrase blank for plain JSON, or enter a strong passphrase for AES-256 encrypted backup.")
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Encryption Passphrase (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    pendingBackupPassphrase = passphrase.ifBlank { null }
                    showBackupDialog = false
                    val fileName = "smart_expense_backup_${MoneyFormatter.formatDate(System.currentTimeMillis(), "yyyyMMdd")}.json"
                    saveBackupLauncher.launch(fileName)
                }) { Text("Choose Location") }
            },
            dismissButton = { TextButton(onClick = { showBackupDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRestorePassDialog != null) {
        var passphrase by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestorePassDialog = null },
            title = { Text("Decrypt Encrypted Backup") },
            text = {
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val payload = showRestorePassDialog ?: return@Button
                    showRestorePassDialog = null
                    onRestoreBackup(payload, passphrase)
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { showRestorePassDialog = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StaffManagementDialog(
    staffList: List<StaffMemberEntity>,
    currentStaffId: Long,
    onDismiss: () -> Unit,
    onAddStaff: (StaffMemberEntity, String, String) -> Unit,
    onUpdateStaff: (StaffMemberEntity, String?, String?) -> Unit,
    onDeleteStaff: (StaffMemberEntity) -> Unit
) {
    var adding by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var canPersonal by remember { mutableStateOf(false) }
    var canBusiness by remember { mutableStateOf(true) }
    var canTransfer by remember { mutableStateOf(false) }
    var canViewAll by remember { mutableStateOf(false) }
    var canDelete by remember { mutableStateOf(false) }
    var canExport by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (adding) "Add Staff Member" else "Staff & Permissions", fontWeight = FontWeight.Bold) },
        text = {
            if (!adding) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    staffList.forEach { member ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${member.fullName} (${member.role})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("@${member.username} • ${if (member.isActive) "Active" else "Disabled"}", style = MaterialTheme.typography.labelSmall)
                                }
                                if (member.id != currentStaffId) {
                                    Switch(
                                        checked = member.isActive,
                                        onCheckedChange = { onUpdateStaff(member.copy(isActive = it), null, null) }
                                    )
                                    IconButton(onClick = { onDeleteStaff(member) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove staff", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                    Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Staff Account")
                    }
                }
            } else {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = username, onValueChange = { username = it.filter(Char::isLetterOrDigit) }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password (min 4)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = pin, onValueChange = { if (it.length <= 6) pin = it.filter(Char::isDigit) }, label = { Text("PIN (4–6 digits)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    PermCheck("Access Business Finance", canBusiness) { canBusiness = it }
                    PermCheck("Access Personal Finance", canPersonal) { canPersonal = it }
                    PermCheck("Internal Transfers", canTransfer) { canTransfer = it }
                    PermCheck("View All Transactions", canViewAll) { canViewAll = it }
                    PermCheck("Delete Transactions", canDelete) { canDelete = it }
                    PermCheck("Export & Share Reports", canExport) { canExport = it }
                }
            }
        },
        confirmButton = {
            if (adding) {
                Button(
                    onClick = {
                        onAddStaff(
                            StaffMemberEntity(
                                fullName = fullName,
                                username = username,
                                role = StaffRole.STAFF.name,
                                passwordHash = "",
                                pinHash = "",
                                salt = "",
                                canAccessPersonal = canPersonal,
                                canAccessBusiness = canBusiness,
                                canTransfer = canTransfer,
                                canViewAllTransactions = canViewAll,
                                canDeleteTransactions = canDelete,
                                canExportReports = canExport
                            ),
                            password,
                            pin
                        )
                        adding = false
                    },
                    enabled = fullName.isNotBlank() && username.isNotBlank() && password.length >= 4 && pin.length >= 4
                ) { Text("Create") }
            } else {
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        },
        dismissButton = { if (adding) TextButton(onClick = { adding = false }) { Text("Back") } }
    )
}

@Composable
private fun PermCheck(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onChange(!checked) }) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CategoriesDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (CategoryEntity) -> Unit,
    onDelete: (CategoryEntity) -> Unit
) {
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }

    if (showForm) {
        var name by remember { mutableStateOf(editing?.name.orEmpty()) }
        var type by remember { mutableStateOf(editing?.type ?: "EXPENSE") }
        var scope by remember { mutableStateOf(runCatching { CategoryScope.valueOf(editing?.scope ?: "BOTH") }.getOrDefault(CategoryScope.BOTH)) }
        var iconKey by remember { mutableStateOf(editing?.iconKey ?: "category") }

        AlertDialog(
            onDismissRequest = { showForm = false; editing = null },
            title = { Text(if (editing == null) "Add Category" else "Edit Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = type == "EXPENSE", onClick = { type = "EXPENSE" }, label = { Text("Expense") })
                        FilterChip(selected = type == "INCOME", onClick = { type = "INCOME" }, label = { Text("Income") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CategoryScope.entries.forEach { s ->
                            FilterChip(selected = scope == s, onClick = { scope = s }, label = { Text(s.label) })
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconMapper.availableIcons.take(16).forEach { (key, vec) ->
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (iconKey == key) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { iconKey = key },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(vec, contentDescription = key, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSave(
                            (editing ?: CategoryEntity(name = name, scope = scope.name, type = type)).copy(
                                name = name.trim(),
                                scope = scope.name,
                                type = type,
                                iconKey = iconKey
                            )
                        )
                        showForm = false
                        editing = null
                    },
                    enabled = name.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showForm = false; editing = null }) { Text("Cancel") } }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Categories (${categories.size})", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(IconMapper.iconFor(cat.iconKey), contentDescription = null, tint = Color(cat.colorHex), modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("${cat.type} • ${cat.scope}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { editing = cat; showForm = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit category", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDelete(cat) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete unused category", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { editing = null; showForm = true }) { Text("Add Category") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
        )
    }
}

@Composable
private fun BusinessInfoDialog(
    prefs: AppPreferences,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(prefs.businessName) }
    var addr by remember { mutableStateOf(prefs.businessAddress) }
    var phone by remember { mutableStateOf(prefs.businessPhone) }
    var email by remember { mutableStateOf(prefs.businessEmail) }
    var tax by remember { mutableStateOf(prefs.businessTaxNumber) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Business Information", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Address") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tax, onValueChange = { tax = it }, label = { Text("VAT / Tax Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(onClick = { onSave(name.trim(), addr.trim(), phone.trim(), email.trim(), tax.trim()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CurrencyRegionalDialog(
    prefs: AppPreferences,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean) -> Unit
) {
    var code by remember { mutableStateOf(prefs.currencyCode) }
    var pattern by remember { mutableStateOf(prefs.dateFormatPattern) }
    var use24h by remember { mutableStateOf(prefs.use24HourTime) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Currency, Date & Time", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Currency", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CurrencyOption.entries.forEach { c ->
                        FilterChip(selected = code == c.code, onClick = { code = c.code }, label = { Text("${c.code} (${c.symbol.trim()})") })
                    }
                }
                Text("Date Format", style = MaterialTheme.typography.labelLarge)
                DateFormatOption.entries.forEach { df ->
                    FilterChip(selected = pattern == df.pattern, onClick = { pattern = df.pattern }, label = { Text("${df.pattern} (${df.example})") })
                }
                SettingsToggleRow("Use 24-hour time format", use24h) { use24h = it }
            }
        },
        confirmButton = { Button(onClick = { onSave(code, pattern, use24h) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ReportPrefsDialog(
    prefs: AppPreferences,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean) -> Unit
) {
    var emails by remember { mutableStateOf(prefs.defaultEmailRecipients) }
    var waSig by remember { mutableStateOf(prefs.whatsappSignature) }
    var footer by remember { mutableStateOf(prefs.reportFooterNote) }
    var showChart by remember { mutableStateOf(prefs.showChartInPdf) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report & Sharing Defaults", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = emails, onValueChange = { emails = it }, label = { Text("Default Email Recipients") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = waSig, onValueChange = { waSig = it }, label = { Text("WhatsApp Footer Signature") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = footer, onValueChange = { footer = it }, label = { Text("PDF Footer Note") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                SettingsToggleRow("Include category bar chart in PDF", showChart) { showChart = it }
            }
        },
        confirmButton = { Button(onClick = { onSave(emails.trim(), waSig.trim(), footer.trim(), showChart) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
