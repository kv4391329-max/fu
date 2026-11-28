package com.example.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Unified custom geometric vector icon set (1.8f stroke weight, rounded caps/joins).
 * Zero emojis are used anywhere in the application.
 */
object McIcons {
    private val strokeBrush = SolidColor(Color.Black)

    val Home: ImageVector by lazy {
        strokeIcon("McHome") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 10.5f)
                lineTo(12f, 3.5f)
                lineTo(20.5f, 10.5f)
                moveTo(5.5f, 9.5f)
                verticalLineTo(19.5f)
                horizontalLineTo(18.5f)
                verticalLineTo(9.5f)
                moveTo(9.8f, 19.5f)
                verticalLineTo(14f)
                horizontalLineTo(14.2f)
                verticalLineTo(19.5f)
            }
        }
    }

    val Focus: ImageVector by lazy {
        strokeIcon("McFocus") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, true, true, 11.99f, 3.5f)
                moveTo(12f, 7.5f)
                arcTo(4.5f, 4.5f, 0f, true, true, 11.99f, 7.5f)
                moveTo(12f, 12f)
                lineTo(12.01f, 12f)
            }
        }
    }

    val Projects: ImageVector by lazy {
        strokeIcon("McProjects") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 4f)
                horizontalLineTo(10.5f)
                verticalLineTo(10.5f)
                horizontalLineTo(4f)
                close()
                moveTo(13.5f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(10.5f)
                horizontalLineTo(13.5f)
                close()
                moveTo(4f, 13.5f)
                horizontalLineTo(10.5f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                close()
                moveTo(13.5f, 13.5f)
                horizontalLineTo(20f)
                verticalLineTo(20f)
                horizontalLineTo(13.5f)
                close()
            }
        }
    }

    val Idea: ImageVector by lazy {
        strokeIcon("McIdea") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(14.5f, 9.5f)
                lineTo(21f, 12f)
                lineTo(14.5f, 14.5f)
                lineTo(12f, 21f)
                lineTo(9.5f, 14.5f)
                lineTo(3f, 12f)
                lineTo(9.5f, 9.5f)
                close()
            }
        }
    }

    val Knowledge: ImageVector by lazy {
        strokeIcon("McKnowledge") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.5f, 6.5f)
                arcTo(2.2f, 2.2f, 0f, true, true, 6.49f, 6.5f)
                moveTo(17.5f, 6.5f)
                arcTo(2.2f, 2.2f, 0f, true, true, 17.49f, 6.5f)
                moveTo(12f, 17.5f)
                arcTo(2.2f, 2.2f, 0f, true, true, 11.99f, 17.5f)
                moveTo(8.3f, 7.7f)
                lineTo(15.7f, 7.7f)
                moveTo(7.7f, 8.5f)
                lineTo(10.9f, 15.5f)
                moveTo(16.3f, 8.5f)
                lineTo(13.1f, 15.5f)
            }
        }
    }

    val Challenges: ImageVector by lazy {
        strokeIcon("McChallenges") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(13f, 3f)
                lineTo(5.5f, 13.5f)
                horizontalLineTo(11.5f)
                lineTo(10.5f, 21f)
                lineTo(18.5f, 10.5f)
                horizontalLineTo(12.5f)
                close()
            }
        }
    }

    val Progress: ImageVector by lazy {
        strokeIcon("McProgress") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 19f)
                horizontalLineTo(20f)
                moveTo(6.5f, 15.5f)
                lineTo(10.5f, 11f)
                lineTo(14f, 13.5f)
                lineTo(19f, 6.5f)
                moveTo(15.8f, 6.5f)
                horizontalLineTo(19f)
                verticalLineTo(9.7f)
            }
        }
    }

    val Archive: ImageVector by lazy {
        strokeIcon("McArchive") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 5.5f)
                horizontalLineTo(20f)
                verticalLineTo(9f)
                horizontalLineTo(4f)
                close()
                moveTo(5.5f, 9f)
                verticalLineTo(19.5f)
                horizontalLineTo(18.5f)
                verticalLineTo(9f)
                moveTo(10f, 13f)
                horizontalLineTo(14f)
            }
        }
    }

    val Music: ImageVector by lazy {
        strokeIcon("McMusic") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 17.5f)
                verticalLineTo(6f)
                lineTo(19f, 4.5f)
                verticalLineTo(15.5f)
                moveTo(9f, 17.5f)
                arcTo(2.2f, 2.2f, 0f, true, true, 4.6f, 17.5f)
                arcTo(2.2f, 2.2f, 0f, true, true, 9f, 17.5f)
                moveTo(19f, 15.5f)
                arcTo(2.2f, 2.2f, 0f, true, true, 14.6f, 15.5f)
                arcTo(2.2f, 2.2f, 0f, true, true, 19f, 15.5f)
            }
        }
    }

    val Profile: ImageVector by lazy {
        strokeIcon("McProfile") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 11.5f)
                arcTo(3.5f, 3.5f, 0f, true, true, 12f, 4.5f)
                arcTo(3.5f, 3.5f, 0f, true, true, 12f, 11.5f)
                moveTo(5f, 19.5f)
                curveTo(5.5f, 15.8f, 8.2f, 14.2f, 12f, 14.2f)
                curveTo(15.8f, 14.2f, 18.5f, 15.8f, 19f, 19.5f)
            }
        }
    }

    val Library: ImageVector by lazy {
        strokeIcon("McLibrary") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 4.5f)
                horizontalLineTo(11f)
                curveTo(11.8f, 4.5f, 12f, 5f, 12f, 6f)
                verticalLineTo(19.5f)
                curveTo(12f, 18.5f, 11.2f, 18f, 10.5f, 18f)
                horizontalLineTo(5f)
                close()
                moveTo(19f, 4.5f)
                horizontalLineTo(13f)
                curveTo(12.2f, 4.5f, 12f, 5f, 12f, 6f)
                verticalLineTo(19.5f)
                curveTo(12f, 18.5f, 12.8f, 18f, 13.5f, 18f)
                horizontalLineTo(19f)
                close()
            }
        }
    }

    val Finance: ImageVector by lazy {
        strokeIcon("McFinance") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(19f)
                verticalLineTo(18f)
                horizontalLineTo(4f)
                close()
                moveTo(4f, 10.5f)
                horizontalLineTo(19f)
                moveTo(14.5f, 14.2f)
                horizontalLineTo(16.8f)
            }
        }
    }

    val Reminders: ImageVector by lazy {
        strokeIcon("McReminders") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.5f, 7.5f)
                lineTo(6.5f, 9.5f)
                lineTo(9.8f, 6f)
                moveTo(12f, 8f)
                horizontalLineTo(19.5f)
                moveTo(4.5f, 15.5f)
                lineTo(6.5f, 17.5f)
                lineTo(9.8f, 14f)
                moveTo(12f, 16f)
                horizontalLineTo(19.5f)
            }
        }
    }

    val Assistant: ImageVector by lazy {
        strokeIcon("McAssistant") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                lineTo(13.8f, 8.7f)
                lineTo(19f, 10.5f)
                lineTo(13.8f, 12.3f)
                lineTo(12f, 17.5f)
                lineTo(10.2f, 12.3f)
                lineTo(5f, 10.5f)
                lineTo(10.2f, 8.7f)
                close()
                moveTo(18f, 16.5f)
                lineTo(18.7f, 18.3f)
                lineTo(20.5f, 19f)
                lineTo(18.7f, 19.7f)
                lineTo(18f, 21.5f)
                lineTo(17.3f, 19.7f)
                lineTo(15.5f, 19f)
                lineTo(17.3f, 18.3f)
                close()
            }
        }
    }

    val WhatIf: ImageVector by lazy {
        strokeIcon("McWhatIf") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 19.5f)
                verticalLineTo(12f)
                curveTo(6f, 9f, 8.5f, 7.5f, 12f, 7.5f)
                lineTo(18f, 7.5f)
                moveTo(15.2f, 4.7f)
                lineTo(18f, 7.5f)
                lineTo(15.2f, 10.3f)
                moveTo(6f, 13.5f)
                curveTo(6f, 15.5f, 8.5f, 16.5f, 12f, 16.5f)
                lineTo(18f, 16.5f)
                moveTo(15.2f, 13.7f)
                lineTo(18f, 16.5f)
                lineTo(15.2f, 19.3f)
            }
        }
    }

    val More: ImageVector by lazy {
        strokeIcon("McMore") {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 7f)
                horizontalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
                moveTo(5f, 17f)
                horizontalLineTo(14f)
            }
        }
    }

    private inline fun strokeIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()
}
