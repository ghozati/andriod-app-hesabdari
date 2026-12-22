package com.example.ui.reports

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.ServiceEntity
import com.example.data.model.TransactionEntity
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BorderLight
import com.example.ui.theme.CardBackground
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryGreenLight
import com.example.ui.theme.PrimaryOrange
import com.example.ui.theme.PrimaryOrangeLight
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextMedium
import com.example.ui.util.CurrencyFormatter
import com.example.ui.util.JalaliCalendar

private data class DrillDownSheetData(
    val title: String,
    val subtitle: String,
    val totalAmount: Double,
    val accentColor: Color,
    val transactions: List<TransactionEntity>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    transactions: List<TransactionEntity>,
    services: List<ServiceEntity>,
    categories: List<CategoryEntity>,
    bankAccounts: List<BankAccountEntity>,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    var periodMode by remember { mutableStateOf(ReportPeriodMode.ALL_TIME) }
    var selectedYearMonthKey by remember { mutableIntStateOf(JalaliCalendar.currentYearMonthKey()) }
    var bankFilter by remember { mutableStateOf<BankFilterMode>(BankFilterMode.All) }

    var drillDownData by remember { mutableStateOf<DrillDownSheetData?>(null) }
    var showPdfSheet by remember { mutableStateOf(false) }

    val filter = remember(periodMode, selectedYearMonthKey, bankFilter) {
        ReportFilter(
            periodMode = periodMode,
            selectedYearMonthKey = selectedYearMonthKey,
            bankFilter = bankFilter
        )
    }

    val report = remember(transactions, services, categories, bankAccounts, filter) {
        ReportEngine.buildReport(
            transactions = transactions,
            services = services,
            categories = categories,
            banks = bankAccounts,
            filter = filter
        )
    }

    Scaffold(
        containerColor = AppBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Surface(
                color = CardBackground,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("reports_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "بازگشت",
                                tint = TextDark
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "گزارش‌گیری جامع مالی",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextDark
                            )
                            Text(
                                text = "تحلیل دقیق خدمات، بانک‌ها، دسته‌ها و ماهانه",
                                fontSize = 11.sp,
                                color = TextMedium
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showPdfSheet = true },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFFFEE2E2),
                                contentColor = Color(0xFFDC2626)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("reports_pdf_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "خروجی PDF",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = {
                                val summaryText = ReportEngine.exportTextSummary(report)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, summaryText)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "اشتراک‌گذاری گزارش مالی"))
                            },
                            modifier = Modifier.testTag("reports_share_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "اشتراک‌گذاری متنی",
                                tint = PrimaryGreen
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Global Filters Card (Time Scope + Jalali Month Picker + Bank Filter)
            item {
                Spacer(modifier = Modifier.height(6.dp))
                GlobalReportFiltersCard(
                    periodMode = periodMode,
                    selectedYearMonthKey = selectedYearMonthKey,
                    availableMonths = report.availableMonths,
                    bankAccounts = bankAccounts,
                    bankFilter = bankFilter,
                    onPeriodChange = { newMode ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        periodMode = newMode
                    },
                    onMonthSelect = { ym ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        selectedYearMonthKey = ym
                    },
                    onBankFilterChange = { bf ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        bankFilter = bf
                    }
                )
            }

            // 1.5 Quick PDF Export Banner
            item {
                Surface(
                    onClick = { showPdfSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFFF1F2),
                    border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_pdf_banner_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFFEE2E2)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "دریافت گزارش PDF قابل دانلود",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF881337)
                                )
                                Text(
                                    text = "تراکنش‌های بانکی، همه خدمات، درآمدها، هزینه‌ها و صورت‌حساب مغازه",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF9F1239)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFDC2626)
                        ) {
                            Text(
                                text = "ساخت PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 2. 5 Report Sub-Tabs
            item {
                ReportCategoryTabStrip(
                    selectedTab = selectedTab,
                    onSelectTab = { idx ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        selectedTab = idx
                    }
                )
            }

            // 3. Selected Tab Content
            item {
                when (selectedTab) {
                    0 -> OverviewReportSection(
                        report = report,
                        categories = categories,
                        onEditTransaction = onEditTransaction
                    )
                    1 -> ServicesReportSection(
                        report = report,
                        onInspectService = { item ->
                            drillDownData = DrillDownSheetData(
                                title = item.title,
                                subtitle = "${CurrencyFormatter.formatNumber(item.count)} بار انجام شده • میانگین ${CurrencyFormatter.format(item.averageAmount)}",
                                totalAmount = item.totalAmount,
                                accentColor = Color(0xFF7E22CE),
                                transactions = item.transactions
                            )
                        }
                    )
                    2 -> CategoriesReportSection(
                        report = report,
                        categories = categories,
                        onInspectCategory = { item ->
                            drillDownData = DrillDownSheetData(
                                title = item.categoryName,
                                subtitle = "${CurrencyFormatter.formatNumber(item.count)} تراکنش شخصی",
                                totalAmount = item.totalAmount,
                                accentColor = Color(item.colorHex),
                                transactions = item.transactions
                            )
                        },
                        onEditTransaction = onEditTransaction
                    )
                    3 -> BanksReportSection(
                        report = report,
                        onSelectBankFilter = { newBankFilter ->
                            bankFilter = newBankFilter
                        },
                        onInspectBank = { bankItem ->
                            drillDownData = DrillDownSheetData(
                                title = bankItem.bankName,
                                subtitle = "واریزی: +${CurrencyFormatter.format(bankItem.periodInflow)} • برداشت: −${CurrencyFormatter.format(bankItem.periodOutflow)}",
                                totalAmount = bankItem.currentRealBalance ?: bankItem.periodNet,
                                accentColor = PrimaryGreen,
                                transactions = bankItem.transactions
                            )
                        }
                    )
                    4 -> MonthlyReportSection(
                        report = report,
                        onOpenSpecificMonth = { ym ->
                            selectedYearMonthKey = ym
                            periodMode = ReportPeriodMode.MONTHLY
                            selectedTab = 0
                        }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }

    // Drill-Down Bottom Sheet for Service / Category / Bank details
    drillDownData?.let { sheetInfo ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { drillDownData = null },
            sheetState = sheetState,
            containerColor = CardBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sheetInfo.title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = sheetInfo.subtitle,
                            fontSize = 11.sp,
                            color = TextMedium
                        )
                    }
                    IconButton(onClick = { drillDownData = null }) {
                        Icon(Icons.Default.Close, contentDescription = "بستن", tint = TextMedium)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = sheetInfo.accentColor.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("جمع کل:", fontSize = 12.sp, color = TextDark, fontWeight = FontWeight.Medium)
                        Text(
                            text = CurrencyFormatter.format(sheetInfo.totalAmount),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = sheetInfo.accentColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (sheetInfo.transactions.isEmpty()) {
                    Text(
                        text = "تراکنشی در این بخش ثبت نشده است.",
                        fontSize = 12.sp,
                        color = TextMedium,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sheetInfo.transactions, key = { it.id }) { tx ->
                            val catName = categories.find { it.id == tx.categoryId }?.name
                            CompactReportTxRow(
                                tx = tx,
                                categoryName = catName,
                                onClick = {
                                    drillDownData = null
                                    onEditTransaction(tx)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPdfSheet) {
        PdfExportSheet(
            report = report,
            categories = categories,
            services = services,
            bankAccounts = bankAccounts,
            onDismiss = { showPdfSheet = false }
        )
    }
}

@Composable
private fun GlobalReportFiltersCard(
    periodMode: ReportPeriodMode,
    selectedYearMonthKey: Int,
    availableMonths: List<JalaliMonthOption>,
    bankAccounts: List<BankAccountEntity>,
    bankFilter: BankFilterMode,
    onPeriodChange: (ReportPeriodMode) -> Unit,
    onMonthSelect: (Int) -> Unit,
    onBankFilterChange: (BankFilterMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardBackground,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Period Modes Row
            Text(
                text = "بازه زمانی گزارش",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextMedium
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReportPeriodMode.entries.forEach { mode ->
                    val selected = periodMode == mode
                    FilterPill(
                        label = mode.label,
                        selected = selected,
                        activeColor = PrimaryGreen,
                        activeBg = PrimaryGreenLight,
                        onClick = { onPeriodChange(mode) },
                        testTag = "period_${mode.name}"
                    )
                }
            }

            // Jalali Month Selector when Monthly mode is active
            if (periodMode == ReportPeriodMode.MONTHLY && availableMonths.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "انتخاب ماه شمسی",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableMonths.forEach { m ->
                        val selected = selectedYearMonthKey == m.yearMonthKey
                        FilterPill(
                            label = "${m.label} (${CurrencyFormatter.formatNumber(m.transactionCount)})",
                            selected = selected,
                            activeColor = Color(0xFF2563EB),
                            activeBg = Color(0xFFEFF6FF),
                            onClick = { onMonthSelect(m.yearMonthKey) },
                            testTag = "month_${m.yearMonthKey}"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bank Filter Row
            Text(
                text = "تفکیک بانک",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextMedium
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterPill(
                    label = "همه بانک‌ها",
                    selected = bankFilter is BankFilterMode.All,
                    activeColor = PrimaryOrange,
                    activeBg = PrimaryOrangeLight,
                    onClick = { onBankFilterChange(BankFilterMode.All) },
                    testTag = "bank_filter_all"
                )

                bankAccounts.forEach { bank ->
                    val selected = bankFilter is BankFilterMode.Specific && bankFilter.bankId == bank.id
                    FilterPill(
                        label = bank.name,
                        selected = selected,
                        activeColor = PrimaryOrange,
                        activeBg = PrimaryOrangeLight,
                        onClick = { onBankFilterChange(BankFilterMode.Specific(bank.id, bank.name)) },
                        testTag = "bank_filter_${bank.id}"
                    )
                }

                FilterPill(
                    label = "بدون بانک مشخص",
                    selected = bankFilter is BankFilterMode.Unassigned,
                    activeColor = PrimaryOrange,
                    activeBg = PrimaryOrangeLight,
                    onClick = { onBankFilterChange(BankFilterMode.Unassigned) },
                    testTag = "bank_filter_unassigned"
                )
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    activeColor: Color,
    activeBg: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) activeBg else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, if (selected) activeColor else BorderLight),
        modifier = Modifier.testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) activeColor else TextMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

private data class ReportTabSpec(
    val index: Int,
    val title: String,
    val icon: ImageVector
)

@Composable
private fun ReportCategoryTabStrip(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val tabs = listOf(
        ReportTabSpec(0, "واریزی و برداشت", Icons.Default.PieChart),
        ReportTabSpec(1, "خدمات", Icons.Default.Build),
        ReportTabSpec(2, "هزینه و درآمد شخصی", Icons.Default.Category),
        ReportTabSpec(3, "بانک‌ها", Icons.Default.AccountBalance),
        ReportTabSpec(4, "ماهانه", Icons.Default.CalendarMonth)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { tab ->
            val selected = selectedTab == tab.index
            Surface(
                onClick = { onSelectTab(tab.index) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) PrimaryGreen else CardBackground,
                shadowElevation = if (selected) 3.dp else 1.dp,
                modifier = Modifier.testTag("report_tab_${tab.index}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (selected) Color.White else TextMedium,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tab.title,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White else TextDark
                    )
                }
            }
        }
    }
}
