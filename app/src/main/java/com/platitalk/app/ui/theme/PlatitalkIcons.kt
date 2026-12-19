package com.platitalk.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 100% monochrome vector icon set with uniform 1.65.dp stroke (Lucide / SF Symbols style).
 * Keeps the APK minimal without pulling material-icons-extended.
 */
object PlatitalkIcons {
    private const val STROKE = 1.65f
    private val ink = SolidColor(Color.Black)

    val Home: ImageVector by lazy {
        icon("Home") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 10.5f)
                lineTo(12f, 3f)
                lineTo(21f, 10.5f)
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5.5f, 9.5f)
                verticalLineTo(19.5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 7f, 21f)
                horizontalLineTo(17f)
                arcTo(1.5f, 1.5f, 0f, false, false, 18.5f, 19.5f)
                verticalLineTo(9.5f)
            }
        }
    }

    val Charts: ImageVector by lazy {
        icon("Charts") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(5f, 19f); verticalLineTo(13f)
                moveTo(10f, 19f); verticalLineTo(7f)
                moveTo(15f, 19f); verticalLineTo(11f)
                moveTo(20f, 19f); verticalLineTo(5f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        icon("Settings") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(4f, 7f); horizontalLineTo(20f)
                moveTo(4f, 12f); horizontalLineTo(20f)
                moveTo(4f, 17f); horizontalLineTo(20f)
            }
            path(stroke = ink, strokeLineWidth = STROKE, fill = SolidColor(Color.Transparent)) {
                moveTo(9f, 5f); arcTo(2f, 2f, 0f, true, false, 9f, 9f); arcTo(2f, 2f, 0f, true, false, 9f, 5f)
                moveTo(15f, 10f); arcTo(2f, 2f, 0f, true, false, 15f, 14f); arcTo(2f, 2f, 0f, true, false, 15f, 10f)
                moveTo(10f, 15f); arcTo(2f, 2f, 0f, true, false, 10f, 19f); arcTo(2f, 2f, 0f, true, false, 10f, 15f)
            }
        }
    }

    val Mic: ImageVector by lazy {
        icon("Mic") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f)
                arcTo(3f, 3f, 0f, false, false, 9f, 6f)
                verticalLineTo(11f)
                arcTo(3f, 3f, 0f, false, false, 15f, 11f)
                verticalLineTo(6f)
                arcTo(3f, 3f, 0f, false, false, 12f, 3f)
                close()
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(5.5f, 10.5f)
                arcTo(6.5f, 6.5f, 0f, false, false, 18.5f, 10.5f)
                moveTo(12f, 17f)
                verticalLineTo(21f)
                moveTo(9f, 21f)
                horizontalLineTo(15f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        icon("Bell") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 16f)
                verticalLineTo(10f)
                arcTo(6f, 6f, 0f, false, true, 18f, 10f)
                verticalLineTo(16f)
                lineTo(20f, 18f)
                horizontalLineTo(4f)
                lineTo(6f, 16f)
                close()
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(10f, 20.5f)
                arcTo(2.2f, 2.2f, 0f, false, false, 14f, 20.5f)
            }
        }
    }

    val Send: ImageVector by lazy {
        icon("Send") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 12f)
                horizontalLineTo(19f)
                moveTo(13.5f, 6.5f)
                lineTo(19f, 12f)
                lineTo(13.5f, 17.5f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        icon("Plus") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 5f); verticalLineTo(19f)
                moveTo(5f, 12f); horizontalLineTo(19f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 12.5f)
                lineTo(9.5f, 17f)
                lineTo(19f, 7.5f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 7f); horizontalLineTo(20f)
                moveTo(9f, 7f); verticalLineTo(4.5f); horizontalLineTo(15f); verticalLineTo(7f)
                moveTo(6.5f, 7f); lineTo(7.5f, 19.5f); horizontalLineTo(16.5f); lineTo(17.5f, 7f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        icon("Repeat") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(17f, 3.5f); lineTo(20f, 6.5f); lineTo(17f, 9.5f)
                moveTo(4f, 11f); verticalLineTo(9.5f); arcTo(3f, 3f, 0f, false, true, 7f, 6.5f); horizontalLineTo(20f)
                moveTo(7f, 20.5f); lineTo(4f, 17.5f); lineTo(7f, 14.5f)
                moveTo(20f, 13f); verticalLineTo(14.5f); arcTo(3f, 3f, 0f, false, true, 17f, 17.5f); horizontalLineTo(4f)
            }
        }
    }

    val Download: ImageVector by lazy {
        icon("Download") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); verticalLineTo(15f)
                moveTo(7.5f, 11f); lineTo(12f, 15.5f); lineTo(16.5f, 11f)
                moveTo(4.5f, 19f); horizontalLineTo(19.5f)
            }
        }
    }

    val Upload: ImageVector by lazy {
        icon("Upload") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 15f); verticalLineTo(4f)
                moveTo(7.5f, 8.5f); lineTo(12f, 4f); lineTo(16.5f, 8.5f)
                moveTo(4.5f, 19f); horizontalLineTo(19.5f)
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        icon("EyeOff") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 3f); lineTo(21f, 21f)
                moveTo(10.5f, 10.6f); arcTo(2.5f, 2.5f, 0f, false, false, 13.4f, 13.5f)
                moveTo(9.8f, 5.2f); quadTo(12f, 4.8f, 14.5f, 5.6f); quadTo(18.5f, 7f, 21f, 12f)
                moveTo(3f, 12f); quadTo(5.5f, 17f, 12f, 17.5f); quadTo(14f, 17.6f, 15.8f, 17f)
            }
        }
    }

    val ArrowUpRight: ImageVector by lazy {
        icon("ArrowUpRight") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 17f); lineTo(17f, 7f)
                moveTo(9f, 7f); horizontalLineTo(17f); verticalLineTo(15f)
            }
        }
    }

    val ArrowDownLeft: ImageVector by lazy {
        icon("ArrowDownLeft") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(17f, 7f); lineTo(7f, 17f)
                moveTo(15f, 17f); horizontalLineTo(7f); verticalLineTo(9f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        icon("ChevronLeft") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(14.5f, 6.5f); lineTo(9f, 12f); lineTo(14.5f, 17.5f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9.5f, 6.5f); lineTo(15f, 12f); lineTo(9.5f, 17.5f)
            }
        }
    }

    val ArrowLeft: ImageVector by lazy {
        icon("ArrowLeft") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19f, 12f); horizontalLineTo(5f)
                moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(11f, 4.5f)
                arcTo(6.5f, 6.5f, 0f, true, false, 11f, 17.5f)
                arcTo(6.5f, 6.5f, 0f, true, false, 11f, 4.5f)
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(15.8f, 15.8f)
                lineTo(20f, 20f)
            }
        }
    }

    val GitHub: ImageVector by lazy {
        icon("GitHub") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(15f, 21f)
                verticalLineTo(17.5f)
                curveTo(15f, 16.5f, 14.9f, 15.6f, 14.1f, 15f)
                curveTo(17.2f, 14.65f, 20f, 13.5f, 20f, 9f)
                curveTo(20f, 7.75f, 19.55f, 6.6f, 18.8f, 5.75f)
                curveTo(18.95f, 5.35f, 19.3f, 4.1f, 18.7f, 2.75f)
                curveTo(18.7f, 2.75f, 17.6f, 2.4f, 15.2f, 4f)
                curveTo(13.1f, 3.45f, 10.9f, 3.45f, 8.8f, 4f)
                curveTo(6.4f, 2.4f, 5.3f, 2.75f, 5.3f, 2.75f)
                curveTo(4.7f, 4.1f, 5.05f, 5.35f, 5.2f, 5.75f)
                curveTo(4.45f, 6.6f, 4f, 7.75f, 4f, 9f)
                curveTo(4f, 13.5f, 6.8f, 14.65f, 9.9f, 15f)
                curveTo(9.1f, 15.6f, 9f, 16.5f, 9f, 17.5f)
                verticalLineTo(21f)
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 18.5f)
                curveTo(6.5f, 19.3f, 5f, 17.5f, 4f, 16.5f)
            }
        }
    }

    val YouTube: ImageVector by lazy {
        icon("YouTube") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(21f, 8.5f)
                curveTo(21f, 6.8f, 19.7f, 5.5f, 18f, 5.5f)
                horizontalLineTo(6f)
                curveTo(4.3f, 5.5f, 3f, 6.8f, 3f, 8.5f)
                verticalLineTo(15.5f)
                curveTo(3f, 17.2f, 4.3f, 18.5f, 6f, 18.5f)
                horizontalLineTo(18f)
                curveTo(19.7f, 18.5f, 21f, 17.2f, 21f, 15.5f)
                close()
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(10f, 9.2f)
                lineTo(15.2f, 12f)
                lineTo(10f, 14.8f)
                close()
            }
        }
    }

    val Instagram: ImageVector by lazy {
        icon("Instagram") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7.5f, 3.5f)
                horizontalLineTo(16.5f)
                arcTo(4f, 4f, 0f, false, true, 20.5f, 7.5f)
                verticalLineTo(16.5f)
                arcTo(4f, 4f, 0f, false, true, 16.5f, 20.5f)
                horizontalLineTo(7.5f)
                arcTo(4f, 4f, 0f, false, true, 3.5f, 16.5f)
                verticalLineTo(7.5f)
                arcTo(4f, 4f, 0f, false, true, 7.5f, 3.5f)
                close()
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 8.5f)
                arcTo(3.5f, 3.5f, 0f, true, false, 12f, 15.5f)
                arcTo(3.5f, 3.5f, 0f, true, false, 12f, 8.5f)
            }
            path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                moveTo(16.8f, 7.2f)
                lineTo(16.81f, 7.2f)
            }
        }
    }

    val Target: ImageVector by lazy {
        icon("Target") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, true, false, 12f, 20.5f)
                arcTo(8.5f, 8.5f, 0f, true, false, 12f, 3.5f)
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 7.5f)
                arcTo(4.5f, 4.5f, 0f, true, false, 12f, 16.5f)
                arcTo(4.5f, 4.5f, 0f, true, false, 12f, 7.5f)
            }
            path(stroke = ink, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 12f)
                lineTo(12.01f, 12f)
            }
        }
    }

    val Trophy: ImageVector by lazy {
        icon("Trophy") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 4f)
                horizontalLineTo(17f)
                verticalLineTo(10f)
                arcTo(5f, 5f, 0f, false, true, 7f, 10f)
                close()
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(7f, 6f)
                horizontalLineTo(4.5f)
                verticalLineTo(8.5f)
                arcTo(2.5f, 2.5f, 0f, false, false, 7f, 11f)
                moveTo(17f, 6f)
                horizontalLineTo(19.5f)
                verticalLineTo(8.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 17f, 11f)
                moveTo(12f, 15f)
                verticalLineTo(19f)
                moveTo(8.5f, 19.5f)
                horizontalLineTo(15.5f)
            }
        }
    }

    val Scale: ImageVector by lazy {
        icon("Scale") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); verticalLineTo(20f)
                moveTo(5f, 7.5f); horizontalLineTo(19f)
                moveTo(8f, 20f); horizontalLineTo(16f)
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 7.5f); lineTo(3f, 13f); horizontalLineTo(7f); close()
                moveTo(19f, 7.5f); lineTo(17f, 13f); horizontalLineTo(21f); close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 11f)
                horizontalLineTo(17.5f)
                arcTo(2f, 2f, 0f, false, true, 19.5f, 13f)
                verticalLineTo(18.5f)
                arcTo(2f, 2f, 0f, false, true, 17.5f, 20.5f)
                horizontalLineTo(6.5f)
                arcTo(2f, 2f, 0f, false, true, 4.5f, 18.5f)
                verticalLineTo(13f)
                arcTo(2f, 2f, 0f, false, true, 6.5f, 11f)
                close()
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8f, 11f)
                verticalLineTo(7.5f)
                arcTo(4f, 4f, 0f, false, true, 16f, 7.5f)
                verticalLineTo(11f)
            }
            path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 15.5f)
                lineTo(12f, 16.5f)
            }
        }
    }

    val Shield: ImageVector by lazy {
        icon("Shield") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f)
                lineTo(19f, 6f)
                verticalLineTo(11.5f)
                curveTo(19f, 16f, 16f, 19.2f, 12f, 21f)
                curveTo(8f, 19.2f, 5f, 16f, 5f, 11.5f)
                verticalLineTo(6f)
                close()
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9.2f, 12.2f)
                lineTo(11.2f, 14.2f)
                lineTo(15f, 10.2f)
            }
        }
    }

    val Key: ImageVector by lazy {
        icon("Key") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8.5f, 7f)
                arcTo(4f, 4f, 0f, true, false, 8.5f, 15f)
                arcTo(4f, 4f, 0f, true, false, 8.5f, 7f)
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12.5f, 11f)
                horizontalLineTo(20.5f)
                moveTo(17.5f, 11f)
                verticalLineTo(14f)
                moveTo(20.5f, 11f)
                verticalLineTo(13.5f)
            }
        }
    }

    val Eye: ImageVector by lazy {
        icon("Eye") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(2.5f, 12f)
                curveTo(4.8f, 7.5f, 8.1f, 5.5f, 12f, 5.5f)
                curveTo(15.9f, 5.5f, 19.2f, 7.5f, 21.5f, 12f)
                curveTo(19.2f, 16.5f, 15.9f, 18.5f, 12f, 18.5f)
                curveTo(8.1f, 18.5f, 4.8f, 16.5f, 2.5f, 12f)
                close()
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round) {
                moveTo(12f, 9.2f)
                arcTo(2.8f, 2.8f, 0f, true, false, 12f, 14.8f)
                arcTo(2.8f, 2.8f, 0f, true, false, 12f, 9.2f)
            }
        }
    }

    val FileSpreadsheet: ImageVector by lazy {
        icon("FileSpreadsheet") {
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6f, 3.5f)
                horizontalLineTo(14f)
                lineTo(18.5f, 8f)
                verticalLineTo(19f)
                arcTo(1.5f, 1.5f, 0f, false, true, 17f, 20.5f)
                horizontalLineTo(6f)
                arcTo(1.5f, 1.5f, 0f, false, true, 4.5f, 19f)
                verticalLineTo(5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 6f, 3.5f)
                close()
            }
            path(stroke = ink, strokeLineWidth = STROKE, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(13.5f, 3.5f)
                verticalLineTo(8.5f)
                horizontalLineTo(18.5f)
                moveTo(8f, 12f)
                horizontalLineTo(15f)
                moveTo(8f, 15.5f)
                horizontalLineTo(15f)
                moveTo(11f, 12f)
                verticalLineTo(17.5f)
            }
        }
    }

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
}
