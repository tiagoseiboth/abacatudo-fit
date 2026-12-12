package com.abacatudo.fit.ui.screens.evolucao

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.abacatudo.fit.data.local.LocalMediaStore
import com.abacatudo.fit.domain.model.ProgressPhoto
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.components.LocalPhotoImage
import com.abacatudo.fit.ui.components.formatDecimalPtBr
import com.abacatudo.fit.ui.components.formatIsoDateBr

internal fun clampPhotoScale(
    scale: Float,
    minScale: Float = 1f,
    maxScale: Float = 4f,
): Float {
    if (!scale.isFinite()) return minScale
    return scale.coerceIn(minScale, maxScale)
}

internal fun clampPhotoPan(
    x: Float,
    y: Float,
    scale: Float,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
): Pair<Float, Float> {
    if (!scale.isFinite() || scale <= 1f || viewportWidthPx <= 0 || viewportHeightPx <= 0) {
        return 0f to 0f
    }
    val maxX = viewportWidthPx * (scale - 1f) / 2f
    val maxY = viewportHeightPx * (scale - 1f) / 2f
    val clampedX = if (x.isFinite()) x.coerceIn(-maxX, maxX) else 0f
    val clampedY = if (y.isFinite()) y.coerceIn(-maxY, maxY) else 0f
    return clampedX to clampedY
}

internal fun resolveInitialPhotoIndex(
    photoIds: List<String>,
    targetId: String,
): Int {
    if (photoIds.isEmpty()) return 0
    val idx = photoIds.indexOf(targetId)
    return if (idx >= 0) idx else 0
}

@Composable
internal fun FullScreenProgressPhotoDialog(
    photos: List<ProgressPhoto>,
    initialPhotoId: String,
    mediaStore: LocalMediaStore,
    onDismiss: () -> Unit,
) {
    if (photos.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    var currentIndex by remember(initialPhotoId) {
        mutableIntStateOf(resolveInitialPhotoIndex(photos.map { it.id }, initialPhotoId))
    }
    val safeIndex = currentIndex.coerceIn(0, photos.lastIndex)
    val currentPhoto = photos[safeIndex]

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var showControls by remember { mutableStateOf(true) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(currentPhoto.id) {
        scale = 1f
        offset = Offset.Zero
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = clampPhotoScale(scale * zoomChange)
        val rawX = offset.x + panChange.x
        val rawY = offset.y + panChange.y
        val (clampedX, clampedY) = clampPhotoPan(
            x = rawX,
            y = rawY,
            scale = nextScale,
            viewportWidthPx = containerSize.width,
            viewportHeightPx = containerSize.height,
        )
        scale = nextScale
        offset = Offset(clampedX, clampedY)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clipToBounds()
                .onSizeChanged { containerSize = it },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(currentPhoto.id) {
                        detectTapGestures(
                            onTap = { showControls = !showControls },
                            onDoubleTap = {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            },
                        )
                    }
                    .transformable(
                        state = transformState,
                        canPan = { scale > 1.02f },
                        lockRotationOnZoomPan = true,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                LocalPhotoImage(
                    file = mediaStore.resolveSafeRelativeFile(currentPhoto.relativePath),
                    contentDescription = "${currentPhoto.poseTag.labelPtBr} - ${formatIsoDateBr(currentPhoto.takenDate)}",
                    maxPx = 1600,
                    contentScale = ContentScale.Fit,
                    backgroundColor = Color.Transparent,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
            }

            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                            ),
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FitPillBadge(text = currentPhoto.poseTag.labelPtBr)
                    Text(
                        text = formatIsoDateBr(currentPhoto.takenDate),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (photos.size > 1) {
                        Text(
                            text = "${safeIndex + 1}/${photos.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (scale > 1.05f) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            onClick = {
                                scale = 1f
                                offset = Offset.Zero
                            },
                        ) {
                            Text(
                                text = "1x",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f),
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Fechar",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (currentPhoto.notes.isNotBlank()) {
                        Text(
                            text = currentPhoto.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f),
                        )
                    }
                    Text(
                        text = if (scale > 1.05f) {
                            "Zoom ${formatDecimalPtBr(scale.toDouble())}x"
                        } else {
                            "Pinça ou toque duplo para zoom"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                    if (photos.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = { currentIndex = (safeIndex - 1).coerceAtLeast(0) },
                                enabled = safeIndex > 0,
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = Color.White,
                                    disabledContentColor = Color.White.copy(alpha = 0.35f),
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Anterior")
                            }
                            TextButton(
                                onClick = { currentIndex = (safeIndex + 1).coerceAtMost(photos.lastIndex) },
                                enabled = safeIndex < photos.lastIndex,
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = Color.White,
                                    disabledContentColor = Color.White.copy(alpha = 0.35f),
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text("Próxima")
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
