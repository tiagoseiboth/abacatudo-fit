package com.abacatudo.fit.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DinnerDining
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.FreeBreakfast
import androidx.compose.material.icons.outlined.LocalDining
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.abacatudo.fit.data.remote.RealtimeConnectionState
import com.abacatudo.fit.domain.model.GroupIconOption
import com.abacatudo.fit.domain.model.GroupWorkoutFeedItem
import com.abacatudo.fit.domain.model.MealType
import com.abacatudo.fit.domain.model.MemberRankingRow
import com.abacatudo.fit.domain.model.RankingCriterion
import com.abacatudo.fit.domain.model.SharedDailyResult
import com.abacatudo.fit.domain.model.SharedMealItem
import com.abacatudo.fit.domain.model.SharedWorkoutDetails
import com.abacatudo.fit.domain.model.SocialProfile
import com.abacatudo.fit.domain.model.WorkoutCheckin
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

fun groupIconVector(iconKey: String): ImageVector = when (GroupIconOption.fromKey(iconKey)) {
    GroupIconOption.AVOCADO -> Icons.Outlined.Eco
    GroupIconOption.FITNESS -> Icons.Outlined.FitnessCenter
    GroupIconOption.WATER -> Icons.Outlined.WaterDrop
    GroupIconOption.FIRE -> Icons.Outlined.LocalFireDepartment
    GroupIconOption.TROPHY -> Icons.Outlined.EmojiEvents
    GroupIconOption.SALAD -> Icons.Outlined.Restaurant
    GroupIconOption.RUN -> Icons.AutoMirrored.Outlined.DirectionsRun
    GroupIconOption.HEART -> Icons.Outlined.FavoriteBorder
}

fun socialMealIcon(mealType: MealType): ImageVector = when (mealType) {
    MealType.BREAKFAST -> Icons.Outlined.FreeBreakfast
    MealType.LUNCH -> Icons.Outlined.Restaurant
    MealType.DINNER -> Icons.Outlined.DinnerDining
    MealType.SNACKS -> Icons.Outlined.LocalDining
}

@Composable
fun SocialAvatar(
    displayName: String,
    avatarPath: String?,
    avatarRevision: Int,
    loadAvatarBytes: suspend (String) -> ByteArray?,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(avatarPath, avatarRevision) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(avatarPath, avatarRevision) {
        val clean = avatarPath?.trim().orEmpty()
        if (clean.isBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        val bytes = loadAvatarBytes(clean)
        bitmap = if (bytes != null && bytes.isNotEmpty()) {
            withContext(Dispatchers.IO) { decodeAvatarBitmap(bytes) }
        } else {
            null
        }
    }

    val initials = remember(displayName) {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts[0].first()}${parts[1].first()}".uppercase()
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        val img = bitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Text(
                text = initials,
                style = if (size >= 50.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
fun GroupIconBadge(
    iconKey: String,
    imageUrl: String?,
    name: String,
    avatarRevision: Int,
    loadAvatarBytes: suspend (String) -> ByteArray?,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(imageUrl, avatarRevision) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(imageUrl, avatarRevision) {
        val clean = imageUrl?.trim().orEmpty()
        if (clean.isBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        val bytes = loadAvatarBytes(clean)
        bitmap = if (bytes != null && bytes.isNotEmpty()) {
            withContext(Dispatchers.IO) { decodeAvatarBitmap(bytes) }
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        val img = bitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Icon(
                imageVector = groupIconVector(iconKey),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

@Composable
fun RealtimeStatusChip(
    state: RealtimeConnectionState,
    isSyncing: Boolean,
) {
    val label = when {
        isSyncing -> "Sincronizando..."
        state == RealtimeConnectionState.CONNECTED -> "Ao vivo"
        state == RealtimeConnectionState.CONNECTING || state == RealtimeConnectionState.RECONNECTING -> "Conectando..."
        else -> "Cache local"
    }
    val container = when {
        state == RealtimeConnectionState.CONNECTED && !isSyncing -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val content = when {
        state == RealtimeConnectionState.CONNECTED && !isSyncing -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                Icons.Outlined.CloudSync,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = content,
            )
        }
    }
}

fun formatSharedDailyTotalsLine(result: SharedDailyResult): String {
    val parts = mutableListOf<String>()
    result.kcalConsumed?.let { parts += "$it kcal" }
    result.proteinConsumedG?.let { parts += "${it.roundToInt()}g prot" }
    result.waterConsumedMl?.let { parts += "$it ml água" }
    return parts.joinToString(" • ")
}

fun formatDietCriterionValue(row: MemberRankingRow, criterion: RankingCriterion): String {
    if (!row.hasRealData) return "Sem dados"
    return when (criterion) {
        RankingCriterion.BEST_RESULT -> {
            val best = row.bestDayAdherencePercent?.let { "${it.roundToInt()}%" } ?: "–"
            "${row.bestStreakDays}d streak • $best"
        }
        RankingCriterion.ACCUMULATED -> {
            val avg = row.averageAdherencePercent?.let { "${it.roundToInt()}%" } ?: "–"
            "${row.totalGoalsMet} metas • $avg"
        }
        RankingCriterion.EVOLUTION -> {
            val delta = row.evolutionDeltaPercent
            if (delta == null) {
                row.averageAdherencePercent?.let { "${it.roundToInt()}%" } ?: "–"
            } else {
                val sign = if (delta > 0.05) "+" else ""
                String.format(Locale.forLanguageTag("pt-BR"), "%s%.1f p.p.", sign, delta)
            }
        }
        RankingCriterion.RECORD_COUNT -> {
            "${row.loggedDaysCount} dia(s) • ${row.totalMealEntries} reg."
        }
    }
}

@Composable
fun DailyMealsBreakdownSection(
    meals: List<SharedMealItem>,
    filterMealType: MealType? = null,
) {
    val filtered = remember(meals, filterMealType) {
        if (filterMealType == null) meals else meals.filter { it.mealType == filterMealType }
    }
    if (filtered.isEmpty()) {
        Text(
            text = "Nenhuma refeição detalhada neste filtro.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val grouped = remember(filtered) {
        MealType.entries.mapNotNull { type ->
            val items = filtered.filter { it.mealType == type }
            if (items.isEmpty()) null else type to items
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        grouped.forEach { (mealType, items) ->
            val groupKcal = items.mapNotNull { it.kcal }.sum()
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = socialMealIcon(mealType),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = mealType.labelPtBr,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        if (groupKcal > 0) {
                            Text(
                                text = "$groupKcal kcal",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    items.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = buildList {
                                    if (item.quantityLabel.isNotBlank()) add(item.quantityLabel)
                                    item.proteinG?.let { add("P ${it.roundToInt()}g") }
                                    item.carbsG?.let { add("C ${it.roundToInt()}g") }
                                    item.fatG?.let { add("G ${it.roundToInt()}g") }
                                }.joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            item.kcal?.let { kcal ->
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "$kcal kcal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UserSharedMealsDialog(
    profile: SocialProfile,
    isMe: Boolean,
    results: List<SharedDailyResult>,
    initialDate: String? = null,
    onDismiss: () -> Unit,
) {
    val withMeals = remember(results) {
        results.filter { it.meals.isNotEmpty() }.sortedByDescending { it.resultDate }
    }
    var selectedDate by remember(withMeals, initialDate) {
        mutableStateOf(
            initialDate?.takeIf { d -> withMeals.any { it.resultDate == d } }
                ?: withMeals.firstOrNull()?.resultDate,
        )
    }
    var filterMealType by remember { mutableStateOf<MealType?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (isMe) "Suas refeições compartilhadas" else "Refeições de ${profile.displayName}",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!profile.consent.shareResultsEnabled || !profile.consent.shareMeals) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "As refeições detalhadas estão ocultas pela privacidade do usuário.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                } else if (withMeals.isEmpty()) {
                    Text(
                        text = "Nenhuma refeição detalhada sincronizada ainda pelo Abacatudo Receitas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(withMeals, key = { it.resultDate }) { res ->
                            FilterChip(
                                selected = selectedDate == res.resultDate,
                                onClick = { selectedDate = res.resultDate },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(formatShortDateBr(res.resultDate)) },
                            )
                        }
                    }

                    val active = withMeals.firstOrNull { it.resultDate == selectedDate } ?: withMeals.first()
                    val availableTypes = remember(active) {
                        MealType.entries.filter { t -> active.meals.any { it.mealType == t } }
                    }
                    if (availableTypes.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = filterMealType == null,
                                    onClick = { filterMealType = null },
                                    shape = RoundedCornerShape(999.dp),
                                    label = { Text("Todas") },
                                )
                            }
                            items(availableTypes) { type ->
                                FilterChip(
                                    selected = filterMealType == type,
                                    onClick = { filterMealType = if (filterMealType == type) null else type },
                                    shape = RoundedCornerShape(999.dp),
                                    label = { Text(type.labelPtBr) },
                                )
                            }
                        }
                    }

                    val totals = formatSharedDailyTotalsLine(active)
                    if (totals.isNotBlank()) {
                        Text(
                            text = totals,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            DailyMealsBreakdownSection(meals = active.meals, filterMealType = filterMealType)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        },
    )
}

@Composable
fun GroupComparisonBarChart(
    rows: List<MemberRankingRow>,
    criterion: RankingCriterion,
) {
    val activeRows = remember(rows) { rows.filter { it.hasRealData }.take(8) }
    if (activeRows.isEmpty()) return

    val maxVal = remember(activeRows, criterion) {
        activeRows.maxOf { row ->
            when (criterion) {
                RankingCriterion.BEST_RESULT -> (row.bestDayAdherencePercent ?: 0.0).coerceAtLeast(1.0)
                RankingCriterion.ACCUMULATED -> row.totalGoalsMet.toDouble().coerceAtLeast(1.0)
                RankingCriterion.EVOLUTION -> kotlin.math.abs(row.evolutionDeltaPercent ?: 0.0).coerceAtLeast(1.0)
                RankingCriterion.RECORD_COUNT -> row.loggedDaysCount.toDouble().coerceAtLeast(1.0)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        activeRows.forEachIndexed { idx, row ->
            val raw = when (criterion) {
                RankingCriterion.BEST_RESULT -> (row.bestDayAdherencePercent ?: 0.0).coerceAtLeast(0.0)
                RankingCriterion.ACCUMULATED -> row.totalGoalsMet.toDouble().coerceAtLeast(0.0)
                RankingCriterion.EVOLUTION -> (row.evolutionDeltaPercent ?: 0.0).coerceAtLeast(0.0)
                RankingCriterion.RECORD_COUNT -> row.loggedDaysCount.toDouble().coerceAtLeast(0.0)
            }
            val fraction = (raw / maxVal).toFloat().coerceIn(0.06f, 1f)
            val barColor = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = row.member.profile.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatDietCriterionValue(row, criterion),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(barColor),
                    )
                }
            }
        }
    }
}

@Composable
fun MemberEvolutionLineChart(results: List<SharedDailyResult>) {
    val points = remember(results) {
        results.filter { it.adherencePercent != null }.sortedBy { it.resultDate }.takeLast(14)
    }
    if (points.size < 2) {
        Text(
            text = "Registre ou sincronize ao menos 2 dias com metas para ver o gráfico de aderência.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val avg = points.mapNotNull { it.adherencePercent }.average()

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Aderência (${points.size} dias)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Média ${avg.roundToInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = lineColor)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .padding(vertical = 4.dp),
        ) {
            val w = size.width
            val h = size.height
            val pad = 8.dp.toPx()
            val midY = pad + (h - 2f * pad) * 0.5f
            drawLine(
                color = gridColor,
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
            val offsets = points.mapIndexed { idx, res ->
                val x = (idx.toFloat() / (points.size - 1).coerceAtLeast(1).toFloat()) * (w - 2f * pad) + pad
                val norm = ((res.adherencePercent ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f)
                val y = h - pad - norm * (h - 2f * pad)
                Offset(x, y)
            }
            val path = Path().apply {
                moveTo(offsets.first().x, offsets.first().y)
                offsets.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            offsets.forEach { p ->
                drawCircle(color = lineColor, radius = 5.5f, center = p)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatShortDateBr(points.first().resultDate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatShortDateBr(points.last().resultDate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemberHistoryDialog(
    profile: SocialProfile,
    isMe: Boolean,
    dietResults: List<SharedDailyResult>,
    workoutCheckins: List<WorkoutCheckin>,
    workoutPhotoRevision: Int,
    onEnsureCheckinPhoto: suspend (WorkoutCheckin) -> File?,
    onOpenWorkoutDetails: (SharedWorkoutDetails) -> Unit,
    onOpenFullPhoto: (GroupWorkoutFeedItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialTab = remember(workoutCheckins, dietResults) {
        if (workoutCheckins.isNotEmpty() || dietResults.isEmpty()) 0 else 1
    }
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var expandedMealDate by remember { mutableStateOf<String?>(null) }

    val sortedWorkouts = remember(workoutCheckins) {
        workoutCheckins.sortedWith(compareByDescending<WorkoutCheckin> { it.workoutDate }.thenByDescending { it.createdAtIso })
    }
    val sortedDiet = remember(dietResults) {
        dietResults.sortedByDescending { it.resultDate }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (isMe) "Sua evolução compartilhada" else profile.displayName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 490.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FitSegmentedTabs(
                    options = listOf("Treinos (${sortedWorkouts.size})", "Dieta (${sortedDiet.size})"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    if (selectedTab == 0) {
                        if (sortedWorkouts.isEmpty()) {
                            item {
                                Text(
                                    text = "Nenhum check-in de treino visível nos grupos em comum.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            items(sortedWorkouts.take(25), key = { it.id }) { chk ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                    border = BorderStroke(1.dp, LocalAbacatudoFitColors.current.cardBorderColor),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    imageVector = workoutCategoryIcon(chk.category),
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = buildString {
                                                        append(chk.category.labelPtBr)
                                                        chk.durationMin?.let { append(" • $it min") }
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            Text(
                                                text = formatShortDateBr(chk.workoutDate),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }

                                        CheckinPhotoBox(
                                            checkin = chk,
                                            photoRevision = workoutPhotoRevision,
                                            onEnsureCached = onEnsureCheckinPhoto,
                                            height = 135.dp,
                                            onClick = { onOpenFullPhoto(GroupWorkoutFeedItem(chk, profile)) },
                                        )

                                        if (chk.caption.isNotBlank()) {
                                            Text(chk.caption, style = MaterialTheme.typography.bodySmall)
                                        }

                                        chk.workoutDetails?.let { details ->
                                            WorkoutDetailsSummaryChip(
                                                details = details,
                                                onClick = { onOpenWorkoutDetails(details) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (sortedDiet.isEmpty()) {
                            item {
                                Text(
                                    text = "Nenhum dado nutricional compartilhado pelo Abacatudo Receitas ainda.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            item {
                                MemberEvolutionLineChart(results = sortedDiet)
                                Spacer(Modifier.height(6.dp))
                                HorizontalDivider(color = LocalAbacatudoFitColors.current.cardBorderColor)
                            }
                            items(sortedDiet.take(20), key = { it.resultDate }) { res ->
                                val isExpanded = expandedMealDate == res.resultDate
                                val hasMeals = res.meals.isNotEmpty() && profile.consent.shareResultsEnabled && profile.consent.shareMeals
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize()
                                        .then(
                                            if (hasMeals) {
                                                Modifier.clickable {
                                                    expandedMealDate = if (isExpanded) null else res.resultDate
                                                }
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = formatIsoDateBr(res.resultDate),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                res.adherencePercent?.let { adh ->
                                                    FitPillBadge(text = "${adh.roundToInt()}%")
                                                }
                                                if (hasMeals) {
                                                    Icon(
                                                        imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }

                                        val totals = formatSharedDailyTotalsLine(res)
                                        if (totals.isNotBlank()) {
                                            Text(
                                                text = totals,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }

                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            res.carbsConsumedG?.let { c ->
                                                Text("Carbo ${c.roundToInt()}g", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            res.fatConsumedG?.let { g ->
                                                Text("Gord ${g.roundToInt()}g", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            res.weightDeltaKg?.let { d ->
                                                val sign = if (d > 0) "+" else ""
                                                Text("${sign}${formatDecimalPtBr(d)} kg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }

                                        if (isExpanded && hasMeals) {
                                            Spacer(Modifier.height(4.dp))
                                            DailyMealsBreakdownSection(meals = res.meals)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        },
    )
}

private fun decodeAvatarBitmap(bytes: ByteArray): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val maxDim = max(bounds.outWidth, bounds.outHeight)
    val opts = BitmapFactory.Options().apply {
        if (maxDim > 512) {
            inSampleSize = (maxDim / 256).coerceAtLeast(2)
        }
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
}.getOrNull()
