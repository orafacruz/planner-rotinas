package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RoutineCategory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

@Composable
fun StreakPill(
    days: Int,
    isDark: Boolean = false,
    compact: Boolean = false,
    isWeekly: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bg = if (isDark) Color(0xFF473014) else Color(0xFFFFF0D9)
    val fg = if (isDark) Color(0xFFFFBE6B) else Color(0xFFB55D00)
    val unit = if (isWeekly) " sem" else "d"
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 5.dp else 7.dp,
                vertical = if (compact) 2.dp else 3.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocalFireDepartment,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Text(
                text = "${days}$unit",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compact) 10.sp else 11.sp
                ),
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun BestStreakPill(
    days: Int,
    isDark: Boolean = false,
    showLabel: Boolean = false,
    isWeekly: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bg = if (isDark) Color(0xFF282B47) else Color(0xFFEBEEFA)
    val fg = if (isDark) Color(0xFFB6C2FF) else Color(0xFF3E4AA3)
    val unit = if (isWeekly) " sem" else "d"
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = if (showLabel) "Recorde ${days}$unit" else "${days}$unit",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CategoryRankingCard(
    rankings: List<CategoryInsightStats>,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("category_ranking_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Ranking por Categoria",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Consistência média das rotinas no período",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (rankings.isEmpty() || rankings.all { it.totalRoutines == 0 }) {
                Text(
                    text = "Adicione rotinas às suas categorias para acompanhar o ranking.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                rankings.forEachIndexed { index, item ->
                    val style = RoutineCategoryStyle.colorsFor(item.category.colorKey, isDark)
                    val targetProgress = if (item.totalRoutines == 0) 0f else item.completionRate.coerceIn(0f, 1f)
                    val animatedProgress by animateFloatAsState(
                        targetValue = targetProgress,
                        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                        label = "cat_rank_${item.category.id}"
                    )
                    val subtitle = buildList {
                        if (item.habitsCount > 0) {
                            add("${item.habitsCount} ${if (item.habitsCount == 1) "hábito" else "hábitos"}")
                        }
                        if (item.limitsCount > 0) {
                            add("${item.limitsCount} ${if (item.limitsCount == 1) "limite" else "limites"}")
                        }
                    }.joinToString(" • ").ifEmpty { "Sem rotinas" }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (index == 0 && item.totalRoutines > 0) {
                                    style.accent.copy(alpha = 0.16f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (index == 0 && item.totalRoutines > 0) {
                                            style.accent
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(style.chipContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = RoutineCategoryStyle.iconFor(item.category.iconKey),
                                    contentDescription = null,
                                    tint = style.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.category.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = if (item.totalRoutines == 0) "—" else "${(targetProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.totalRoutines == 0) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        style.accent
                                    }
                                )
                                if (item.bestStreak > 0) {
                                    BestStreakPill(days = item.bestStreak, isDark = isDark)
                                }
                            }
                        }

                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = style.accent,
                            trackColor = style.chipContainer.copy(alpha = if (isDark) 0.55f else 0.7f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyHeatmapCard(
    year: Int,
    month0Based: Int,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    isNextMonthDisabled: Boolean,
    categories: List<RoutineCategory>,
    selectedCategoryId: String?,
    onSelectCategory: (String?) -> Unit,
    days: List<HeatmapDayStatus>,
    selectedDay: HeatmapDayStatus?,
    onSelectDay: (HeatmapDayStatus?) -> Unit,
    commentsForSelectedDay: List<Pair<String, String>>,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val ptBr = remember { Locale("pt", "BR") }
    val monthLabel = remember(year, month0Based) {
        val c = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month0Based)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", ptBr).format(c.time).replaceFirstChar { it.uppercase() }
    }
    val firstDayOffset = remember(year, month0Based) {
        val c = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month0Based)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        c.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    val selectedCategory = categories.find { it.id == selectedCategoryId }
    val accentColor = if (selectedCategory != null) {
        RoutineCategoryStyle.colorsFor(selectedCategory.colorKey, isDark).accent
    } else {
        MaterialTheme.colorScheme.primary
    }
    val fullTextColor = if (selectedCategory != null && !isDark) {
        Color.White
    } else if (selectedCategory != null && isDark) {
        Color(0xFF101318)
    } else {
        MaterialTheme.colorScheme.onPrimary
    }

    val emptyCellColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.25f else 0.45f)
    val zeroCellColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.85f)
    val level1Color = accentColor.copy(alpha = if (isDark) 0.30f else 0.25f)
    val level2Color = accentColor.copy(alpha = if (isDark) 0.60f else 0.55f)
    val level3Color = accentColor.copy(alpha = 0.94f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_heatmap_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header with month navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mapa de Consistência",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPrevMonth,
                        modifier = Modifier.testTag("heatmap_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Mês anterior"
                        )
                    }
                    IconButton(
                        onClick = onNextMonth,
                        enabled = !isNextMonthDisabled,
                        modifier = Modifier.testTag("heatmap_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Próximo mês"
                        )
                    }
                }
            }

            // Category filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategoryId == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("Todas", maxLines = 1) },
                    modifier = Modifier.testTag("heatmap_filter_all")
                )
                categories.forEach { cat ->
                    val style = RoutineCategoryStyle.colorsFor(cat.colorKey, isDark)
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { onSelectCategory(cat.id) },
                        label = { Text(cat.name, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = style.chipContainer,
                            selectedLabelColor = style.chipContent
                        ),
                        modifier = Modifier.testTag("heatmap_filter_${cat.id}")
                    )
                }
            }

            // Weekday headers
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Calendar cells
            val totalCells = firstDayOffset + days.size
            val numRows = ceil(totalCells / 7.0).toInt()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until numRows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (col in 0..6) {
                            val cellIndex = row * 7 + col
                            val dayIndex = cellIndex - firstDayOffset
                            if (dayIndex in days.indices) {
                                val day = days[dayIndex]
                                val isSelected = selectedDay?.dateStr == day.dateStr
                                val bgColor = when {
                                    day.isFuture || day.ratio < 0f -> emptyCellColor
                                    day.ratio == 0f -> zeroCellColor
                                    day.ratio < 0.5f -> level1Color
                                    day.ratio < 1f -> level2Color
                                    else -> level3Color
                                }
                                val numColor = when {
                                    day.isFuture || day.ratio < 0f -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    day.ratio >= 0.99f -> fullTextColor
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                val cellBorder = when {
                                    isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface)
                                    day.isToday -> BorderStroke(1.5.dp, accentColor)
                                    else -> null
                                }
                                val dayDesc = if (day.isFuture || day.totalCount == 0) {
                                    "Dia ${day.dayOfMonth}, sem rotinas"
                                } else {
                                    "Dia ${day.dayOfMonth}, ${day.metCount} de ${day.totalCount} cumpridas"
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(bgColor)
                                        .then(
                                            if (cellBorder != null) {
                                                Modifier.border(cellBorder, RoundedCornerShape(9.dp))
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .semantics { contentDescription = dayDesc }
                                        .clickable {
                                            onSelectDay(if (isSelected) null else day)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = day.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (day.isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = numColor
                                    )
                                    if (day.hasComment) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 3.dp)
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (day.ratio >= 0.99f) fullTextColor else accentColor
                                                )
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                            }
                        }
                    }
                }
            }

            // Legend row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "0%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(zeroCellColor, level1Color, level2Color, level3Color).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(swatch)
                        )
                    }
                    Text(
                        text = "100%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = "Anotação",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Selected day detail banner
            AnimatedVisibility(visible = selectedDay != null) {
                selectedDay?.let { day ->
                    val displayDate = remember(day.dateStr) {
                        val parts = day.dateStr.split("-")
                        if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else day.dateStr
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.55f else 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("heatmap_day_detail")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = displayDate,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val badgeText = when {
                                    day.isFuture -> "Futuro"
                                    day.totalCount == 0 -> "Sem rotinas"
                                    else -> "${day.metCount}/${day.totalCount} cumpridas (${(day.ratio * 100).toInt()}%)"
                                }
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor
                                )
                            }
                            if (commentsForSelectedDay.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                commentsForSelectedDay.forEach { (routineName, comment) ->
                                    Text(
                                        text = "$routineName: $comment",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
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
