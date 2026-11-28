package com.rakibul.hisabflow.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Custom Canvas charts only — no chart library is used anywhere in HisabFlow.
 * Every chart is interactive: tapping a bar / slice / point reports its index
 * through onSelect, and the screen shows the detail below the chart.
 */

data class BarEntry(val label: String, val incomeMinor: Long, val expenseMinor: Long)
data class DonutSlice(val label: String, val valueMinor: Long, val color: Color)
data class LinePoint(val label: String, val valueMinor: Long)

/** Grouped income-vs-expense bar chart. Tap a month's group to select it. */
@Composable
fun MonthlyBarChart(
    entries: List<BarEntry>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val incomeColor = MaterialTheme.colorScheme.primary
    val expenseColor = MaterialTheme.colorScheme.error
    val onSurface = MaterialTheme.colorScheme.onSurface
    val textMeasurer = rememberTextMeasurer()
    val maxValue = entries.maxOfOrNull { maxOf(it.incomeMinor, it.expenseMinor) }?.coerceAtLeast(1L) ?: 1L
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .pointerInput(entries) {
                detectTapGestures { offset ->
                    if (entries.isEmpty()) return@detectTapGestures
                    val groupWidth = size.width / entries.size
                    val index = (offset.x / groupWidth).toInt().coerceIn(0, entries.size - 1)
                    onSelect(index)
                }
            }
    ) {
        if (entries.isEmpty()) return@Canvas
        val groupWidth = size.width / entries.size
        val barWidth = (groupWidth * 0.28f).coerceAtLeast(4f)
        val chartHeight = size.height - 28f // room for labels
        entries.forEachIndexed { index, entry ->
            val centre = groupWidth * index + groupWidth / 2f
            val incomeH = chartHeight * (entry.incomeMinor.toFloat() / maxValue)
            val expenseH = chartHeight * (entry.expenseMinor.toFloat() / maxValue)
            val selected = index == selectedIndex
            drawRect(
                color = incomeColor.copy(alpha = if (selected) 1f else 0.75f),
                topLeft = Offset(centre - barWidth - 2f, chartHeight - incomeH),
                size = Size(barWidth, incomeH)
            )
            drawRect(
                color = expenseColor.copy(alpha = if (selected) 1f else 0.75f),
                topLeft = Offset(centre + 2f, chartHeight - expenseH),
                size = Size(barWidth, expenseH)
            )
            if (selected) {
                drawRect(
                    color = onSurface.copy(alpha = 0.25f),
                    topLeft = Offset(groupWidth * index, 0f),
                    size = Size(groupWidth, chartHeight)
                )
            }
            val labelLayout = textMeasurer.measure(
                text = entry.label,
                style = TextStyle(fontSize = 10.sp, color = onSurface)
            )
            drawText(
                textLayoutResult = labelLayout,
                topLeft = Offset(centre - labelLayout.size.width / 2f, size.height - 22f)
            )
        }
    }
}

/** Donut chart with a hole in the middle. Tap a slice to select it. */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.valueMinor }.coerceAtLeast(1L)
    val onSurface = MaterialTheme.colorScheme.onSurface
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .pointerInput(slices) {
                detectTapGestures { offset ->
                    if (slices.isEmpty()) return@detectTapGestures
                    val centre = Offset(size.width / 2f, size.height / 2f)
                    val dx = offset.x - centre.x
                    val dy = offset.y - centre.y
                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                    if (angle < 0) angle += 360f
                    // Donut starts at -90deg (top), so shift the tap angle the same way.
                    val shifted = (angle + 90f) % 360f
                    var acc = 0f
                    slices.forEachIndexed { index, slice ->
                        val sweep = slice.valueMinor.toFloat() / total * 360f
                        if (shifted in acc..(acc + sweep)) { onSelect(index); return@detectTapGestures }
                        acc += sweep
                    }
                }
            }
    ) {
        if (slices.isEmpty()) return@Canvas
        val radius = min(size.width, size.height) / 2f - 8f
        val stroke = radius * 0.45f
        val centre = Offset(size.width / 2f, size.height / 2f)
        var startAngle = -90f
        slices.forEachIndexed { index, slice ->
            val sweep = slice.valueMinor.toFloat() / total * 360f
            drawArc(
                color = slice.color,
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(centre.x - radius, centre.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = if (index == selectedIndex) stroke + 8f else stroke)
            )
            startAngle += sweep
        }
        // Centre hole outline.
        drawCircle(color = onSurface.copy(alpha = 0.08f), radius = radius - stroke, center = centre)
    }
}

/** Simple line chart for a monthly trend. Tap a point to select it. */
@Composable
fun TrendLineChart(
    points: List<LinePoint>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    // Hoisted: MaterialTheme reads are @Composable and cannot run inside the
    // Canvas DrawScope lambda below.
    val surfaceColor = MaterialTheme.colorScheme.surface
    val textMeasurer = rememberTextMeasurer()
    val maxValue = points.maxOfOrNull { it.valueMinor }?.coerceAtLeast(1L) ?: 1L
    val minValue = 0L
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .pointerInput(points) {
                detectTapGestures { offset ->
                    if (points.size < 2) return@detectTapGestures
                    val step = size.width / (points.size - 1)
                    val index = (offset.x / step).toInt().coerceIn(0, points.size - 1)
                    onSelect(index)
                }
            }
    ) {
        if (points.size < 2) return@Canvas
        val chartHeight = size.height - 28f
        val step = size.width / (points.size - 1)
        val coords = points.mapIndexed { index, point ->
            val x = step * index
            val ratio = (point.valueMinor - minValue).toFloat() / (maxValue - minValue).coerceAtLeast(1L)
            Offset(x, chartHeight - ratio * chartHeight)
        }
        val path = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            coords.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, color = lineColor, style = Stroke(width = 5f))
        coords.forEachIndexed { index, point ->
            drawCircle(
                color = if (index == selectedIndex) lineColor else surfaceColor,
                radius = if (index == selectedIndex) 10f else 7f,
                center = point
            )
            if (index == selectedIndex) {
                drawCircle(color = lineColor, radius = 5f, center = point)
            }
            val labelLayout = textMeasurer.measure(
                text = points[index].label,
                style = TextStyle(fontSize = 10.sp, color = onSurface, fontWeight = FontWeight.Normal)
            )
            drawText(
                textLayoutResult = labelLayout,
                topLeft = Offset(point.x - labelLayout.size.width / 2f, size.height - 22f)
            )
        }
    }
}

/** Small legend dot + label used under the charts. */
@Composable
fun LegendDot(color: Color, label: String) {
    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(10.dp)) { drawCircle(color = color) }
        androidx.compose.foundation.layout.Spacer(Modifier.size(4.dp))
        androidx.compose.material3.Text(label, fontSize = 12.sp)
    }
}
