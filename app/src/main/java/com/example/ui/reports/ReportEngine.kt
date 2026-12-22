package com.example.ui.reports

import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.ServiceEntity
import com.example.data.model.TransactionEntity
import com.example.ui.util.CurrencyFormatter
import com.example.ui.util.JalaliCalendar

enum class ReportPeriodMode(val label: String) {
    ALL_TIME("کلی (همه)"),
    MONTHLY("ماهانه"),
    TODAY("امروز"),
    LAST_7_DAYS("۷ روز اخیر"),
    LAST_30_DAYS("۳۰ روز اخیر")
}

sealed class BankFilterMode {
    data object All : BankFilterMode()
    data class Specific(val bankId: Long, val bankName: String) : BankFilterMode()
    data object Unassigned : BankFilterMode()
}

data class ReportFilter(
    val periodMode: ReportPeriodMode = ReportPeriodMode.ALL_TIME,
    val selectedYearMonthKey: Int = JalaliCalendar.currentYearMonthKey(),
    val bankFilter: BankFilterMode = BankFilterMode.All
)

data class JalaliMonthOption(
    val yearMonthKey: Int,
    val label: String,
    val shortLabel: String,
    val transactionCount: Int
)

data class OverviewReport(
    val totalInflow: Double,
    val inflowCount: Int,
    val totalOutflow: Double,
    val outflowCount: Int,
    val netCashFlow: Double,
    val shopInflow: Double,
    val shopOutflow: Double,
    val shopClearedOutflow: Double,
    val shopPendingOutflow: Double,
    val personalInflow: Double,
    val personalOutflow: Double,
    val transferInflow: Double,
    val transferOutflow: Double,
    val totalServicesValue: Double,
    val servicesCount: Int,
    val servicesClearedValue: Double,
    val servicesPendingValue: Double,
    val totalTransactionsCount: Int,
    val filteredTransactions: List<TransactionEntity>
)

data class ServiceBreakdownItem(
    val title: String,
    val catalogServiceId: Long?,
    val count: Int,
    val totalAmount: Double,
    val averageAmount: Double,
    val sharePercent: Float,
    val clearedAmount: Double,
    val pendingAmount: Double,
    val transactions: List<TransactionEntity>
)

data class MonthlyServicePoint(
    val yearMonthKey: Int,
    val monthLabel: String,
    val shortLabel: String,
    val totalAmount: Double,
    val count: Int
)

data class ServicesReport(
    val totalValue: Double,
    val totalCount: Int,
    val averagePerService: Double,
    val clearedValue: Double,
    val pendingValue: Double,
    val clearedCount: Int,
    val pendingCount: Int,
    val items: List<ServiceBreakdownItem>,
    val monthlyTrend: List<MonthlyServicePoint>
)

data class CategoryBreakdownItem(
    val categoryId: Long?,
    val categoryName: String,
    val colorHex: Long,
    val totalAmount: Double,
    val count: Int,
    val sharePercent: Float,
    val transactions: List<TransactionEntity>
)

data class CategoriesReport(
    val totalPersonalExpense: Double,
    val expenseCount: Int,
    val totalPersonalIncome: Double,
    val incomeCount: Int,
    val uncategorizedExpense: Double,
    val uncategorizedCount: Int,
    val expenseItems: List<CategoryBreakdownItem>,
    val incomeItems: List<CategoryBreakdownItem> = emptyList(),
    val expenseTransactions: List<TransactionEntity> = emptyList(),
    val incomeTransactions: List<TransactionEntity>
)

data class BankBreakdownItem(
    val bankId: Long?,
    val bankName: String,
    val accountNumber: String,
    val currentRealBalance: Double?,
    val periodInflow: Double,
    val periodOutflow: Double,
    val periodNet: Double,
    val shopInflow: Double,
    val shopOutflow: Double,
    val personalInflow: Double,
    val personalOutflow: Double,
    val inflowCount: Int,
    val outflowCount: Int,
    val transactions: List<TransactionEntity>
)

data class BanksReport(
    val items: List<BankBreakdownItem>,
    val totalPeriodInflow: Double,
    val totalPeriodOutflow: Double,
    val totalCurrentRealBalance: Double
)

data class MonthlyBreakdownItem(
    val yearMonthKey: Int,
    val monthLabel: String,
    val shortLabel: String,
    val totalInflow: Double,
    val inflowCount: Int,
    val totalOutflow: Double,
    val outflowCount: Int,
    val netCashFlow: Double,
    val servicesValue: Double,
    val servicesCount: Int,
    val shopInflow: Double,
    val shopOutflow: Double,
    val personalExpense: Double,
    val personalIncome: Double,
    val transactionCount: Int
)

data class ComprehensiveReport(
    val filter: ReportFilter,
    val availableMonths: List<JalaliMonthOption>,
    val overview: OverviewReport,
    val servicesReport: ServicesReport,
    val categoriesReport: CategoriesReport,
    val banksReport: BanksReport,
    val monthlyReport: List<MonthlyBreakdownItem>
)

object ReportEngine {

    private val categoryPalette = longArrayOf(
        0xFF10B981L, // Emerald
        0xFFF97316L, // Orange
        0xFF3B82F6L, // Blue
        0xFF8B5CF6L, // Violet
        0xFFEC4899L, // Pink
        0xFF14B8A6L, // Teal
        0xFFEAB308L, // Amber
        0xFF6366F1L, // Indigo
        0xFFEF4444L, // Red
        0xFF06B6D4L  // Cyan
    )

    fun matchesBank(tx: TransactionEntity, bank: BankAccountEntity): Boolean {
        return (tx.bankId == bank.id) || (
            tx.bankId == null && tx.bankName != null &&
                (tx.bankName.contains(bank.name, ignoreCase = true) ||
                    bank.name.contains(tx.bankName, ignoreCase = true))
            )
    }

    private fun resolveBankForTransaction(
        tx: TransactionEntity,
        banks: List<BankAccountEntity>
    ): BankAccountEntity? {
        if (tx.type == TransactionEntity.TYPE_SERVICE) return null
        return banks.firstOrNull { matchesBank(tx, it) }
    }

    private fun matchesPeriod(tx: TransactionEntity, filter: ReportFilter): Boolean {
        return when (filter.periodMode) {
            ReportPeriodMode.ALL_TIME -> true
            ReportPeriodMode.MONTHLY -> {
                val jDate = JalaliCalendar.fromTimestamp(tx.date)
                jDate.yearMonthKey == filter.selectedYearMonthKey
            }
            ReportPeriodMode.TODAY -> {
                tx.date >= JalaliCalendar.startOfTodayMillis()
            }
            ReportPeriodMode.LAST_7_DAYS -> {
                tx.date >= JalaliCalendar.daysAgoStartMillis(6)
            }
            ReportPeriodMode.LAST_30_DAYS -> {
                tx.date >= JalaliCalendar.daysAgoStartMillis(29)
            }
        }
    }

    private fun matchesBankFilter(
        tx: TransactionEntity,
        bankFilter: BankFilterMode,
        banks: List<BankAccountEntity>
    ): Boolean {
        return when (bankFilter) {
            BankFilterMode.All -> true
            is BankFilterMode.Specific -> {
                val target = banks.find { it.id == bankFilter.bankId }
                if (target != null) matchesBank(tx, target) else tx.bankId == bankFilter.bankId
            }
            BankFilterMode.Unassigned -> {
                tx.type != TransactionEntity.TYPE_SERVICE && resolveBankForTransaction(tx, banks) == null
            }
        }
    }

    /**
     * Resolves the individual service title from a TYPE_SERVICE transaction.
     * Matches against the defined ServiceEntity catalog first (longest title match),
     * then falls back to extracting from standard note format ("خدمت: X" or "X - note").
     */
    fun resolveServiceTitle(
        tx: TransactionEntity,
        catalogServices: List<ServiceEntity>
    ): Pair<String, Long?> {
        val rawNote = tx.notes.trim()
        val sortedCatalog = catalogServices.sortedByDescending { it.title.length }
        for (svc in sortedCatalog) {
            val t = svc.title.trim()
            if (t.isNotEmpty() && (
                    rawNote == "خدمت: $t" ||
                        rawNote.startsWith("$t - ") ||
                        rawNote == t
                    )
            ) {
                return t to svc.id
            }
        }
        if (rawNote.isBlank()) return "سایر خدمات" to null
        val withoutPrefix = if (rawNote.startsWith("خدمت:")) {
            rawNote.removePrefix("خدمت:").trim()
        } else {
            rawNote
        }
        val base = withoutPrefix.substringBefore(" - ").trim()
        return (base.ifBlank { withoutPrefix.ifBlank { "سایر خدمات" } }) to null
    }

    fun buildReport(
        transactions: List<TransactionEntity>,
        services: List<ServiceEntity>,
        categories: List<CategoryEntity>,
        banks: List<BankAccountEntity>,
        filter: ReportFilter
    ): ComprehensiveReport {
        val confirmed = transactions
            .filter { it.status == TransactionEntity.STATUS_CONFIRMED }
            .sortedByDescending { it.date }

        // Available Jalali months across all confirmed transactions + current month
        val currentYm = JalaliCalendar.currentYearMonthKey()
        val monthCounts = mutableMapOf<Int, Int>()
        for (tx in confirmed) {
            val ym = JalaliCalendar.fromTimestamp(tx.date).yearMonthKey
            monthCounts[ym] = (monthCounts[ym] ?: 0) + 1
        }
        if (!monthCounts.containsKey(currentYm)) {
            monthCounts[currentYm] = 0
        }
        val availableMonths = monthCounts.keys
            .sortedDescending()
            .map { ym ->
                val monthOnly = ym % 100
                JalaliMonthOption(
                    yearMonthKey = ym,
                    label = JalaliCalendar.formatYearMonthKey(ym),
                    shortLabel = JalaliCalendar.monthName(monthOnly),
                    transactionCount = monthCounts[ym] ?: 0
                )
            }

        // Apply period + bank filters
        val periodTransactions = confirmed.filter { matchesPeriod(it, filter) }
        val fullyFiltered = periodTransactions.filter { matchesBankFilter(it, filter.bankFilter, banks) }

        // 1. Overview Report (Deposits vs Withdrawals & Summary)
        val overview = buildOverviewReport(fullyFiltered)

        // 2. Services Report (Overall + Itemized; uses periodTransactions so services remain visible with info note)
        val servicesReport = buildServicesReport(periodTransactions, confirmed, services)

        // 3. Personal Categories Report (respects both period and bank filter)
        val categoriesReport = buildCategoriesReport(fullyFiltered, categories)

        // 4. Banks Report (compares all banks over the selected period + all-time real balances)
        val banksReport = buildBanksReport(periodTransactions, confirmed, banks)

        // 5. Monthly Report (respects bank filter, aggregates across all Jalali months)
        val bankScopedConfirmed = confirmed.filter { matchesBankFilter(it, filter.bankFilter, banks) }
        val monthlyReport = buildMonthlyReport(bankScopedConfirmed)

        return ComprehensiveReport(
            filter = filter,
            availableMonths = availableMonths,
            overview = overview,
            servicesReport = servicesReport,
            categoriesReport = categoriesReport,
            banksReport = banksReport,
            monthlyReport = monthlyReport
        )
    }

    private fun buildOverviewReport(filtered: List<TransactionEntity>): OverviewReport {
        var totalInflow = 0.0
        var inflowCount = 0
        var totalOutflow = 0.0
        var outflowCount = 0
        var shopInflow = 0.0
        var shopOutflow = 0.0
        var shopClearedOutflow = 0.0
        var shopPendingOutflow = 0.0
        var personalInflow = 0.0
        var personalOutflow = 0.0
        var transferInflow = 0.0
        var transferOutflow = 0.0
        var totalServicesValue = 0.0
        var servicesCount = 0
        var servicesClearedValue = 0.0
        var servicesPendingValue = 0.0

        for (tx in filtered) {
            if (tx.type == TransactionEntity.TYPE_SERVICE) {
                totalServicesValue += tx.amount
                servicesCount++
                if (tx.isCleared) servicesClearedValue += tx.amount else servicesPendingValue += tx.amount
            } else {
                if (tx.isIncoming) {
                    totalInflow += tx.amount
                    inflowCount++
                } else {
                    totalOutflow += tx.amount
                    outflowCount++
                }

                when (tx.type) {
                    TransactionEntity.TYPE_SHOP -> {
                        if (tx.isIncoming) {
                            shopInflow += tx.amount
                        } else {
                            shopOutflow += tx.amount
                            if (tx.isCleared) shopClearedOutflow += tx.amount else shopPendingOutflow += tx.amount
                        }
                    }
                    TransactionEntity.TYPE_PERSONAL -> {
                        if (tx.isIncoming) personalInflow += tx.amount else personalOutflow += tx.amount
                    }
                    TransactionEntity.TYPE_TRANSFER -> {
                        if (tx.isIncoming) transferInflow += tx.amount else transferOutflow += tx.amount
                    }
                }
            }
        }

        return OverviewReport(
            totalInflow = totalInflow,
            inflowCount = inflowCount,
            totalOutflow = totalOutflow,
            outflowCount = outflowCount,
            netCashFlow = totalInflow - totalOutflow,
            shopInflow = shopInflow,
            shopOutflow = shopOutflow,
            shopClearedOutflow = shopClearedOutflow,
            shopPendingOutflow = shopPendingOutflow,
            personalInflow = personalInflow,
            personalOutflow = personalOutflow,
            transferInflow = transferInflow,
            transferOutflow = transferOutflow,
            totalServicesValue = totalServicesValue,
            servicesCount = servicesCount,
            servicesClearedValue = servicesClearedValue,
            servicesPendingValue = servicesPendingValue,
            totalTransactionsCount = filtered.size,
            filteredTransactions = filtered
        )
    }

    private fun buildServicesReport(
        periodTransactions: List<TransactionEntity>,
        allConfirmed: List<TransactionEntity>,
        catalogServices: List<ServiceEntity>
    ): ServicesReport {
        val periodServiceTxs = periodTransactions.filter { it.type == TransactionEntity.TYPE_SERVICE }
        val totalValue = periodServiceTxs.sumOf { it.amount }
        val totalCount = periodServiceTxs.size
        val average = if (totalCount > 0) totalValue / totalCount else 0.0

        val clearedTxs = periodServiceTxs.filter { it.isCleared }
        val pendingTxs = periodServiceTxs.filter { !it.isCleared }

        val grouped = linkedMapOf<String, MutableList<TransactionEntity>>()
        val catalogIdMap = mutableMapOf<String, Long?>()

        for (tx in periodServiceTxs) {
            val (title, svcId) = resolveServiceTitle(tx, catalogServices)
            grouped.getOrPut(title) { mutableListOf() }.add(tx)
            if (!catalogIdMap.containsKey(title) && svcId != null) {
                catalogIdMap[title] = svcId
            }
        }

        val items = grouped.entries.map { (title, list) ->
            val sum = list.sumOf { it.amount }
            val clearedSum = list.filter { it.isCleared }.sumOf { it.amount }
            val pendingSum = list.filter { !it.isCleared }.sumOf { it.amount }
            val share = if (totalValue > 0.0) ((sum / totalValue) * 100.0).toFloat() else 0f
            ServiceBreakdownItem(
                title = title,
                catalogServiceId = catalogIdMap[title],
                count = list.size,
                totalAmount = sum,
                averageAmount = if (list.isNotEmpty()) sum / list.size else 0.0,
                sharePercent = share,
                clearedAmount = clearedSum,
                pendingAmount = pendingSum,
                transactions = list.sortedByDescending { it.date }
            )
        }.sortedByDescending { it.totalAmount }

        // Monthly service trend across all confirmed service txs (chronological)
        val allServiceTxs = allConfirmed.filter { it.type == TransactionEntity.TYPE_SERVICE }
        val byMonth = allServiceTxs.groupBy { JalaliCalendar.fromTimestamp(it.date).yearMonthKey }
        val monthlyTrend = byMonth.keys.sorted().map { ym ->
            val list = byMonth[ym].orEmpty()
            MonthlyServicePoint(
                yearMonthKey = ym,
                monthLabel = JalaliCalendar.formatYearMonthKey(ym),
                shortLabel = JalaliCalendar.monthName(ym % 100),
                totalAmount = list.sumOf { it.amount },
                count = list.size
            )
        }

        return ServicesReport(
            totalValue = totalValue,
            totalCount = totalCount,
            averagePerService = average,
            clearedValue = clearedTxs.sumOf { it.amount },
            pendingValue = pendingTxs.sumOf { it.amount },
            clearedCount = clearedTxs.size,
            pendingCount = pendingTxs.size,
            items = items,
            monthlyTrend = monthlyTrend
        )
    }

    private fun buildCategoriesReport(
        filtered: List<TransactionEntity>,
        categories: List<CategoryEntity>
    ): CategoriesReport {
        val personalTxs = filtered.filter { it.type == TransactionEntity.TYPE_PERSONAL }
        val expenses = personalTxs.filter { !it.isIncoming }
        val incomes = personalTxs.filter { it.isIncoming }

        val totalExpense = expenses.sumOf { it.amount }
        val totalIncome = incomes.sumOf { it.amount }

        val uncategorized = expenses.filter { it.categoryId == null || categories.none { c -> c.id == it.categoryId } }
        val categoryMap = categories.associateBy { it.id }

        val grouped = expenses.groupBy { tx ->
            if (tx.categoryId != null && categoryMap.containsKey(tx.categoryId)) tx.categoryId else null
        }

        val sortedGroups = grouped.entries.sortedByDescending { entry -> entry.value.sumOf { it.amount } }
        val items = sortedGroups.mapIndexed { index, (catId, list) ->
            val sum = list.sumOf { it.amount }
            val name = if (catId == null) "بدون دسته‌بندی ⚠️" else (categoryMap[catId]?.name ?: "سایر")
            val color = if (catId == null) 0xFFF59E0BL else categoryPalette[index % categoryPalette.size]
            val share = if (totalExpense > 0.0) ((sum / totalExpense) * 100.0).toFloat() else 0f
            CategoryBreakdownItem(
                categoryId = catId,
                categoryName = name,
                colorHex = color,
                totalAmount = sum,
                count = list.size,
                sharePercent = share,
                transactions = list.sortedByDescending { it.date }
            )
        }

        val incomeGrouped = incomes.groupBy { tx ->
            if (tx.categoryId != null && categoryMap.containsKey(tx.categoryId)) tx.categoryId else null
        }
        val sortedIncomeGroups = incomeGrouped.entries.sortedByDescending { entry -> entry.value.sumOf { it.amount } }
        val incomePalette = longArrayOf(
            0xFF10B981L, // Emerald
            0xFF059669L, // Deep Emerald
            0xFF14B8A6L, // Teal
            0xFF3B82F6L, // Blue
            0xFF6366F1L, // Indigo
            0xFF06B6D4L, // Cyan
            0xFF84CC16L  // Lime
        )
        val incomeItems = sortedIncomeGroups.mapIndexed { index, (catId, list) ->
            val sum = list.sumOf { it.amount }
            val name = if (catId == null) "درآمد عمومی (بدون دسته‌بندی)" else (categoryMap[catId]?.name ?: "سایر")
            val color = incomePalette[index % incomePalette.size]
            val share = if (totalIncome > 0.0) ((sum / totalIncome) * 100.0).toFloat() else 0f
            CategoryBreakdownItem(
                categoryId = catId,
                categoryName = name,
                colorHex = color,
                totalAmount = sum,
                count = list.size,
                sharePercent = share,
                transactions = list.sortedByDescending { it.date }
            )
        }

        return CategoriesReport(
            totalPersonalExpense = totalExpense,
            expenseCount = expenses.size,
            totalPersonalIncome = totalIncome,
            incomeCount = incomes.size,
            uncategorizedExpense = uncategorized.sumOf { it.amount },
            uncategorizedCount = uncategorized.size,
            expenseItems = items,
            incomeItems = incomeItems,
            expenseTransactions = expenses.sortedByDescending { it.date },
            incomeTransactions = incomes.sortedByDescending { it.date }
        )
    }

    private fun buildBanksReport(
        periodTransactions: List<TransactionEntity>,
        allConfirmed: List<TransactionEntity>,
        banks: List<BankAccountEntity>
    ): BanksReport {
        val periodCashMoves = periodTransactions.filter { it.type != TransactionEntity.TYPE_SERVICE }
        val allCashMoves = allConfirmed.filter { it.type != TransactionEntity.TYPE_SERVICE }

        val bankItems = banks.map { bank ->
            val allBankMoves = allCashMoves.filter { matchesBank(it, bank) }
            val realBal = bank.initialBalance +
                allBankMoves.filter { it.isIncoming }.sumOf { it.amount } -
                allBankMoves.filter { !it.isIncoming }.sumOf { it.amount }

            val pMoves = periodCashMoves.filter { matchesBank(it, bank) }
            buildSingleBankItem(
                bankId = bank.id,
                bankName = bank.name,
                accountNumber = bank.accountNumber,
                currentRealBalance = realBal,
                periodMoves = pMoves
            )
        }.toMutableList()

        // Also capture cash/unassigned transactions that don't match any defined bank
        val unassignedPeriod = periodCashMoves.filter { tx ->
            banks.none { bank -> matchesBank(tx, bank) }
        }
        if (unassignedPeriod.isNotEmpty()) {
            bankItems.add(
                buildSingleBankItem(
                    bankId = null,
                    bankName = "تراکنش‌های بدون بانک مشخص",
                    accountNumber = "",
                    currentRealBalance = null,
                    periodMoves = unassignedPeriod
                )
            )
        }

        val totalReal = bankItems.mapNotNull { it.currentRealBalance }.sum()
        val totalPeriodIn = bankItems.sumOf { it.periodInflow }
        val totalPeriodOut = bankItems.sumOf { it.periodOutflow }

        return BanksReport(
            items = bankItems,
            totalPeriodInflow = totalPeriodIn,
            totalPeriodOutflow = totalPeriodOut,
            totalCurrentRealBalance = totalReal
        )
    }

    private fun buildSingleBankItem(
        bankId: Long?,
        bankName: String,
        accountNumber: String,
        currentRealBalance: Double?,
        periodMoves: List<TransactionEntity>
    ): BankBreakdownItem {
        val inflows = periodMoves.filter { it.isIncoming }
        val outflows = periodMoves.filter { !it.isIncoming }
        val totalIn = inflows.sumOf { it.amount }
        val totalOut = outflows.sumOf { it.amount }

        return BankBreakdownItem(
            bankId = bankId,
            bankName = bankName,
            accountNumber = accountNumber,
            currentRealBalance = currentRealBalance,
            periodInflow = totalIn,
            periodOutflow = totalOut,
            periodNet = totalIn - totalOut,
            shopInflow = inflows.filter { it.type == TransactionEntity.TYPE_SHOP }.sumOf { it.amount },
            shopOutflow = outflows.filter { it.type == TransactionEntity.TYPE_SHOP }.sumOf { it.amount },
            personalInflow = inflows.filter { it.type == TransactionEntity.TYPE_PERSONAL }.sumOf { it.amount },
            personalOutflow = outflows.filter { it.type == TransactionEntity.TYPE_PERSONAL }.sumOf { it.amount },
            inflowCount = inflows.size,
            outflowCount = outflows.size,
            transactions = periodMoves.sortedByDescending { it.date }
        )
    }

    private fun buildMonthlyReport(bankScopedConfirmed: List<TransactionEntity>): List<MonthlyBreakdownItem> {
        val byMonth = bankScopedConfirmed.groupBy { JalaliCalendar.fromTimestamp(it.date).yearMonthKey }
        return byMonth.keys.sortedDescending().map { ym ->
            val list = byMonth[ym].orEmpty()
            var inflow = 0.0
            var inflowCnt = 0
            var outflow = 0.0
            var outflowCnt = 0
            var servicesVal = 0.0
            var servicesCnt = 0
            var shopIn = 0.0
            var shopOut = 0.0
            var personalExp = 0.0
            var personalInc = 0.0

            for (tx in list) {
                if (tx.type == TransactionEntity.TYPE_SERVICE) {
                    servicesVal += tx.amount
                    servicesCnt++
                } else {
                    if (tx.isIncoming) {
                        inflow += tx.amount
                        inflowCnt++
                    } else {
                        outflow += tx.amount
                        outflowCnt++
                    }
                    when (tx.type) {
                        TransactionEntity.TYPE_SHOP -> {
                            if (tx.isIncoming) shopIn += tx.amount else shopOut += tx.amount
                        }
                        TransactionEntity.TYPE_PERSONAL -> {
                            if (tx.isIncoming) personalInc += tx.amount else personalExp += tx.amount
                        }
                    }
                }
            }

            MonthlyBreakdownItem(
                yearMonthKey = ym,
                monthLabel = JalaliCalendar.formatYearMonthKey(ym),
                shortLabel = JalaliCalendar.monthName(ym % 100),
                totalInflow = inflow,
                inflowCount = inflowCnt,
                totalOutflow = outflow,
                outflowCount = outflowCnt,
                netCashFlow = inflow - outflow,
                servicesValue = servicesVal,
                servicesCount = servicesCnt,
                shopInflow = shopIn,
                shopOutflow = shopOut,
                personalExpense = personalExp,
                personalIncome = personalInc,
                transactionCount = list.size
            )
        }
    }

    fun exportTextSummary(report: ComprehensiveReport): String {
        val periodText = when (report.filter.periodMode) {
            ReportPeriodMode.ALL_TIME -> "کل دوره"
            ReportPeriodMode.MONTHLY -> "ماه ${JalaliCalendar.formatYearMonthKey(report.filter.selectedYearMonthKey)}"
            else -> report.filter.periodMode.label
        }
        val bankText = when (val b = report.filter.bankFilter) {
            BankFilterMode.All -> "همه بانک‌ها"
            is BankFilterMode.Specific -> b.bankName
            BankFilterMode.Unassigned -> "بدون بانک مشخص"
        }

        val sb = StringBuilder()
        sb.appendLine("📊 گزارش مالی جامع ShopLedger")
        sb.appendLine("📅 بازه: $periodText | 🏦 بانک: $bankText")
        sb.appendLine("────────────────────")
        sb.appendLine("💰 واریزی‌ها (${report.overview.inflowCount} مورد): +${CurrencyFormatter.format(report.overview.totalInflow)}")
        sb.appendLine("💸 برداشت‌ها (${report.overview.outflowCount} مورد): −${CurrencyFormatter.format(report.overview.totalOutflow)}")
        sb.appendLine("📈 خالص جریان نقدی: ${CurrencyFormatter.format(report.overview.netCashFlow)}")
        sb.appendLine("")
        sb.appendLine("🏪 حساب مغازه:")
        sb.appendLine("  • واریزی مغازه: ${CurrencyFormatter.format(report.overview.shopInflow)}")
        sb.appendLine("  • خرجکرد مغازه: ${CurrencyFormatter.format(report.overview.shopOutflow)}")
        sb.appendLine("")
        sb.appendLine("🛠️ خدمات (${report.servicesReport.totalCount} مورد): ${CurrencyFormatter.format(report.servicesReport.totalValue)}")
        if (report.servicesReport.items.isNotEmpty()) {
            report.servicesReport.items.take(8).forEach { svc ->
                sb.appendLine("  • ${svc.title} (${svc.count}×): ${CurrencyFormatter.format(svc.totalAmount)}")
            }
        }
        sb.appendLine("")
        sb.appendLine("👤 هزینه‌های شخصی (${report.categoriesReport.expenseCount} مورد): ${CurrencyFormatter.format(report.categoriesReport.totalPersonalExpense)}")
        if (report.categoriesReport.expenseItems.isNotEmpty()) {
            report.categoriesReport.expenseItems.take(8).forEach { cat ->
                sb.appendLine("  • ${cat.categoryName} (${cat.count}×): ${CurrencyFormatter.format(cat.totalAmount)}")
            }
        }
        return sb.toString().trim()
    }
}
