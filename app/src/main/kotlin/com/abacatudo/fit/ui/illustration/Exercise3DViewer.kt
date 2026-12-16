package com.abacatudo.fit.ui.illustration

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.ui.components.FitCard
import com.abacatudo.fit.ui.components.FitPillBadge
import com.abacatudo.fit.ui.theme.LocalAbacatudoFitColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val VIEWER_ASSET_DOMAIN = "appassets.androidplatform.net"
private const val VIEWER_INDEX_URL = "https://$VIEWER_ASSET_DOMAIN/assets/viewer3d/index.html"

private class OrbitBlockingWebView(context: Context) : WebView(context) {
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.onTouchEvent(event)
    }
}

private class Viewer3DBridge(
    private val onReadyCallback: () -> Unit,
    private val onPhaseCallback: (Float, String, String) -> Unit,
    private val onErrorCallback: (String) -> Unit,
) {
    @JavascriptInterface
    fun onReady() {
        onReadyCallback()
    }

    @JavascriptInterface
    fun onPhaseUpdate(phase: Float, label: String?, cue: String?) {
        onPhaseCallback(
            Exercise3DRegistry.clampPhase(phase),
            label.orEmpty(),
            cue.orEmpty(),
        )
    }

    @JavascriptInterface
    fun onWebGlError(reason: String?) {
        onErrorCallback(reason.orEmpty())
    }
}

private fun Color.toHexRgb(): String {
    val argb = toArgb() and 0xFFFFFF
    return String.format("#%06X", argb)
}

@Composable
fun Exercise3DViewerCard(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    viewportHeight: Dp = 285.dp,
    showFullscreenButton: Boolean = true,
    onOpenFullscreen: (() -> Unit)? = null,
) {
    val cardBorder = LocalAbacatudoFitColors.current.cardBorderColor
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var selectedPreset by remember(exercise.id) { mutableStateOf(Exercise3DCameraPreset.ISO) }
    var isPlaying by remember(exercise.id) { mutableStateOf(true) }
    var speed by remember(exercise.id) { mutableStateOf(Exercise3DSpeed.NORMAL) }
    var sliderPhase by remember(exercise.id) { mutableFloatStateOf(0f) }
    var isScrubbing by remember(exercise.id) { mutableStateOf(false) }
    var phaseLabel by remember(exercise.id) { mutableStateOf("Posição inicial") }
    var phaseCue by remember(exercise.id) { mutableStateOf("") }
    var use2DFallback by remember(exercise.id) { mutableStateOf(false) }

    if (use2DFallback) {
        ExerciseDualViewIllustration(
            illustrationKey = exercise.illustrationKey,
            modifier = modifier,
        )
        return
    }

    FitCard(modifier = modifier, borderColor = cardBorder) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Cabeçalho
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Execução 3D",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = phaseLabel.ifBlank { exercise.primaryMuscle.labelPtBr },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showFullscreenButton && onOpenFullscreen != null) {
                    Surface(
                        onClick = onOpenFullscreen,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fullscreen,
                                contentDescription = "Tela cheia",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Tela cheia",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            // Atalhos de câmera
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Exercise3DCameraPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = selectedPreset == preset,
                        onClick = { selectedPreset = preset },
                        shape = RoundedCornerShape(999.dp),
                        label = {
                            Text(
                                text = preset.labelPtBr,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Viewport 3D
            Exercise3DWebCanvas(
                exercise = exercise,
                isDark = isDark,
                isPlaying = isPlaying && !isScrubbing,
                speedMultiplier = speed.multiplier,
                manualPhase = if (isScrubbing || !isPlaying) sliderPhase else null,
                cameraPreset = selectedPreset,
                onPhaseUpdate = { p, lbl, cue ->
                    if (!isScrubbing) {
                        sliderPhase = p
                    }
                    if (lbl.isNotBlank()) phaseLabel = lbl
                    if (cue.isNotBlank()) phaseCue = cue
                },
                onFallbackTo2D = { use2DFallback = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(viewportHeight),
            )

            // Controles de reprodução + scrubber
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = { isPlaying = !isPlaying },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Slider(
                    value = sliderPhase,
                    onValueChange = { next ->
                        isScrubbing = true
                        sliderPhase = Exercise3DRegistry.clampPhase(next)
                    },
                    onValueChangeFinished = {
                        isScrubbing = false
                    },
                    modifier = Modifier.weight(1f),
                )

                Surface(
                    onClick = {
                        speed = if (speed == Exercise3DSpeed.NORMAL) {
                            Exercise3DSpeed.SLOW
                        } else {
                            Exercise3DSpeed.NORMAL
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, cardBorder),
                ) {
                    Text(
                        text = speed.labelPtBr,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            if (phaseCue.isNotBlank()) {
                Text(
                    text = phaseCue,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // Legenda muscular + gesto 360°
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MuscleLegendDot(color = Color(0xFFE5533D), label = "Principal")
                    if (exercise.secondaryMuscles.isNotEmpty()) {
                        MuscleLegendDot(color = Color(0xFFE5A91A), label = "Secundário")
                    }
                }
                Text(
                    text = "Gire 360° • Pinça zoom",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MuscleLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Exercise3DWebCanvas(
    exercise: Exercise,
    isDark: Boolean,
    isPlaying: Boolean,
    speedMultiplier: Float,
    manualPhase: Float?,
    cameraPreset: Exercise3DCameraPreset,
    onPhaseUpdate: (Float, String, String) -> Unit,
    onFallbackTo2D: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val floorColor = MaterialTheme.colorScheme.surfaceVariant
    val accentColor = MaterialTheme.colorScheme.primary

    var isReady by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<OrbitBlockingWebView?>(null) }

    val payloadJson = remember(
        exercise.id,
        exercise.slug,
        exercise.illustrationKey,
        exercise.primaryMuscle,
        exercise.secondaryMuscles,
        exercise.name,
        exercise.equipment,
    ) {
        Exercise3DRegistry.buildPayloadJson(exercise)
    }

    val themeJson = remember(isDark, surfaceBg, floorColor, accentColor) {
        Exercise3DRegistry.buildThemeJson(
            isDark = isDark,
            backgroundHex = surfaceBg.toHexRgb(),
            floorHex = floorColor.toHexRgb(),
            accentHex = accentColor.toHexRgb(),
        )
    }

    // Timeout de segurança: se WebGL/GLB não sinalizar onReady em 8s, cai silenciosamente para o 2D
    LaunchedEffect(isReady) {
        if (!isReady) {
            delay(8000L)
            if (!isReady) {
                onFallbackTo2D()
            }
        }
    }

    // Pausar loop WebGL automaticamente em background
    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    wv.evaluateJavascript("window.fit3d?.setPausedByLifecycle?.(true);", null)
                    wv.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    wv.onResume()
                    wv.evaluateJavascript("window.fit3d?.setPausedByLifecycle?.(false);", null)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Sincronizar propriedades Kotlin -> JS após pronto
    LaunchedEffect(isReady, payloadJson) {
        if (isReady) {
            webViewRef?.evaluateJavascript(
                "window.fit3d?.setExercise?.(${JSONObject.quote(payloadJson)});",
                null,
            )
        }
    }
    LaunchedEffect(isReady, themeJson) {
        if (isReady) {
            webViewRef?.evaluateJavascript(
                "window.fit3d?.setTheme?.(${JSONObject.quote(themeJson)});",
                null,
            )
        }
    }
    LaunchedEffect(isReady, isPlaying) {
        if (isReady) {
            webViewRef?.evaluateJavascript(
                "window.fit3d?.setPlaying?.(${if (isPlaying) "true" else "false"});",
                null,
            )
        }
    }
    LaunchedEffect(isReady, speedMultiplier) {
        if (isReady) {
            webViewRef?.evaluateJavascript(
                "window.fit3d?.setSpeed?.($speedMultiplier);",
                null,
            )
        }
    }
    LaunchedEffect(isReady, cameraPreset) {
        if (isReady) {
            webViewRef?.evaluateJavascript(
                "window.fit3d?.setCameraPreset?.(${JSONObject.quote(cameraPreset.rawValue)}, false);",
                null,
            )
        }
    }
    LaunchedEffect(isReady, manualPhase) {
        if (isReady && manualPhase != null) {
            webViewRef?.evaluateJavascript(
                "window.fit3d?.setPhase?.(${Exercise3DRegistry.clampPhase(manualPhase)});",
                null,
            )
        }
    }

    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(surfaceBg),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val assetLoader = WebViewAssetLoader.Builder()
                    .setDomain(VIEWER_ASSET_DOMAIN)
                    .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
                    .build()

                OrbitBlockingWebView(ctx).apply {
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = false
                        allowFileAccess = false
                        allowContentAccess = false
                        @Suppress("DEPRECATION")
                        allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        allowUniversalAccessFromFileURLs = false
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        mediaPlaybackRequiresUserGesture = false
                    }
                    val bridge = Viewer3DBridge(
                        onReadyCallback = {
                            scope.launch {
                                isReady = true
                            }
                        },
                        onPhaseCallback = { p, lbl, cue ->
                            scope.launch {
                                onPhaseUpdate(p, lbl, cue)
                            }
                        },
                        onErrorCallback = {
                            scope.launch {
                                onFallbackTo2D()
                            }
                        },
                    )
                    addJavascriptInterface(bridge, "AndroidBridge")

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: WebResourceRequest,
                        ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean {
                            val host = request.url.host
                            return host != VIEWER_ASSET_DOMAIN
                        }

                        override fun onReceivedError(
                            view: WebView,
                            request: WebResourceRequest,
                            error: WebResourceError,
                        ) {
                            if (request.isForMainFrame) {
                                scope.launch { onFallbackTo2D() }
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView,
                            detail: RenderProcessGoneDetail,
                        ): Boolean {
                            scope.launch { onFallbackTo2D() }
                            return true
                        }
                    }

                    webViewRef = this
                    loadUrl(VIEWER_INDEX_URL)
                }
            },
            onRelease = { wv ->
                wv.evaluateJavascript("window.fit3d?.dispose?.();", null)
                wv.removeJavascriptInterface("AndroidBridge")
                wv.stopLoading()
                wv.destroy()
                if (webViewRef === wv) {
                    webViewRef = null
                }
            },
        )

        if (!isReady) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.5.dp,
            )
        }
    }
}

@Composable
fun FullScreenExercise3DDialog(
    exercise: Exercise,
    onDismiss: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var selectedPreset by remember(exercise.id) { mutableStateOf(Exercise3DCameraPreset.ISO) }
    var isPlaying by remember(exercise.id) { mutableStateOf(true) }
    var speed by remember(exercise.id) { mutableStateOf(Exercise3DSpeed.NORMAL) }
    var sliderPhase by remember(exercise.id) { mutableFloatStateOf(0f) }
    var isScrubbing by remember(exercise.id) { mutableStateOf(false) }
    var phaseLabel by remember(exercise.id) { mutableStateOf("Posição inicial") }
    var phaseCue by remember(exercise.id) { mutableStateOf("") }
    var use2DFallback by remember(exercise.id) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = exercise.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${exercise.primaryMuscle.labelPtBr} • ${phaseLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Fechar")
                    }
                }

                if (use2DFallback) {
                    ExerciseDualViewIllustration(
                        illustrationKey = exercise.illustrationKey,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Exercise3DCameraPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = { selectedPreset = preset },
                                shape = RoundedCornerShape(999.dp),
                                label = { Text(preset.labelPtBr) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Exercise3DWebCanvas(
                        exercise = exercise,
                        isDark = isDark,
                        isPlaying = isPlaying && !isScrubbing,
                        speedMultiplier = speed.multiplier,
                        manualPhase = if (isScrubbing || !isPlaying) sliderPhase else null,
                        cameraPreset = selectedPreset,
                        onPhaseUpdate = { p, lbl, cue ->
                            if (!isScrubbing) sliderPhase = p
                            if (lbl.isNotBlank()) phaseLabel = lbl
                            if (cue.isNotBlank()) phaseCue = cue
                        },
                        onFallbackTo2D = { use2DFallback = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = { isPlaying = !isPlaying },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }

                        Slider(
                            value = sliderPhase,
                            onValueChange = { next ->
                                isScrubbing = true
                                sliderPhase = Exercise3DRegistry.clampPhase(next)
                            },
                            onValueChangeFinished = { isScrubbing = false },
                            modifier = Modifier.weight(1f),
                        )

                        Surface(
                            onClick = {
                                speed = if (speed == Exercise3DSpeed.NORMAL) {
                                    Exercise3DSpeed.SLOW
                                } else {
                                    Exercise3DSpeed.NORMAL
                                }
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = speed.labelPtBr,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }

                    if (phaseCue.isNotBlank()) {
                        Text(
                            text = phaseCue,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExerciseQuick3DModal(
    exercise: Exercise,
    onDismiss: () -> Unit,
    onOpenFullDetail: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFullscreen by remember(exercise.id) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FitPillBadge(text = exercise.primaryMuscle.labelPtBr)
                        FitPillBadge(
                            text = exercise.equipment,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Fechar")
                }
            }

            Exercise3DViewerCard(
                exercise = exercise,
                viewportHeight = 260.dp,
                showFullscreenButton = true,
                onOpenFullscreen = { showFullscreen = true },
            )

            FitCard {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Como executar",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = exercise.instructionsText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (exercise.commonMistakesText.isNotBlank()) {
                        Text(
                            text = "Evite: ${exercise.commonMistakesText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenFullDetail,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ver ficha completa")
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Voltar ao treino")
                }
            }
        }
    }

    if (showFullscreen) {
        FullScreenExercise3DDialog(
            exercise = exercise,
            onDismiss = { showFullscreen = false },
        )
    }
}
