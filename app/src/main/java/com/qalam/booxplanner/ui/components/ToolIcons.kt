package com.qalam.booxplanner.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * High-contrast custom vector icons for Qalam Planner's BOOX E-Ink toolbar.
 * Specifically distinguishes Regular Ballpoint Pen from Arabic Calligraphy Qalam Nib.
 */
object QalamToolIcons {

    /**
     * Slim Ballpoint Pen icon (cylindrical body + pocket clip + sharp needle tip).
     */
    val BallpointPen: ImageVector by lazy {
        ImageVector.Builder(
            name = "BallpointPen",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Pen barrel & sharp tip
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(16.8f, 3.2f)
                lineTo(20.8f, 7.2f)
                lineTo(8.5f, 19.5f)
                lineTo(3.2f, 20.8f)
                lineTo(4.5f, 15.5f)
                close()
            }
            // Grip collar ring
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(14.5f, 5.5f)
                lineTo(18.5f, 9.5f)
            }
            // Pocket clip along the side (makes it unmistakably a regular pen)
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(15.2f, 4.8f)
                lineTo(12.2f, 1.8f)
                lineTo(7.4f, 6.6f)
            }
            // Fine ink tip point
            path(
                fill = SolidColor(Color.Black)
            ) {
                moveTo(3.2f, 20.8f)
                lineTo(6.2f, 20.0f)
                lineTo(4.0f, 17.8f)
                close()
            }
        }.build()
    }

    /**
     * Classic Arabic Calligraphy / Fountain Qalam Nib icon:
     * Broad diamond nib shoulders, central ink slit, breather hole, and calligraphic flourish stroke.
     */
    val CalligraphyQalamNib: ImageVector by lazy {
        ImageVector.Builder(
            name = "CalligraphyQalamNib",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Broad diamond calligraphy fountain nib body
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Nib tip at bottom-left -> wide shoulders -> base collar at top-right
                moveTo(3.5f, 20.5f)
                lineTo(6.8f, 9.2f)
                lineTo(13.8f, 6.2f)
                lineTo(17.8f, 10.2f)
                lineTo(14.8f, 17.2f)
                close()
            }
            // Top wooden/reed collar holder
            path(
                fill = SolidColor(Color.Black)
            ) {
                moveTo(14.3f, 5.7f)
                lineTo(17.6f, 2.4f)
                lineTo(21.6f, 6.4f)
                lineTo(18.3f, 9.7f)
                close()
            }
            // Central nib ink slit from tip to breather hole
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(3.8f, 20.2f)
                lineTo(10.6f, 13.4f)
            }
            // Breather hole dot in center of nib
            path(
                fill = SolidColor(Color.Black)
            ) {
                moveTo(11.6f, 11.1f)
                arcTo(1.5f, 1.5f, 0f, true, true, 11.59f, 11.1f)
                close()
            }
            // Subtle calligraphic baseline wave at bottom-right
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(10.5f, 21.0f)
                lineTo(20.5f, 21.0f)
            }
        }.build()
    }
}
