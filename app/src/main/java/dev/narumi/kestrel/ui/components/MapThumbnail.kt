package dev.narumi.kestrel.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.map.ThumbnailFrame
import dev.narumi.kestrel.core.map.ThumbnailRenderer
import dev.narumi.kestrel.core.map.thumbnailFrame
import dev.narumi.kestrel.ui.theme.MapTrace
import kotlinx.coroutines.Dispatchers

internal val LocalMapThumbnailsEnabled = compositionLocalOf { false }

@Composable
internal fun rememberThumbnailRenderer(): ThumbnailRenderer? {
    if (!LocalMapThumbnailsEnabled.current) return null
    val context = LocalContext.current.applicationContext
    // MapLibre resets its callbacks after onSnapshotReady returns. Never resume the next request inline.
    val scope = rememberCoroutineScope { Dispatchers.Main }
    val renderer = remember(context, scope) { ThumbnailRenderer(context, scope) }
    LifecycleStartEffect(renderer) {
        onStopOrDispose { renderer.clear() }
    }
    return renderer
}

@Composable
internal fun MapThumbnail(
    points: List<LatLng>,
    renderer: ThumbnailRenderer?,
    modifier: Modifier = Modifier,
) {
    if (renderer == null) return
    val colors = MaterialTheme.colorScheme
    var visible by remember { mutableStateOf(false) }
    BoxWithConstraints(
        modifier
            .clip(MaterialTheme.shapes.small)
            .background(colors.surfaceContainerHighest)
            .onVisibilityChanged(minDurationMs = 180, minFractionVisible = 0.1f) { visible = it },
    ) {
        val frame = remember(points, constraints) { thumbnailFrame(points, constraints.maxWidth, constraints.maxHeight) }
        if (frame != null) {
            val image = rememberThumbnail(frame, visible, renderer)
            val ink = if (image == null) colors.primary else MapTrace
            val pin = painterResource(R.drawable.map_preview_pin)
            Canvas(Modifier.fillMaxSize()) {
                if (image != null) drawImage(image, dstSize = size.toIntSize())

                fun project(pixel: ThumbnailFrame.Pixel) = Offset(pixel.x * size.width / frame.width, pixel.y * size.height / frame.height)
                val start = project(frame.line.first())
                if (frame.line.size > 1) {
                    val path =
                        Path().apply {
                            moveTo(start.x, start.y)
                            for (index in 1 until frame.line.size) {
                                val next = project(frame.line[index])
                                lineTo(next.x, next.y)
                            }
                        }
                    val stroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    if (image != null) drawPath(path, Color.White, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(path, ink, style = stroke)
                    val radius = if (size.minDimension > 80.dp.toPx()) 2.3.dp.toPx() else 1.4.dp.toPx()
                    if (frame.line.size <= 24) {
                        for (i in 1 until frame.line.lastIndex) {
                            val center = project(frame.line[i])
                            drawCircle(ink, radius, center)
                            drawCircle(Color.White, radius * 0.58f, center)
                        }
                    }
                    val end = project(frame.line.last())
                    drawCircle(Color.White, 4.dp.toPx(), end)
                    drawCircle(Color(0xFF17243B), 3.dp.toPx(), end)
                }
                val height = minOf(24.dp.toPx(), size.minDimension * 0.34f)
                val width = height * 30f / 38f
                val top = (start.y - height).coerceAtLeast(0f)
                translate(start.x - width / 2, top) {
                    with(pin) { draw(Size(width, height)) }
                }
            }
        }
    }
}

@Composable
private fun rememberThumbnail(
    frame: ThumbnailFrame,
    visible: Boolean,
    renderer: ThumbnailRenderer,
): ImageBitmap? {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var image by remember(frame) { mutableStateOf<ImageBitmap?>(null) }
    if (visible && !LocalInspectionMode.current && frame.zoom >= 0 && image == null) {
        LaunchedEffect(frame, lifecycle, renderer) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                image = renderer.snapshot(frame)?.asImageBitmap()
            }
        }
    }
    return image
}

@Composable
internal fun MapThumbnailCredit(modifier: Modifier = Modifier) {
    if (!LocalMapThumbnailsEnabled.current) return
    Text(
        buildAnnotatedString {
            withLink(LinkAnnotation.Url("https://www.openstreetmap.org/copyright")) {
                append("© OpenStreetMap contributors")
            }
        },
        modifier = modifier,
        textDecoration = TextDecoration.Underline,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelSmall,
    )
}
