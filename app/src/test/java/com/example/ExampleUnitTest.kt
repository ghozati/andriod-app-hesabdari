package com.example

import com.example.data.model.TransactionEntity
import com.example.util.SmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testSmsParser_mellatDeposit_convertsRialToToman() {
        val sms = "بانک ملت: واریز مبلغ 3,500,000 ریال به حساب 8291. مانده: 18,200,000 ریال"
        val parsed = SmsParser.parse(sms, "BankMellat")
        assertNotNull(parsed)
        // 3,500,000 Rials divided by 10 = 350,000 Tomans
        assertEquals(350000.0, parsed!!.amount, 0.01)
        assertTrue(parsed.isIncoming)
        assertEquals("بانک ملت", parsed.bankName)
    }

    @Test
    fun testSmsParser_bluBankWithdrawal_samples() {
        val bluExpenseSms = """
            بلو
            برداشت پول
            میرمحمدرضا عزیز، 40,000,000 ریال از حساب شما پرید.
            موجودی: 1,353,705,475 ریال
            ۲۰:۱۱
            ۱۴۰۵.۰۷.۰۵
        """.trimIndent()
        val parsedExpense = SmsParser.parse(bluExpenseSms, "")
        assertNotNull(parsedExpense)
        // 40,000,000 Rials / 10 = 4,000,000 Tomans
        assertEquals(4000000.0, parsedExpense!!.amount, 0.01)
        assertFalse(parsedExpense.isIncoming)
        assertEquals("بلوبانک", parsedExpense.bankName)

        val bluDepositSms = """
            بلو
            واریز پول
            میرمحمدرضا عزیز، 48,900,000 ریال به حساب شما نشست.
            موجودی: 1,393,726,975 ریال
            ۱۸:۲۴
            ۱۴۰۵.۰۷.۰۵
        """.trimIndent()
        val parsedDeposit = SmsParser.parse(bluDepositSms, "")
        assertNotNull(parsedDeposit)
        // 48,900,000 Rials / 10 = 4,890,000 Tomans
        assertEquals(4890000.0, parsedDeposit!!.amount, 0.01)
        assertTrue(parsedDeposit.isIncoming)
        assertEquals("بلوبانک", parsedDeposit.bankName)
    }

    @Test
    fun testSmsParser_bankMelliDirectDeposit() {
        val melliSms = """
            حساب7703571824
            واریز50,000,000
            مانده335,547,577
            05/07/05-14:08
        """.trimIndent()
        val parsed = SmsParser.parse(melliSms, "BankMelli")
        assertNotNull(parsed)
        // 50,000,000 Rials / 10 = 5,000,000 Tomans
        assertEquals(5000000.0, parsed!!.amount, 0.01)
        assertTrue(parsed.isIncoming)
    }

    @Test
    fun testSmsParser_samanWithdrawalInToman() {
        val sms = "بانک سامان: برداشت مبلغ 450,000 تومان - خرید اینترنتی"
        val parsed = SmsParser.parse(sms, "SamanBank")
        assertNotNull(parsed)
        // Already explicit تومان -> 450,000
        assertEquals(450000.0, parsed!!.amount, 0.01)
        assertFalse(parsed.isIncoming)
        assertEquals("بانک سامان", parsed.bankName)
    }

    @Test
    fun testCommingledFundsCalculationRules() {
        // Rule 1: Deposit of shop money increases bank balance and shop debt
        val shopDeposit = TransactionEntity(
            amount = 10000000.0,
            isIncoming = true,
            type = TransactionEntity.TYPE_SHOP,
            status = TransactionEntity.STATUS_CONFIRMED
        )

        // Rule 2: Money spent for shop decreases bank balance and shop debt
        val shopExpense = TransactionEntity(
            amount = 2000000.0,
            isIncoming = false,
            type = TransactionEntity.TYPE_SHOP,
            status = TransactionEntity.STATUS_CONFIRMED
        )

        // Rule 3: Money spent for personal reasons decreases bank balance, debt unchanged
        val personalExpense = TransactionEntity(
            amount = 500000.0,
            isIncoming = false,
            type = TransactionEntity.TYPE_PERSONAL,
            status = TransactionEntity.STATUS_CONFIRMED
        )

        // Rule 4: Service provided to shop acts as salary, decreases debt without bank cash movement
        val serviceRendered = TransactionEntity(
            amount = 800000.0,
            isIncoming = false,
            type = TransactionEntity.TYPE_SERVICE,
            status = TransactionEntity.STATUS_CONFIRMED
        )

        val transactions = listOf(shopDeposit, shopExpense, personalExpense, serviceRendered)

        // Bank balance = 10,000,000 (deposit) - 2,000,000 (shop expense) - 500,000 (personal expense) = 7,500,000
        var bankBalance = 0.0
        var shopDebt = 0.0

        for (tx in transactions) {
            if (tx.type != TransactionEntity.TYPE_SERVICE) {
                if (tx.isIncoming) bankBalance += tx.amount else bankBalance -= tx.amount
            }

            when (tx.type) {
                TransactionEntity.TYPE_SHOP -> {
                    if (tx.isIncoming) shopDebt += tx.amount else shopDebt -= tx.amount
                }
                TransactionEntity.TYPE_SERVICE -> {
                    shopDebt -= tx.amount
                }
                TransactionEntity.TYPE_PERSONAL -> {
                    // Debt unchanged
                }
            }
        }

        assertEquals(7500000.0, bankBalance, 0.01)
        // Shop Debt = 10,000,000 - 2,000,000 - 800,000 = 7,200,000
        assertEquals(7200000.0, shopDebt, 0.01)
    }

    @Test
    fun testCurrencyFormatter_usesAsciiEnglishNumerals() {
        val formatted = com.example.ui.util.CurrencyFormatter.format(9195000.0)
        assertEquals("9,195,000 تومان", formatted)

        val zeroFormatted = com.example.ui.util.CurrencyFormatter.format(0.0)
        assertEquals("0 تومان", zeroFormatted)

        val numberFormatted = com.example.ui.util.CurrencyFormatter.formatNumber(42)
        assertEquals("42", numberFormatted)
    }

    @Test
    fun testSettlementReversionRuleOnEdit() {
        // A settled transaction (isCleared = true)
        val settledTransaction = TransactionEntity(
            id = 10,
            amount = 1500000.0,
            isIncoming = false,
            type = TransactionEntity.TYPE_SHOP,
            status = TransactionEntity.STATUS_CONFIRMED,
            isCleared = true
        )

        // Editing amount: should revert isCleared to false
        val newAmount = 1800000.0
        val amountChanged = settledTransaction.amount != newAmount
        val reverted = settledTransaction.isCleared && amountChanged
        val updatedTransaction = settledTransaction.copy(
            amount = newAmount,
            isCleared = if (reverted) false else settledTransaction.isCleared
        )

        assertTrue(reverted)
        assertFalse(updatedTransaction.isCleared)
        assertEquals(1800000.0, updatedTransaction.amount, 0.01)
    }

    @Test
    fun testSmsParser_rejectsPersonalMobileNumbers() {
        val personalSms = "سلام داداش 500000 تومن به کارتت زدم دستت درد نکنه"
        val parsed = SmsParser.parse(personalSms, "09121234567")
        org.junit.Assert.assertNull("Personal mobile numbers must be rejected", parsed)

        val parsedWithPlus98 = SmsParser.parse(personalSms, "+989351234567")
        org.junit.Assert.assertNull("Personal mobile numbers with +98 must be rejected", parsedWithPlus98)
    }

    @Test
    fun testSmsParser_rejectsOtpAndVerificationCodes() {
        val otp1 = "کد تایید ورود به دیوار: 58291"
        org.junit.Assert.assertNull(SmsParser.parse(otp1, "Divar"))

        val otp2 = "رمز یکبار مصرف بانک ملت: 591024 معتبر تا 120 ثانیه"
        org.junit.Assert.assertNull(SmsParser.parse(otp2, "BankMellat"))

        val otp3 = "رمز پویا: 728194 بانک صادرات"
        org.junit.Assert.assertNull(SmsParser.parse(otp3, "20000000"))
    }

    @Test
    fun testSmsParser_rejectsTelecomPromosAndJunk() {
        val promo1 = "همراه اول: ۵۰% تخفیف در خرید بسته اینترنت ۱۰ گیگابایت برای شما با قیمت ۳۵۰۰۰ تومان"
        org.junit.Assert.assertNull(SmsParser.parse(promo1, "HamrahAval"))

        val promo2 = "ایرانسل: مانده بسته اینترنت شما 500 مگابایت است. تمدید با ارسال 1"
        org.junit.Assert.assertNull(SmsParser.parse(promo2, "Irancell"))

        val spam = "وام فوری بدون ضامن تا سقف 50000000 تومان برای دریافت کلیک کنید"
        org.junit.Assert.assertNull(SmsParser.parse(spam, "10008888"))

        val randomText = "فردا ساعت 8 صبح 4 قطعه بفرست دفتر"
        org.junit.Assert.assertNull(SmsParser.parse(randomText, "Office"))
    }

    @Test
    fun testSmsParser_blubankPurchase() {
        val bluSms = "بلوبانک: خرید به مبلغ 85,000 تومان با کارت 1234. مانده: 415,000 تومان"
        val parsed = SmsParser.parse(bluSms, "BluBank")
        assertNotNull(parsed)
        assertEquals(85000.0, parsed!!.amount, 0.01)
        assertFalse(parsed.isIncoming)
        assertEquals("بلوبانک", parsed.bankName)
    }

    @Test
    fun testJalaliCalendar_knownDates() {
        // 2025-03-21 -> 1404/01/01
        assertEquals(Triple(1404, 1, 1), com.example.ui.util.JalaliCalendar.gregorianToJalali(2025, 3, 21))
        // 2026-03-21 -> 1405/01/01
        assertEquals(Triple(1405, 1, 1), com.example.ui.util.JalaliCalendar.gregorianToJalali(2026, 3, 21))
        // 2026-11-13 -> 1405/08/22 (Aban 22, 1405)
        assertEquals(Triple(1405, 8, 22), com.example.ui.util.JalaliCalendar.gregorianToJalali(2026, 11, 13))
    }

    @Test
    fun testReportEngine_comprehensiveBreakdownAndFilters() {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        // 2026-11-10 -> Aban 1405 (140508)
        cal.set(2026, java.util.Calendar.NOVEMBER, 10, 12, 0, 0)
        val abanTime = cal.timeInMillis
        // 2026-10-10 -> Mehr 1405 (140507)
        cal.set(2026, java.util.Calendar.OCTOBER, 10, 12, 0, 0)
        val mehrTime = cal.timeInMillis

        val bluBank = com.example.data.model.BankAccountEntity(id = 1L, name = "بلوبانک", initialBalance = 1000000.0)
        val mellatBank = com.example.data.model.BankAccountEntity(id = 2L, name = "بانک ملت", initialBalance = 500000.0)
        val banks = listOf(bluBank, mellatBank)

        val foodCat = com.example.data.model.CategoryEntity(id = 1L, name = "خوراک")
        val categories = listOf(foodCat)

        val screenSvc = com.example.data.model.ServiceEntity(id = 1L, title = "تعویض ال سی دی", defaultPrice = 400000.0)
        val batterySvc = com.example.data.model.ServiceEntity(id = 2L, title = "تعویض باتری", defaultPrice = 200000.0)
        val services = listOf(screenSvc, batterySvc)

        val txs = listOf(
            TransactionEntity(id = 1, amount = 5000000.0, isIncoming = true, type = TransactionEntity.TYPE_SHOP, status = TransactionEntity.STATUS_CONFIRMED, bankId = 1L, bankName = "بلوبانک", date = abanTime),
            TransactionEntity(id = 2, amount = 300000.0, isIncoming = false, type = TransactionEntity.TYPE_PERSONAL, status = TransactionEntity.STATUS_CONFIRMED, categoryId = 1L, bankId = 1L, bankName = "بلوبانک", date = abanTime),
            TransactionEntity(id = 3, amount = 150000.0, isIncoming = false, type = TransactionEntity.TYPE_PERSONAL, status = TransactionEntity.STATUS_CONFIRMED, categoryId = null, bankId = 2L, bankName = "بانک ملت", date = mehrTime),
            TransactionEntity(id = 4, amount = 400000.0, isIncoming = false, type = TransactionEntity.TYPE_SERVICE, status = TransactionEntity.STATUS_CONFIRMED, isCleared = true, notes = "تعویض ال سی دی - آیفون", date = abanTime),
            TransactionEntity(id = 5, amount = 450000.0, isIncoming = false, type = TransactionEntity.TYPE_SERVICE, status = TransactionEntity.STATUS_CONFIRMED, isCleared = false, notes = "خدمت: تعویض ال سی دی", date = abanTime),
            TransactionEntity(id = 6, amount = 200000.0, isIncoming = false, type = TransactionEntity.TYPE_SERVICE, status = TransactionEntity.STATUS_CONFIRMED, isCleared = false, notes = "خدمت: تعویض باتری", date = mehrTime),
            // Pending inbox item must be excluded from confirmed reports
            TransactionEntity(id = 7, amount = 999999.0, isIncoming = true, type = TransactionEntity.TYPE_SHOP, status = TransactionEntity.STATUS_PENDING, bankId = 1L, date = abanTime)
        )

        // 1. All-Time, All-Banks Report
        val allReport = com.example.ui.reports.ReportEngine.buildReport(
            transactions = txs,
            services = services,
            categories = categories,
            banks = banks,
            filter = com.example.ui.reports.ReportFilter()
        )

        assertEquals(5000000.0, allReport.overview.totalInflow, 0.01)
        assertEquals(450000.0, allReport.overview.totalOutflow, 0.01)
        assertEquals(1050000.0, allReport.servicesReport.totalValue, 0.01)
        assertEquals(2, allReport.servicesReport.items.size)
        assertEquals("تعویض ال سی دی", allReport.servicesReport.items[0].title)
        assertEquals(2, allReport.servicesReport.items[0].count)
        assertEquals(850000.0, allReport.servicesReport.items[0].totalAmount, 0.01)

        // Personal categories: 300k food + 150k uncategorized
        assertEquals(450000.0, allReport.categoriesReport.totalPersonalExpense, 0.01)
        assertEquals(150000.0, allReport.categoriesReport.uncategorizedExpense, 0.01)
        assertEquals(2, allReport.categoriesReport.expenseItems.size)

        // Banks real balance: Blu = 1,000,000 + 5,000,000 - 300,000 = 5,700,000; Mellat = 500,000 - 150,000 = 350,000
        val bluRep = allReport.banksReport.items.first { it.bankId == 1L }
        val mellatRep = allReport.banksReport.items.first { it.bankId == 2L }
        assertEquals(5700000.0, bluRep.currentRealBalance!!, 0.01)
        assertEquals(350000.0, mellatRep.currentRealBalance!!, 0.01)

        // 2. Filter by Specific Bank (Mellat) + Monthly (Mehr 1405 -> 140507)
        val mehrYm = com.example.ui.util.JalaliCalendar.fromTimestamp(mehrTime).yearMonthKey
        val mellatMehrReport = com.example.ui.reports.ReportEngine.buildReport(
            transactions = txs,
            services = services,
            categories = categories,
            banks = banks,
            filter = com.example.ui.reports.ReportFilter(
                periodMode = com.example.ui.reports.ReportPeriodMode.MONTHLY,
                selectedYearMonthKey = mehrYm,
                bankFilter = com.example.ui.reports.BankFilterMode.Specific(2L, "بانک ملت")
            )
        )
        assertEquals(0.0, mellatMehrReport.overview.totalInflow, 0.01)
        assertEquals(150000.0, mellatMehrReport.overview.totalOutflow, 0.01)
        assertEquals(200000.0, mellatMehrReport.servicesReport.totalValue, 0.01)
    }

    @Test
    fun testJalaliCalendar_weekdayAndTimeFormats() {
        val tz = java.util.TimeZone.getTimeZone("UTC")
        val cal = java.util.Calendar.getInstance(tz)
        // 2026-11-13 is Friday -> جمعه 22 آبان 1405
        cal.set(2026, java.util.Calendar.NOVEMBER, 13, 14, 5, 0)
        val jDate = com.example.ui.util.JalaliCalendar.fromTimestamp(cal.timeInMillis, tz)
        assertEquals("جمعه", jDate.dayOfWeekName)
        assertEquals("14:05", jDate.formatTime())
        assertEquals("1405/08/22 14:05", jDate.formatShortDateTime())
        assertEquals("22 آبان - 14:05", jDate.formatDayMonthTime())
        assertEquals("جمعه 22 آبان 1405", jDate.formatFullDateWithWeekday())
        assertEquals("جمعه 22 آبان - 14:05", jDate.formatDayMonthWeekdayTime())
    }

    @Test
    fun testPdfReportGenerator_presetsAndIncomeExpenseLists() {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        cal.set(2026, java.util.Calendar.NOVEMBER, 13, 9, 30, 0)
        val ts = cal.timeInMillis

        val banks = listOf(com.example.data.model.BankAccountEntity(id = 1L, name = "بلوبانک", initialBalance = 1000000.0))
        val categories = listOf(
            com.example.data.model.CategoryEntity(id = 1L, name = "خوراک"),
            com.example.data.model.CategoryEntity(id = 2L, name = "پروژه آزاد")
        )
        val services = listOf(com.example.data.model.ServiceEntity(id = 1L, title = "نرم‌افزار", defaultPrice = 300000.0))

        val txs = listOf(
            TransactionEntity(id = 1, amount = 2000000.0, isIncoming = true, type = TransactionEntity.TYPE_SHOP, status = TransactionEntity.STATUS_CONFIRMED, bankId = 1L, bankName = "بلوبانک", date = ts, notes = "فروش روز"),
            TransactionEntity(id = 2, amount = 500000.0, isIncoming = false, type = TransactionEntity.TYPE_SHOP, status = TransactionEntity.STATUS_CONFIRMED, bankId = 1L, bankName = "بلوبانک", date = ts, notes = "خرید جنس"),
            TransactionEntity(id = 3, amount = 1200000.0, isIncoming = true, type = TransactionEntity.TYPE_PERSONAL, status = TransactionEntity.STATUS_CONFIRMED, categoryId = 2L, bankId = 1L, bankName = "بلوبانک", date = ts, notes = "درآمد شخصی"),
            TransactionEntity(id = 4, amount = 250000.0, isIncoming = false, type = TransactionEntity.TYPE_PERSONAL, status = TransactionEntity.STATUS_CONFIRMED, categoryId = 1L, bankId = 1L, bankName = "بلوبانک", date = ts, notes = "ناهار"),
            TransactionEntity(id = 5, amount = 300000.0, isIncoming = false, type = TransactionEntity.TYPE_SERVICE, status = TransactionEntity.STATUS_CONFIRMED, isCleared = false, date = ts, notes = "خدمت: نرم‌افزار")
        )

        val report = com.example.ui.reports.ReportEngine.buildReport(
            transactions = txs,
            services = services,
            categories = categories,
            banks = banks,
            filter = com.example.ui.reports.ReportFilter()
        )

        // Personal income & expense lists
        assertEquals(1, report.categoriesReport.expenseTransactions.size)
        assertEquals(1, report.categoriesReport.incomeTransactions.size)
        assertEquals(1, report.categoriesReport.incomeItems.size)
        assertEquals("پروژه آزاد", report.categoriesReport.incomeItems[0].categoryName)

        // PDF presets row selection
        val allBankTx = com.example.ui.reports.PdfReportGenerator.buildTableModel(
            com.example.ui.reports.PdfReportType.ALL_TRANSACTIONS, report, categories, services, banks, ts
        )
        assertEquals(4, allBankTx.rowCount)

        val allServices = com.example.ui.reports.PdfReportGenerator.buildTableModel(
            com.example.ui.reports.PdfReportType.ALL_SERVICES, report, categories, services, banks, ts
        )
        assertEquals(1, allServices.rowCount)

        val allIncomes = com.example.ui.reports.PdfReportGenerator.buildTableModel(
            com.example.ui.reports.PdfReportType.ALL_INCOMES, report, categories, services, banks, ts
        )
        assertEquals(2, allIncomes.rowCount)

        val allExpenses = com.example.ui.reports.PdfReportGenerator.buildTableModel(
            com.example.ui.reports.PdfReportType.ALL_EXPENSES, report, categories, services, banks, ts
        )
        assertEquals(2, allExpenses.rowCount)

        val shopSettle = com.example.ui.reports.PdfReportGenerator.buildTableModel(
            com.example.ui.reports.PdfReportType.SHOP_SETTLEMENT, report, categories, services, banks, ts
        )
        assertEquals(3, shopSettle.rowCount)

        val personalSummary = com.example.ui.reports.PdfReportGenerator.buildTableModel(
            com.example.ui.reports.PdfReportType.PERSONAL_SUMMARY, report, categories, services, banks, ts
        )
        assertEquals(2, personalSummary.rowCount)

        val comprehensive = com.example.ui.reports.PdfReportGenerator.buildTableModel(
            com.example.ui.reports.PdfReportType.COMPREHENSIVE, report, categories, services, banks, ts
        )
        assertEquals(5, comprehensive.rowCount)
    }
}
