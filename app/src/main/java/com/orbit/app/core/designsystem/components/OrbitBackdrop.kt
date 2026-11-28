package com.orbit.app.core.designsystem.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.orbit.app.core.datastore.GlassTier
import com.orbit.app.core.designsystem.theme.LocalCustomBackdropPath
import com.orbit.app.core.designsystem.theme.LocalGlassTier
import com.orbit.app.core.designsystem.theme.LocalOrbitColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Full-bleed soft gradient backdrop with diffused ambient glow orbs (or user-selected
 * wallpaper backdrop for true wallpaper-synced glass). Renders flat in Tier C (Solid).
 */
@Composable
fun OrbitBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalOrbitColors.current
    val tier = LocalGlassTier.current
    val customPath = LocalCustomBackdropPath.current

    val wallpaperBitmap by produceState<ImageBitmap?>(initialValue = null, customPath) {
        value = if (!customPath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(customPath)
                    if (file.exists()) {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeFile(customPath, opts)?.asImageBitmap()
                    } else null
                }.getOrNull()
            }
        } else null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceBase)
    ) {
        if (wallpaperBitmap != null && tier != GlassTier.C_SOLID) {
            Image(
                bitmap = wallpaperBitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(26.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (colors.isDark) Color.Black.copy(alpha = 0.45f)
                        else Color.White.copy(alpha = 0.35f)
                    )
            )
        } else if (tier != GlassTier.C_SOLID) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Top-left warm accent orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.backdropFieldPrimary, Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.12f),
                        radius = w * 0.85f
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.15f, h * 0.12f)
                )

                // Mid-right cool mint field
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.backdropFieldCool, Color.Transparent),
                        center = Offset(w * 0.88f, h * 0.42f),
                        radius = w * 0.75f
                    ),
                    radius = w * 0.75f,
                    center = Offset(w * 0.88f, h * 0.42f)
                )

                // Bottom-left soft secondary warmth
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.backdropFieldSecondary, Color.Transparent),
                        center = Offset(w * 0.25f, h * 0.86f),
                        radius = w * 0.70f
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.25f, h * 0.86f)
                )
            }
        }
        content()
    }
}
