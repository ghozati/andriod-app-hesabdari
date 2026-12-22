package com.example.ui.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEntity
import com.example.data.model.TransactionEntity
import com.example.ui.components.FintechCard
import com.example.ui.theme.BorderLight
import com.example.ui.theme.CardBackground
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryGreenLight
import com.example.ui.theme.PrimaryOrange
import com.example.ui.theme.PrimaryOrangeLight
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMedium
import com.example.ui.theme.WarningYellowBg
import com.example.ui.theme.WarningYellowBorder
import com.example.ui.theme.WarningYellowText
import com.example.ui.util.CurrencyFormatter
import com.example.ui.util.JalaliCalendar
import java.util.Locale

// ==================== TAB 0: OVERVIEW & DEPOSITS / WITHDRAWALS ====================
@Composable
fun OverviewReportSection(
    report: ComprehensiveReport,
    categories: List<CategoryEntity>,
    onEditTransaction: (TransactionEntity) -> Unit
) {
    val overview = report.overview
    var cashFlowFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Inflows only, 2 = Outflows only
    var showAllOverviewTx by remember { mutableStateOf(false) }

    val displayedTransactions = remember(overview.filteredTransactions, cashFlowFilter) {
        when (cashFlowFilter) {
            1 -> overview.filteredTransactions.filter { it.type != TransactionEntity.TYPE_SERVICE && it.isIncoming }
            2 -> overview.filteredTransactions.filter { it.type != TransactionEntity.TYPE_SERVICE && !it.isIncoming }
            else -> overview.filteredTransactions
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 2x2 KPI Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ReportKpiCard(
                title = "مجموع واریزی‌ها",
                value = "+${CurrencyFormatter.format(overview.totalInflow)}",
                subtitle = "${CurrencyFormatter.formatNumber(overview.inflowCount)} تراکنش ورودی",
                accentColor = PrimaryGreen,
                bgTint = PrimaryGreenLight,
                icon = Icons.Default.ArrowUpward,
                modifier = Modifier.weight(1f)
            )
            ReportKpiCard(
                title = "مجموع برداشت‌ها",
                value = "−${CurrencyFormatter.format(overview.totalOutflow)}",
                subtitle = "${CurrencyFormatter.formatNumber(overview.outflowCount)} تراکنش خروجی",
                accentColor = PrimaryOrange,
                bgTint = PrimaryOrangeLight,
                icon = Icons.Default.ArrowDownward,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val netPositive = overview.netCashFlow >= 0
            ReportKpiCard(
                title = "خالص جریان نقدی",
                value = CurrencyFormatter.format(overview.netCashFlow),
                subtitle = if (netPositive) "ورودی بیشتر از خروجی" else "خروجی بیشتر از ورودی",
                accentColor = if (netPositive) Color(0xFF047857) else Color(0xFFDC2626),
                bgTint = if (netPositive) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                icon = Icons.Default.SwapHoriz,
                modifier = Modifier.weight(1f)
            )
            ReportKpiCard(
                title = "خدمات ثبت‌شده",
                value = CurrencyFormatter.format(overview.totalServicesValue),
                subtitle = "${CurrencyFormatter.formatNumber(overview.servicesCount)} خدمت (غیربانکی)",
                accentColor = Color(0xFF7E22CE),
                bgTint = Color(0xFFF3E8FF),
                icon = Icons.Default.Build,
                modifier = Modifier.weight(1f)
            )
        }

        // Monthly Chart (when monthly history is available)
        if (report.monthlyReport.isNotEmpty()) {
            FintechCard(elevation = 2.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "نمودار مقایسه واریزی، برداشت و خدمات",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Text(
                        text = "روی هر ماه بزنید تا جزئیات دقیق آن نمایش داده شود",
                        fontSize = 11.sp,
                        color = TextMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    MonthlyCashFlowBarChart(
                        months = report.monthlyReport,
                        showServicesBar = report.filter.bankFilter is BankFilterMode.All
                    )
                }
            }
        }

        // Shop vs Personal vs Transfer Breakdown Card
        FintechCard(elevation = 2.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "تفکیک واریزی و برداشت بر اساس نوع",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Spacer(modifier = Modifier.height(12.dp))

                TypeFlowSummaryRow(
                    icon = Icons.Default.Storefront,
                    title = "حساب مغازه",
                    tint = PrimaryGreen,
                    inflow = overview.shopInflow,
                    outflow = overview.shopOutflow,
                    extraInfo = "تسویه‌شده: ${CurrencyFormatter.format(overview.shopClearedOutflow)} • منتظر: ${CurrencyFormatter.format(overview.shopPendingOutflow)}"
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0xFFF1F5F9))

                TypeFlowSummaryRow(
                    icon = Icons.Default.Person,
                    title = "حساب شخصی",
                    tint = Color(0xFF2563EB),
                    inflow = overview.personalInflow,
                    outflow = overview.personalOutflow,
                    extraInfo = null
                )

                if (overview.transferInflow > 0 || overview.transferOutflow > 0) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0xFFF1F5F9))
                    TypeFlowSummaryRow(
                        icon = Icons.Default.SwapHoriz,
                        title = "انتقال بین حساب‌ها",
                        tint = Color(0xFF64748B),
                        inflow = overview.transferInflow,
                        outflow = overview.transferOutflow,
                        extraInfo = null
                    )
                }
            }
        }

        // Filterable Transactions List (All / Inflows / Outflows)
        FintechCard(elevation = 2.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ریز واریزی‌ها و برداشت‌ها",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Text(
                        text = "${CurrencyFormatter.formatNumber(displayedTransactions.size)} مورد",
                        fontSize = 11.sp,
                        color = TextMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF1F5F9))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        0 to "همه",
                        1 to "واریزی‌ها (+)",
                        2 to "برداشت‌ها (−)"
                    ).forEach { (idx, label) ->
                        val selected = cashFlowFilter == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) CardBackground else Color.Transparent)
                                .clickable { cashFlowFilter = idx }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    selected && idx == 1 -> PrimaryGreen
                                    selected && idx == 2 -> PrimaryOrange
                                    selected -> TextDark
                                    else -> TextMedium
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (displayedTransactions.isEmpty()) {
                    ReportEmptyNotice(
                        icon = Icons.Default.ReceiptLong,
                        title = "تراکنشی در این فیلتر یافت نشد",
                        subtitle = "بازه زمانی یا بانک انتخاب‌شده را تغییر دهید."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val visibleList = if (showAllOverviewTx) displayedTransactions else displayedTransactions.take(40)
                        visibleList.forEach { tx ->
                            val catName = categories.find { it.id == tx.categoryId }?.name
                            CompactReportTxRow(
                                tx = tx,
                                categoryName = catName,
                                onClick = { onEditTransaction(tx) }
                            )
                        }
                        if (displayedTransactions.size > 40) {
                            OutlinedButton(
                                onClick = { showAllOverviewTx = !showAllOverviewTx },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .testTag("overview_toggle_all_tx_btn")
                            ) {
                                Text(
                                    text = if (showAllOverviewTx) {
                                        "نمایش خلاصه (۴۰ مورد اول)"
                                    } else {
                                        "نمایش همه ${CurrencyFormatter.formatNumber(displayedTransactions.size)} تراکنش"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== TAB 1: SERVICES (OVERALL & ITEMIZED) ====================
@Composable
fun ServicesReportSection(
    report: ComprehensiveReport,
    onInspectService: (ServiceBreakdownItem) -> Unit
) {
    val svc = report.servicesReport
    val servicePurple = Color(0xFF7E22CE)
    val servicePurpleLight = Color(0xFFF3E8FF)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (report.filter.bankFilter !is BankFilterMode.All) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFEFF6FF),
                border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = Color(0xFF2563EB),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "خدمات مغازه گردش بانکی ندارند و مستقل از فیلتر بانک بر اساس دوره زمانی نمایش داده می‌شوند.",
                        fontSize = 11.sp,
                        color = Color(0xFF1E3A8A),
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // Overall Services Card
        FintechCard(elevation = 2.5.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(servicePurpleLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = null,
                                tint = servicePurple,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "گزارش کلی خدمات مغازه",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(
                                text = "${CurrencyFormatter.formatNumber(svc.totalCount)} بار خدمت ثبت شده در این دوره",
                                fontSize = 11.sp,
                                color = TextMedium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = CurrencyFormatter.format(svc.totalValue),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = servicePurple
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF8FAFC))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("میانگین هر خدمت", fontSize = 10.sp, color = TextMedium)
                        Text(
                            text = CurrencyFormatter.format(svc.averagePerService),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                    }
                    Column {
                        Text("تسویه شده رسمی", fontSize = 10.sp, color = TextMedium)
                        Text(
                            text = "${CurrencyFormatter.format(svc.clearedValue)} (${CurrencyFormatter.formatNumber(svc.clearedCount)})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryGreen
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("منتظر تسویه", fontSize = 10.sp, color = TextMedium)
                        Text(
                            text = "${CurrencyFormatter.format(svc.pendingValue)} (${CurrencyFormatter.formatNumber(svc.pendingCount)})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryOrange
                        )
                    }
                }

                if (svc.totalValue > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val clearedProgress = (svc.clearedValue / svc.totalValue).toFloat().coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { clearedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = PrimaryGreen,
                        trackColor = PrimaryOrangeLight,
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${String.format(Locale.US, "%.0f", clearedProgress * 100)}% از مبلغ کل خدمات تسویه رسمی شده است",
                        fontSize = 10.sp,
                        color = TextMedium
                    )
                }
            }
        }

        // Monthly Services Trend Chart
        if (svc.monthlyTrend.isNotEmpty()) {
            FintechCard(elevation = 2.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "روند ماهانه ارزش خدمات",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SingleSeriesMonthlyBarChart(
                        points = svc.monthlyTrend,
                        barColor = servicePurple
                    )
                }
            }
        }

        // Item-by-Item Services Breakdown
        FintechCard(elevation = 2.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "گزارش تک‌به‌تک خدمات",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Text(
                        text = "${CurrencyFormatter.formatNumber(svc.items.size)} نوع خدمت",
                        fontSize = 11.sp,
                        color = TextMedium
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (svc.items.isEmpty()) {
                    ReportEmptyNotice(
                        icon = Icons.Default.Build,
                        title = "خدمتی در این بازه زمانی ثبت نشده است",
                        subtitle = "از تب خدمات یا دکمه + می‌توانید خدمات انجام‌شده برای مغازه را ثبت کنید."
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        svc.items.forEachIndexed { idx, item ->
                            Surface(
                                onClick = { onInspectService(item) },
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFFAF8FF),
                                border = BorderStroke(1.dp, Color(0xFFE9D5FF)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(servicePurple),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = CurrencyFormatter.formatNumber(idx + 1),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = item.title,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextDark
                                                )
                                                Text(
                                                    text = "${CurrencyFormatter.formatNumber(item.count)} بار • میانگین ${CurrencyFormatter.format(item.averageAmount)}",
                                                    fontSize = 10.sp,
                                                    color = TextMedium
                                                )
                                            }
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = CurrencyFormatter.format(item.totalAmount),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = servicePurple
                                            )
                                            Text(
                                                text = "${String.format(Locale.US, "%.1f", item.sharePercent)}% از کل",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TextMedium
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    LinearProgressIndicator(
                                        progress = { (item.sharePercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = servicePurple,
                                        trackColor = Color(0xFFEDE9FE),
                                        strokeCap = StrokeCap.Round
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (item.clearedAmount > 0) {
                                                Text(
                                                    text = "تسویه: ${CurrencyFormatter.format(item.clearedAmount)}",
                                                    fontSize = 10.sp,
                                                    color = PrimaryGreen,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                            if (item.pendingAmount > 0) {
                                                Text(
                                                    text = "منتظر: ${CurrencyFormatter.format(item.pendingAmount)}",
                                                    fontSize = 10.sp,
                                                    color = PrimaryOrange,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                        Text(
                                            text = "مشاهده سوابق ❯",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = servicePurple
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== TAB 2: PERSONAL CATEGORIES ====================
@Composable
fun CategoriesReportSection(
    report: ComprehensiveReport,
    categories: List<CategoryEntity> = emptyList(),
    onInspectCategory: (CategoryBreakdownItem) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit
) {
    val cat = report.categoriesReport
    var selectedFlowMode by remember { mutableIntStateOf(0) } // 0 = Both, 1 = Expenses, 2 = Incomes
    var showAllExpenses by remember { mutableStateOf(false) }
    var showAllIncomes by remember { mutableStateOf(false) }
    val categoryNameMap = remember(categories) { categories.associate { it.id to it.name } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Summary KPI Row (clickable to switch mode)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ReportKpiCard(
                title = "هزینه‌های شخصی",
                value = "−${CurrencyFormatter.format(cat.totalPersonalExpense)}",
                subtitle = "${CurrencyFormatter.formatNumber(cat.expenseCount)} تراکنش هزینه",
                accentColor = PrimaryOrange,
                bgTint = PrimaryOrangeLight,
                icon = Icons.Default.ArrowDownward,
                modifier = Modifier
                    .weight(1f)
                    .clickable { selectedFlowMode = if (selectedFlowMode == 1) 0 else 1 }
            )
            ReportKpiCard(
                title = "درآمدها و واریزی شخصی",
                value = "+${CurrencyFormatter.format(cat.totalPersonalIncome)}",
                subtitle = "${CurrencyFormatter.formatNumber(cat.incomeCount)} تراکنش درآمد",
                accentColor = PrimaryGreen,
                bgTint = PrimaryGreenLight,
                icon = Icons.Default.ArrowUpward,
                modifier = Modifier
                    .weight(1f)
                    .clickable { selectedFlowMode = if (selectedFlowMode == 2) 0 else 2 }
            )
        }

        // Net Personal Balance Card
        val personalNet = cat.totalPersonalIncome - cat.totalPersonalExpense
        val netPos = personalNet >= 0
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (netPos) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
            border = BorderStroke(1.dp, if (netPos) Color(0xFFA7F3D0) else Color(0xFFFECACA)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تراز خالص شخصی (درآمد منهای هزینه)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextDark
                )
                Text(
                    text = "${if (netPos) "+" else ""}${CurrencyFormatter.format(personalNet)}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (netPos) Color(0xFF047857) else Color(0xFFDC2626)
                )
            }
        }

        // Filter Toggle: All / Expenses / Incomes
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF1F5F9),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0 to "همه (${CurrencyFormatter.formatNumber(cat.expenseCount + cat.incomeCount)})",
                    1 to "هزینه‌ها (${CurrencyFormatter.formatNumber(cat.expenseCount)})",
                    2 to "درآمدها (${CurrencyFormatter.formatNumber(cat.incomeCount)})"
                ).forEach { (idx, label) ->
                    val selected = selectedFlowMode == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) CardBackground else Color.Transparent)
                            .clickable { selectedFlowMode = idx }
                            .testTag("cat_flow_mode_$idx")
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                selected && idx == 1 -> PrimaryOrange
                                selected && idx == 2 -> PrimaryGreen
                                selected -> TextDark
                                else -> TextMedium
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // ============ EXPENSES SECTION ============
        if (selectedFlowMode == 0 || selectedFlowMode == 1) {
            if (cat.uncategorizedCount > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WarningYellowBg,
                    border = BorderStroke(1.dp, WarningYellowBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = WarningYellowText,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${CurrencyFormatter.formatNumber(cat.uncategorizedCount)} هزینه شخصی به مبلغ ${CurrencyFormatter.format(cat.uncategorizedExpense)} هنوز دسته‌بندی نشده‌اند. با لمس آن می‌توانید دسته‌بندی را مشخص کنید.",
                            fontSize = 11.sp,
                            color = WarningYellowText,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            // Donut Chart for Expenses
            if (cat.expenseItems.isNotEmpty()) {
                FintechCard(elevation = 2.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "نمودار سهم دسته‌بندی‌های هزینه شخصی",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        DonutBreakdownChart(
                            segments = cat.expenseItems.map {
                                DonutSegment(
                                    label = it.categoryName.replace(" ⚠️", ""),
                                    amount = it.totalAmount,
                                    sharePercent = it.sharePercent,
                                    color = Color(it.colorHex)
                                )
                            },
                            centerTitle = "جمع هزینه‌ها",
                            centerValue = CurrencyFormatter.format(cat.totalPersonalExpense)
                        )
                    }
                }
            }

            // Expense Category Breakdown Cards
            FintechCard(elevation = 2.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "تفکیک هزینه‌ها بر اساس دسته‌بندی",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryOrange
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (cat.expenseItems.isEmpty()) {
                        ReportEmptyNotice(
                            icon = Icons.Default.Category,
                            title = "هزینه شخصی در این بازه ثبت نشده است",
                            subtitle = "با ثبت تراکنش‌های شخصی و تخصیص دسته‌بندی، آمار دقیق در اینجا نمایش داده می‌شود."
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            cat.expenseItems.forEach { item ->
                                CategoryBreakdownRowCard(
                                    item = item,
                                    shareSuffix = "کل هزینه شخصی",
                                    onClick = { onInspectCategory(item) }
                                )
                            }
                        }
                    }
                }
            }

            // Full Browsable List of Expense Transactions
            if (cat.expenseTransactions.isNotEmpty()) {
                FintechCard(elevation = 2.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "لیست کامل هزینه‌های شخصی",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryOrange
                            )
                            Text(
                                text = "${CurrencyFormatter.formatNumber(cat.expenseTransactions.size)} مورد",
                                fontSize = 11.sp,
                                color = TextMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val listToShow = if (showAllExpenses) cat.expenseTransactions else cat.expenseTransactions.take(25)
                            listToShow.forEach { tx ->
                                CompactReportTxRow(
                                    tx = tx,
                                    categoryName = tx.categoryId?.let { categoryNameMap[it] },
                                    onClick = { onEditTransaction(tx) }
                                )
                            }
                            if (cat.expenseTransactions.size > 25) {
                                OutlinedButton(
                                    onClick = { showAllExpenses = !showAllExpenses },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("categories_toggle_all_expenses_btn")
                                ) {
                                    Text(
                                        text = if (showAllExpenses) {
                                            "نمایش خلاصه (۲۵ مورد اول)"
                                        } else {
                                            "نمایش همه ${CurrencyFormatter.formatNumber(cat.expenseTransactions.size)} هزینه"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryOrange
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ============ INCOMES SECTION ============
        if (selectedFlowMode == 0 || selectedFlowMode == 2) {
            if (cat.incomeItems.size > 1) {
                FintechCard(elevation = 2.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "نمودار سهم دسته‌بندی‌های درآمد شخصی",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        DonutBreakdownChart(
                            segments = cat.incomeItems.map {
                                DonutSegment(
                                    label = it.categoryName,
                                    amount = it.totalAmount,
                                    sharePercent = it.sharePercent,
                                    color = Color(it.colorHex)
                                )
                            },
                            centerTitle = "جمع درآمدها",
                            centerValue = CurrencyFormatter.format(cat.totalPersonalIncome)
                        )
                    }
                }
            }

            if (cat.incomeItems.isNotEmpty()) {
                FintechCard(elevation = 2.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "تفکیک درآمدها بر اساس دسته‌بندی",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryGreen
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            cat.incomeItems.forEach { item ->
                                CategoryBreakdownRowCard(
                                    item = item,
                                    shareSuffix = "کل درآمد شخصی",
                                    onClick = { onInspectCategory(item) }
                                )
                            }
                        }
                    }
                }
            }

            FintechCard(elevation = 2.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "لیست کامل درآمدها و واریزی‌های شخصی",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryGreen
                        )
                        Text(
                            text = "${CurrencyFormatter.formatNumber(cat.incomeCount)} مورد",
                            fontSize = 11.sp,
                            color = TextMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (cat.incomeTransactions.isEmpty()) {
                        ReportEmptyNotice(
                            icon = Icons.Default.ArrowUpward,
                            title = "درآمد یا واریزی شخصی در این بازه ثبت نشده است",
                            subtitle = "تراکنش‌های ورودی شخصی در این لیست نمایش داده می‌شوند."
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val listToShow = if (showAllIncomes) cat.incomeTransactions else cat.incomeTransactions.take(25)
                            listToShow.forEach { tx ->
                                CompactReportTxRow(
                                    tx = tx,
                                    categoryName = tx.categoryId?.let { categoryNameMap[it] },
                                    onClick = { onEditTransaction(tx) }
                                )
                            }
                            if (cat.incomeTransactions.size > 25) {
                                OutlinedButton(
                                    onClick = { showAllIncomes = !showAllIncomes },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("categories_toggle_all_incomes_btn")
                                ) {
                                    Text(
                                        text = if (showAllIncomes) {
                                            "نمایش خلاصه (۲۵ مورد اول)"
                                        } else {
                                            "نمایش همه ${CurrencyFormatter.formatNumber(cat.incomeTransactions.size)} درآمد"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownRowCard(
    item: CategoryBreakdownItem,
    shareSuffix: String,
    onClick: () -> Unit
) {
    val itemColor = Color(item.colorHex)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, BorderLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(itemColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = item.categoryName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = "${CurrencyFormatter.formatNumber(item.count)} تراکنش",
                            fontSize = 10.sp,
                            color = TextMedium
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.format(item.totalAmount),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextDark
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", item.sharePercent)}% $shareSuffix",
                        fontSize = 10.sp,
                        color = itemColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { (item.sharePercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = itemColor,
                trackColor = Color(0xFFF1F5F9),
                strokeCap = StrokeCap.Round
            )
        }
    }
}

// ==================== TAB 3: BANKS BREAKDOWN ====================
@Composable
fun BanksReportSection(
    report: ComprehensiveReport,
    onSelectBankFilter: (BankFilterMode) -> Unit,
    onInspectBank: (BankBreakdownItem) -> Unit
) {
    val banksRep = report.banksReport
    val maxTurnOver = remember(banksRep.items) {
        banksRep.items.maxOfOrNull { maxOf(it.periodInflow, it.periodOutflow) }?.coerceAtLeast(1.0) ?: 1.0
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Total Bank Summary Card
        FintechCard(elevation = 2.5.dp) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "گزارش تفکیکی حساب‌های بانکی",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = "جمع کل موجودی فعلی همه بانک‌ها",
                            fontSize = 11.sp,
                            color = TextMedium
                        )
                    }
                    Text(
                        text = CurrencyFormatter.format(banksRep.totalCurrentRealBalance),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = PrimaryGreen
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF8FAFC))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("کل واریزی دوره", fontSize = 10.sp, color = TextMedium)
                        Text(
                            text = "+${CurrencyFormatter.format(banksRep.totalPeriodInflow)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryGreen
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("کل برداشت دوره", fontSize = 10.sp, color = TextMedium)
                        Text(
                            text = "−${CurrencyFormatter.format(banksRep.totalPeriodOutflow)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryOrange
                        )
                    }
                }
            }
        }

        if (banksRep.items.isEmpty()) {
            FintechCard(elevation = 1.dp) {
                Box(modifier = Modifier.padding(20.dp)) {
                    ReportEmptyNotice(
                        icon = Icons.Default.AccountBalance,
                        title = "حساب بانکی یا تراکنشی ثبت نشده است",
                        subtitle = "در تب بانک‌ها حساب‌های خود را تعریف کنید تا مقایسه دقیق نمایش داده شود."
                    )
                }
            }
        } else {
            banksRep.items.forEach { bankItem ->
                val isCurrentlyFiltered = when (val bf = report.filter.bankFilter) {
                    is BankFilterMode.Specific -> bf.bankId == bankItem.bankId
                    BankFilterMode.Unassigned -> bankItem.bankId == null
                    BankFilterMode.All -> false
                }

                FintechCard(
                    elevation = 2.dp,
                    border = if (isCurrentlyFiltered) BorderStroke(1.5.dp, PrimaryGreen) else null
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(PrimaryGreenLight),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalance,
                                        contentDescription = null,
                                        tint = PrimaryGreen,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = bankItem.bankName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextDark
                                    )
                                    if (bankItem.currentRealBalance != null) {
                                        Text(
                                            text = "موجودی فعلی: ${CurrencyFormatter.format(bankItem.currentRealBalance)}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PrimaryGreen
                                        )
                                    } else {
                                        Text(
                                            text = "بدون حساب بانکی متصل",
                                            fontSize = 11.sp,
                                            color = TextMedium
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (bankItem.periodNet >= 0) PrimaryGreenLight else PrimaryOrangeLight
                            ) {
                                Text(
                                    text = "تراز: ${CurrencyFormatter.format(bankItem.periodNet)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (bankItem.periodNet >= 0) PrimaryGreen else PrimaryOrange,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Comparative Inflow & Outflow Progress Bars
                        Text(
                            text = "واریزی: +${CurrencyFormatter.format(bankItem.periodInflow)} (${CurrencyFormatter.formatNumber(bankItem.inflowCount)})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = PrimaryGreen
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (bankItem.periodInflow / maxTurnOver).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = PrimaryGreen,
                            trackColor = Color(0xFFF1F5F9),
                            strokeCap = StrokeCap.Round
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "برداشت: −${CurrencyFormatter.format(bankItem.periodOutflow)} (${CurrencyFormatter.formatNumber(bankItem.outflowCount)})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = PrimaryOrange
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (bankItem.periodOutflow / maxTurnOver).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = PrimaryOrange,
                            trackColor = Color(0xFFF1F5F9),
                            strokeCap = StrokeCap.Round
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Shop vs Personal inside this bank
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFF8FAFC))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "مغازه: +${CurrencyFormatter.format(bankItem.shopInflow, false)} / −${CurrencyFormatter.format(bankItem.shopOutflow, false)}",
                                fontSize = 10.sp,
                                color = TextMedium
                            )
                            Text(
                                text = "شخصی: +${CurrencyFormatter.format(bankItem.personalInflow, false)} / −${CurrencyFormatter.format(bankItem.personalOutflow, false)}",
                                fontSize = 10.sp,
                                color = TextMedium
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Action Buttons: Inspect Transactions + Focus Global Filter
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { onInspectBank(bankItem) },
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF1F5F9),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.ReceiptLong,
                                        contentDescription = null,
                                        tint = TextDark,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "ریز تراکنش‌ها (${CurrencyFormatter.formatNumber(bankItem.transactions.size)})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextDark
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    val target = if (isCurrentlyFiltered) {
                                        BankFilterMode.All
                                    } else if (bankItem.bankId != null) {
                                        BankFilterMode.Specific(bankItem.bankId, bankItem.bankName)
                                    } else {
                                        BankFilterMode.Unassigned
                                    }
                                    onSelectBankFilter(target)
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isCurrentlyFiltered) PrimaryGreen else PrimaryGreenLight,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.FilterAlt,
                                        contentDescription = null,
                                        tint = if (isCurrentlyFiltered) Color.White else PrimaryGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isCurrentlyFiltered) "حذف فیلتر بانک" else "فیلتر کل گزارش‌ها",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrentlyFiltered) Color.White else PrimaryGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== TAB 4: MONTHLY LEDGER ====================
@Composable
fun MonthlyReportSection(
    report: ComprehensiveReport,
    onOpenSpecificMonth: (Int) -> Unit
) {
    val months = report.monthlyReport

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (months.isNotEmpty()) {
            FintechCard(elevation = 2.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "نمودار عملکرد ماه‌به‌ماه (تقویم شمسی)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MonthlyCashFlowBarChart(
                        months = months,
                        showServicesBar = report.filter.bankFilter is BankFilterMode.All
                    )
                }
            }
        }

        if (months.isEmpty()) {
            FintechCard(elevation = 1.dp) {
                Box(modifier = Modifier.padding(20.dp)) {
                    ReportEmptyNotice(
                        icon = Icons.Default.CalendarMonth,
                        title = "داده ماهانه‌ای یافت نشد",
                        subtitle = "پس از ثبت تراکنش‌ها، جدول مقایسه ماهانه در اینجا شکل می‌گیرد."
                    )
                }
            }
        } else {
            months.forEach { m ->
                FintechCard(elevation = 2.dp) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEFF6FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = Color(0xFF2563EB),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = m.monthLabel,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextDark
                                    )
                                    Text(
                                        text = "${CurrencyFormatter.formatNumber(m.transactionCount)} تراکنش ثبت‌شده",
                                        fontSize = 10.sp,
                                        color = TextMedium
                                    )
                                }
                            }

                            Surface(
                                onClick = { onOpenSpecificMonth(m.yearMonthKey) },
                                shape = RoundedCornerShape(8.dp),
                                color = PrimaryGreenLight
                            ) {
                                Text(
                                    text = "تحلیل این ماه ❯",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryGreen,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFF8FAFC))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("واریزی (${m.inflowCount})", fontSize = 10.sp, color = TextMedium)
                                Text(
                                    text = "+${CurrencyFormatter.format(m.totalInflow)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryGreen
                                )
                            }
                            Column {
                                Text("برداشت (${m.outflowCount})", fontSize = 10.sp, color = TextMedium)
                                Text(
                                    text = "−${CurrencyFormatter.format(m.totalOutflow)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryOrange
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("خالص ماه", fontSize = 10.sp, color = TextMedium)
                                Text(
                                    text = CurrencyFormatter.format(m.netCashFlow),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (m.netCashFlow >= 0) Color(0xFF047857) else Color(0xFFDC2626)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "🛠️ خدمات: ${CurrencyFormatter.format(m.servicesValue)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF7E22CE)
                            )
                            Text(
                                text = "👤 هزینه شخصی: ${CurrencyFormatter.format(m.personalExpense)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==================== SHARED HELPER COMPOSABLES ====================

@Composable
fun ReportKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    bgTint: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    FintechCard(elevation = 2.dp, modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(bgTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = TextMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TypeFlowSummaryRow(
    icon: ImageVector,
    title: String,
    tint: Color,
    inflow: Double,
    outflow: Double,
    extraInfo: String?
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "+${CurrencyFormatter.format(inflow, false)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryGreen
                )
                Text(
                    text = "−${CurrencyFormatter.format(outflow, false)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryOrange
                )
            }
        }
        if (extraInfo != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = extraInfo, fontSize = 10.sp, color = TextMedium)
        }
    }
}

@Composable
fun CompactReportTxRow(
    tx: TransactionEntity,
    categoryName: String?,
    onClick: () -> Unit
) {
    val isService = tx.type == TransactionEntity.TYPE_SERVICE
    val jDate = remember(tx.date) { JalaliCalendar.fromTimestamp(tx.date) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, BorderLight),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tx.notes.ifBlank {
                            when (tx.type) {
                                TransactionEntity.TYPE_SHOP -> "تراکنش مغازه"
                                TransactionEntity.TYPE_PERSONAL -> "تراکنش شخصی"
                                TransactionEntity.TYPE_SERVICE -> "خدمت مغازه"
                                else -> "انتقال"
                            }
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (tx.isCleared) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "تسویه شده",
                            tint = PrimaryGreen,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(jDate.formatDateTime())
                        if (!tx.bankName.isNullOrBlank() && !isService) {
                            append(" • ${tx.bankName}")
                        }
                        if (!categoryName.isNullOrBlank()) {
                            append(" • $categoryName")
                        }
                    },
                    fontSize = 10.sp,
                    color = TextMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = when {
                    isService -> CurrencyFormatter.format(tx.amount)
                    tx.isIncoming -> "+${CurrencyFormatter.format(tx.amount)}"
                    else -> "−${CurrencyFormatter.format(tx.amount)}"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = when {
                    isService -> Color(0xFF7E22CE)
                    tx.isIncoming -> PrimaryGreen
                    else -> PrimaryOrange
                }
            )
        }
    }
}

@Composable
fun ReportEmptyNotice(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = TextLight, modifier = Modifier.size(36.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = subtitle, fontSize = 11.sp, color = TextMedium, textAlign = TextAlign.Center)
    }
}
