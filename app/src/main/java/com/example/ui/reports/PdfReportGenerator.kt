package com.example.ui.reports

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.ServiceEntity
import com.example.data.model.TransactionEntity
import com.example.ui.util.CurrencyFormatter
import com.example.ui.util.JalaliCalendar
import java.io.File
import java.io.FileOutputStream

enum class PdfReportType(
    val title: String,
    val subtitle: String,
    val fileSlug: String,
    val accentHex: Long
) {
    ALL_TRANSACTIONS(
        title = "تمام تراکنش‌های بانکی",
        subtitle = "لیست کامل واریزی‌ها و برداشت‌های بانکی با تاریخ، ساعت، مبلغ و توضیحات",
        fileSlug = "bank_transactions",
        accentHex = 0xFF0F766EL
    ),
    ALL_SERVICES(
        title = "همه خدمات مغازه",
        subtitle = "ریز کامل خدمات ثبت‌شده، وضعیت تسویه و خلاصه تفکیکی هر خدمت",
        fileSlug = "all_services",
        accentHex = 0xFF7E22CEL
    ),
    ALL_INCOMES(
        title = "همه درآمدها و واریزی‌ها",
        subtitle = "تمامی واریزی‌های ورودی (مغازه و شخصی) با جزئیات کامل",
        fileSlug = "all_incomes",
        accentHex = 0xFF059669L
    ),
    ALL_EXPENSES(
        title = "فقط هزینه‌ها و برداشت‌ها",
        subtitle = "تمامی برداشت‌ها و مخارج خروجی (مغازه و شخصی) با جزئیات کامل",
        fileSlug = "all_expenses",
        accentHex = 0xFFEA580CL
    ),
    SHOP_SETTLEMENT(
        title = "صورت‌حساب و تسویه مغازه",
        subtitle = "گزارش واریزی‌ها، هزینه‌ها و خدمات مغازه جهت بررسی و تسویه حساب",
        fileSlug = "shop_settlement",
        accentHex = 0xFF2563EBL
    ),
    PERSONAL_SUMMARY(
        title = "گزارش هزینه‌ها و درآمدهای شخصی",
        subtitle = "خلاصه دسته‌بندی‌ها و لیست کامل تراکنش‌های شخصی (درآمد و هزینه)",
        fileSlug = "personal_summary",
        accentHex = 0xFFDB2777L
    ),
    BANK_STATEMENT(
        title = "گردش حساب بانک‌ها",
        subtitle = "موجودی واقعی، جمع واریزی/برداشت و ریز تراکنش‌های هر بانک",
        fileSlug = "bank_statement",
        accentHex = 0xFF0284C7L
    ),
    COMPREHENSIVE(
        title = "گزارش جامع کامل",
        subtitle = "نمای کلی، آمار خدمات، دسته‌بندی‌ها، بانک‌ها و لیست تمام تراکنش‌ها",
        fileSlug = "comprehensive_report",
        accentHex = 0xFF1E293BL
    )
}

data class PdfKpiItem(
    val label: String,
    val value: String,
    val isPositive: Boolean? = null
)

data class PdfTableRow(
    val index: Int,
    val jalaliDate: String,
    val time: String,
    val typeAndCategory: String,
    val bankOrStatus: String,
    val amountText: String,
    val isIncoming: Boolean?,
    val description: String
)

data class PdfTableModel(
    val type: PdfReportType,
    val title: String,
    val subtitle: String,
    val periodLabel: String,
    val bankLabel: String,
    val generatedAt: String,
    val kpis: List<PdfKpiItem>,
    val summaryLines: List<String>,
    val rows: List<PdfTableRow>,
    val totalFooterLabel: String,
    val totalFooterValue: String,
    val fileSlug: String,
    val rowCount: Int
)

object PdfReportGenerator {

    private fun periodLabelOf(report: ComprehensiveReport): String {
        return when (report.filter.periodMode) {
            ReportPeriodMode.ALL_TIME -> "کل تاریخچه"
            ReportPeriodMode.MONTHLY -> "ماه ${JalaliCalendar.formatYearMonthKey(report.filter.selectedYearMonthKey)}"
            ReportPeriodMode.TODAY -> "امروز (${JalaliCalendar.todayFullDateWithWeekday()})"
            ReportPeriodMode.LAST_7_DAYS -> "۷ روز اخیر"
            ReportPeriodMode.LAST_30_DAYS -> "۳۰ روز اخیر"
        }
    }

    private fun bankLabelOf(report: ComprehensiveReport): String {
        return when (val bf = report.filter.bankFilter) {
            BankFilterMode.All -> "همه بانک‌ها"
            is BankFilterMode.Specific -> bf.bankName
            BankFilterMode.Unassigned -> "بدون بانک مشخص"
        }
    }

    /**
     * Pure-Kotlin helper that builds the table model for any PDF preset.
     * Kept free of Android framework calls so it can be unit-tested on JVM.
     */
    fun buildTableModel(
        type: PdfReportType,
        report: ComprehensiveReport,
        categories: List<CategoryEntity>,
        services: List<ServiceEntity>,
        bankAccounts: List<BankAccountEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): PdfTableModel {
        val catMap = categories.associate { it.id to it.name }
        val bankMap = bankAccounts.associate { it.id to it.name }
        val allFiltered = report.overview.filteredTransactions.sortedByDescending { it.date }
        val nonService = allFiltered.filter { it.type != TransactionEntity.TYPE_SERVICE }
        val serviceTxs = allFiltered.filter { it.type == TransactionEntity.TYPE_SERVICE }

        val periodLabel = periodLabelOf(report)
        val bankLabel = bankLabelOf(report)
        val generatedAt = JalaliCalendar.fromTimestamp(nowMillis).formatShortDateTime()

        fun resolveTypeLabel(tx: TransactionEntity): String {
            return when (tx.type) {
                TransactionEntity.TYPE_SERVICE -> {
                    val (title, _) = ReportEngine.resolveServiceTitle(tx, services)
                    "خدمت: $title"
                }
                TransactionEntity.TYPE_SHOP -> if (tx.isIncoming) "واریزی مغازه" else "برداشت مغازه"
                TransactionEntity.TYPE_TRANSFER -> if (tx.isIncoming) "انتقال ورودی" else "انتقال خروجی"
                TransactionEntity.TYPE_PERSONAL -> {
                    val catName = tx.categoryId?.let { catMap[it] }
                    val base = if (tx.isIncoming) "درآمد شخصی" else "هزینه شخصی"
                    if (catName != null) "$base ($catName)" else base
                }
                else -> if (tx.isIncoming) "واریزی" else "برداشت"
            }
        }

        fun resolveBankOrStatus(tx: TransactionEntity): String {
            if (tx.type == TransactionEntity.TYPE_SERVICE || tx.type == TransactionEntity.TYPE_SHOP) {
                val status = if (tx.isCleared) "تسویه‌شده" else "در انتظار"
                val bank = tx.bankName ?: tx.bankId?.let { bankMap[it] }
                return if (!bank.isNullOrBlank() && tx.type != TransactionEntity.TYPE_SERVICE) {
                    "$bank • $status"
                } else {
                    status
                }
            }
            return tx.bankName ?: tx.bankId?.let { bankMap[it] } ?: "نامشخص"
        }

        fun toRow(idx: Int, tx: TransactionEntity): PdfTableRow {
            val jDate = JalaliCalendar.fromTimestamp(tx.date)
            val sign = when {
                tx.type == TransactionEntity.TYPE_SERVICE -> ""
                tx.isIncoming -> "+"
                else -> "−"
            }
            val desc = tx.notes.trim().ifEmpty { "—" }
            return PdfTableRow(
                index = idx + 1,
                jalaliDate = jDate.formatShortDate(),
                time = jDate.formatTime(),
                typeAndCategory = resolveTypeLabel(tx),
                bankOrStatus = resolveBankOrStatus(tx),
                amountText = "$sign${CurrencyFormatter.format(tx.amount, withCurrency = false)}",
                isIncoming = if (tx.type == TransactionEntity.TYPE_SERVICE) null else tx.isIncoming,
                description = desc
            )
        }

        return when (type) {
            PdfReportType.ALL_TRANSACTIONS -> {
                val inflow = nonService.filter { it.isIncoming }.sumOf { it.amount }
                val outflow = nonService.filter { !it.isIncoming }.sumOf { it.amount }
                val net = inflow - outflow
                PdfTableModel(
                    type = type,
                    title = type.title,
                    subtitle = type.subtitle,
                    periodLabel = periodLabel,
                    bankLabel = bankLabel,
                    generatedAt = generatedAt,
                    kpis = listOf(
                        PdfKpiItem("تعداد تراکنش", "${CurrencyFormatter.formatNumber(nonService.size)} مورد"),
                        PdfKpiItem("مجموع واریزی", "+${CurrencyFormatter.format(inflow)}", true),
                        PdfKpiItem("مجموع برداشت", "−${CurrencyFormatter.format(outflow)}", false),
                        PdfKpiItem("خالص", CurrencyFormatter.format(net), net >= 0)
                    ),
                    summaryLines = emptyList(),
                    rows = nonService.mapIndexed { i, tx -> toRow(i, tx) },
                    totalFooterLabel = "خالص کل تراکنش‌های بانکی:",
                    totalFooterValue = CurrencyFormatter.format(net),
                    fileSlug = type.fileSlug,
                    rowCount = nonService.size
                )
            }

            PdfReportType.ALL_SERVICES -> {
                val svcReport = report.servicesReport
                val summaryLines = svcReport.items.take(15).map { item ->
                    "• ${item.title}: ${CurrencyFormatter.formatNumber(item.count)} بار — جمع ${CurrencyFormatter.format(item.totalAmount)} (میانگین ${CurrencyFormatter.format(item.averageAmount)})"
                }
                PdfTableModel(
                    type = type,
                    title = type.title,
                    subtitle = type.subtitle,
                    periodLabel = periodLabel,
                    bankLabel = bankLabel,
                    generatedAt = generatedAt,
                    kpis = listOf(
                        PdfKpiItem("تعداد کل خدمات", "${CurrencyFormatter.formatNumber(svcReport.totalCount)} مورد"),
                        PdfKpiItem("ارزش کل خدمات", CurrencyFormatter.format(svcReport.totalValue), true),
                        PdfKpiItem("تسویه‌شده", CurrencyFormatter.format(svcReport.clearedValue), true),
                        PdfKpiItem("در انتظار تسویه", CurrencyFormatter.format(svcReport.pendingValue), false)
                    ),
                    summaryLines = summaryLines,
                    rows = serviceTxs.mapIndexed { i, tx -> toRow(i, tx) },
                    totalFooterLabel = "مجموع ارزش همه خدمات:",
                    totalFooterValue = CurrencyFormatter.format(svcReport.totalValue),
                    fileSlug = type.fileSlug,
                    rowCount = serviceTxs.size
                )
            }

            PdfReportType.ALL_INCOMES -> {
                val incomes = nonService.filter { it.isIncoming }
                val total = incomes.sumOf { it.amount }
                val shopIn = incomes.filter { it.type == TransactionEntity.TYPE_SHOP }.sumOf { it.amount }
                val personalIn = incomes.filter { it.type == TransactionEntity.TYPE_PERSONAL }.sumOf { it.amount }
                val transferIn = incomes.filter { it.type == TransactionEntity.TYPE_TRANSFER }.sumOf { it.amount }
                val lines = buildList {
                    if (shopIn > 0) add("• واریزی مغازه: ${CurrencyFormatter.format(shopIn)}")
                    if (personalIn > 0) add("• درآمد شخصی: ${CurrencyFormatter.format(personalIn)}")
                    if (transferIn > 0) add("• انتقال ورودی: ${CurrencyFormatter.format(transferIn)}")
                }
                PdfTableModel(
                    type = type,
                    title = type.title,
                    subtitle = type.subtitle,
                    periodLabel = periodLabel,
                    bankLabel = bankLabel,
                    generatedAt = generatedAt,
                    kpis = listOf(
                        PdfKpiItem("تعداد واریزی‌ها", "${CurrencyFormatter.formatNumber(incomes.size)} مورد"),
                        PdfKpiItem("جمع کل درآمدها", "+${CurrencyFormatter.format(total)}", true),
                        PdfKpiItem("واریزی مغازه", CurrencyFormatter.format(shopIn), true),
                        PdfKpiItem("درآمد شخصی", CurrencyFormatter.format(personalIn), true)
                    ),
                    summaryLines = lines,
                    rows = incomes.mapIndexed { i, tx -> toRow(i, tx) },
                    totalFooterLabel = "مجموع کل درآمدها و واریزی‌ها:",
                    totalFooterValue = "+${CurrencyFormatter.format(total)}",
                    fileSlug = type.fileSlug,
                    rowCount = incomes.size
                )
            }

            PdfReportType.ALL_EXPENSES -> {
                val expenses = nonService.filter { !it.isIncoming }
                val total = expenses.sumOf { it.amount }
                val shopOut = expenses.filter { it.type == TransactionEntity.TYPE_SHOP }.sumOf { it.amount }
                val personalOut = expenses.filter { it.type == TransactionEntity.TYPE_PERSONAL }.sumOf { it.amount }
                val transferOut = expenses.filter { it.type == TransactionEntity.TYPE_TRANSFER }.sumOf { it.amount }
                val lines = buildList {
                    if (shopOut > 0) add("• هزینه مغازه: ${CurrencyFormatter.format(shopOut)}")
                    if (personalOut > 0) add("• هزینه شخصی: ${CurrencyFormatter.format(personalOut)}")
                    if (transferOut > 0) add("• انتقال خروجی: ${CurrencyFormatter.format(transferOut)}")
                }
                PdfTableModel(
                    type = type,
                    title = type.title,
                    subtitle = type.subtitle,
                    periodLabel = periodLabel,
                    bankLabel = bankLabel,
                    generatedAt = generatedAt,
                    kpis = listOf(
                        PdfKpiItem("تعداد برداشت‌ها", "${CurrencyFormatter.formatNumber(expenses.size)} مورد"),
                        PdfKpiItem("جمع کل هزینه‌ها", "−${CurrencyFormatter.format(total)}", false),
                        PdfKpiItem("هزینه مغازه", CurrencyFormatter.format(shopOut), false),
                        PdfKpiItem("هزینه شخصی", CurrencyFormatter.format(personalOut), false)
                    ),
                    summaryLines = lines,
                    rows = expenses.mapIndexed { i, tx -> toRow(i, tx) },
                    totalFooterLabel = "مجموع کل هزینه‌ها و برداشت‌ها:",
                    totalFooterValue = "−${CurrencyFormatter.format(total)}",
                    fileSlug = type.fileSlug,
                    rowCount = expenses.size
                )
            }

            PdfReportType.SHOP_SETTLEMENT -> {
                val shopItems = allFiltered.filter {
                    it.type == TransactionEntity.TYPE_SHOP || it.type == TransactionEntity.TYPE_SERVICE
                }
                val shopIn = shopItems.filter { it.type == TransactionEntity.TYPE_SHOP && it.isIncoming }.sumOf { it.amount }
                val shopOut = shopItems.filter { it.type == TransactionEntity.TYPE_SHOP && !it.isIncoming }.sumOf { it.amount }
                val svcTotal = shopItems.filter { it.type == TransactionEntity.TYPE_SERVICE }.sumOf { it.amount }
                val pendingCount = shopItems.count { !it.isCleared }
                val pendingShopOut = shopItems.filter { it.type == TransactionEntity.TYPE_SHOP && !it.isIncoming && !it.isCleared }.sumOf { it.amount }
                val pendingSvc = shopItems.filter { it.type == TransactionEntity.TYPE_SERVICE && !it.isCleared }.sumOf { it.amount }
                val pendingShopIn = shopItems.filter { it.type == TransactionEntity.TYPE_SHOP && it.isIncoming && !it.isCleared }.sumOf { it.amount }
                val summaryLines = listOf(
                    "• اقلام در انتظار تسویه: ${CurrencyFormatter.formatNumber(pendingCount)} مورد (هزینه: ${CurrencyFormatter.format(pendingShopOut)} | خدمات: ${CurrencyFormatter.format(pendingSvc)} | واریزی: ${CurrencyFormatter.format(pendingShopIn)})",
                    "• جمع خدمات مغازه در بازه: ${CurrencyFormatter.format(svcTotal)}"
                )
                PdfTableModel(
                    type = type,
                    title = type.title,
                    subtitle = type.subtitle,
                    periodLabel = periodLabel,
                    bankLabel = bankLabel,
                    generatedAt = generatedAt,
                    kpis = listOf(
                        PdfKpiItem("تعداد اقلام مغازه", "${CurrencyFormatter.formatNumber(shopItems.size)} مورد"),
                        PdfKpiItem("واریزی مغازه", "+${CurrencyFormatter.format(shopIn)}", true),
                        PdfKpiItem("هزینه مغازه", "−${CurrencyFormatter.format(shopOut)}", false),
                        PdfKpiItem("خدمات مغازه", CurrencyFormatter.format(svcTotal))
                    ),
                    summaryLines = summaryLines,
                    rows = shopItems.mapIndexed { i, tx -> toRow(i, tx) },
                    totalFooterLabel = "جمع هزینه + خدمات مغازه:",
                    totalFooterValue = CurrencyFormatter.format(shopOut + svcTotal),
                    fileSlug = type.fileSlug,
                    rowCount = shopItems.size
                )
            }

            PdfReportType.PERSONAL_SUMMARY -> {
                val cat = report.categoriesReport
                val personalAll = allFiltered.filter { it.type == TransactionEntity.TYPE_PERSONAL }
                val net = cat.totalPersonalIncome - cat.totalPersonalExpense
                val lines = buildList {
                    cat.expenseItems.take(12).forEach { item ->
                        add("• هزینه — ${item.categoryName.replace(" ⚠️", "")}: ${CurrencyFormatter.format(item.totalAmount)} (${CurrencyFormatter.formatNumber(item.count)} مورد)")
                    }
                    cat.incomeItems.take(8).forEach { item ->
                        add("• درآمد — ${item.categoryName}: ${CurrencyFormatter.format(item.totalAmount)} (${CurrencyFormatter.formatNumber(item.count)} مورد)")
                    }
                }
                PdfTableModel(
                    type = type,
                    title = type.title,
                    subtitle = type.subtitle,
                    periodLabel = periodLabel,
                    bankLabel = bankLabel,
                    generatedAt = generatedAt,
                    kpis = listOf(
                        PdfKpiItem("کل تراکنش شخصی", "${CurrencyFormatter.formatNumber(personalAll.size)} مورد"),
                        PdfKpiItem("درآمد شخصی", "+${CurrencyFormatter.format(cat.totalPersonalIncome)}", true),
                        PdfKpiItem("هزینه شخصی", "−${CurrencyFormatter.format(cat.totalPersonalExpense)}", false),
                        PdfKpiItem("تراز شخصی", CurrencyFormatter.format(net), net >= 0)
                    ),
                    summaryLines = lines,
                    rows = personalAll.mapIndexed { i, tx -> toRow(i, tx) },
                    totalFooterLabel = "تراز خالص شخصی (درآمد − هزینه):",
                    totalFooterValue = CurrencyFormatter.format(net),
                    fileSlug = type.fileSlug,
                    rowCount = personalAll.size
                )
            }

            PdfReportType.BANK_STATEMENT -> {
                val bReport = report.banksReport
                val lines = bReport.items.map { b ->
                    val realStr = b.currentRealBalance?.let { " | موجودی فعلی: ${CurrencyFormatter.format(it)}" } ?: ""
                    "• ${b.bankName}: واریزی +${CurrencyFormatter.format(b.periodInflow)} | برداشت −${CurrencyFormatter.format(b.periodOutflow)}$realStr"
                }
                val net = bReport.totalPeriodInflow - bReport.totalPeriodOutflow
                PdfTableModel(
                    type = type,
                    title = type.title,
                    subtitle = type.subtitle,
                    periodLabel = periodLabel,
                    bankLabel = bankLabel,
                    generatedAt = generatedAt,
                    kpis = listOf(
                        PdfKpiItem("موجودی کل بانک‌ها", CurrencyFormatter.format(bReport.totalCurrentRealBalance), true),
                        PdfKpiItem("واریزی بازه", "+${CurrencyFormatter.format(bReport.totalPeriodInflow)}", true),
                        PdfKpiItem("برداشت بازه", "−${CurrencyFormatter.format(bReport.totalPeriodOutflow)}", false),
                        PdfKpiItem("خالص بازه", CurrencyFormatter.format(net), net >= 0)
                    ),
                    summaryLines = lines,
                    rows = nonService.mapIndexed { i, tx -> toRow(i, tx) },
                    totalFooterLabel = "مجموع موجودی فعلی بانک‌ها:",
                    totalFooterValue = CurrencyFormatter.format(bReport.totalCurrentRealBalance),
                    fileSlug = type.fileSlug,
                    rowCount = nonService.size
                )
            }

            PdfReportType.COMPREHENSIVE -> {
                val ov = report.overview
                val lines = buildList {
                    add("• حساب مغازه — واریزی: ${CurrencyFormatter.format(ov.shopInflow)} | برداشت: ${CurrencyFormatter.format(ov.shopOutflow)} | خدمات: ${CurrencyFormatter.format(ov.totalServicesValue)}")
                    add("• حساب شخصی — درآمد: ${CurrencyFormatter.format(ov.personalInflow)} | هزینه: ${CurrencyFormatter.format(ov.personalOutflow)}")
                    if (ov.transferInflow > 0 || ov.transferOutflow > 0) {
                        add("• انتقال بین حساب‌ها — ورودی: ${CurrencyFormatter.format(ov.transferInflow)} | خروجی: ${CurrencyFormatter.format(ov.transferOutflow)}")
                    }
                    report.servicesReport.items.take(6).forEach { s ->
                        add("• خدمت ${s.title}: ${CurrencyFormatter.formatNumber(s.count)} بار (${CurrencyFormatter.format(s.totalAmount)})")
                    }
                    report.categoriesReport.expenseItems.take(6).forEach { c ->
                        add("• دسته ${c.categoryName.replace(" ⚠️", "")}: ${CurrencyFormatter.format(c.totalAmount)}")
                    }
                }
                PdfTableModel(
                    type = type,
                    title = type.title,
                    subtitle = type.subtitle,
                    periodLabel = periodLabel,
                    bankLabel = bankLabel,
                    generatedAt = generatedAt,
                    kpis = listOf(
                        PdfKpiItem("مجموع واریزی", "+${CurrencyFormatter.format(ov.totalInflow)}", true),
                        PdfKpiItem("مجموع برداشت", "−${CurrencyFormatter.format(ov.totalOutflow)}", false),
                        PdfKpiItem("خالص نقدی", CurrencyFormatter.format(ov.netCashFlow), ov.netCashFlow >= 0),
                        PdfKpiItem("ارزش خدمات", CurrencyFormatter.format(ov.totalServicesValue))
                    ),
                    summaryLines = lines,
                    rows = allFiltered.mapIndexed { i, tx -> toRow(i, tx) },
                    totalFooterLabel = "خالص جریان نقدی (${CurrencyFormatter.formatNumber(allFiltered.size)} مورد):",
                    totalFooterValue = CurrencyFormatter.format(ov.netCashFlow),
                    fileSlug = type.fileSlug,
                    rowCount = allFiltered.size
                )
            }
        }
    }

    /**
     * Generates a multi-page A4 RTL Persian PDF in app cacheDir/reports/.
     * Returns Pair(file, userFriendlyFileName).
     */
    fun generatePdfFile(
        context: Context,
        type: PdfReportType,
        report: ComprehensiveReport,
        categories: List<CategoryEntity>,
        services: List<ServiceEntity>,
        bankAccounts: List<BankAccountEntity>
    ): Pair<File, String> {
        val model = buildTableModel(type, report, categories, services, bankAccounts)
        val now = JalaliCalendar.fromTimestamp(System.currentTimeMillis())
        val stamp = "${now.year}${now.month.toString().padStart(2, '0')}${now.day.toString().padStart(2, '0')}_${now.hour.toString().padStart(2, '0')}${now.minute.toString().padStart(2, '0')}"
        val displayName = "ShopLedger_${model.fileSlug}_$stamp.pdf"

        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outputFile = File(reportsDir, displayName)

        // A4 Portrait at 72 DPI: 595 x 842 pt
        val pageWidth = 595
        val pageHeight = 842
        val marginH = 26f
        val marginTop = 26f
        val footerReserve = 34f
        val contentWidth = pageWidth - (marginH * 2) // 543 pt
        val contentLeft = marginH
        val contentRight = pageWidth - marginH

        // Column widths right-to-left (sum = 543 pt)
        val wIndex = 24f
        val wDate = 58f
        val wTime = 34f
        val wType = 84f
        val wBank = 74f
        val wAmount = 80f
        val wDesc = contentWidth - (wIndex + wDate + wTime + wType + wBank + wAmount) // 189 pt

        val xIndex = contentRight - wIndex
        val xDate = xIndex - wDate
        val xTime = xDate - wTime
        val xType = xTime - wType
        val xBank = xType - wBank
        val xAmount = xBank - wAmount
        val xDesc = contentLeft

        val accentInt = type.accentHex.toInt()
        val darkText = Color.parseColor("#0F172A")
        val mutedText = Color.parseColor("#475569")
        val greenText = Color.parseColor("#047857")
        val orangeText = Color.parseColor("#C2410C")
        val borderColor = Color.parseColor("#E2E8F0")
        val stripeBg = Color.parseColor("#F8FAFC")
        val headerRowBg = Color.parseColor("#1E293B")

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
            color = borderColor
        }

        fun makeTextPaint(sizeSp: Float, colorInt: Int, bold: Boolean = false): TextPaint {
            return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = sizeSp
                color = colorInt
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
        }

        fun buildRtlLayout(text: String, paint: TextPaint, widthPx: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout {
            val safeW = widthPx.coerceAtLeast(10)
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, safeW)
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(1.5f, 1.0f)
                .setIncludePad(false)
                .build()
        }

        fun drawCell(
            canvas: Canvas,
            text: String,
            paint: TextPaint,
            left: Float,
            top: Float,
            width: Float,
            padH: Float = 4f,
            align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
        ): StaticLayout {
            val layout = buildRtlLayout(text, paint, (width - padH * 2).toInt(), align)
            canvas.save()
            canvas.translate(left + padH, top)
            layout.draw(canvas)
            canvas.restore()
            return layout
        }

        fun drawTableHeader(canvas: Canvas, y: Float): Float {
            val headerH = 24f
            bgPaint.color = headerRowBg
            canvas.drawRoundRect(
                RectF(contentLeft, y, contentRight, y + headerH),
                4f, 4f, bgPaint
            )
            val hp = makeTextPaint(7.8f, Color.WHITE, bold = true)
            val textTop = y + 7f
            drawCell(canvas, "#", hp, xIndex, textTop, wIndex, 2f, Layout.Alignment.ALIGN_CENTER)
            drawCell(canvas, "تاریخ", hp, xDate, textTop, wDate, 2f, Layout.Alignment.ALIGN_CENTER)
            drawCell(canvas, "ساعت", hp, xTime, textTop, wTime, 2f, Layout.Alignment.ALIGN_CENTER)
            drawCell(canvas, "نوع / دسته‌بندی", hp, xType, textTop, wType, 4f)
            drawCell(canvas, "بانک / وضعیت", hp, xBank, textTop, wBank, 4f)
            drawCell(canvas, "مبلغ (تومان)", hp, xAmount, textTop, wAmount, 4f, Layout.Alignment.ALIGN_CENTER)
            drawCell(canvas, "توضیحات", hp, xDesc, textTop, wDesc, 4f)
            return y + headerH
        }

        val doc = PdfDocument()

        val cellPaintNormal = makeTextPaint(7.4f, darkText)
        val cellPaintMuted = makeTextPaint(7.1f, mutedText)
        val cellPaintBold = makeTextPaint(7.4f, darkText, bold = true)
        val cellPaintGreen = makeTextPaint(7.5f, greenText, bold = true)
        val cellPaintOrange = makeTextPaint(7.5f, orangeText, bold = true)

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas
        var y = marginTop

        fun drawFooter(targetCanvas: Canvas, pNum: Int) {
            val fy = pageHeight - 24f
            strokePaint.color = borderColor
            targetCanvas.drawLine(contentLeft, fy - 4f, contentRight, fy - 4f, strokePaint)
            val fp = makeTextPaint(7f, mutedText)
            drawCell(
                targetCanvas,
                "صفحه $pNum • تولیدشده در ${model.generatedAt}",
                fp, contentLeft, fy, 260f, 0f, Layout.Alignment.ALIGN_OPPOSITE
            )
            drawCell(
                targetCanvas,
                "دفتر حسابداری مغازه — ${model.title}",
                fp, contentRight - 260f, fy, 260f, 0f, Layout.Alignment.ALIGN_NORMAL
            )
        }

        fun startNextPage() {
            drawFooter(canvas, pageNum)
            doc.finishPage(page)
            pageNum++
            pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            page = doc.startPage(pageInfo)
            canvas = page.canvas
            y = marginTop
            // Mini continuation header
            val miniPaint = makeTextPaint(8f, mutedText, bold = true)
            drawCell(canvas, "${model.title} — ${model.periodLabel} (${model.bankLabel})", miniPaint, contentLeft, y, contentWidth, 0f)
            y += 16f
            y = drawTableHeader(canvas, y)
        }

        // ---- PAGE 1 HEADER BANNER ----
        val bannerH = 62f
        bgPaint.color = accentInt
        canvas.drawRoundRect(RectF(contentLeft, y, contentRight, y + bannerH), 8f, 8f, bgPaint)

        val titlePaint = makeTextPaint(15f, Color.WHITE, bold = true)
        val subPaint = makeTextPaint(8.5f, Color.parseColor("#E2E8F0"))
        val metaPaint = makeTextPaint(7.6f, Color.WHITE, bold = true)

        drawCell(canvas, model.title, titlePaint, contentLeft + 12f, y + 10f, contentWidth - 24f, 0f)
        drawCell(canvas, model.subtitle, subPaint, contentLeft + 12f, y + 31f, contentWidth - 24f, 0f)
        drawCell(
            canvas,
            "بازه: ${model.periodLabel}   |   بانک: ${model.bankLabel}   |   تاریخ گزارش: ${model.generatedAt}",
            metaPaint, contentLeft + 12f, y + 45f, contentWidth - 24f, 0f
        )
        y += bannerH + 10f

        // ---- KPI CARDS ----
        if (model.kpis.isNotEmpty()) {
            val count = model.kpis.size
            val gap = 6f
            val cardW = (contentWidth - gap * (count - 1)) / count
            val cardH = 38f
            model.kpis.forEachIndexed { idx, kpi ->
                // Right-to-left card ordering
                val left = contentRight - ((idx + 1) * cardW) - (idx * gap)
                bgPaint.color = stripeBg
                val rect = RectF(left, y, left + cardW, y + cardH)
                canvas.drawRoundRect(rect, 5f, 5f, bgPaint)
                strokePaint.color = borderColor
                canvas.drawRoundRect(rect, 5f, 5f, strokePaint)

                val valColor = when (kpi.isPositive) {
                    true -> greenText
                    false -> orangeText
                    null -> darkText
                }
                drawCell(canvas, kpi.label, makeTextPaint(7.0f, mutedText), left, y + 6f, cardW, 6f, Layout.Alignment.ALIGN_CENTER)
                drawCell(canvas, kpi.value, makeTextPaint(8.4f, valColor, bold = true), left, y + 19f, cardW, 6f, Layout.Alignment.ALIGN_CENTER)
            }
            y += cardH + 10f
        }

        // ---- OPTIONAL SUMMARY BLOCK ----
        if (model.summaryLines.isNotEmpty()) {
            val sumText = model.summaryLines.joinToString("\n")
            val sumPaint = makeTextPaint(7.6f, darkText)
            val sumLayout = buildRtlLayout(sumText, sumPaint, (contentWidth - 20f).toInt())
            val boxH = sumLayout.height + 24f
            if (y + boxH > pageHeight - footerReserve - 60f) {
                startNextPage()
            }
            bgPaint.color = Color.parseColor("#F1F5F9")
            val rect = RectF(contentLeft, y, contentRight, y + boxH)
            canvas.drawRoundRect(rect, 5f, 5f, bgPaint)
            strokePaint.color = borderColor
            canvas.drawRoundRect(rect, 5f, 5f, strokePaint)

            drawCell(canvas, "خلاصه آماری:", makeTextPaint(8.0f, darkText, bold = true), contentLeft + 8f, y + 5f, contentWidth - 16f, 2f)
            canvas.save()
            canvas.translate(contentLeft + 10f, y + 18f)
            sumLayout.draw(canvas)
            canvas.restore()
            y += boxH + 10f
        }

        // ---- TABLE HEADER ----
        y = drawTableHeader(canvas, y)

        // ---- TABLE ROWS ----
        if (model.rows.isEmpty()) {
            val emptyH = 44f
            bgPaint.color = stripeBg
            canvas.drawRect(contentLeft, y, contentRight, y + emptyH, bgPaint)
            drawCell(
                canvas,
                "هیچ رکوردی در این بازه زمانی و فیلتر یافت نشد.",
                makeTextPaint(9f, mutedText, bold = true),
                contentLeft, y + 14f, contentWidth, 8f, Layout.Alignment.ALIGN_CENTER
            )
            y += emptyH
        } else {
            val maxBottom = pageHeight - footerReserve
            model.rows.forEachIndexed { idx, row ->
                val amountPaint = when (row.isIncoming) {
                    true -> cellPaintGreen
                    false -> cellPaintOrange
                    null -> cellPaintBold
                }
                val lIdx = buildRtlLayout(row.index.toString(), cellPaintMuted, (wIndex - 4f).toInt(), Layout.Alignment.ALIGN_CENTER)
                val lDate = buildRtlLayout(row.jalaliDate, cellPaintNormal, (wDate - 4f).toInt(), Layout.Alignment.ALIGN_CENTER)
                val lTime = buildRtlLayout(row.time, cellPaintMuted, (wTime - 4f).toInt(), Layout.Alignment.ALIGN_CENTER)
                val lType = buildRtlLayout(row.typeAndCategory, cellPaintBold, (wType - 8f).toInt())
                val lBank = buildRtlLayout(row.bankOrStatus, cellPaintMuted, (wBank - 8f).toInt())
                val lAmt = buildRtlLayout(row.amountText, amountPaint, (wAmount - 8f).toInt(), Layout.Alignment.ALIGN_CENTER)
                val lDesc = buildRtlLayout(row.description, cellPaintNormal, (wDesc - 8f).toInt())

                val maxH = maxOf(lIdx.height, lDate.height, lTime.height, lType.height, lBank.height, lAmt.height, lDesc.height)
                val rowH = (maxH + 10f).coerceAtLeast(22f)

                if (y + rowH > maxBottom) {
                    startNextPage()
                }

                if (idx % 2 == 1) {
                    bgPaint.color = stripeBg
                    canvas.drawRect(contentLeft, y, contentRight, y + rowH, bgPaint)
                }

                val textY = y + 5f
                canvas.save(); canvas.translate(xIndex + 2f, textY); lIdx.draw(canvas); canvas.restore()
                canvas.save(); canvas.translate(xDate + 2f, textY); lDate.draw(canvas); canvas.restore()
                canvas.save(); canvas.translate(xTime + 2f, textY); lTime.draw(canvas); canvas.restore()
                canvas.save(); canvas.translate(xType + 4f, textY); lType.draw(canvas); canvas.restore()
                canvas.save(); canvas.translate(xBank + 4f, textY); lBank.draw(canvas); canvas.restore()
                canvas.save(); canvas.translate(xAmount + 4f, textY); lAmt.draw(canvas); canvas.restore()
                canvas.save(); canvas.translate(xDesc + 4f, textY); lDesc.draw(canvas); canvas.restore()

                y += rowH
                strokePaint.color = borderColor
                canvas.drawLine(contentLeft, y, contentRight, y, strokePaint)
            }
        }

        // ---- TOTAL FOOTER BAR ----
        val totalBarH = 26f
        if (y + totalBarH + 8f > pageHeight - footerReserve) {
            startNextPage()
        }
        y += 6f
        bgPaint.color = Color.parseColor("#ECFDF5")
        val totalRect = RectF(contentLeft, y, contentRight, y + totalBarH)
        canvas.drawRoundRect(totalRect, 5f, 5f, bgPaint)
        strokePaint.color = Color.parseColor("#10B981")
        canvas.drawRoundRect(totalRect, 5f, 5f, strokePaint)

        drawCell(
            canvas,
            model.totalFooterLabel,
            makeTextPaint(8.8f, darkText, bold = true),
            contentRight - 270f, y + 7f, 260f, 6f, Layout.Alignment.ALIGN_NORMAL
        )
        drawCell(
            canvas,
            model.totalFooterValue,
            makeTextPaint(9.4f, greenText, bold = true),
            contentLeft + 8f, y + 7f, 240f, 6f, Layout.Alignment.ALIGN_OPPOSITE
        )

        drawFooter(canvas, pageNum)
        doc.finishPage(page)

        FileOutputStream(outputFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()

        return outputFile to displayName
    }

    /**
     * Saves the generated PDF to the public Downloads folder using MediaStore (API 29+),
     * requiring zero runtime storage permissions.
     */
    fun savePdfToDownloads(context: Context, sourceFile: File, displayName: String): Result<Uri> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ShopLedger")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("امکان ایجاد فایل در پوشه Downloads وجود ندارد")
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: error("خطا در نوشتن فایل PDF")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                error("برای این نسخه اندروید، لطفاً از دکمه «ذخیره در مسیر دلخواه» استفاده کنید")
            }
        }
    }

    fun copyPdfToUri(context: Context, sourceFile: File, targetUri: Uri): Result<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: error("خطا در ذخیره فایل در مسیر انتخاب‌شده")
        }
    }

    fun sharePdf(context: Context, file: File, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری گزارش PDF"))
    }

    fun openPdf(context: Context, file: File): Result<Unit> {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "باز کردن گزارش PDF"))
        }
    }
}
