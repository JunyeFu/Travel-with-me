package me.travel.journal.ui.theme

import android.view.Window
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import me.travel.journal.R

@Composable
internal fun JournalLaunchScreen(window: Window) {
    val background = colorResource(R.color.brand_launch_surface)
    val artwork = painterResource(R.drawable.brand_splash_art)
    val wordmark = painterResource(R.drawable.brand_splash_wordmark)

    DisposableEffect(window, background) {
        val insets = WindowCompat.getInsetsController(window, window.decorView)
        val statusColor = window.statusBarColor
        val navigationColor = window.navigationBarColor
        val lightStatus = insets.isAppearanceLightStatusBars
        val lightNavigation = insets.isAppearanceLightNavigationBars
        window.statusBarColor = background.toArgb()
        window.navigationBarColor = background.toArgb()
        insets.isAppearanceLightStatusBars = true
        insets.isAppearanceLightNavigationBars = true
        onDispose {
            window.statusBarColor = statusColor
            window.navigationBarColor = navigationColor
            insets.isAppearanceLightStatusBars = lightStatus
            insets.isAppearanceLightNavigationBars = lightNavigation
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(background)) {
        val titleWidth = 150.dp.coerceAtMost(maxWidth)
        val titleHeight = titleWidth * (wordmark.intrinsicSize.height / wordmark.intrinsicSize.width)
        val gap = 8.dp
        val titleTop = maxHeight * 0.56f - titleHeight / 2
        val naturalArtworkHeight = maxWidth * (artwork.intrinsicSize.height / artwork.intrinsicSize.width)
        val artworkHeight = naturalArtworkHeight.coerceAtMost((titleTop - gap).coerceAtLeast(1.dp))

        Column(
            Modifier.fillMaxWidth().offset(y = (titleTop - gap - artworkHeight).coerceAtLeast(0.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            Image(
                artwork,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(artworkHeight),
                contentScale = ContentScale.Crop,
            )
            Image(
                wordmark,
                contentDescription = "Travel With Me",
                modifier = Modifier.width(titleWidth).height(titleHeight),
            )
        }
    }
}
