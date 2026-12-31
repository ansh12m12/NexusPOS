package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.SaleEntity
import com.example.core.util.NexusFormatters
import com.example.ui.theme.LocalNexusSemanticColors
import com.example.ui.theme.NexusRadius
import com.example.ui.theme.TabularNumberStyle
import java.util.Calendar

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
    val reducedMotion = rememberReducedMotion()
    val stats = remember(values) {
        if (values.size < 2) null
        else {
            val safe = values.map { if (it.isFinite()) it else 0.0 }
            val maxV = (safe.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
            val minV = (safe.minOrNull() ?: 0.0).coerceAtLeast(0.0)
            val span = (maxV - minV).coerceAtLeast(1.0)
            Triple(safe, minV, span)
        }
    }
    val linePath = remember { Path() }
    val fillPath = remember { Path() }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(values, reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else if (stats != null) {
            progress.snapTo(0.85f)
            progress.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
        }
    }
    Canvas(
        modifier = modifier.semantics { contentDescription = "Sales trend sparkline" }
    ) {
        val (safeValues, minVal, span) = stats ?: return@Canvas
        val stepX = size.width / (safeValues.size - 1).coerceAtLeast(1)
        val verticalPad = 3.dp.toPx()
        val usableH = (size.height - verticalPad * 2).coerceAtLeast(1f)
        val pVal = progress.value

        linePath.reset()
        var prevX = 0f
        var prevY = 0f
        var lastX = 0f
        var lastY = 0f
        for (idx in safeValues.indices) {
            val norm = (((safeValues[idx] - minVal) / span).toFloat() * pVal).coerceIn(0f, 1f)
            val x = idx * stepX
            val y = size.height - verticalPad - (norm * usableH)
            if (idx == 0) {
                linePath.moveTo(x, y)
            } else {
                val cx = (prevX + x) / 2f
                val minSegY = minOf(prevY, y)
                val maxSegY = maxOf(prevY, y)
                linePath.cubicTo(
                    cx,
                    prevY.coerceIn(minSegY, maxSegY),
                    cx,
                    y.coerceIn(minSegY, maxSegY),
                    x,
                    y
                )
            }
            prevX = x
            prevY = y
            lastX = x
            lastY = y
        }
        fillPath.reset()
        fillPath.addPath(linePath)
        fillPath.lineTo(lastX, size.height)
        fillPath.lineTo(0f, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawCircle(
            color = lineColor,
            radius = 3.dp.toPx(),
            center = Offset(lastX, lastY)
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
    val semantics = LocalNexusSemanticColors.current
    val reducedMotion = rememberReducedMotion()
    var selectedIdx by remember(points, range) {
        mutableIntStateOf((points.indexOfLast { it.revenue > 0.0 }).takeIf { it >= 0 } ?: (points.size - 1).coerceAtLeast(0))
    }
    val anim = remember { Animatable(1f) }
    LaunchedEffect(points, range, reducedMotion) {
        if (reducedMotion) {
            anim.snapTo(1f)
        } else {
            anim.snapTo(0.25f)
            anim.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        }
    }

    val totalRevenue = remember(points) { points.sumOf { it.revenue } }
    val selected = points.getOrNull(selectedIdx)
    val hasData = totalRevenue > 0.0

    Surface(
        shape = RoundedCornerShape(NexusRadius.xl),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Revenue Pulse",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = selected?.let {
                            "$currencyCode ${NexusFormatters.formatDecimal2(it.revenue)}"
                        } ?: "$currencyCode ${NexusFormatters.formatDecimal2(totalRevenue)}",
                        style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle).copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (selected != null && hasData) {
                        Text(
                            text = "${selected.label} · ${selected.billCount} ${if (selected.billCount == 1) "bill" else "bills"} · Total $currencyCode ${NexusFormatters.formatDecimal2(totalRevenue)}",
                            style = TabularNumberStyle.merge(MaterialTheme.typography.labelSmall),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // Sleek segmented range track (Monekin / iOS style) with full 48.dp touch height
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semantics.tonalSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChartRange.entries.forEach { r ->
                                val isSelected = range == r
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 34.dp, minHeight = 48.dp)
                                        .clickable(role = Role.Tab) {
                                            if (!isSelected) haptic.tapLight()
                                            onRangeChange(r)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(28.dp)
                                            .defaultMinSize(minWidth = 30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent
                                            )
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = r.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!hasData) {
                BrandedEmptyState(
                    illustrationRes = R.drawable.img_empty_analytics_1798133087362,
                    title = "No sales recorded yet",
                    message = "Complete your first bill in POS to unlock live revenue trends.",
                    primaryLabel = if (onEmptyCtaClick != null) "Open POS" else null,
                    onPrimaryClick = onEmptyCtaClick,
                    imageWidth = 148.dp
                )
            } else {
                val primary = MaterialTheme.colorScheme.primary
                val primarySoft = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                val primaryLight = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                val gridColor = semantics.borderSubtle

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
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
                    val barW = (slotW * 0.52f).coerceIn(10.dp.toPx(), 38.dp.toPx())
                    val topPad = 8.dp.toPx()
                    val bottomPad = 2.dp.toPx()
                    val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    // Quiet horizontal hairline gridlines
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = topPad + usableH * (1f - frac)
                        drawLine(
                            color = gridColor.copy(alpha = 0.7f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 0.75.dp.toPx()
                        )
                    }

                    points.forEachIndexed { idx, p ->
                        val safeRev = if (p.revenue.isFinite()) p.revenue.coerceAtLeast(0.0) else 0.0
                        val frac = ((safeRev / maxVal).toFloat() * anim.value).coerceIn(0f, 1f)
                        val barH = (frac * usableH).coerceAtLeast(if (safeRev > 0) 6.dp.toPx() else 3.dp.toPx())
                        val x = idx * slotW + (slotW - barW) / 2f
                        val y = size.height - bottomPad - barH
                        val isSelected = idx == selectedIdx
                        if (isSelected) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(primary, primaryLight),
                                    startY = y,
                                    endY = size.height - bottomPad
                                ),
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                            )
                        } else {
                            drawRoundRect(
                                color = primarySoft,
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                            )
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
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
