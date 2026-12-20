package com.example.datealarm.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 与 Figma 2.1 设计稿 1:1 对应的轻量矢量图标库，零额外依赖。
 */
object WenjiIcons {

    val Bell: ImageVector by lazy {
        ImageVector.Builder("WenjiBell", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(18f, 8f)
                arcTo(6f, 6f, 0f, false, false, 6f, 8f)
                curveTo(6f, 15f, 3f, 17f, 3f, 17f)
                horizontalLineTo(21f)
                curveTo(21f, 17f, 18f, 15f, 18f, 8f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(13.73f, 21f)
                arcTo(2f, 2f, 0f, false, true, 10.27f, 21f)
            }
        }.build()
    }

    val Calendar: ImageVector by lazy {
        ImageVector.Builder("WenjiCalendar", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 4f)
                horizontalLineTo(18f)
                arcTo(3f, 3f, 0f, false, true, 21f, 7f)
                verticalLineTo(19f)
                arcTo(3f, 3f, 0f, false, true, 18f, 22f)
                horizontalLineTo(6f)
                arcTo(3f, 3f, 0f, false, true, 3f, 19f)
                verticalLineTo(7f)
                arcTo(3f, 3f, 0f, false, true, 6f, 4f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(16f, 2f); verticalLineTo(6f)
                moveTo(8f, 2f); verticalLineTo(6f)
                moveTo(3f, 10f); horizontalLineTo(21f)
            }
        }.build()
    }

    val ShieldCheck: ImageVector by lazy {
        ImageVector.Builder("WenjiShieldCheck", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 22f)
                curveTo(12f, 22f, 20f, 18f, 20f, 12f)
                verticalLineTo(5f)
                lineTo(12f, 2f)
                lineTo(4f, 5f)
                verticalLineTo(12f)
                curveTo(4f, 18f, 12f, 22f, 12f, 22f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 12f)
                lineTo(11f, 14f)
                lineTo(15f, 10f)
            }
        }.build()
    }

    val ShieldAlert: ImageVector by lazy {
        ImageVector.Builder("WenjiShieldAlert", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 22f)
                curveTo(12f, 22f, 20f, 18f, 20f, 12f)
                verticalLineTo(5f)
                lineTo(12f, 2f)
                lineTo(4f, 5f)
                verticalLineTo(12f)
                curveTo(4f, 18f, 12f, 22f, 12f, 22f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 8f); verticalLineTo(12.5f)
                moveTo(12f, 16f); horizontalLineTo(12.01f)
            }
        }.build()
    }

    val Plus: ImageVector by lazy {
        ImageVector.Builder("WenjiPlus", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.3f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 5f); verticalLineTo(19f)
                moveTo(5f, 12f); horizontalLineTo(19f)
            }
        }.build()
    }

    val Trash: ImageVector by lazy {
        ImageVector.Builder("WenjiTrash", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 6f); horizontalLineTo(21f)
                moveTo(8f, 6f); verticalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 10f, 2f)
                horizontalLineTo(14f)
                arcTo(2f, 2f, 0f, false, true, 16f, 4f)
                verticalLineTo(6f)
                moveTo(19f, 6f); verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 17f, 22f)
                horizontalLineTo(7f)
                arcTo(2f, 2f, 0f, false, true, 5f, 20f)
                verticalLineTo(6f)
            }
        }.build()
    }

    val Refresh: ImageVector by lazy {
        ImageVector.Builder("WenjiRefresh", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 12f)
                arcTo(9f, 9f, 0f, true, false, 6f, 5.3f)
                lineTo(3f, 8f)
                moveTo(3f, 3f); verticalLineTo(8f); horizontalLineTo(8f)
            }
        }.build()
    }

    val Copy: ImageVector by lazy {
        ImageVector.Builder("WenjiCopy", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11.5f, 9f)
                horizontalLineTo(19.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 22f, 11.5f)
                verticalLineTo(19.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 19.5f, 22f)
                horizontalLineTo(11.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 9f, 19.5f)
                verticalLineTo(11.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 11.5f, 9f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(5f, 15f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 2f, 13f)
                verticalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 4f, 2f)
                horizontalLineTo(13f)
                arcTo(2f, 2f, 0f, false, true, 15f, 4f)
                verticalLineTo(5f)
            }
        }.build()
    }

    val Clipboard: ImageVector by lazy {
        ImageVector.Builder("WenjiClipboard", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 2f)
                horizontalLineTo(15f)
                arcTo(1f, 1f, 0f, false, true, 16f, 3f)
                verticalLineTo(5f)
                arcTo(1f, 1f, 0f, false, true, 15f, 6f)
                horizontalLineTo(9f)
                arcTo(1f, 1f, 0f, false, true, 8f, 5f)
                verticalLineTo(3f)
                arcTo(1f, 1f, 0f, false, true, 9f, 2f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(16f, 4f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, false, true, 20f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 18f, 22f)
                horizontalLineTo(6f)
                arcTo(2f, 2f, 0f, false, true, 4f, 20f)
                verticalLineTo(6f)
                arcTo(2f, 2f, 0f, false, true, 6f, 4f)
                horizontalLineTo(8f)
            }
        }.build()
    }

    val WeChat: ImageVector by lazy {
        ImageVector.Builder("WenjiWeChat", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(9.5f, 4f)
                curveTo(5.36f, 4f, 2f, 6.84f, 2f, 10.35f)
                curveTo(2f, 12.33f, 3.07f, 14.09f, 4.74f, 15.26f)
                lineTo(4.04f, 17.75f)
                lineTo(6.70f, 16.42f)
                curveTo(7.58f, 16.67f, 8.52f, 16.80f, 9.50f, 16.80f)
                curveTo(9.80f, 16.80f, 10.10f, 16.78f, 10.39f, 16.75f)
                curveTo(10.14f, 16.08f, 10.00f, 15.36f, 10.00f, 14.60f)
                curveTo(10.00f, 11.40f, 12.91f, 8.80f, 16.50f, 8.80f)
                curveTo(16.77f, 8.80f, 17.04f, 8.82f, 17.30f, 8.85f)
                curveTo(16.65f, 6.08f, 13.40f, 4f, 9.5f, 4f)
                close()
            }
            path(fill = SolidColor(Color.Black), fillAlpha = 0.88f) {
                moveTo(16.5f, 10.2f)
                curveTo(13.46f, 10.2f, 11f, 12.33f, 11f, 14.95f)
                curveTo(11f, 17.57f, 13.46f, 19.7f, 16.5f, 19.7f)
                curveTo(17.22f, 19.7f, 17.91f, 19.58f, 18.54f, 19.37f)
                lineTo(20.60f, 20.40f)
                lineTo(20.08f, 18.52f)
                curveTo(21.27f, 17.64f, 22f, 16.36f, 22f, 14.95f)
                curveTo(22f, 12.33f, 19.54f, 10.2f, 16.5f, 10.2f)
                close()
            }
        }.build()
    }

    val Check: ImageVector by lazy {
        ImageVector.Builder("WenjiCheck", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 12.5f)
                lineTo(9.5f, 17f)
                lineTo(19f, 7.5f)
            }
        }.build()
    }
}
