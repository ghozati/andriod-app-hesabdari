package com.example.ui.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryOrange
import com.example.ui.theme.TextDark
import com.example.ui.theme.TextMedium
import com.example.ui.util.CurrencyFormatter
import kotlin.math.max

/**
 * Interactive Grouped Bar Chart for Monthly Inflows vs Outflows (plus optional Services).
 * Accepts items in chronological order (oldest -> newest) or reverses descending lists automatically.
 */
@Composable
fun MonthlyCashFlowBarChart(
    months: List<MonthlyBreakdownItem>,
    showServicesBar: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (months.isEmpty()) return

    val chronological = remember(months) { months.sortedBy { it.yearMonthKey } }
    var selectedIdx by remember(chronological) { mutableIntStateOf(chronological.lastIndex) }
    val safeIdx = selectedIdx.coerceIn(0, chronological.lastIndex)
    val selectedMonth = chronological[safeIdx]

    val maxVal = remember(chronological, showServicesBar) {
        var m = 1.0
        for (item in chronological) {
            m = max(m, item.totalInflow)
            m = max(m, item.totalOutflow)
            if (showServicesBar) m = max(m, item.servicesValue)
        }
        m
    }

    val scrollState = rememberScrollState()
    val servicePurple = Color(0xFF7E22CE)

    Column(modifier = modifier.fillMaxWidth()) {
        // Legend + Selected Month Inspector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendDot(color = PrimaryGreen, label = "واریزی")
                ChartLegendDot(color = PrimaryOrange, label = "برداشت")
                if (showServicesBar) {
                    ChartLegendDot(color = servicePurple, label = "خدمات")
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFF1F5F9)
            ) {
                Text(
                    text = selectedMonth.monthLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Selected month exact readout
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFF8FAFC),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("واریزی ماه", fontSize = 10.sp, color = TextMedium)
                    Text(
                        text = "+${CurrencyFormatter.format(selectedMonth.totalInflow)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryGreen
                    )
                }
                Column {
                    Text("برداشت ماه", fontSize = 10.sp, color = TextMedium)
                    Text(
                        text = "−${CurrencyFormatter.format(selectedMonth.totalOutflow)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryOrange
                    )
                }
                if (showServicesBar) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("خدمات ماه", fontSize = 10.sp, color = TextMedium)
                        Text(
                            text = CurrencyFormatter.format(selectedMonth.servicesValue),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = servicePurple
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Horizontally scrollable bars so labels stay crisp even across 12+ months
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            chronological.forEachIndexed { idx, item ->
                val isSelected = idx == safeIdx
                val groupWidth = if (showServicesBar) 66.dp else 54.dp

                Column(
                    modifier = Modifier
                        .width(groupWidth)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) Color(0xFFF1F5F9) else Color.Transparent)
                        .clickable { selectedIdx = idx }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                    ) {
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        val gridColor = Color(0xFFE2E8F0)
                        for (step in 1..3) {
                            val y = size.height * (1f - step / 3f)
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }

                        val barCount = if (showServicesBar) 3 else 2
                        val gap = 4.dp.toPx()
                        val totalGaps = gap * (barCount - 1)
                        val barWidth = ((size.width - totalGaps) / barCount).coerceAtLeast(6f)
                        val minBarH = 4.dp.toPx()

                        val valuesAndColors = buildList {
                            add(item.totalInflow to PrimaryGreen)
                            add(item.totalOutflow to PrimaryOrange)
                            if (showServicesBar) add(item.servicesValue to servicePurple)
                        }

                        valuesAndColors.forEachIndexed { bIdx, (value, color) ->
                            val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
                            val barH = if (value > 0) max(minBarH, size.height * ratio) else 0f
                            if (barH > 0f) {
                                val x = bIdx * (barWidth + gap)
                                val top = size.height - barH
                                drawRoundRect(
                                    color = if (isSelected) color else color.copy(alpha = 0.78f),
                                    topLeft = Offset(x, top),
                                    size = Size(barWidth, barH),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = item.shortLabel,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) TextDark else TextMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Single-series Rounded Bar Chart (e.g. Monthly Services Value Trend).
 */
@Composable
fun SingleSeriesMonthlyBarChart(
    points: List<MonthlyServicePoint>,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return
    val maxVal = remember(points) { points.maxOfOrNull { it.totalAmount }?.coerceAtLeast(1.0) ?: 1.0 }
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    val safeIdx = selectedIdx.coerceIn(0, points.lastIndex)
    val selected = points[safeIdx]

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${selected.monthLabel} (${CurrencyFormatter.formatNumber(selected.count)} خدمت)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
            Text(
                text = CurrencyFormatter.format(selected.totalAmount),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = barColor
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            points.forEachIndexed { idx, pt ->
                val isSelected = idx == safeIdx
                Column(
                    modifier = Modifier
                        .width(52.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) barColor.copy(alpha = 0.08f) else Color.Transparent)
                        .clickable { selectedIdx = idx }
                        .padding(vertical = 6.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                    ) {
                        val ratio = (pt.totalAmount / maxVal).toFloat().coerceIn(0f, 1f)
                        val barH = if (pt.totalAmount > 0) max(6.dp.toPx(), size.height * ratio) else 0f
                        if (barH > 0f) {
                            drawRoundRect(
                                color = if (isSelected) barColor else barColor.copy(alpha = 0.65f),
                                topLeft = Offset(size.width * 0.2f, size.height - barH),
                                size = Size(size.width * 0.6f, barH),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = pt.shortLabel,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) barColor else TextMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

data class DonutSegment(
    val label: String,
    val amount: Double,
    val sharePercent: Float,
    val color: Color
)

/**
 * Crisp Donut Chart with center KPI and FlowRow legend chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DonutBreakdownChart(
    segments: List<DonutSegment>,
    centerTitle: String,
    centerValue: String,
    modifier: Modifier = Modifier
) {
    val nonZero = remember(segments) { segments.filter { it.amount > 0.0 } }
    if (nonZero.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(180.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(168.dp)) {
                val strokeWidth = 24.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                val arcSize = Size(diameter, diameter)

                val total = nonZero.sumOf { it.amount }.coerceAtLeast(1.0)
                val gapDegrees = if (nonZero.size > 1) 3f else 0f
                var startAngle = -90f

                for (seg in nonZero) {
                    val sweepRaw = ((seg.amount / total) * 360.0).toFloat()
                    val sweep = (sweepRaw - gapDegrees).coerceAtLeast(2f)
                    drawArc(
                        color = seg.color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += sweepRaw
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = centerTitle,
                    fontSize = 11.sp,
                    color = TextMedium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = centerValue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    color = TextDark
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            nonZero.take(8).forEach { seg ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF8FAFC)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(seg.color)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "${seg.label} (${seg.sharePercent.toInt()}%)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextDark
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, fontSize = 11.sp, color = TextMedium, fontWeight = FontWeight.Medium)
    }
}
