package com.example.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ChatWallpaperBackground(
    wallpaper: ChatWallpaperConfig,
    isDarkTheme: Boolean,
    customBitmap: Bitmap?,
    modifier: Modifier = Modifier,
) {
    val preset = remember(wallpaper.presetId) { WallpaperCatalog.findPreset(wallpaper.presetId) }
    val rawColors = if (isDarkTheme) preset.darkColors else preset.lightColors
    val paletteColors = remember(rawColors) {
        if (rawColors.isEmpty()) listOf(Color(0xFFE7EFF6))
        else rawColors.map { Color(it) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("chat_wallpaper_background"),
    ) {
        if (wallpaper.type == WallpaperType.CUSTOM_IMAGE && customBitmap != null) {
            Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Gentle scrim for bubble legibility on photos
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isDarkTheme) {
                            Color.Black.copy(alpha = if (wallpaper.blurred) 0.42f else 0.30f)
                        } else {
                            Color.White.copy(alpha = if (wallpaper.blurred) 0.20f else 0.08f)
                        },
                    ),
            )
        } else {
            val baseBrush = if (paletteColors.size >= 2) {
                Brush.linearGradient(colors = paletteColors)
            } else {
                Brush.linearGradient(colors = listOf(paletteColors.first(), paletteColors.first()))
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(baseBrush),
            )

            if (wallpaper.type == WallpaperType.PATTERN || wallpaper.type == WallpaperType.DEFAULT) {
                val patternColor = if (isDarkTheme) {
                    Color.White.copy(alpha = if (wallpaper.blurred) 0.03f else 0.055f)
                } else {
                    Color(0xFF1F4E79).copy(alpha = if (wallpaper.blurred) 0.035f else 0.065f)
                }
                val secondaryPatternColor = if (isDarkTheme) {
                    Color.White.copy(alpha = if (wallpaper.blurred) 0.02f else 0.035f)
                } else {
                    Color.White.copy(alpha = if (wallpaper.blurred) 0.16f else 0.28f)
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = if (wallpaper.type == WallpaperType.DEFAULT) 136f else 118f
                    val cols = (size.width / step).toInt() + 2
                    val rows = (size.height / step).toInt() + 2
                    val patternId = preset.id

                    for (r in 0..rows) {
                        for (c in 0..cols) {
                            val offsetX = if (r % 2 == 1) step * 0.5f else 0f
                            val cx = c * step + offsetX
                            val cy = r * step
                            val seed = (r * 31 + c * 17) and 3

                            when {
                                patternId == "pattern_geo" -> {
                                    if (seed % 2 == 0) {
                                        drawRect(
                                            color = patternColor,
                                            topLeft = Offset(cx - 18f, cy - 18f),
                                            size = Size(36f, 36f),
                                            style = Stroke(width = 2.5f),
                                        )
                                    } else {
                                        val diamond = Path().apply {
                                            moveTo(cx, cy - 22f)
                                            lineTo(cx + 22f, cy)
                                            lineTo(cx, cy + 22f)
                                            lineTo(cx - 22f, cy)
                                            close()
                                        }
                                        drawPath(diamond, color = secondaryPatternColor, style = Stroke(width = 2.5f))
                                    }
                                }

                                patternId == "pattern_stars" -> {
                                    val starRadius = if (seed == 0) 16f else 11f
                                    drawFourPointStar(
                                        center = Offset(cx, cy),
                                        outerRadius = starRadius,
                                        color = if (seed % 2 == 0) patternColor else secondaryPatternColor,
                                    )
                                }

                                else -> {
                                    // Telegram-style organic doodles / soft circles & sparkles
                                    when (seed) {
                                        0 -> drawCircle(
                                            color = patternColor,
                                            radius = 16f,
                                            center = Offset(cx, cy),
                                            style = Stroke(width = 2.4f),
                                        )
                                        1 -> drawFourPointStar(
                                            center = Offset(cx, cy),
                                            outerRadius = 13f,
                                            color = secondaryPatternColor,
                                        )
                                        2 -> drawArc(
                                            color = patternColor,
                                            startAngle = 15f,
                                            sweepAngle = 210f,
                                            useCenter = false,
                                            topLeft = Offset(cx - 14f, cy - 14f),
                                            size = Size(28f, 28f),
                                            style = Stroke(width = 2.4f),
                                        )
                                        else -> drawCircle(
                                            color = secondaryPatternColor,
                                            radius = 6f,
                                            center = Offset(cx, cy),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (wallpaper.blurred) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (isDarkTheme) Color.Black.copy(alpha = 0.16f)
                            else Color.White.copy(alpha = 0.18f),
                        ),
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFourPointStar(
    center: Offset,
    outerRadius: Float,
    color: Color,
) {
    val innerRadius = outerRadius * 0.38f
    val path = Path()
    for (i in 0 until 8) {
        val radius = if (i % 2 == 0) outerRadius else innerRadius
        val angleRad = Math.toRadians((i * 45.0) - 90.0)
        val x = center.x + (radius * cos(angleRad)).toFloat()
        val y = center.y + (radius * sin(angleRad)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}
