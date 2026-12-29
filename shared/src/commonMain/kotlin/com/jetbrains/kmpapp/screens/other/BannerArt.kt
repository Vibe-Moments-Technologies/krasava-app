package com.jetbrains.kmpapp.screens.other

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// Local artwork only. The feed selects a drawing, never supplies paths to the parser.
private fun poster(name: String, draw: ImageVector.Builder.() -> Unit) =
    ImageVector.Builder(name, 112.dp, 104.dp, 112f, 104f).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M108 17C116 29 99 54 70 73C41 92 11 98 3 86C-5 74 12 49 41 30C70 11 100 5 108 17Z"
            ).toNodes(),
            stroke = SolidColor(Color(0x50FFFFFF)), strokeLineWidth = 0.9f
        )
        shape("M10 26L12 32L18 34L12 36L10 42L8 36L2 34L8 32Z M85 78L87 83L92 85L87 87L85 92L83 87L78 85L83 83Z", 0xFFFFE6A0)
        draw()
    }.build()

private fun ImageVector.Builder.shape(path: String, top: Long, bottom: Long = top) {
    addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        fill = if (top == bottom) SolidColor(Color(top)) else Brush.linearGradient(
            listOf(Color(top), Color(bottom)), Offset(38f, 15f), Offset(68f, 84f)
        )
    )
}

internal val bannerPlane by lazy {
    poster("Plane") {
        shape("M8 49L101 12L70 85L43 61L26 69Z", 0xFFFFFFFF, 0xFFCDCFFF)
        shape("M26 69L87 24L45 62L40 81Z", 0xFFCCBEFF, 0xFF7360E3)
        shape("M40 81L45 62L56 72Z", 0xFF5941BD)
        shape("M45 62L101 12L70 85Z", 0xFFFFFFFF, 0xFFE0EAFF)
    }
}

internal val bannerSpark by lazy {
    poster("Spark") {
        shape("M51 9Q56 44 93 51Q56 56 51 94Q45 57 9 51Q45 44 51 9Z", 0xFFFFFFEB, 0xFF53F7C2)
        shape("M51 9Q56 44 93 51H51V94Q45 57 9 51H51Z", 0xFFB4FFD2, 0xFF21C8B2)
        shape("M89 6L93 18L105 22L93 26L89 38L85 26L73 22L85 18Z", 0xFFFFE78F, 0xFFFF9E5E)
    }
}

internal val bannerRocket by lazy {
    poster("Rocket") {
        shape("M39 59Q22 60 14 90Q42 83 46 66Z", 0xFFFF8121, 0xFFFFE37A)
        shape("M40 62Q31 65 26 78Q40 73 43 65Z", 0xFFFFF6CA)
        shape("M49 35Q29 31 18 53L40 51Z M68 54Q72 74 50 85L52 63Z", 0xFFFFD1A8, 0xFFFF655F)
        shape("M32 53Q51 14 90 13Q89 52 50 71Z", 0xFFFFFFFF, 0xFFFFD49D)
        shape("M69 17Q79 13 90 13Q90 24 86 34Q74 29 69 17Z", 0xFFD83459)
        shape("M54 38A10 10 0 1 1 74 38A10 10 0 1 1 54 38Z", 0xFFFFB069)
        shape("M57 38A7 7 0 1 1 71 38A7 7 0 1 1 57 38Z", 0xFF472057, 0xFFE13954)
    }
}
