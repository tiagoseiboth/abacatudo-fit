package com.abacatudo.fit.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsBike
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.abacatudo.fit.core.media.ImageCompressionResult
import com.abacatudo.fit.core.media.ImageCompressor
import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.GroupSummary
import com.abacatudo.fit.domain.model.GroupWorkoutFeedItem
import com.abacatudo.fit.domain.model.SetType
import com.abacatudo.fit.domain.model.SharedWorkoutDetails
import com.abacatudo.fit.domain.model.SharedWorkoutExerciseDetail
import com.abacatudo.fit.domain.model.SharedWorkoutSetDetail
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutCheckin
import com.abacatudo.fit.domain.model.WorkoutMemberRankingRow
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import com.abacatudo.fit.domain.model.WorkoutRankingCriterion
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

fun workoutCategoryIcon(category: WorkoutCategory): ImageVector = when (category) {
    WorkoutCategory.STRENGTH -> Icons.Outlined.FitnessCenter
    WorkoutCategory.CARDIO -> Icons.Outlined.DirectionsBike
    WorkoutCategory.RUNNING -> Icons.AutoMirrored.Outlined.DirectionsRun
    WorkoutCategory.SPORT -> Icons.Outlined.SportsSoccer
    WorkoutCategory.MOBILITY -> Icons.Outlined.SelfImprovement
    WorkoutCategory.OTHER -> Icons.Outlined.AccessibilityNew
}

@Composable
fun CheckinPhotoBox(
    checkin: WorkoutCheckin,
    photoRevision: Int,
    onEnsureCached: suspend (WorkoutCheckin) -> File?,
    modifier: Modifier = Modifier,
    height: Dp = 210.dp,
    onClick: (() -> Unit)? = null,
) {
    val fileState by produceState<File?>(
        initialValue = checkin.localPhotoPath?.let(::File)?.takeIf { it.exists() },
        checkin.id,
        checkin.localPhotoPath,
        checkin.remotePhotoPath,
        photoRevision,
    ) {
        value = withContext(Dispatchers.IO) { onEnsureCached(checkin) }
    }

    val boxModifier = modifier
        .fillMaxWidth()
        .height(height)
        .clip(RoundedCornerShape(14.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))

    val currentFile = fileState
    if (currentFile != null && currentFile.exists()) {
        LocalPhotoImage(
            file = currentFile,
            contentDescription = "Foto de check-in (${checkin.category.labelPtBr})",
            maxPx = 1080,
            onClick = onClick,
            modifier = boxModifier,
        )
    } else {
        Box(
            modifier = if (onClick != null) boxModifier.clickable(onClick = onClick) else boxModifier,
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = workoutCategoryIcon(checkin.category),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(34.dp),
                )
                Text(
                    text = "Foto indisponível offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun FullScreenCheckinPhotoDialog(
    checkin: WorkoutCheckin,
    authorName: String,
    photoRevision: Int,
    onEnsureCached: suspend (WorkoutCheckin) -> File?,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable(onClick = onDismiss)
                .padding(16.dp),
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Fechar", tint = Color.White)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "$authorName • ${checkin.category.labelPtBr} • ${formatIsoDateBr(checkin.workoutDate)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                )
                CheckinPhotoBox(
                    checkin = checkin,
                    photoRevision = photoRevision,
                    onEnsureCached = onEnsureCached,
                    height = 420.dp,
                )
                if (checkin.caption.isNotBlank()) {
                    Text(
                        text = checkin.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }
            }
        }
    }
}

@Composable
fun WorkoutDetailsSummaryChip(
    details: SharedWorkoutDetails,
    onClick: () -> Unit,
) {
    val sub = buildString {
        append("${details.exercises.size} exercício(s) • ${details.totalSets} série(s)")
        val vol = details.totalVolumeKg
        if (!details.hideLoads && vol != null && vol > 0.0) {
            append(" • ${WorkoutCalculators.formatWeightKg(vol)}")
        }
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Outlined.ListAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${details.title} • Ver treino completo",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun WorkoutDetailsDialog(
    details: SharedWorkoutDetails,
    onDismiss: () -> Unit,
) {
    val groupedBlocks = remember(details.exercises) {
        val result = mutableListOf<Pair<String?, List<SharedWorkoutExerciseDetail>>>()
        for (ex in details.exercises) {
            val ss = ex.supersetGroup?.trim()?.takeIf { it.isNotEmpty() }
            val last = result.lastOrNull()
            if (ss != null && last != null && last.first == ss) {
                result[result.lastIndex] = ss to (last.second + ex)
            } else {
                result += ss to listOf(ex)
            }
        }
        result
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(details.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (details.hideLoads) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Cargas ocultadas pelo autor.",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                } else {
                    val vol = details.totalVolumeKg
                    if (vol != null && vol > 0.0) {
                        FitPillBadge(text = "Volume total: ${WorkoutCalculators.formatWeightKg(vol)}")
                    }
                }

                if (details.notes.isNotBlank()) {
                    Text(
                        text = details.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    groupedBlocks.forEachIndexed { blockIdx, (supersetId, exercisesInBlock) ->
                        item(key = "blk_${blockIdx}_${exercisesInBlock.firstOrNull()?.name.orEmpty()}") {
                            if (supersetId != null && exercisesInBlock.size > 1) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    border = BorderStroke(1.5.dp, LocalAbacatudoFitColors.current.supersetStripeColor),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        FitPillBadge(text = if (exercisesInBlock.size == 2) "Bi-set" else "Superset")
                                        exercisesInBlock.forEach { ex ->
                                            SharedExerciseBlock(ex = ex, hideLoads = details.hideLoads)
                                        }
                                    }
                                }
                            } else {
                                exercisesInBlock.forEach { ex ->
                                    SharedExerciseBlock(ex = ex, hideLoads = details.hideLoads)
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

@Composable
private fun SharedExerciseBlock(
    ex: SharedWorkoutExerciseDetail,
    hideLoads: Boolean,
) {
    val extras = LocalAbacatudoFitColors.current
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ex.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (ex.muscleGroup.isNotBlank()) {
                    FitPillBadge(
                        text = ex.muscleGroup,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (ex.notes.isNotBlank()) {
                Text(
                    text = ex.notes,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            var workingCounter = 0
            ex.sets.forEach { set ->
                val setType = SetType.fromRaw(set.setType)
                val badgeText: String
                val badgeBg: Color
                val badgeFg: Color
                when (setType) {
                    SetType.WARMUP -> {
                        badgeText = "Aq"
                        badgeBg = extras.warmupColor.copy(alpha = 0.18f)
                        badgeFg = extras.warmupColor
                    }
                    SetType.DROPSET -> {
                        badgeText = "D"
                        badgeBg = extras.dropsetColor.copy(alpha = 0.22f)
                        badgeFg = extras.dropsetColor
                    }
                    SetType.FAILURE -> {
                        badgeText = "F"
                        badgeBg = extras.failureColor.copy(alpha = 0.18f)
                        badgeFg = extras.failureColor
                    }
                    SetType.WORKING -> {
                        workingCounter += 1
                        badgeText = workingCounter.toString()
                        badgeBg = MaterialTheme.colorScheme.primaryContainer
                        badgeFg = MaterialTheme.colorScheme.onPrimaryContainer
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FitPillBadge(text = badgeText, containerColor = badgeBg, contentColor = badgeFg)
                    Text(
                        text = formatSharedSetText(set, hideLoads),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    if (!set.effortType.isNullOrBlank() && set.effortValue != null) {
                        FitPillBadge(
                            text = "${set.effortType.uppercase()} ${formatDecimalPtBr(set.effortValue)}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun formatSharedSetText(set: SharedWorkoutSetDetail, hideLoads: Boolean): String {
    val parts = mutableListOf<String>()
    if (!hideLoads && set.weightKg != null) {
        parts += WorkoutCalculators.formatWeightKg(set.weightKg)
    }
    if (set.reps != null && set.reps > 0) {
        parts += "${set.reps} reps"
    }
    if (set.durationSec != null && set.durationSec > 0) {
        parts += WorkoutCalculators.formatDurationMmSs(set.durationSec)
    }
    if (set.distanceKm != null && set.distanceKm > 0.0) {
        parts += String.format(Locale.forLanguageTag("pt-BR"), "%.2f km", set.distanceKm)
    }
    return if (parts.isEmpty()) "Concluída" else parts.joinToString(" × ")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupFeedCheckinCard(
    item: GroupWorkoutFeedItem,
    isMine: Boolean,
    avatarRevision: Int,
    workoutPhotoRevision: Int,
    loadAvatarBytes: suspend (String) -> ByteArray?,
    onEnsureCheckinPhoto: suspend (WorkoutCheckin) -> File?,
    onOpenWorkoutDetails: (SharedWorkoutDetails) -> Unit,
    onOpenFullPhoto: (GroupWorkoutFeedItem) -> Unit,
    onDeleteClick: (() -> Unit)? = null,
) {
    val chk = item.checkin
    FitCard {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SocialAvatar(
                    displayName = item.author.displayName,
                    avatarPath = item.author.avatarUrl,
                    avatarRevision = avatarRevision,
                    loadAvatarBytes = loadAvatarBytes,
                    size = 40.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isMine) "${item.author.displayName} (Você)" else item.author.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(formatIsoDateBr(chk.workoutDate))
                            chk.durationMin?.let { append(" • $it min") }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FitPillBadge(text = chk.category.labelPtBr)
                if (isMine && onDeleteClick != null) {
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Excluir check-in",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (item.groupNames.isNotEmpty() || chk.badges.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item.groupNames.forEach { gName ->
                        FitPillBadge(
                            text = gName,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    chk.badges.forEach { badge ->
                        WorkoutBadgePill(badge = badge)
                    }
                }
            }

            CheckinPhotoBox(
                checkin = chk,
                photoRevision = workoutPhotoRevision,
                onEnsureCached = onEnsureCheckinPhoto,
                height = 210.dp,
                onClick = { onOpenFullPhoto(item) },
            )

            if (chk.caption.isNotBlank()) {
                Text(
                    text = chk.caption,
                    style = MaterialTheme.typography.bodyMedium,
                )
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

@Composable
fun WorkoutComparisonBarChart(
    rows: List<WorkoutMemberRankingRow>,
    criterion: WorkoutRankingCriterion,
) {
    val active = remember(rows) { rows.filter { it.hasRealData }.take(8) }
    if (active.isEmpty()) return

    val maxVal = remember(active, criterion) {
        active.maxOf { row ->
            when (criterion) {
                WorkoutRankingCriterion.TRAINED_DAYS -> row.trainedDays.toDouble().coerceAtLeast(1.0)
                WorkoutRankingCriterion.LONGEST_STREAK -> row.longestStreak.toDouble().coerceAtLeast(1.0)
                WorkoutRankingCriterion.SCHEDULE_ADHERENCE -> (row.scheduleAdherencePercent ?: 0.0).coerceAtLeast(1.0)
                WorkoutRankingCriterion.TOTAL_CHECKINS -> row.totalCheckins.toDouble().coerceAtLeast(1.0)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        active.forEachIndexed { idx, row ->
            val value = when (criterion) {
                WorkoutRankingCriterion.TRAINED_DAYS -> row.trainedDays.toDouble()
                WorkoutRankingCriterion.LONGEST_STREAK -> row.longestStreak.toDouble()
                WorkoutRankingCriterion.SCHEDULE_ADHERENCE -> row.scheduleAdherencePercent ?: 0.0
                WorkoutRankingCriterion.TOTAL_CHECKINS -> row.totalCheckins.toDouble()
            }
            val labelText = when (criterion) {
                WorkoutRankingCriterion.TRAINED_DAYS -> "${row.trainedDays} dia(s)"
                WorkoutRankingCriterion.LONGEST_STREAK -> "${row.longestStreak} seg."
                WorkoutRankingCriterion.SCHEDULE_ADHERENCE ->
                    row.scheduleAdherencePercent?.let { "${it.roundToInt()}%" } ?: "–"
                WorkoutRankingCriterion.TOTAL_CHECKINS -> "${row.totalCheckins} check-in(s)"
            }
            val fraction = (value / maxVal).toFloat().coerceIn(0.06f, 1f)
            val color = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary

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
                        text = labelText,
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
                            .background(color),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateWorkoutCheckinDialog(
    availableGroups: List<GroupSummary>,
    defaultGroupId: String,
    imageCompressor: ImageCompressor,
    onDismiss: () -> Unit,
    onSubmit: (
        workoutDate: String,
        category: WorkoutCategory,
        durationMin: Int?,
        caption: String,
        jpegBytes: ByteArray,
        photoSource: WorkoutPhotoSource,
        exifTakenAtIso: String?,
        groupIds: List<String>,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val dateOptions = remember(today) {
        listOf(
            today.toString() to "Hoje",
            today.minusDays(1).toString() to "Ontem",
            today.minusDays(2).toString() to "-2d",
        )
    }

    var selectedDate by remember { mutableStateOf(today.toString()) }
    var selectedCategory by remember { mutableStateOf(WorkoutCategory.STRENGTH) }
    var durationInput by remember { mutableStateOf("45") }
    var captionInput by remember { mutableStateOf("") }
    var selectedGroupIds by remember { mutableStateOf(setOf(defaultGroupId)) }
    var compressedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoSource by remember { mutableStateOf(WorkoutPhotoSource.CAMERA) }
    var exifIso by remember { mutableStateOf<String?>(null) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun handleSelectedUri(uri: Uri, src: WorkoutPhotoSource) {
        scope.launch {
            photoError = null
            when (val res = imageCompressor.compressCheckinFromUri(context, uri)) {
                is ImageCompressionResult.Success -> {
                    compressedBytes = res.jpegBytes
                    photoSource = src
                    exifIso = res.exifTakenAtIso
                }
                is ImageCompressionResult.Error -> {
                    photoError = res.messagePtBr
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { ok ->
        val uri = tempCameraUri
        if (ok && uri != null) {
            handleSelectedUri(uri, WorkoutPhotoSource.CAMERA)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            handleSelectedUri(uri, WorkoutPhotoSource.GALLERY)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Novo check-in no grupo") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val uri = createCameraTempUri(context, "group_checkin")
                                tempCameraUri = uri
                                cameraLauncher.launch(uri)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Câmera")
                        }
                        OutlinedButton(
                            onClick = {
                                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Galeria")
                        }
                    }

                    val bytes = compressedBytes
                    if (bytes != null) {
                        Spacer(Modifier.height(6.dp))
                        FitPillBadge(
                            text = "Foto pronta (${(bytes.size / 1024).coerceAtLeast(1)} KB • ${photoSource.labelPtBr})",
                        )
                    }
                    photoError?.let { err ->
                        Spacer(Modifier.height(4.dp))
                        Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }

                item {
                    Text("Data", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        dateOptions.forEach { (iso, label) ->
                            FilterChip(
                                selected = selectedDate == iso,
                                onClick = { selectedDate = iso },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(label) },
                            )
                        }
                    }
                }

                item {
                    Text("Modalidade", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WorkoutCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(cat.labelPtBr) },
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = durationInput,
                        onValueChange = { durationInput = it },
                        label = { Text("Duração (min)") },
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = captionInput,
                        onValueChange = { captionInput = it.take(240) },
                        label = { Text("Legenda (opcional)") },
                        shape = RoundedCornerShape(12.dp),
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item {
                    Text("Publicar nos grupos", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Column {
                        availableGroups.forEach { grp ->
                            val checked = grp.id in selectedGroupIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedGroupIds = if (checked && selectedGroupIds.size > 1) {
                                            selectedGroupIds - grp.id
                                        } else {
                                            selectedGroupIds + grp.id
                                        }
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { on ->
                                        selectedGroupIds = if (!on && selectedGroupIds.size > 1) {
                                            selectedGroupIds - grp.id
                                        } else {
                                            selectedGroupIds + grp.id
                                        }
                                    },
                                )
                                Text(grp.name, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bytes = compressedBytes ?: return@Button
                    val dur = durationInput.toIntOrNull()?.takeIf { it in 1..600 }
                    onSubmit(
                        selectedDate,
                        selectedCategory,
                        dur,
                        captionInput.trim(),
                        bytes,
                        photoSource,
                        exifIso,
                        selectedGroupIds.toList(),
                    )
                },
                enabled = compressedBytes != null && selectedGroupIds.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
            ) { Text("Publicar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
