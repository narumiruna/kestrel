package dev.narumi.kestrel.feature.options

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object OptionsIcons {
    val Home =
        outline("Home", 1.7f) {
            moveTo(1f, 12f)
            lineTo(12f, 1f)
            lineTo(23f, 12f)
            moveTo(4f, 9f)
            verticalLineTo(20f)
            horizontalLineTo(20f)
            verticalLineTo(9f)
            moveTo(10f, 20f)
            verticalLineTo(14f)
            horizontalLineTo(15f)
            verticalLineTo(20f)
        }

    val Link =
        outline("Link") {
            moveTo(11f, 6f)
            lineTo(12.5f, 4.5f)
            curveTo(16.8f, 0.2f, 23.8f, 7.2f, 19.5f, 11.5f)
            lineTo(18f, 13f)
            moveTo(6f, 11f)
            lineTo(4.5f, 12.5f)
            curveTo(0.2f, 16.8f, 7.2f, 23.8f, 11.5f, 19.5f)
            lineTo(13f, 18f)
            moveTo(9f, 15f)
            lineTo(15f, 9f)
        }

    val Shuffle =
        outline("Shuffle") {
            moveTo(1f, 18.5f)
            curveTo(13f, 18.5f, 10f, 5.5f, 20f, 5.5f)
            horizontalLineTo(22f)
            moveTo(19f, 2.5f)
            lineTo(22.5f, 5.5f)
            lineTo(19f, 8.5f)
            moveTo(1f, 5.5f)
            curveTo(5f, 5.5f, 8f, 7f, 10f, 10f)
            moveTo(13f, 14f)
            curveTo(15f, 17.5f, 17f, 18.5f, 22f, 18.5f)
            moveTo(19f, 15.5f)
            lineTo(22.5f, 18.5f)
            lineTo(19f, 21.5f)
        }

    val Timer =
        outline("Timer") {
            moveTo(4.3f, 5.8f)
            arcTo(9.8f, 9.8f, 0f, true, false, 12f, 2.2f)
            verticalLineTo(5.5f)
            moveTo(7.5f, 7.5f)
            lineTo(12f, 12f)
        }

    val Globe =
        outline("Globe", 1.2f) {
            moveTo(12f, 2f)
            arcTo(10f, 10f, 0f, true, true, 12f, 22f)
            arcTo(10f, 10f, 0f, true, true, 12f, 2f)
            moveTo(12f, 2f)
            arcTo(5f, 10f, 0f, true, true, 12f, 22f)
            arcTo(5f, 10f, 0f, true, true, 12f, 2f)
            verticalLineTo(22f)
            moveTo(2f, 12f)
            horizontalLineTo(22f)
            moveTo(3.2f, 8f)
            curveTo(9f, 7f, 15f, 7f, 20.8f, 8f)
            moveTo(3.2f, 16f)
            curveTo(9f, 17f, 15f, 17f, 20.8f, 16f)
        }

    val Sync =
        outline("Sync") {
            moveTo(10f, 21.5f)
            arcTo(9.8f, 9.8f, 0f, false, true, 9f, 2.5f)
            moveTo(4f, 2.5f)
            horizontalLineTo(9f)
            verticalLineTo(7.5f)
            moveTo(14f, 2.5f)
            arcTo(9.8f, 9.8f, 0f, false, true, 15f, 21.5f)
            moveTo(20f, 21.5f)
            horizontalLineTo(15f)
            verticalLineTo(16.5f)
        }

    val Desktop =
        outline("Desktop") {
            moveTo(2f, 4f)
            horizontalLineTo(22f)
            quadTo(23f, 4f, 23f, 5f)
            verticalLineTo(17f)
            quadTo(23f, 18f, 22f, 18f)
            horizontalLineTo(2f)
            quadTo(1f, 18f, 1f, 17f)
            verticalLineTo(5f)
            quadTo(1f, 4f, 2f, 4f)
            moveTo(9f, 18f)
            lineTo(8.5f, 21f)
            horizontalLineTo(15.5f)
            lineTo(15f, 18f)
        }

    val Chevron =
        outline("Chevron", autoMirror = true) {
            moveTo(10f, 5.5f)
            lineTo(16f, 12f)
            lineTo(10f, 18.5f)
        }

    val Close =
        outline("Close", 1.8f) {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }

    private fun outline(
        name: String,
        width: Float = 1.5f,
        autoMirror: Boolean = false,
        draw: PathBuilder.() -> Unit,
    ): ImageVector =
        ImageVector
            .Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = autoMirror)
            .path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                draw()
            }.build()
}
