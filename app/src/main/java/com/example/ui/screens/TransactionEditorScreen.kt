package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.db.CategoryEntity
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.StaffMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.FinanceScope
import com.example.data.model.PaymentMethod
import com.example.data.model.StaffRole
import com.example.data.model.TransactionType
import com.example.data.prefs.AppPreferences
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MoneyStyleLarge
import com.example.util.ExportEngine
import com.example.util.MoneyFormatter
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorScreen(
    staff: StaffMemberEntity,
    initialType: TransactionType,
    initialScope: FinanceScope,
    initialDateMillis: Long,
    existing: TransactionEntity?,
    prefillTitle: String = "",
    prefillAmountCents: Long = 0L,
    prefillCategoryId: Long? = null,
    prefillAccountId: Long? = null,
    prefillPaymentMethod: PaymentMethod? = null,
    accounts: List<FinancialAccountEntity>,
    categories: List<CategoryEntity>,
    prefs: AppPreferences,
    onCheckDuplicates: suspend (type: String, scope: String, amountCents: Long, dateMillis: Long, title: String, excludeId: Long?) -> List<TransactionEntity>,
    onCopyReceipt: suspend (Uri) -> String?,
    onCreateCameraFile: () -> File,
    onSave: (TransactionEntity, Boolean) -> Unit,
    onClose: () -> Unit,
    onMessage: (String) -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val scopeCoroutine = rememberCoroutineScope()
    val financeColors = LocalFinanceColors.current

    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }

    var txType by remember {
        mutableStateOf(
            existing?.let { runCatching { TransactionType.valueOf(it.type) }.getOrDefault(initialType) } ?: initialType
        )
    }
    var txScope by remember {
        val defaultScope = existing?.let { runCatching { FinanceScope.valueOf(it.scope) }.getOrDefault(initialScope) } ?: initialScope
        mutableStateOf(
            if (staff.role != StaffRole.ADMIN.name && !staff.canAccessPersonal && defaultScope == FinanceScope.PERSONAL)
                FinanceScope.BUSINESS
            else if (staff.role != StaffRole.ADMIN.name && !staff.canAccessBusiness && defaultScope == FinanceScope.BUSINESS)
                FinanceScope.PERSONAL
            else defaultScope
        )
    }
    var title by remember { mutableStateOf(existing?.title ?: prefillTitle) }
    var amountText by remember {
        mutableStateOf(
            when {
                existing != null -> MoneyFormatter.centsToInputString(existing.amountCents)
                prefillAmountCents > 0L -> MoneyFormatter.centsToInputString(prefillAmountCents)
                else -> ""
            }
        )
    }
    var dateMillis by remember { mutableLongStateOf(existing?.dateEpochMillis ?: initialDateMillis) }
    var selectedCategoryId by remember { mutableStateOf(existing?.categoryId ?: prefillCategoryId) }
    var subcategoryName by remember { mutableStateOf(existing?.subcategoryName.orEmpty()) }
    var selectedAccountId by remember {
        mutableStateOf(
            existing?.accountId ?: prefillAccountId ?: activeAccounts.firstOrNull { it.scope == txScope.name }?.id ?: activeAccounts.firstOrNull()?.id ?: 0L
        )
    }
    var selectedToAccountId by remember {
        mutableStateOf(
            existing?.toAccountId ?: activeAccounts.firstOrNull { it.id != selectedAccountId }?.id ?: selectedAccountId
        )
    }
    var paymentMethod by remember {
        mutableStateOf(
            existing?.let { runCatching { PaymentMethod.valueOf(it.paymentMethod) }.getOrDefault(PaymentMethod.CASH) }
                ?: prefillPaymentMethod ?: PaymentMethod.CASH
        )
    }
    var partyName by remember { mutableStateOf(existing?.partyName.orEmpty()) }
    var personName by remember { mutableStateOf(existing?.personName.orEmpty()) }
    var refNumber by remember { mutableStateOf(existing?.referenceNumber.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var isOutstanding by remember { mutableStateOf(existing?.isOutstanding ?: false) }
    var attachments by remember { mutableStateOf(existing?.attachmentsList().orEmpty()) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pendingDuplicateTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var pendingDuplicateCount by remember { mutableStateOf(0) }

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    // Zero-Permission Photo Picker (Google Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scopeCoroutine.launch {
                val copied = uris.mapNotNull { onCopyReceipt(it) }
                attachments = (attachments + copied).distinct()
                if (copied.isNotEmpty()) onMessage("Attached ${copied.size} receipt image(s).")
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCameraFile?.let { file ->
                attachments = (attachments + file.absolutePath).distinct()
                onMessage("Receipt captured.")
            }
        }
    }

    val launchCamera: () -> Unit = {
        val file = onCreateCameraFile()
        pendingCameraFile = file
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
        else onMessage("Camera permission denied. You can still attach photos from your gallery.")
    }

    val filteredCategories = remember(categories, txType) {
        val targetType = if (txType == TransactionType.INCOME) "INCOME" else "EXPENSE"
        categories.filter { it.type == targetType && it.parentCategoryId == null }
    }
    val subCategories = remember(categories, selectedCategoryId) {
        if (selectedCategoryId == null) emptyList()
        else categories.filter { it.parentCategoryId == selectedCategoryId }
    }

    val availableFromAccounts = remember(activeAccounts, txScope, txType) {
        if (txType == TransactionType.TRANSFER) activeAccounts
        else activeAccounts.filter { it.scope == txScope.name }.ifEmpty { activeAccounts }
    }

    var catExpanded by remember { mutableStateOf(false) }
    var accExpanded by remember { mutableStateOf(false) }
    var toAccExpanded by remember { mutableStateOf(false) }
    var payExpanded by remember { mutableStateOf(false) }

    fun attemptSave() {
        val cents = MoneyFormatter.parseToCents(amountText)
        if (cents == null || cents <= 0L) {
            onMessage("Enter a valid amount greater than zero.")
            return
        }
        val cleanTitle = if (txType == TransactionType.TRANSFER && title.isBlank()) "Internal Transfer" else title.trim()
        if (cleanTitle.isBlank()) {
            onMessage("Please enter a title.")
            return
        }
        if (selectedAccountId == 0L) {
            onMessage("Please create/select an account first.")
            return
        }
        if (txType == TransactionType.TRANSFER && selectedToAccountId == selectedAccountId) {
            onMessage("Source and destination accounts must be different.")
            return
        }
        val candidate = (existing ?: TransactionEntity(
            type = txType.name,
            scope = txScope.name,
            title = cleanTitle,
            amountCents = cents,
            accountId = selectedAccountId,
            dateEpochMillis = dateMillis,
            paymentMethod = paymentMethod.name
        )).copy(
            type = txType.name,
            scope = txScope.name,
            title = cleanTitle,
            amountCents = cents,
            categoryId = if (txType == TransactionType.TRANSFER) null else selectedCategoryId ?: filteredCategories.firstOrNull()?.id,
            subcategoryName = subcategoryName.trim(),
            accountId = selectedAccountId,
            toAccountId = if (txType == TransactionType.TRANSFER) selectedToAccountId else null,
            dateEpochMillis = dateMillis,
            paymentMethod = paymentMethod.name,
            partyName = partyName.trim(),
            personName = personName.trim(),
            referenceNumber = refNumber.trim(),
            description = description.trim(),
            notes = notes.trim(),
            attachmentPaths = attachments.joinToString("\n"),
            isOutstanding = if (txType == TransactionType.TRANSFER) false else isOutstanding
        )

        if (existing == null) {
            scopeCoroutine.launch {
                val dups = onCheckDuplicates(
                    candidate.type, candidate.scope, candidate.amountCents,
                    candidate.dateEpochMillis, candidate.title, null
                )
                if (dups.isNotEmpty()) {
                    pendingDuplicateTx = candidate
                    pendingDuplicateCount = dups.size
                } else {
                    onSave(candidate, false)
                }
            }
        } else {
            onSave(candidate, true)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (existing != null) "Edit ${txType.label}" else "New ${txType.label}",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { attemptSave() },
                        modifier = Modifier.testTag("save_transaction_button")
                    ) {
                        Text("SAVE", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Type Tabs
            PrimaryTabRow(selectedTabIndex = txType.ordinal) {
                TransactionType.entries.forEach { t ->
                    val enabled = when (t) {
                        TransactionType.EXPENSE -> staff.role == StaffRole.ADMIN.name || staff.canRecordExpense
                        TransactionType.INCOME -> staff.role == StaffRole.ADMIN.name || staff.canRecordIncome
                        TransactionType.TRANSFER -> staff.role == StaffRole.ADMIN.name || staff.canTransfer
                    }
                    Tab(
                        selected = txType == t,
                        enabled = enabled,
                        onClick = {
                            txType = t
                            selectedCategoryId = null
                        },
                        text = { Text(t.label) }
                    )
                }
            }

            // Personal / Business Scope Chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val allowP = staff.role == StaffRole.ADMIN.name || staff.canAccessPersonal
                val allowB = staff.role == StaffRole.ADMIN.name || staff.canAccessBusiness
                if (allowP) {
                    FilterChip(
                        selected = txScope == FinanceScope.PERSONAL,
                        onClick = { txScope = FinanceScope.PERSONAL },
                        label = { Text("Personal Finance") }
                    )
                }
                if (allowB) {
                    FilterChip(
                        selected = txScope == FinanceScope.BUSINESS,
                        onClick = { txScope = FinanceScope.BUSINESS },
                        label = { Text("Business Finance") }
                    )
                }
            }

            // Amount Input Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        when (txType) {
                            TransactionType.EXPENSE -> financeColors.expense.copy(alpha = 0.08f)
                            TransactionType.INCOME -> financeColors.income.copy(alpha = 0.08f)
                            TransactionType.TRANSFER -> financeColors.transfer.copy(alpha = 0.08f)
                        }
                    )
                    .padding(14.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (${prefs.currency.code})") },
                    prefix = { Text(prefs.currency.symbol, style = MoneyStyleLarge) },
                    textStyle = MoneyStyleLarge,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(if (txType == TransactionType.TRANSFER) "Transfer Title (optional)" else "Title *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_title_input")
            )

            // Date & Time Row
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(MoneyFormatter.formatDate(dateMillis, prefs.dateFormatPattern))
                }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier.weight(0.75f).height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(MoneyFormatter.formatTime(dateMillis, prefs.use24HourTime))
                }
            }

            // Category & Subcategory (non-transfer)
            if (txType != TransactionType.TRANSFER) {
                val activeCat = filteredCategories.firstOrNull { it.id == selectedCategoryId }
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                    OutlinedTextField(
                        value = activeCat?.name ?: "Select Category",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        filteredCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    selectedCategoryId = cat.id
                                    catExpanded = false
                                }
                            )
                        }
                    }
                }
                if (subCategories.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        subCategories.forEach { sub ->
                            FilterChip(
                                selected = subcategoryName == sub.name,
                                onClick = { subcategoryName = if (subcategoryName == sub.name) "" else sub.name },
                                label = { Text(sub.name) }
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = subcategoryName,
                        onValueChange = { subcategoryName = it },
                        label = { Text("Subcategory (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Account Selector
            val fromAcc = activeAccounts.firstOrNull { it.id == selectedAccountId }
            ExposedDropdownMenuBox(expanded = accExpanded, onExpandedChange = { accExpanded = it }) {
                OutlinedTextField(
                    value = fromAcc?.name ?: "Select Account",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(if (txType == TransactionType.TRANSFER) "From Account" else if (txType == TransactionType.INCOME) "Received Into Account" else "Paid From Account") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accExpanded) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = accExpanded, onDismissRequest = { accExpanded = false }) {
                    availableFromAccounts.forEach { acc ->
                        DropdownMenuItem(
                            text = { Text("${acc.name} (${acc.scope})") },
                            onClick = {
                                selectedAccountId = acc.id
                                accExpanded = false
                            }
                        )
                    }
                }
            }

            if (txType == TransactionType.TRANSFER) {
                val toAcc = activeAccounts.firstOrNull { it.id == selectedToAccountId }
                ExposedDropdownMenuBox(expanded = toAccExpanded, onExpandedChange = { toAccExpanded = it }) {
                    OutlinedTextField(
                        value = toAcc?.name ?: "Select Destination Account",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("To Account") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = toAccExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = toAccExpanded, onDismissRequest = { toAccExpanded = false }) {
                        activeAccounts.forEach { acc ->
                            DropdownMenuItem(
                                text = { Text("${acc.name} (${acc.scope})") },
                                onClick = {
                                    selectedToAccountId = acc.id
                                    toAccExpanded = false
                                }
                            )
                        }
                    }
                }
            } else {
                // Payment Method
                ExposedDropdownMenuBox(expanded = payExpanded, onExpandedChange = { payExpanded = it }) {
                    OutlinedTextField(
                        value = paymentMethod.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Payment Method") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = payExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = payExpanded, onDismissRequest = { payExpanded = false }) {
                        PaymentMethod.entries.forEach { pm ->
                            DropdownMenuItem(
                                text = { Text(pm.label) },
                                onClick = { paymentMethod = pm; payExpanded = false }
                            )
                        }
                    }
                }

                // Outstanding toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (txType == TransactionType.EXPENSE) "Mark as Outstanding Payable" else "Mark as Pending Receivable",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "Tracks due amount without affecting settled balance yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isOutstanding, onCheckedChange = { isOutstanding = it })
                }
            }

            // Party / Person / Ref
            OutlinedTextField(
                value = partyName,
                onValueChange = { partyName = it },
                label = { Text(if (txType == TransactionType.INCOME) "Customer / Source Name" else "Shop / Supplier Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Person's Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = refNumber,
                    onValueChange = { refNumber = it },
                    label = { Text("Reference #") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Additional Notes") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            // Receipt Scanner & Multi-Attachment Gallery (Zero-permission Photo Picker + Camera)
            Text("Receipts & Attachments (${attachments.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) launchCamera()
                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Receipt")
                }
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Attach Photo")
                }
            }
            if (attachments.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    attachments.forEach { path ->
                        Box(modifier = Modifier.size(84.dp)) {
                            AsyncImage(
                                model = File(path),
                                contentDescription = "Receipt attachment",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.7f))
                                    .clickable { attachments = attachments - path },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            Text(
                "Recorded by: ${existing?.createdByStaffName ?: staff.fullName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { attemptSave() },
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("tx_submit_bottom_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(if (existing != null) "Update Transaction" else "Save ${txType.label}", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { picked ->
                        val old = Calendar.getInstance().apply { timeInMillis = dateMillis }
                        val next = Calendar.getInstance().apply {
                            timeInMillis = picked
                            set(Calendar.HOUR_OF_DAY, old.get(Calendar.HOUR_OF_DAY))
                            set(Calendar.MINUTE, old.get(Calendar.MINUTE))
                        }
                        dateMillis = next.timeInMillis
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }

    if (showTimePicker) {
        val cal = remember(dateMillis) { Calendar.getInstance().apply { timeInMillis = dateMillis } }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = prefs.use24HourTime
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    dateMillis = Calendar.getInstance().apply {
                        timeInMillis = dateMillis
                        set(Calendar.HOUR_OF_DAY, timeState.hour)
                        set(Calendar.MINUTE, timeState.minute)
                    }.timeInMillis
                    showTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancel") } }
        )
    }

    if (pendingDuplicateTx != null) {
        AlertDialog(
            onDismissRequest = { pendingDuplicateTx = null },
            title = { Text("Possible Duplicate Detected", fontWeight = FontWeight.Bold) },
            text = { Text("Found $pendingDuplicateCount similar transaction(s) with the same title and amount within 24 hours. Save anyway?") },
            confirmButton = {
                Button(onClick = {
                    val tx = pendingDuplicateTx ?: return@Button
                    pendingDuplicateTx = null
                    onSave(tx, false)
                }) { Text("Save Anyway") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDuplicateTx = null }) { Text("Review") }
            }
        )
    }
}

@Composable
fun TransactionDetailDialog(
    tx: TransactionEntity,
    category: CategoryEntity?,
    account: FinancialAccountEntity?,
    toAccount: FinancialAccountEntity?,
    staff: StaffMemberEntity,
    prefs: AppPreferences,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMarkPaid: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var showConfirmDelete by remember { mutableStateOf(false) }
    val canDelete = staff.role == StaffRole.ADMIN.name || staff.canDeleteTransactions
    val attachments = tx.attachmentsList()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(tx.title, fontWeight = FontWeight.Bold)
                Text(
                    "${tx.scope} • ${tx.type}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    MoneyFormatter.formatCents(tx.amountCents, prefs.currency),
                    style = MoneyStyleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                DetailRow("Date", MoneyFormatter.formatDateTime(tx.dateEpochMillis, prefs.dateFormatPattern, prefs.use24HourTime))
                if (tx.type == TransactionType.TRANSFER.name) {
                    DetailRow("Route", "${account?.name ?: "-"} → ${toAccount?.name ?: "-"}")
                } else {
                    DetailRow("Category", listOfNotNull(category?.name, tx.subcategoryName.ifBlank { null }).joinToString(" / ").ifBlank { "-" })
                    DetailRow("Account", account?.name ?: "-")
                    DetailRow("Payment", runCatching { PaymentMethod.valueOf(tx.paymentMethod).label }.getOrDefault(tx.paymentMethod))
                }
                if (tx.partyName.isNotBlank()) DetailRow("Party / Shop", tx.partyName)
                if (tx.personName.isNotBlank()) DetailRow("Person", tx.personName)
                if (tx.referenceNumber.isNotBlank()) DetailRow("Reference", tx.referenceNumber)
                if (tx.description.isNotBlank()) DetailRow("Description", tx.description)
                if (tx.notes.isNotBlank()) DetailRow("Notes", tx.notes)
                if (tx.isOutstanding) DetailRow("Status", "Outstanding / Unpaid")
                DetailRow("Recorded by", tx.createdByStaffName)
                if (tx.updatedByStaffName.isNotBlank()) DetailRow("Last edited by", tx.updatedByStaffName)

                if (attachments.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Receipts (${attachments.size})", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        attachments.forEach { path ->
                            AsyncImage(
                                model = File(path),
                                contentDescription = "Receipt photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(92.dp).clip(RoundedCornerShape(10.dp))
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        val text = buildString {
                            appendLine("*${tx.type}: ${tx.title}*")
                            appendLine("Amount: ${MoneyFormatter.formatCents(tx.amountCents, prefs.currency)}")
                            appendLine("Date: ${MoneyFormatter.formatDate(tx.dateEpochMillis, prefs.dateFormatPattern)}")
                            if (category != null) appendLine("Category: ${category.name}")
                            if (tx.partyName.isNotBlank()) appendLine("Party: ${tx.partyName}")
                            if (tx.referenceNumber.isNotBlank()) appendLine("Ref: ${tx.referenceNumber}")
                            appendLine("_${prefs.whatsappSignature}_")
                        }
                        ExportEngine.shareTextViaWhatsApp(context, text)
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                    OutlinedButton(onClick = onDuplicate, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                }
                if (tx.isOutstanding) {
                    Button(onClick = onMarkPaid, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mark as Settled / Paid")
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canDelete) {
                    TextButton(
                        onClick = { showConfirmDelete = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Delete")
                    }
                }
                Button(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )

    if (showConfirmDelete) {
        ConfirmDeleteDialog(
            title = "Delete Transaction?",
            message = "This will permanently remove '${tx.title}' (${MoneyFormatter.formatCents(tx.amountCents, prefs.currency)}) and recalculate all balances.",
            onConfirm = {
                showConfirmDelete = false
                onDelete()
            },
            onDismiss = { showConfirmDelete = false }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
