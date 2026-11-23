package me.travel.journal.ui.itinerary

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import me.travel.journal.ui.components.WarmIcons

data class ItineraryIcon(val id: String, val label: String, val vector: ImageVector)

object ItineraryIcons {
    private fun vector(name: String, data: String, viewport: Float = 24f, stroke: Float = 1.8f) =
        ImageVector.Builder(name, 24.dp, 24.dp, viewport, viewport)
        .addPath(PathParser().parsePathString(data).toNodes(), fill = null, stroke = SolidColor(Color.Black),
            strokeLineWidth = stroke, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()
    private val ticket = vector("ticket", "M3 6h18v4a2 2 0 0 0 0 4v4H3v-4a2 2 0 0 0 0-4V6Z M15 6v3 M15 11v2 M15 15v3")
    private val calendar = vector("calendar", "M5 4h14a2 2 0 0 1 2 2v14H3V6a2 2 0 0 1 2-2Z M7 2v4 M17 2v4 M3 10h18 M8 14h2 M14 14h2")
    private val food = vector("food", "M3 2v7c0 1.1.9 2 2 2h4a2 2 0 0 0 2-2V2 M7 2v20 M21 15V2a5 5 0 0 0-5 5v6c0 1.1.9 2 2 2h3Z M21 15v7")
    private val note = vector("note", "M73.9769 31.1481V27.2546L54.5093 7.78704H19.4676V85.6574H73.9769V31.1481ZM54.5093 7.78704V31.1481H73.9769M31.1481 50.6157H62.2963M31.1481 66.1898H62.2963", 93.4444f, 6.61898f)
    private val river = vector("river", "M2 8c2.5-4 5-4 7.5 0s5 4 7.5 0 5-4 5 0 M2 15c2.5-4 5-4 7.5 0s5 4 7.5 0 5-4 5 0")
    private val drive = vector("drive", "M3 17v-6l2-6h14l2 6v6H3Z M3 11h18 M5 17v3 M19 17v3 M6 14h2 M16 14h2")
    val edit = vector("edit", "M3 17 16 4l4 4L7 21H3v-4Z M13 7l4 4")
    val close = vector("close", "M5 5l14 14 M19 5 5 19")
    val plus = vector("plus", "M12 5v14 M5 12h14")
    val settings = vector("settings", "M9 3h6l1 3 3 1 2 5-2 5-3 1-1 3H9l-1-3-3-1-2-5 2-5 3-1 1-3Z M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z")
    val check = vector("check", "M5 12l4 4L19 6")
    val customItems = listOf(ItineraryIcon("ticket", "门票", ticket), ItineraryIcon("calendar", "预约", calendar),
        ItineraryIcon("food", "餐饮", food), ItineraryIcon("note", "备注", note))
    val items = customItems + listOf(ItineraryIcon("place", "地点", WarmIcons.place), ItineraryIcon("hotel", "酒店", WarmIcons.hotel),
        ItineraryIcon("transport", "交通", WarmIcons.transport), ItineraryIcon("park", "水岸", river))
    fun image(id: String) = items.firstOrNull { it.id == id }?.vector ?: WarmIcons.place
    fun traffic(mode: String?) = when (mode) {
        "walking" -> WarmIcons.walk
        "driving" -> drive
        else -> WarmIcons.transport
    }
}
