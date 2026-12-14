package me.travel.journal.ui.components

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import me.travel.journal.ui.theme.WarmColors

/** Android vector conversion of the warm Figma icon masters. */
object WarmIcons {
    private fun icon(name: String, vararg paths: String): ImageVector {
        val vector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        for (path in paths) {
            vector.addPath(
                PathParser().parsePathString(path).toNodes(),
                fill = null,
                stroke = SolidColor(WarmColors.text),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return vector.build()
    }

    // Figma 32:1405
    val message = icon("message",
        "M21 11C21 13.1217 20.0518 15.1566 18.364 16.6569C16.6761 18.1571 14.3869 19 12 19H8L3 22L4 16C3.13022 14.487 2.77904 12.7311 3 11C3 8.87827 3.94821 6.84344 5.63604 5.34315C7.32387 3.84285 9.61305 3 12 3C14.3869 3 16.6761 3.84285 18.364 5.34315C20.0518 6.84344 21 8.87827 21 11Z",
        "M8 11H8.01M12 11H12.01M16 11H16.01",
    )

    // Figma 32:1409
    val compose = icon("compose",
        "M14 3H5C4.46957 3 3.96086 3.21071 3.58579 3.58579C3.21071 3.96086 3 4.46957 3 5V19C3 19.5304 3.21071 20.0391 3.58579 20.4142C3.96086 20.7893 4.46957 21 5 21H19C19.5304 21 20.0391 20.7893 20.4142 20.4142C20.7893 20.0391 21 19.5304 21 19V10M15 3L21 9M9 15L10 10L19 1L23 5L14 14L9 15Z",
    )

    // Figma 32:1420
    val pin = icon("pin",
        "M12 15V22M9 3H15L14 9L18 13V15H6V13L10 9L9 3Z",
    )

    // Figma 32:1423
    val trash = icon("trash",
        "M3 6H21M8 6V3H16V6M5 6L6 21H18L19 6M10 10V17M14 10V17",
    )

    // Figma 5:43
    val map = icon("map",
        "M3 6L9 3L15 6L21 3V18L15 21L9 18L3 21V6Z",
        "M9 3V18M15 6V21",
    )

    // Figma 5:72
    val place = icon("place",
        "M20 10C20 16 12 22 12 22C12 22 4 16 4 10C4 7.87827 4.84285 5.84344 6.34315 4.34315C7.84344 2.84285 9.87827 2 12 2C14.1217 2 16.1566 2.84285 17.6569 4.34315C19.1571 5.84344 20 7.87827 20 10Z",
        "M12 13C13.6569 13 15 11.6569 15 10C15 8.34315 13.6569 7 12 7C10.3431 7 9 8.34315 9 10C9 11.6569 10.3431 13 12 13Z",
    )

    // Figma 5:76
    val hotel = icon("hotel",
        "M3 4V21M21 11V21M3 16H21V10C21 9.46957 20.7893 8.96086 20.4142 8.58579C20.0391 8.21071 19.5304 8 19 8H3M7 8V16",
    )

    // Figma 5:85
    val transport = icon("transport",
        "M5 8L7 3H17L19 8M5 17V20M19 17V20M6 12H7M17 12H18M4 8H20C20.2652 8 20.5196 8.10536 20.7071 8.29289C20.8946 8.48043 21 8.73478 21 9V17H3V9C3 8.73478 3.10536 8.48043 3.29289 8.29289C3.48043 8.10536 3.73478 8 4 8Z",
    )

    // Figma 5:58
    val back = icon("back",
        "M14 19L7 12L14 5M7 12H21",
    )

    // Figma 5:92
    val more = icon("more",
        "M12 6C12.5523 6 13 5.55228 13 5C13 4.44772 12.5523 4 12 4C11.4477 4 11 4.44772 11 5C11 5.55228 11.4477 6 12 6Z",
        "M12 13C12.5523 13 13 12.5523 13 12C13 11.4477 12.5523 11 12 11C11.4477 11 11 11.4477 11 12C11 12.5523 11.4477 13 12 13Z",
        "M12 20C12.5523 20 13 19.5523 13 19C13 18.4477 12.5523 18 12 18C11.4477 18 11 18.4477 11 19C11 19.5523 11.4477 20 12 20Z",
    )

    // Figma 5:47
    val trip = icon("trip",
        "M19 5H5C3.89543 5 3 5.89543 3 7V19C3 20.1046 3.89543 21 5 21H19C20.1046 21 21 20.1046 21 19V7C21 5.89543 20.1046 5 19 5Z",
        "M7 3V7M17 3V7M3 10H21",
    )

    // Figma 5:51
    val explore = icon("explore",
        "M12 22C17.5228 22 22 17.5228 22 12C22 6.47715 17.5228 2 12 2C6.47715 2 2 6.47715 2 12C2 17.5228 6.47715 22 12 22Z",
        "M16 8L13 13L8 16L11 11L16 8Z",
    )

    // Figma 5:55
    val library = icon("library",
        "M2 12L12 17L22 12M2 16L12 21L22 16M12 3L22 8L12 13L2 8L12 3Z",
    )

    // Figma 5:117
    val chevron = icon("chevron",
        "M9 5L16 12L9 19",
    )

    // Figma 5:114
    val check = icon("check",
        "M5 12L9 16L20 5",
    )

    // Figma 5:61
    val settings = icon("settings",
        "M10 3L9 5L7 6L5 5.8L3 9L4.5 10.5V13.5L3 15L5 18.2L7 18L9 19L10 21H14L15 19L17 18L19 18.2L21 15L19.5 13.5V10.5L21 9L19 5.8L17 6L15 5L14 3H10Z",
        "M12 15C13.6569 15 15 13.6569 15 12C15 10.3431 13.6569 9 12 9C10.3431 9 9 10.3431 9 12C9 13.6569 10.3431 15 12 15Z",
    )

    // Figma 5:68
    val clock = icon("clock",
        "M12 21C16.9706 21 21 16.9706 21 12C21 7.02944 16.9706 3 12 3C7.02944 3 3 7.02944 3 12C3 16.9706 7.02944 21 12 21Z",
        "M12 6V12L16 14",
    )

    // Figma 5:82
    val food = icon("food",
        "M4 3V9C4 12 10 12 10 9V3M7 3V21M20 13C14 13 14 3 20 3V13ZM20 13V21",
    )

    // Figma 5:88
    val walk = icon("walk",
        "M14 6C15.1046 6 16 5.10457 16 4C16 2.89543 15.1046 2 14 2C12.8954 2 12 2.89543 12 4C12 5.10457 12.8954 6 14 6Z",
        "M10 20L13 13M17 20L13 13L10 9L7 14M11 8L14 7L17 12L21 13",
    )

    // Figma 5:123
    val search = icon("search",
        "M10 16C13.3137 16 16 13.3137 16 10C16 6.68629 13.3137 4 10 4C6.68629 4 4 6.68629 4 10C4 13.3137 6.68629 16 10 16Z",
        "M15 15L21 21",
    )

    // Figma 32:1417
    val close = icon("close",
        "M6 6L18 18M18 6L6 18",
    )

    // Figma 5:65
    val plus = icon("plus",
        "M12 4V20M4 12H20",
    )

    // Figma 32:1426
    val edit = icon("edit",
        "M14 5L19 10M16 3L21 8L9 20H4V15L16 3Z",
    )
}
