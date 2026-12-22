package com.example.ui.reports

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BankAccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.ServiceEntity
import com.example.ui.theme.BorderLight
import com.example.ui.theme.CardBackground
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryGreenLight
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextMedium
import com.example.ui.util.CurrencyFormatter
import com.example.ui.util.JalaliCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class GeneratedPdfInfo(
    val file: File,
    val displayName: String,
    val title: String,
    val savedLocationText: String
)

private fun iconForPdfType(type: PdfReportType): ImageVector {
    return when (type) {
        PdfReportType.ALL_TRANSACTIONS -> Icons.Default.ReceiptLong
        PdfReportType.ALL_SERVICES -> Icons.Default.Build
        PdfReportType.ALL_INCOMES -> Icons.Default.ArrowUpward
        PdfReportType.ALL_EXPENSES -> Icons.Default.ArrowDownward
        PdfReportType.SHOP_SETTLEMENT -> Icons.Default.Storefront
        PdfReportType.PERSONAL_SUMMARY -> Icons.Default.Person
        PdfReportType.BANK_STATEMENT -> Icons.Default.AccountBalance
        PdfReportType.COMPREHENSIVE -> Icons.Default.Assessment
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfExportSheet(
    report: ComprehensiveReport,
    categories: List<CategoryEntity>,
    services: List<ServiceEntity>,
    bankAccounts: List<BankAccountEntity>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var busyType by remember { mutableStateOf<PdfReportType?>(null) }
    var lastGenerated by remember { mutableStateOf<GeneratedPdfInfo?>(null) }
    var pendingSafFile by remember { mutableStateOf<Pair<File, String>?>(null) }
    var pendingSafTitle by remember { mutableStateOf("") }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val pending = pendingSafFile
        pendingSafFile = null
        if (uri != null && pending != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    PdfReportGenerator.copyPdfToUri(context, pending.first, uri)
                }
                res.onSuccess {
                    lastGenerated = GeneratedPdfInfo(
                        file = pending.first,
                        displayName = pending.second,
                        title = pendingSafTitle,
                        savedLocationText = "فایل در مسیر انتخابی شما ذخیره شد."
                    )
                    Toast.makeText(context, "فایل PDF با موفقیت ذخیره شد", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "خطا در ذخیره فایل", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Precompute preview metadata (row counts & total) for each preset under active filters
    val previews = remember(report, categories, services, bankAccounts) {
        PdfReportType.entries.associateWith { type ->
            PdfReportGenerator.buildTableModel(
                type = type,
                report = report,
                categories = categories,
                services = services,
                bankAccounts = bankAccounts
            )
        }
    }

    val activePeriodText = remember(report.filter) {
        when (report.filter.periodMode) {
            ReportPeriodMode.ALL_TIME -> "کل تاریخچه"
            ReportPeriodMode.MONTHLY -> "ماه ${JalaliCalendar.formatYearMonthKey(report.filter.selectedYearMonthKey)}"
            ReportPeriodMode.TODAY -> "امروز"
            ReportPeriodMode.LAST_7_DAYS -> "۷ روز اخیر"
            ReportPeriodMode.LAST_30_DAYS -> "۳۰ روز اخیر"
        }
    }
    val activeBankText = remember(report.filter.bankFilter) {
        when (val bf = report.filter.bankFilter) {
            BankFilterMode.All -> "همه بانک‌ها"
            is BankFilterMode.Specific -> bf.bankName
            BankFilterMode.Unassigned -> "بدون بانک مشخص"
        }
    }

    fun generateAndDownload(type: PdfReportType, forceSaf: Boolean = false) {
        if (busyType != null) return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        busyType = type
        scope.launch {
            val genResult = withContext(Dispatchers.IO) {
                runCatching {
                    PdfReportGenerator.generatePdfFile(
                        context = context,
                        type = type,
                        report = report,
                        categories = categories,
                        services = services,
                        bankAccounts = bankAccounts
                    )
                }
            }
            busyType = null
            genResult.onSuccess { (file, displayName) ->
                if (!forceSaf && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val saveRes = withContext(Dispatchers.IO) {
                        PdfReportGenerator.savePdfToDownloads(context, file, displayName)
                    }
                    saveRes.onSuccess {
                        lastGenerated = GeneratedPdfInfo(
                            file = file,
                            displayName = displayName,
                            title = type.title,
                            savedLocationText = "ذخیره شد در: Downloads/ShopLedger/$displayName"
                        )
                        Toast.makeText(
                            context,
                            "گزارش PDF در پوشه Downloads/ShopLedger ذخیره شد",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure {
                        // Fallback gracefully to SAF chooser if MediaStore insert fails
                        pendingSafFile = file to displayName
                        pendingSafTitle = type.title
                        createDocumentLauncher.launch(displayName)
                    }
                } else {
                    pendingSafFile = file to displayName
                    pendingSafTitle = type.title
                    createDocumentLauncher.launch(displayName)
                }
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    "خطا در ساخت PDF: ${err.message ?: "نامشخص"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun generateAndShare(type: PdfReportType) {
        if (busyType != null) return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        busyType = type
        scope.launch {
            val genResult = withContext(Dispatchers.IO) {
                runCatching {
                    PdfReportGenerator.generatePdfFile(
                        context = context,
                        type = type,
                        report = report,
                        categories = categories,
                        services = services,
                        bankAccounts = bankAccounts
                    )
                }
            }
            busyType = null
            genResult.onSuccess { (file, _) ->
                PdfReportGenerator.sharePdf(context, file, type.title)
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    "خطا در ساخت PDF: ${err.message ?: "نامشخص"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            // Header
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFEE2E2)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "خروجی PDF",
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ساخت و دانلود گزارش PDF",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextDark
                        )
                        Text(
                            text = "بازه: $activePeriodText • $activeBankText",
                            fontSize = 11.sp,
                            color = TextMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("pdf_sheet_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "بستن",
                        tint = TextMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Info pill
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, BorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "تمام فایل‌ها با تاریخ شمسی، ساعت دقیق، مبلغ، نوع/بانک و توضیحات تولید می‌شوند و از فیلترهای فعال گزارش پیروی می‌کنند.",
                    fontSize = 11.sp,
                    color = TextMedium,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Success banner after saving
            lastGenerated?.let { saved ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PrimaryGreenLight,
                    border = BorderStroke(1.dp, PrimaryGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = PrimaryGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "گزارش «${saved.title}» آماده شد!",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryGreen
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = saved.savedLocationText,
                            fontSize = 10.sp,
                            color = TextDark,
                            lineHeight = 14.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    PdfReportGenerator.openPdf(context, saved.file).onFailure {
                                        Toast.makeText(
                                            context,
                                            "برنامه‌ای برای باز کردن PDF یافت نشد",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pdf_open_saved_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("باز کردن", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { PdfReportGenerator.sharePdf(context, saved.file, saved.title) },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pdf_share_saved_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = PrimaryGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("اشتراک", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PrimaryGreen)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Scrollable list of PDF report presets
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(PdfReportType.entries, key = { it.name }) { type ->
                    val preview = previews[type]
                    val accent = Color(type.accentHex)
                    val isBusy = busyType == type
                    val recordCount = preview?.rowCount ?: 0

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardBackground,
                        border = BorderStroke(1.dp, BorderLight),
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_preset_card_${type.fileSlug}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = iconForPdfType(type),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = type.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextDark,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = accent.copy(alpha = 0.1f)
                                        ) {
                                            Text(
                                                text = "${CurrencyFormatter.formatNumber(recordCount)} ردیف",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = type.subtitle,
                                        fontSize = 10.5.sp,
                                        color = TextMedium,
                                        lineHeight = 15.sp
                                    )
                                    if (preview != null && recordCount > 0) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${preview.totalFooterLabel} ${preview.totalFooterValue}",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accent
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { generateAndDownload(type, forceSaf = false) },
                                    enabled = busyType == null,
                                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pdf_download_btn_${type.fileSlug}")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "در حال ساخت...",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "دانلود PDF",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { generateAndDownload(type, forceSaf = true) },
                                    enabled = busyType == null,
                                    modifier = Modifier.testTag("pdf_save_as_btn_${type.fileSlug}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FolderOpen,
                                        contentDescription = "ذخیره در مسیر دلخواه",
                                        tint = accent
                                    )
                                }

                                IconButton(
                                    onClick = { generateAndShare(type) },
                                    enabled = busyType == null,
                                    modifier = Modifier.testTag("pdf_share_btn_${type.fileSlug}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "اشتراک‌گذاری PDF",
                                        tint = accent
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
