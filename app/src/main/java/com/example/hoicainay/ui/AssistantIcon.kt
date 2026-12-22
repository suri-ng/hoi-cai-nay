package com.example.hoicainay.ui

import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

internal enum class AssistantIcon(val points: String, val filled: Boolean = false) {
    MIC("M9 5a3 3 0 0 1 6 0v6a3 3 0 0 1 -6 0z M5 10v1a7 7 0 0 0 14 0v-1 M12 18v4 M9 22h6"),
    STOP("M7 5h10a2 2 0 0 1 2 2v10a2 2 0 0 1 -2 2H7a2 2 0 0 1 -2 -2V7a2 2 0 0 1 2 -2z", true),
    ATTACH("M8 12.5l6 -6a2.5 2.5 0 0 1 3.5 3.5L9 18.5a4 4 0 0 1 -5.7 -5.7L13 3a5.1 5.1 0 0 1 7.2 7.2l-8.5 8.5"),
    SEND("M12 19V5 M5.5 11.5 12 5l6.5 6.5"),
    SETTINGS(
        "M10 2h4l.7 3 2 .9 2.8-1.2 2.1 3.6-2.2 2v2.4l2.2 2-2.1 3.6-2.8-1.2-2 .9-.7 3h-4l-.7-3-2-.9-2.8 1.2-2.1-3.6 2.2-2v-2.4l-2.2-2 2.1-3.6L7.3 5.9l2-.9z M12 8a4 4 0 1 0 0 8 4 4 0 1 0 0-8z",
        true
    ),
    WIFI("M3 8a14 14 0 0 1 18 0 M6 12a9.5 9.5 0 0 1 12 0 M9 16a4.7 4.7 0 0 1 6 0 M12 20h.01"),
    SOUND("M3 9h4l5-4v14l-5-4H3z M16 9a4 4 0 0 1 0 6 M18.5 6.5a7.5 7.5 0 0 1 0 11"),
    TEXT_SIZE("M2 18 7 6l5 12 M4 14h6 M13.5 18 17 10l3.5 8 M15 15.5h4"),
    STORAGE("M4 5h16a1 1 0 0 1 1 1v12a1 1 0 0 1 -1 1H4a1 1 0 0 1 -1 -1V6a1 1 0 0 1 1 -1z M3 14h18 M7 16.5h.01 M10 16.5h.01"),
    BLUETOOTH("M6 6l12 12-6 4V2l6 4L6 18"),
    MOBILE_DATA("M7 20V4M3 8l4-4 4 4M17 4v16m-4-4 4 4 4-4"),
    BRIGHTNESS("M16 12a4 4 0 1 0-8 0 4 4 0 1 0 8 0z M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5"),
    NOTIFICATIONS("M5 17h14l-2-3V9a5 5 0 1 0-10 0v5zm5 3a2 2 0 0 0 4 0")
}

@Composable
internal fun DrawAssistantIcon(
    icon: AssistantIcon,
    modifier: Modifier,
    description: String? = null,
    tint: Color = LocalContentColor.current
) {
    val path = remember(icon) {
        PathParser().parsePathString(icon.points).toPath().apply {
            fillType = PathFillType.EvenOdd
        }
    }
    val iconModifier = if (description == null) modifier else {
        modifier.semantics { contentDescription = description }
    }

    Canvas(iconModifier) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            drawPath(
                path = path,
                color = tint,
                style = if (icon.filled) Fill else Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}
