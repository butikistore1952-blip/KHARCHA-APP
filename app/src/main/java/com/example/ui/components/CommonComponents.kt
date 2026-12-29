package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.FinancialAccountEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.CurrencyOption
import com.example.data.model.FinanceScope
import com.example.data.model.ScopeFilter
import com.example.data.model.TransactionType
import com.example.data.repo.CategoryBreakdown
import com.example.data.repo.MonthlyPoint
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.MoneyStyleSmall
import com.example.util.MoneyFormatter

@Composable
fun ScopeSegmentedSwitch(
    selected: ScopeFilter,
    allowPersonal: Boolean,
    allowBusiness: Boolean,
    onSelect: (ScopeFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val options = buildList {
        if (allowPersonal && allowBusiness) add(ScopeFilter.ALL)
        if (allowPersonal) add(ScopeFilter.PERSONAL)
        if (allowBusiness) add(ScopeFilter.BUSINESS)
    }
    if (options.size <= 1) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                val isSelected = selected == option
                val bgColor by animateColorAsState(
                    targetValue = when {
                        !isSelected -> Color.Transparent
                        option == ScopeFilter.BUSINESS -> financeColors.businessAccent
                        else -> MaterialTheme.colorScheme.primary
                    },
                    label = "scope_bg"
                )
                val fgColor = when {
                    isSelected && option == ScopeFilter.BUSINESS -> Color.White
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val icon = when (option) {
                    ScopeFilter.ALL -> Icons.Default.Public
                    ScopeFilter.PERSONAL -> Icons.Default.Person
                    ScopeFilter.BUSINESS -> Icons.Default.BusinessCenter
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .height(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(bgColor)
                        .clickable { onSelect(option) }
                        .testTag("scope_tab_${option.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = fgColor)
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = fgColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun TransactionListRow(
    tx: TransactionEntity,
    category: CategoryEntity?,
    account: FinancialAccountEntity?,
    toAccount: FinancialAccountEntity?,
    currency: CurrencyOption,
    datePattern: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val isIncome = tx.type == TransactionType.INCOME.name
    val isTransfer = tx.type == TransactionType.TRANSFER.name
    val badgeColor = when {
        isTransfer -> financeColors.transfer
        isIncome -> financeColors.income
        else -> Color(category?.colorHex ?: 0xFFC63D2FL)
    }
    val amountColor = when {
        isTransfer -> financeColors.transfer
        isIncome -> financeColors.income
        else -> financeColors.expense
    }
    val prefix = when {
        isTransfer -> ""
        isIncome -> "+"
        else -> "-"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("tx_row_${tx.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isTransfer) Icons.AutoMirrored.Filled.CompareArrows
                    else IconMapper.iconFor(category?.iconKey),
                    contentDescription = tx.title,
                    tint = badgeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (tx.scope == FinanceScope.BUSINESS.name) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(financeColors.businessAccent.copy(alpha = 0.14f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                "BIZ",
                                style = MaterialTheme.typography.labelSmall,
                                color = financeColors.businessAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (tx.isOutstanding) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(financeColors.warning.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                "DUE",
                                style = MaterialTheme.typography.labelSmall,
                                color = financeColors.warning,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                val subtitle = if (isTransfer) {
                    "${account?.name ?: "Account"} → ${toAccount?.name ?: "Account"}"
                } else {
                    val catText = category?.name ?: tx.type.lowercase().replaceFirstChar { it.uppercase() }
                    val partyText = if (tx.partyName.isNotBlank()) " • ${tx.partyName}" else ""
                    "$catText$partyText"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${MoneyFormatter.formatDate(tx.dateEpochMillis, datePattern)} • ${tx.createdByStaffName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$prefix${MoneyFormatter.formatCents(tx.amountCents, currency)}",
                style = MoneyStyleSmall,
                color = amountColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun IncomeExpenseBarChart(
    points: List<MonthlyPoint>,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    if (points.all { it.incomeCents == 0L && it.expenseCents == 0L }) {
        EmptyStateCard(
            title = "No monthly data yet",
            subtitle = "Add income and expenses to see your 6-month trend.",
            modifier = modifier
        )
        return
    }

    val maxVal = points.maxOf { maxOf(it.incomeCents, it.expenseCents) }.coerceAtLeast(1L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = financeColors.income, label = "Income")
            LegendDot(color = financeColors.expense, label = "Expenses")
        }
        Spacer(Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            val h = size.height
            val w = size.width
            val step = w / points.size.coerceAtLeast(1)
            val barW = (step * 0.28f).coerceAtLeast(6.dp.toPx())
            val gap = 4.dp.toPx()

            // Horizontal guide lines
            for (i in 0..3) {
                val gy = h * (i / 3f)
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            points.forEachIndexed { idx, pt ->
                val centerX = step * idx + step / 2f
                val incH = (pt.incomeCents.toFloat() / maxVal.toFloat()) * (h - 6.dp.toPx())
                val expH = (pt.expenseCents.toFloat() / maxVal.toFloat()) * (h - 6.dp.toPx())

                if (pt.incomeCents > 0L) {
                    drawRoundRect(
                        color = financeColors.income,
                        topLeft = Offset(centerX - barW - gap / 2f, h - incH),
                        size = Size(barW, incH.coerceAtLeast(4f)),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
                if (pt.expenseCents > 0L) {
                    drawRoundRect(
                        color = financeColors.expense,
                        topLeft = Offset(centerX + gap / 2f, h - expH),
                        size = Size(barW, expH.coerceAtLeast(4f)),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            points.forEach { pt ->
                Text(pt.label, style = MaterialTheme.typography.labelSmall, color = labelColor)
            }
        }
    }
}

@Composable
fun CategoryDonutChart(
    items: List<CategoryBreakdown>,
    currency: CurrencyOption,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        EmptyStateCard(
            title = "No category spending yet",
            subtitle = "Recorded expenses will automatically break down by category.",
            modifier = modifier
        )
        return
    }
    val total = items.sumOf { it.amountCents }.coerceAtLeast(1L)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(116.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(116.dp)) {
                var startAngle = -90f
                val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Butt)
                items.forEach { item ->
                    val sweep = (item.amountCents.toFloat() / total.toFloat()) * 360f
                    drawArc(
                        color = Color(item.colorHex),
                        startAngle = startAngle,
                        sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                        useCenter = false,
                        style = stroke
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    MoneyFormatter.formatCentsCompact(total, currency),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.take(5).forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(item.colorHex))
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        item.name,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${item.percentage.toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Inbox,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
