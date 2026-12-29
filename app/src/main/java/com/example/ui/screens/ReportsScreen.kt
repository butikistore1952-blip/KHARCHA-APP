package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.StaffMemberEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ReportPeriod
import com.example.data.model.ReportType
import com.example.data.model.ScopeFilter
import com.example.data.model.StaffRole
import com.example.data.prefs.AppPreferences
import com.example.data.repo.FinancialReportData
import com.example.ui.ReportFilterState
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MoneyStyleMedium
import com.example.ui.theme.MoneyStyleSmall
import com.example.util.ExportEngine
import com.example.util.MoneyFormatter
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    staff: StaffMemberEntity,
    report: FinancialReportData,
    filterState: ReportFilterState,
    categories: List<CategoryEntity>,
    accounts: List<FinancialAccountEntity>,
    prefs: AppPreferences,
    onUpdateFilter: ((ReportFilterState) -> ReportFilterState) -> Unit,
    onToggleLandscape: (Boolean) -> Unit,
    onLogExport: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val financeColors = LocalFinanceColors.current
    val currency = prefs.currency
    val canExport = staff.role == StaffRole.ADMIN.name || staff.canExportReports

    var typeExpanded by remember { mutableStateOf(false) }
    var showEmailDialog by remember { mutableStateOf(false) }
    var showWhatsAppPreview by remember { mutableStateOf(false) }
    var pickCustomStart by remember { mutableStateOf(false) }
    var pickCustomEnd by remember { mutableStateOf(false) }

    fun shiftAnchor(delta: Int) {
        val cal = Calendar.getInstance().apply { timeInMillis = filterState.anchorMillis }
        when (filterState.period) {
            ReportPeriod.DAILY -> cal.add(Calendar.DAY_OF_YEAR, delta)
            ReportPeriod.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, delta)
            ReportPeriod.MONTHLY -> cal.add(Calendar.MONTH, delta)
            ReportPeriod.YEARLY -> cal.add(Calendar.YEAR, delta)
            ReportPeriod.CUSTOM -> return
        }
        onUpdateFilter { it.copy(anchorMillis = cal.timeInMillis) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Reports & Exports", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("A4 PDF, Excel XLSX, CSV, WhatsApp, Email & Printing", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Report Type + Period Controls
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                        OutlinedTextField(
                            value = filterState.reportType.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Report Type") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                            ReportType.entries.forEach { rt ->
                                DropdownMenuItem(
                                    text = { Text(rt.label) },
                                    onClick = {
                                        onUpdateFilter { it.copy(reportType = rt) }
                                        typeExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportPeriod.entries.forEach { p ->
                            FilterChip(
                                selected = filterState.period == p,
                                onClick = { onUpdateFilter { it.copy(period = p) } },
                                label = { Text(p.label) }
                            )
                        }
                    }

                    if (filterState.period != ReportPeriod.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { shiftAnchor(-1) }) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous period")
                            }
                            Text(report.periodLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { shiftAnchor(1) }) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next period")
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { pickCustomStart = true }, modifier = Modifier.weight(1f)) {
                                Text("From: ${MoneyFormatter.formatDate(report.startMillis, prefs.dateFormatPattern)}")
                            }
                            OutlinedButton(onClick = { pickCustomEnd = true }, modifier = Modifier.weight(1f)) {
                                Text("To: ${MoneyFormatter.formatDate(report.endMillis, prefs.dateFormatPattern)}")
                            }
                        }
                    }

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScopeFilter.entries.forEach { s ->
                            FilterChip(
                                selected = filterState.scopeFilter == s,
                                onClick = { onUpdateFilter { it.copy(scopeFilter = s) } },
                                label = { Text(s.label) }
                            )
                        }
                        PaymentMethod.entries.forEach { pm ->
                            FilterChip(
                                selected = filterState.paymentMethod == pm,
                                onClick = { onUpdateFilter { it.copy(paymentMethod = if (it.paymentMethod == pm) null else pm) } },
                                label = { Text(pm.label) }
                            )
                        }
                    }
                }
            }
        }

        // KPI Summary Card
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(report.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${report.periodLabel} • ${report.transactions.size} transactions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetric("Opening", MoneyFormatter.formatCents(report.openingBalanceCents, currency), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                        ReportMetric("Closing", MoneyFormatter.formatCents(report.closingBalanceCents, currency), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReportMetric("Total Income", MoneyFormatter.formatCents(report.totalIncomeCents, currency), financeColors.income, Modifier.weight(1f))
                        ReportMetric("Total Expense", MoneyFormatter.formatCents(report.totalExpenseCents, currency), financeColors.expense, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Net Savings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            MoneyFormatter.formatCents(report.netSavingsCents, currency),
                            style = MoneyStyleMedium,
                            color = if (report.netSavingsCents >= 0) financeColors.income else financeColors.expense
                        )
                    }
                }
            }
        }

        // WhatsApp, Email, Export & Print Actions
        if (canExport) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Share, Export & Print", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Landscape A4", style = MaterialTheme.typography.labelSmall)
                                Switch(checked = prefs.pdfLandscape, onCheckedChange = onToggleLandscape)
                            }
                        }
                        // WhatsApp row
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showWhatsAppPreview = true },
                                modifier = Modifier.weight(1f).testTag("whatsapp_text_share_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WhatsApp Text")
                            }
                            Button(
                                onClick = {
                                    runCatching {
                                        val pdf = ExportEngine.generatePdf(context, report, categories, accounts, prefs, prefs.pdfLandscape)
                                        ExportEngine.shareFile(context, pdf, "application/pdf", report.title, preferWhatsApp = true)
                                        onLogExport("PDF (WhatsApp)")
                                    }.onFailure { onMessage("Export error: ${it.message}") }
                                },
                                modifier = Modifier.weight(1f).testTag("whatsapp_pdf_share_btn")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WhatsApp PDF")
                            }
                        }
                        // Email & Print row
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showEmailDialog = true },
                                modifier = Modifier.weight(1f).testTag("email_report_btn")
                            ) {
                                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Email Draft")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val pdf = ExportEngine.generatePdf(context, report, categories, accounts, prefs, prefs.pdfLandscape)
                                        ExportEngine.printPdfFile(context, pdf, report.title, prefs.pdfLandscape)
                                        onLogExport("Print A4 PDF")
                                    }.onFailure { onMessage("Print error: ${it.message}") }
                                },
                                modifier = Modifier.weight(1f).testTag("print_report_btn")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print A4")
                            }
                        }
                        // PDF / Excel / CSV export row
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val pdf = ExportEngine.generatePdf(context, report, categories, accounts, prefs, prefs.pdfLandscape)
                                        ExportEngine.shareFile(context, pdf, "application/pdf", "Save or Share PDF")
                                        onLogExport("PDF")
                                    }.onFailure { onMessage("PDF error: ${it.message}") }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val xlsx = ExportEngine.generateXlsx(context, report, categories, accounts, currency)
                                        ExportEngine.shareFile(
                                            context, xlsx,
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "Save or Share Excel XLSX"
                                        )
                                        onLogExport("XLSX")
                                    }.onFailure { onMessage("XLSX error: ${it.message}") }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Excel")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val csv = ExportEngine.generateCsv(context, report, categories, accounts, currency)
                                        ExportEngine.shareFile(context, csv, "text/csv", "Save or Share CSV")
                                        onLogExport("CSV")
                                    }.onFailure { onMessage("CSV error: ${it.message}") }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("CSV")
                            }
                        }
                    }
                }
            }
        }

        // Category Breakdown Chart
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    SectionHeader(if (filterState.reportType == ReportType.INCOME) "Income Breakdown" else "Category Breakdown")
                    Spacer(Modifier.height(10.dp))
                    CategoryDonutChart(
                        items = if (filterState.reportType == ReportType.INCOME) report.incomeCategoryBreakdown else report.categoryBreakdown,
                        currency = currency
                    )
                }
            }
        }

        // Payment Methods Breakdown
        if (report.paymentMethodBreakdown.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader("Payment Methods")
                        report.paymentMethodBreakdown.forEach { (label, sum) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(label, style = MaterialTheme.typography.bodySmall)
                                Text(MoneyFormatter.formatCents(sum, currency), style = MoneyStyleSmall)
                            }
                        }
                    }
                }
            }
        }

        // Staff Activity Breakdown
        if (report.staffBreakdown.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader("Staff-wise Summary")
                        report.staffBreakdown.forEach { (name, inc, exp) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "+${MoneyFormatter.formatCentsCompact(inc, currency)} / -${MoneyFormatter.formatCentsCompact(exp, currency)}",
                                    style = MoneyStyleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Supplier / Customer Breakdown
        if (report.partyBreakdown.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader(if (filterState.reportType == ReportType.CUSTOMER) "Customer Breakdown" else "Supplier / Shop Breakdown")
                        report.partyBreakdown.take(10).forEach { (party, sum, count) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("$party ($count)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text(MoneyFormatter.formatCents(sum, currency), style = MoneyStyleSmall)
                            }
                        }
                    }
                }
            }
        }

        // Account Summary
        if (report.accountBreakdown.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionHeader("Account-wise Closing Balances")
                        report.accountBreakdown.forEach { (name, flow, closing) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text("Period net: ${MoneyFormatter.formatCents(flow, currency, showSign = true)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(MoneyFormatter.formatCents(closing, currency), style = MoneyStyleSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWhatsAppPreview) {
        val summaryText = remember(report, prefs) { ExportEngine.buildWhatsAppTextSummary(report, prefs) }
        AlertDialog(
            onDismissRequest = { showWhatsAppPreview = false },
            title = { Text("WhatsApp Report Preview", fontWeight = FontWeight.Bold) },
            text = { Text(summaryText, style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                Button(onClick = {
                    showWhatsAppPreview = false
                    ExportEngine.shareTextViaWhatsApp(context, summaryText)
                    onLogExport("WhatsApp Text")
                }) { Text("Open WhatsApp") }
            },
            dismissButton = { TextButton(onClick = { showWhatsAppPreview = false }) { Text("Cancel") } }
        )
    }

    if (showEmailDialog) {
        var recipientsText by remember { mutableStateOf(prefs.defaultEmailRecipients) }
        var subject by remember { mutableStateOf("${report.title} - ${report.periodLabel}") }
        var body by remember { mutableStateOf(ExportEngine.buildWhatsAppTextSummary(report, prefs).replace("*", "").replace("_", "")) }
        var attachPdf by remember { mutableStateOf(true) }
        var attachXlsx by remember { mutableStateOf(true) }
        var attachCsv by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showEmailDialog = false },
            title = { Text("Prepare Email Draft", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Opens your installed email app with attachments ready. Sending is confirmed in your email client.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = recipientsText,
                        onValueChange = { recipientsText = it },
                        label = { Text("Recipients (comma separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Message Preview") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = attachPdf, onCheckedChange = { attachPdf = it })
                        Text("PDF", style = MaterialTheme.typography.bodySmall)
                        Checkbox(checked = attachXlsx, onCheckedChange = { attachXlsx = it })
                        Text("Excel", style = MaterialTheme.typography.bodySmall)
                        Checkbox(checked = attachCsv, onCheckedChange = { attachCsv = it })
                        Text("CSV", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val files = mutableListOf<File>()
                    if (attachPdf) files.add(ExportEngine.generatePdf(context, report, categories, accounts, prefs, prefs.pdfLandscape))
                    if (attachXlsx) files.add(ExportEngine.generateXlsx(context, report, categories, accounts, currency))
                    if (attachCsv) files.add(ExportEngine.generateCsv(context, report, categories, accounts, currency))
                    val emails = recipientsText.split(",", ";").map { it.trim() }.filter { it.contains("@") }
                    ExportEngine.openEmailDraftWithAttachments(context, emails, subject, body, files)
                    onLogExport("Email Draft (${files.size} file(s))")
                    showEmailDialog = false
                }) { Text("Open Email App") }
            },
            dismissButton = { TextButton(onClick = { showEmailDialog = false }) { Text("Cancel") } }
        )
    }

    if (pickCustomStart) {
        val state = rememberDatePickerState(initialSelectedDateMillis = report.startMillis)
        DatePickerDialog(
            onDismissRequest = { pickCustomStart = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { s -> onUpdateFilter { it.copy(customStartMillis = s) } }
                    pickCustomStart = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickCustomStart = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }

    if (pickCustomEnd) {
        val state = rememberDatePickerState(initialSelectedDateMillis = report.endMillis)
        DatePickerDialog(
            onDismissRequest = { pickCustomEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { e -> onUpdateFilter { it.copy(customEndMillis = e) } }
                    pickCustomEnd = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickCustomEnd = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun ReportMetric(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MoneyStyleSmall, color = color, maxLines = 1)
    }
}
