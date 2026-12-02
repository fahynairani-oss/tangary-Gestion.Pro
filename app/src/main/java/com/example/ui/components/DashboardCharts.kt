package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.currency.AriaryFormatter
import com.example.core.dashboard.AnnualBudgetSummary
import com.example.core.dashboard.ExpenseCategorySlice
import com.example.core.dashboard.MonthlyCashflowPoint
import com.example.core.dashboard.TaskProductivitySummary
import com.example.core.date.TangaryDateUtil
import com.example.data.local.entity.ProjectEntity
import com.example.ui.theme.*
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * A. Courbe d'évolution financière sur 12 mois (Revenus vs Dépenses) avec inspection interactive.
 */
@Composable
fun FinancialEvolutionLineChart(
    year: Int,
    series: List<MonthlyCashflowPoint>,
    onOpenFinance: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMonthIdx by remember(year, series) {
        val lastNonZero = series.indexOfLast { it.revenueAr > 0L || it.expenseAr > 0L }
        mutableIntStateOf(if (lastNonZero >= 0) lastNonZero else 0)
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val animProgress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "line_chart_anim"
    )

    val hasData = series.any { it.revenueAr > 0L || it.expenseAr > 0L }
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth().testTag("chart_financial_evolution")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Évolution financière ($year)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Courbe mensuelle Revenus vs Dépenses",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenFinance) {
                    Text("Finances")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            if (!hasData) {
                ChartEmptyBanner(
                    icon = Icons.Default.ShowChart,
                    message = "Aucune opération enregistrée en $year. Ajoutez une recette ou une dépense pour afficher la courbe d'évolution."
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ChartLegendChip(label = "Revenus", color = Emerald600)
                    ChartLegendChip(label = "Dépenses", color = SemanticError)
                }

                val selectedPoint = series.getOrNull(selectedMonthIdx)
                if (selectedPoint != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${TangaryDateUtil.monthNameFrench(selectedPoint.month)} $year",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "+${AriaryFormatter.format(selectedPoint.revenueAr)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = Emerald600
                                )
                                Text(
                                    text = "-${AriaryFormatter.format(selectedPoint.expenseAr)}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = SemanticError
                                )
                            }
                        }
                    }
                }

                val maxVal = series.maxOf { maxOf(it.revenueAr, it.expenseAr) }.coerceAtLeast(1L)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .pointerInput(series) {
                            detectTapGestures { offset ->
                                if (series.isNotEmpty() && size.width > 0) {
                                    val step = size.width.toFloat() / (series.size - 1).coerceAtLeast(1)
                                    val idx = (offset.x / step).roundToInt().coerceIn(0, series.lastIndex)
                                    selectedMonthIdx = idx
                                }
                            }
                        }
                ) {
                    val padTop = 14.dp.toPx()
                    val padBottom = 14.dp.toPx()
                    val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val stepX = if (series.size > 1) size.width / (series.size - 1) else size.width

                    // Grille horizontale
                    for (i in 0..3) {
                        val y = padTop + (usableH * i / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                        )
                    }

                    fun yFor(value: Long): Float {
                        val ratio = (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * animProgress
                        return padTop + usableH * (1f - ratio)
                    }

                    val revPath = Path()
                    val revFill = Path()
                    val expPath = Path()

                    series.forEachIndexed { idx, pt ->
                        val x = idx * stepX
                        val yr = yFor(pt.revenueAr)
                        val ye = yFor(pt.expenseAr)
                        if (idx == 0) {
                            revPath.moveTo(x, yr)
                            revFill.moveTo(x, padTop + usableH)
                            revFill.lineTo(x, yr)
                            expPath.moveTo(x, ye)
                        } else {
                            revPath.lineTo(x, yr)
                            revFill.lineTo(x, yr)
                            expPath.lineTo(x, ye)
                        }
                        if (idx == series.lastIndex) {
                            revFill.lineTo(x, padTop + usableH)
                            revFill.close()
                        }
                    }

                    drawPath(
                        path = revFill,
                        brush = Brush.verticalGradient(
                            colors = listOf(Emerald500.copy(alpha = 0.24f), Color.Transparent)
                        )
                    )
                    drawPath(
                        path = revPath,
                        color = Emerald600,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = expPath,
                        color = SemanticError,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Ligne guide verticale du mois sélectionné
                    val selX = selectedMonthIdx * stepX
                    drawLine(
                        color = Gold500.copy(alpha = 0.7f),
                        start = Offset(selX, padTop),
                        end = Offset(selX, padTop + usableH),
                        strokeWidth = 1.5.dp.toPx()
                    )

                    series.forEachIndexed { idx, pt ->
                        val x = idx * stepX
                        val isSel = idx == selectedMonthIdx
                        val yr = yFor(pt.revenueAr)
                        val ye = yFor(pt.expenseAr)
                        drawCircle(color = Emerald600, radius = if (isSel) 5.5.dp.toPx() else 3.dp.toPx(), center = Offset(x, yr))
                        drawCircle(color = SemanticError, radius = if (isSel) 5.5.dp.toPx() else 3.dp.toPx(), center = Offset(x, ye))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    series.forEachIndexed { idx, pt ->
                        val isSelected = idx == selectedMonthIdx
                        Text(
                            text = pt.shortLabel.take(1),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Emerald600 else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedMonthIdx = idx },
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * B. Répartition des dépenses par catégorie (Donut chart interactif).
 */
@Composable
fun ExpenseCategoryDonutChart(
    periodLabel: String,
    slices: List<ExpenseCategorySlice>,
    onInspectExpenses: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSliceIdx by remember(slices) { mutableIntStateOf(0) }
    val totalExpenseAr = slices.sumOf { it.amountAr }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val sweepAnim by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "donut_anim"
    )

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth().testTag("chart_expense_donut")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Répartition des dépenses",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = periodLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onInspectExpenses) {
                    Text("Dépenses")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            if (slices.isEmpty() || totalExpenseAr <= 0L) {
                ChartEmptyBanner(
                    icon = Icons.Default.DonutLarge,
                    message = "Aucune dépense enregistrée sur la période sélectionnée."
                )
            } else {
                val activeSlice = slices.getOrNull(selectedSliceIdx) ?: slices.first()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(152.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(slices) {
                                    detectTapGestures { offset ->
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val dx = offset.x - cx
                                        val dy = offset.y - cy
                                        val r = hypot(dx.toDouble(), dy.toDouble())
                                        val minDim = minOf(size.width, size.height).toFloat()
                                        if (r > minDim * 0.18f) {
                                            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                            angle = (angle + 90f + 360f) % 360f
                                            var acc = 0f
                                            slices.forEachIndexed { idx, sl ->
                                                val sweep = (sl.percentage / 100f) * 360f
                                                if (angle in acc..(acc + sweep)) {
                                                    selectedSliceIdx = idx
                                                    return@detectTapGestures
                                                }
                                                acc += sweep
                                            }
                                        }
                                    }
                                }
                        ) {
                            val strokeW = 24.dp.toPx()
                            val inset = strokeW / 2f + 4.dp.toPx()
                            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                            var startAngle = -90f
                            slices.forEachIndexed { idx, slice ->
                                val sweep = ((slice.percentage / 100f) * 360f * sweepAnim).coerceAtLeast(2f)
                                val isSelected = idx == selectedSliceIdx
                                drawArc(
                                    color = Color(slice.colorHex),
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = if (isSelected) strokeW + 5.dp.toPx() else strokeW, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = AriaryFormatter.formatCompact(totalExpenseAr),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        slices.forEachIndexed { idx, slice ->
                            val isSelected = idx == selectedSliceIdx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        else Color.Transparent
                                    )
                                    .clickable { selectedSliceIdx = idx }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(slice.colorHex))
                                )
                                Text(
                                    text = slice.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${slice.percentage.roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeSlice.category,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${AriaryFormatter.format(activeSlice.amountAr)} (${String.format(java.util.Locale.FRENCH, "%.1f", activeSlice.percentage)}%)",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color(activeSlice.colorHex),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * C. Comparaison mensuelle en barres (Revenus, Dépenses, Résultat net).
 */
@Composable
fun MonthlyComparisonBarChart(
    year: Int,
    series: List<MonthlyCashflowPoint>,
    onOpenFinance: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showNetMode by remember { mutableStateOf(false) }
    var selectedIdx by remember(year, series) {
        val lastNonZero = series.indexOfLast { it.revenueAr > 0L || it.expenseAr > 0L }
        mutableIntStateOf(if (lastNonZero >= 0) lastNonZero else 0)
    }
    val hasData = series.any { it.revenueAr > 0L || it.expenseAr > 0L }

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth().testTag("chart_monthly_bars")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Comparaison mensuelle ($year)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (showNetMode) "Résultat net mensuel" else "Revenus vs Dépenses par mois",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilterChip(
                    selected = showNetMode,
                    onClick = { showNetMode = !showNetMode },
                    label = { Text(if (showNetMode) "Net" else "Rec./Dép.") }
                )
            }

            if (!hasData) {
                ChartEmptyBanner(
                    icon = Icons.Default.BarChart,
                    message = "Aucune donnée mensuelle à comparer pour $year."
                )
            } else {
                val sel = series.getOrNull(selectedIdx)
                if (sel != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .clickable { onOpenFinance() }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(TangaryDateUtil.monthNameFrench(sel.month), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Net : ${AriaryFormatter.format(sel.netAr)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                            color = if (sel.netAr >= 0L) Emerald600 else SemanticError
                        )
                    }
                }

                if (!showNetMode) {
                    TangaryDualBarChart(
                        items = series.map { BarSeriesItem(it.shortLabel.take(1), it.revenueAr, it.expenseAr) },
                        primaryLabel = "Revenus",
                        secondaryLabel = "Dépenses",
                        primaryColor = Emerald600,
                        secondaryColor = SemanticError
                    )
                } else {
                    val maxAbs = series.maxOf { kotlin.math.abs(it.netAr) }.coerceAtLeast(1L)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .pointerInput(series) {
                                detectTapGestures { offset ->
                                    if (series.isNotEmpty() && size.width > 0) {
                                        val gw = size.width.toFloat() / series.size
                                        selectedIdx = (offset.x / gw).toInt().coerceIn(0, series.lastIndex)
                                    }
                                }
                            }
                    ) {
                        val midY = size.height / 2f
                        drawLine(color = SoftGray500.copy(alpha = 0.5f), start = Offset(0f, midY), end = Offset(size.width, midY), strokeWidth = 1.dp.toPx())
                        val gw = size.width / series.size
                        val bw = (gw * 0.55f).coerceAtMost(22.dp.toPx())
                        series.forEachIndexed { idx, pt ->
                            val ratio = (kotlin.math.abs(pt.netAr).toFloat() / maxAbs.toFloat()).coerceIn(0f, 1f)
                            val bh = (ratio * (midY - 8.dp.toPx())).coerceAtLeast(3f)
                            val x = idx * gw + (gw - bw) / 2f
                            if (pt.netAr >= 0L) {
                                drawRoundRect(color = Emerald600, topLeft = Offset(x, midY - bh), size = Size(bw, bh), cornerRadius = CornerRadius(6f, 6f))
                            } else {
                                drawRoundRect(color = SemanticError, topLeft = Offset(x, midY), size = Size(bw, bh), cornerRadius = CornerRadius(6f, 6f))
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        series.forEachIndexed { idx, pt ->
                            Text(
                                text = pt.shortLabel.take(1),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                                color = if (idx == selectedIdx) MidnightBlue600 else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).clickable { selectedIdx = idx },
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * D. Exécution du Budget Annuel (prévu, utilisé, restant, % d'exécution).
 */
@Composable
fun AnnualBudgetCard(
    summary: AnnualBudgetSummary,
    onOpenPlanning: () -> Unit,
    modifier: Modifier = Modifier
) {
    val execClamped = (summary.executionPercent / 100f).coerceIn(0f, 1f)
    val gaugeColor = when {
        summary.executionPercent > 100f -> SemanticError
        summary.executionPercent >= 80f -> SemanticWarning
        else -> Emerald600
    }

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onOpenPlanning() }
            .testTag("chart_annual_budget")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Exécution du Budget ${summary.year}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (summary.hasPlannedBudget) "Suivi dépenses prévues vs réalisées" else "Aucun budget annuel saisi pour ${summary.year}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenPlanning) {
                    Text("Planifier")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            if (!summary.hasPlannedBudget) {
                ChartEmptyBanner(
                    icon = Icons.Default.RequestQuote,
                    message = "Définissez votre budget annuel dans Planification pour suivre votre taux d'exécution en temps réel."
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text("Dépenses réalisées", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = AriaryFormatter.format(summary.actualExpenseAr),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                            color = gaugeColor
                        )
                    }
                    Surface(
                        color = gaugeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${summary.executionPercent.roundToInt()}% exécuté",
                            style = MaterialTheme.typography.labelMedium,
                            color = gaugeColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { execClamped },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = gaugeColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Budget prévu", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = AriaryFormatter.format(summary.plannedExpenseAr),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (summary.remainingExpenseBudgetAr >= 0L) "Reste disponible" else "Dépassement",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = AriaryFormatter.format(kotlin.math.abs(summary.remainingExpenseBudgetAr)),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = if (summary.remainingExpenseBudgetAr >= 0L) Emerald600 else SemanticError
                        )
                    }
                }
            }
        }
    }
}

/**
 * E. Progression des projets actifs.
 */
@Composable
fun ProjectsProgressSection(
    projects: List<ProjectEntity>,
    onOpenProjects: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth().testTag("section_projects_progress")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Progression des Projets (${projects.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onOpenProjects) {
                    Text("Tout voir")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            if (projects.isEmpty()) {
                ChartEmptyBanner(
                    icon = Icons.Default.FolderSpecial,
                    message = "Aucun projet actif dans cet espace. Créez un projet pour suivre son avancement."
                )
            } else {
                projects.take(4).forEach { proj ->
                    val pct = proj.progressionPercent.coerceIn(0, 100)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenProjects() }
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = proj.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = Emerald600
                            )
                        }
                        LinearProgressIndicator(
                            progress = { pct / 100f },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                            color = Emerald600,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(proj.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "Échéance : ${TangaryDateUtil.fromEpochDay(proj.endEpochDay).toFrenchShort()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * F. Productivité des tâches (Terminées, En cours, En attente, En retard).
 */
@Composable
fun TaskProductivityCard(
    summary: TaskProductivitySummary,
    onSelectStatus: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth().testTag("section_task_productivity")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Productivité & Statut des Tâches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { onSelectStatus(null) }) {
                    Text("Tâches")
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            if (summary.total == 0) {
                ChartEmptyBanner(
                    icon = Icons.Default.TaskAlt,
                    message = "Aucune tâche planifiée pour cet espace. Ajoutez vos tâches pour suivre votre productivité."
                )
            } else {
                // Barre segmentée proportionnelle
                val totalF = summary.total.toFloat().coerceAtLeast(1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(999.dp))
                ) {
                    if (summary.completed > 0) {
                        Box(modifier = Modifier.weight(summary.completed / totalF).fillMaxHeight().background(Emerald600))
                    }
                    if (summary.inProgress > 0) {
                        Box(modifier = Modifier.weight(summary.inProgress / totalF).fillMaxHeight().background(SemanticInfo))
                    }
                    if (summary.pending > 0) {
                        Box(modifier = Modifier.weight(summary.pending / totalF).fillMaxHeight().background(Gold500))
                    }
                    if (summary.overdue > 0) {
                        Box(modifier = Modifier.weight(summary.overdue / totalF).fillMaxHeight().background(SemanticError))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProductivityPill("Terminées (${summary.completed})", Emerald600) { onSelectStatus("TERMINE") }
                    ProductivityPill("En cours (${summary.inProgress})", SemanticInfo) { onSelectStatus("EN_COURS") }
                    ProductivityPill("En attente (${summary.pending})", Gold600) { onSelectStatus("A_FAIRE") }
                    ProductivityPill("En retard (${summary.overdue})", SemanticError) { onSelectStatus("EN_RETARD") }
                }
            }
        }
    }
}

@Composable
private fun ProductivityPill(
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ChartLegendChip(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ChartEmptyBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
