package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Renders a scannable Telegram-styled QR code (Error Correction H to accommodate the center crest).
 */
@Composable
fun TelegramQrCodeCard(
    content: String,
    modifier: Modifier = Modifier,
    size: Dp = 228.dp,
) {
    val bitMatrix = remember(content) {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        runCatching {
            QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
        }.getOrNull()
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bitMatrix != null) {
            val moduleColor = Color(0xFF0E1621)
            Canvas(modifier = Modifier.size(size - 32.dp)) {
                val matrixWidth = bitMatrix.width
                val matrixHeight = bitMatrix.height
                val cellW = this.size.width / matrixWidth
                val cellH = this.size.height / matrixHeight
                val radius = CornerRadius(cellW * 0.3f, cellH * 0.3f)

                val centerStart = matrixWidth * 0.39f
                val centerEnd = matrixWidth * 0.61f

                for (y in 0 until matrixHeight) {
                    for (x in 0 until matrixWidth) {
                        val insideCenterCrest = x >= centerStart && x <= centerEnd &&
                            y >= centerStart && y <= centerEnd
                        if (!insideCenterCrest && bitMatrix.get(x, y)) {
                            drawRoundRect(
                                color = moduleColor,
                                topLeft = Offset(x * cellW, y * cellH),
                                size = Size(cellW * 0.94f, cellH * 0.94f),
                                cornerRadius = radius,
                            )
                        }
                    }
                }
            }

            // Center AFgram crest (safe under ErrorCorrectionLevel.H)
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "AFgram QR crest",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
