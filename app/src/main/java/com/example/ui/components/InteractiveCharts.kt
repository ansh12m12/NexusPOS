package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.SaleEntity
import com.example.core.util.NexusFormatters
import com.example.ui.theme.TabularNumberStyle
import java.util.Calendar
import java.util.Locale

enum class ChartRange(val label: String) {
    DAY("D"),
    WEEK("W"),
    MONTH("M"),
    YEAR("Y")
}

@Immutable
data class RevenueChartPoint(
    val label: String,
    val revenue: Double,
    val billCount: Int = 0
)

fun aggregateRevenueBuckets(
    invoices: List<SaleEntity>,
    range: ChartRange,
    nowMs: Long = System.currentTimeMillis()
): List<RevenueChartPoint> {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    return when (range) {
        ChartRange.DAY -> {
            val startDay = (cal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val bucketSpan = 4L * 3_600_000L
            val endDay = startDay + 6L * bucketSpan
            val sums = DoubleArray(6)
            val counts = IntArray(6)
            for (sale in invoices) {
                if (sale.status != "COMPLETED" && sale.status != "PARTIAL_RETURN") continue
                val t = sale.createdAtMs
                if (t in startDay until endDay) {
                    val idx = ((t - startDay) / bucketSpan).toInt()
                    sums[idx] += if (sale.grandTotal.isFinite()) sale.grandTotal else 0.0
                    counts[idx]++
                }
            }
            val labels = listOf("0-4h", "4-8h", "8-12h", "12-16h", "16-20h", "20-24h")
            List(6) { idx -> RevenueChartPoint(labels[idx], sums[idx], counts[idx]) }
        }
        ChartRange.WEEK -> {
            val starts = LongArray(7)
            val ends = LongArray(7)
            val labels = Array(7) { "" }
            for (i in 0 until 7) {
                val offset = 6 - i
                val c = (cal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -offset)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val start = c.timeInMillis
                starts[i] = start
                ends[i] = start + 86_400_000L
                labels[i] = NexusFormatters.formatDayOfWeek(start)
            }
            val sums = DoubleArray(7)
            val counts = IntArray(7)
            for (sale in invoices) {
                if (sale.status != "COMPLETED" && sale.status != "PARTIAL_RETURN") continue
                val t = sale.createdAtMs
                for (i in 0 until 7) {
                    if (t >= starts[i] && t < ends[i]) {
                        sums[i] += if (sale.grandTotal.isFinite()) sale.grandTotal else 0.0
                        counts[i]++
                        break
                    }
                }
            }
            List(7) { i -> RevenueChartPoint(labels[i], sums[i], counts[i]) }
        }
        ChartRange.MONTH -> {
            val weekSpan = 7L * 86_400_000L
            val windowStart = nowMs - 4L * weekSpan
            val sums = DoubleArray(4)
            val counts = IntArray(4)
            for (sale in invoices) {
                if (sale.status != "COMPLETED" && sale.status != "PARTIAL_RETURN") continue
                val t = sale.createdAtMs
                if (t in windowStart until nowMs) {
                    val idx = ((t - windowStart) / weekSpan).toInt()
                    sums[idx] += if (sale.grandTotal.isFinite()) sale.grandTotal else 0.0
                    counts[idx]++
                }
            }
            List(4) { i -> RevenueChartPoint("Wk ${i + 1}", sums[i], counts[i]) }
        }
        ChartRange.YEAR -> {
            val starts = LongArray(6)
            val ends = LongArray(6)
            val labels = Array(6) { "" }
            for (i in 0 until 6) {
                val m = 5 - i
                val c = (cal.clone() as Calendar).apply {
                    add(Calendar.MONTH, -m)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val start = c.timeInMillis
                c.add(Calendar.MONTH, 1)
                starts[i] = start
                ends[i] = c.timeInMillis
                labels[i] = NexusFormatters.formatMonthShort(start)
            }
            val sums = DoubleArray(6)
            val counts = IntArray(6)
            for (sale in invoices) {
                if (sale.status != "COMPLETED" && sale.status != "PARTIAL_RETURN") continue
                val t = sale.createdAtMs
                for (i in 0 until 6) {
                    if (t >= starts[i] && t < ends[i]) {
                        sums[i] += if (sale.grandTotal.isFinite()) sale.grandTotal else 0.0
                        counts[i]++
                        break
                    }
                }
            }
            List(6) { i -> RevenueChartPoint(labels[i], sums[i], counts[i]) }
        }
    }
}

@Composable
fun MiniSparkline(
    values: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(values) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
    }
    Canvas(
        modifier = modifier.semantics { contentDescription = "Sales trend sparkline" }
    ) {
        if (values.size < 2) return@Canvas
        val safeValues = values.map { if (it.isFinite()) it else 0.0 }
        val maxVal = (safeValues.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val minVal = (safeValues.minOrNull() ?: 0.0).coerceAtLeast(0.0)
        val span = (maxVal - minVal).coerceAtLeast(1.0)
        val stepX = size.width / (safeValues.size - 1).coerceAtLeast(1)
        val verticalPad = 4.dp.toPx()
        val usableH = (size.height - verticalPad * 2).coerceAtLeast(1f)

        val points = safeValues.mapIndexed { idx, v ->
            val norm = (((v - minVal) / span).toFloat() * progress.value).coerceIn(0f, 1f)
            Offset(
                x = idx * stepX,
                y = size.height - verticalPad - (norm * usableH)
            )
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val cx = (prev.x + curr.x) / 2f
                cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
        drawCircle(
            color = lineColor,
            radius = 3.5.dp.toPx(),
            center = points.last()
        )
    }
}

@Composable
fun InteractiveRevenueChartCard(
    range: ChartRange,
    onRangeChange: (ChartRange) -> Unit,
    points: List<RevenueChartPoint>,
    currencyCode: String,
    modifier: Modifier = Modifier,
    onEmptyCtaClick: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    var selectedIdx by remember(points, range) {
        mutableIntStateOf((points.indexOfLast { it.revenue > 0.0 }).takeIf { it >= 0 } ?: (points.size - 1).coerceAtLeast(0))
    }
    val anim = remember { Animatable(0f) }
    LaunchedEffect(points, range) {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }

    val totalRevenue = points.sumOf { it.revenue }
    val selected = points.getOrNull(selectedIdx)
    val hasData = totalRevenue > 0.0

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Revenue Pulse",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        selected?.let {
                            "${it.label} · $currencyCode ${com.example.core.util.NexusFormatters.formatDecimal2(it.revenue)} (${it.billCount} bills)"
                        } ?: "Total $currencyCode ${com.example.core.util.NexusFormatters.formatDecimal2(totalRevenue)}",
                        style = TabularNumberStyle.merge(MaterialTheme.typography.bodySmall),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ChartRange.entries.forEach { r ->
                        FilterChip(
                            selected = range == r,
                            onClick = {
                                haptic.tapLight()
                                onRangeChange(r)
                            },
                            label = { Text(r.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            if (!hasData) {
                BrandedEmptyState(
                    illustrationRes = R.drawable.img_empty_analytics_1798133087362,
                    title = "No sales recorded in this period",
                    message = "Complete your first checkout in POS to unlock live revenue trends and comparisons.",
                    primaryLabel = if (onEmptyCtaClick != null) "Open POS" else null,
                    onPrimaryClick = onEmptyCtaClick,
                    imageWidth = 156.dp
                )
            } else {
                val primary = MaterialTheme.colorScheme.primary
                val primaryMuted = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                val accent = MaterialTheme.colorScheme.tertiary
                val gridColor = MaterialTheme.colorScheme.outlineVariant

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .pointerInput(points) {
                                detectTapGestures { offset ->
                                    if (points.isEmpty() || size.width <= 0) return@detectTapGestures
                                    val idx = ((offset.x / size.width) * points.size)
                                        .toInt()
                                        .coerceIn(0, points.lastIndex)
                                    if (idx != selectedIdx) {
                                        selectedIdx = idx
                                        haptic.tapLight()
                                    }
                                }
                            }
                            .pointerInput(points) {
                                detectHorizontalDragGestures { change, _ ->
                                    change.consume()
                                    if (points.isEmpty() || size.width <= 0) return@detectHorizontalDragGestures
                                    val idx = ((change.position.x / size.width) * points.size)
                                        .toInt()
                                        .coerceIn(0, points.lastIndex)
                                    if (idx != selectedIdx) {
                                        selectedIdx = idx
                                        haptic.tapLight()
                                    }
                                }
                            }
                    ) {
                        val maxVal = (points.maxOfOrNull { if (it.revenue.isFinite()) it.revenue else 0.0 } ?: 1.0).coerceAtLeast(1.0)
                        val count = points.size.coerceAtLeast(1)
                        val slotW = size.width / count
                        val barW = (slotW * 0.56f).coerceIn(10.dp.toPx(), 42.dp.toPx())
                        val topPad = 12.dp.toPx()
                        val bottomPad = 6.dp.toPx()
                        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                        // Subtle horizontal hairline gridlines
                        listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                            val y = topPad + usableH * (1f - frac)
                            drawLine(
                                color = gridColor.copy(alpha = 0.6f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        val centers = mutableListOf<Offset>()
                        points.forEachIndexed { idx, p ->
                            val safeRev = if (p.revenue.isFinite()) p.revenue.coerceAtLeast(0.0) else 0.0
                            val frac = ((safeRev / maxVal).toFloat() * anim.value).coerceIn(0f, 1f)
                            val barH = (frac * usableH).coerceAtLeast(if (safeRev > 0) 4.dp.toPx() else 2.dp.toPx())
                            val x = idx * slotW + (slotW - barW) / 2f
                            val y = size.height - bottomPad - barH
                            val isSelected = idx == selectedIdx
                            drawRoundRect(
                                color = if (isSelected) primary else primaryMuted,
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                            centers.add(Offset(x + barW / 2f, y))
                        }

                        if (centers.size >= 2) {
                            val linePath = Path().apply {
                                moveTo(centers.first().x, centers.first().y)
                                for (i in 1 until centers.size) {
                                    val prev = centers[i - 1]
                                    val curr = centers[i]
                                    val cx = (prev.x + curr.x) / 2f
                                    cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                                }
                            }
                            drawPath(
                                path = linePath,
                                color = primary.copy(alpha = 0.75f),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        centers.getOrNull(selectedIdx)?.let { c ->
                            drawCircle(color = Color.White, radius = 6.dp.toPx(), center = c)
                            drawCircle(color = accent, radius = 4.dp.toPx(), center = c)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    points.forEachIndexed { idx, p ->
                        val isSelected = idx == selectedIdx
                        Text(
                            text = p.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (selected != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Drag or tap bars to inspect",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Window total: $currencyCode ${com.example.core.util.NexusFormatters.formatDecimal2(totalRevenue)}",
                                style = TabularNumberStyle.merge(MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
