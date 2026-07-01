package com.example.quota.core.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Quota logo: a donut-style circular chart merged with the letter Q.
 *
 * The ring forms the body of the Q, one sector is filled with the brand orange
 * to suggest a progress / quota chart, and the sector tapers into the Q tail.
 *
 * @param darkTheme When true the ring is rendered on a dark surface tone;
 *                  when false it uses a light surface tone. The brand orange
 *                  accent is used in both modes.
 */
fun QuotaLogo(darkTheme: Boolean = true): ImageVector {
    val ringGradient = if (darkTheme) {
        Brush.linearGradient(
            0.0f to Color(0xFF323235),
            1.0f to Color(0xFF1C1C1E),
            start = Offset(28f, 28f),
            end = Offset(80f, 80f)
        )
    } else {
        Brush.linearGradient(
            0.0f to Color(0xFFFFFFFF),
            1.0f to Color(0xFFE5E5E5),
            start = Offset(28f, 28f),
            end = Offset(80f, 80f)
        )
    }

    val orangeGradient = Brush.linearGradient(
        0.0f to Color(0xFFFFBA47),
        1.0f to Color(0xFFFF9F0A),
        start = Offset(58f, 58f),
        end = Offset(84f, 84f)
    )

    return ImageVector.Builder(
        name = "QuotaLogo",
        defaultWidth = 108.dp,
        defaultHeight = 108.dp,
        viewportWidth = 108f,
        viewportHeight = 108f
    ).apply {
        // Donut ring base (outer clockwise, inner counter-clockwise => hole)
        path(
            name = "ring",
            fill = ringGradient
        ) {
            moveTo(28f, 54f)
            arcTo(26f, 26f, 0f, false, true, 80f, 54f)
            arcTo(26f, 26f, 0f, false, true, 28f, 54f)

            moveTo(37f, 54f)
            arcTo(17f, 17f, 0f, false, false, 71f, 54f)
            arcTo(17f, 17f, 0f, false, false, 37f, 54f)
        }

        // Filled chart segment + integrated Q tail pointer
        path(
            name = "segment",
            fill = orangeGradient
        ) {
            moveTo(70.42f, 58.40f)
            lineTo(79.11f, 60.73f)
            arcTo(26f, 26f, 0f, false, true, 73.92f, 70.71f)
            lineTo(77.34f, 77.34f)
            lineTo(70.71f, 73.92f)
            arcTo(26f, 26f, 0f, false, true, 60.73f, 79.11f)
            lineTo(58.40f, 70.42f)
            arcTo(17f, 17f, 0f, false, false, 70.42f, 58.40f)
            close()
        }
    }.build()
}

/**
 * Default dark-themed Quota logo for direct use in Compose UI.
 */
val LogoQuota: ImageVector
    get() = QuotaLogo(darkTheme = true)
