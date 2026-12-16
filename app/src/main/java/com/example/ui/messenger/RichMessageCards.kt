package com.example.ui.messenger

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.AFgramStrings
import com.example.services.telegram.ContactCardInfo
import com.example.services.telegram.GeoLocationInfo
import com.example.services.telegram.TelegramPhotoRef
import com.example.services.telegram.WebPagePreview
import com.example.services.telegram.avatarColorIndexFor
import com.example.services.telegram.computeInitials
import com.example.ui.theme.TelegramBlue
import java.util.Locale

@Composable
fun WebPagePreviewCard(
    webPage: WebPagePreview,
    isOutgoing: Boolean,
    photoBitmaps: Map<String, Bitmap>,
    blurredThumbs: Map<String, Bitmap>,
    strings: AFgramStrings,
    onRequestPhotoMedia: (TelegramPhotoRef) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val photoRef = webPage.photoRef
    LaunchedEffect(photoRef?.cacheKey) {
        if (photoRef != null) {
            onRequestPhotoMedia(photoRef)
        }
    }

    val previewBitmap = photoRef?.let { photoBitmaps[it.cacheKey] ?: blurredThumbs[it.cacheKey] }
    val cardBg = if (isOutgoing) Color.White.copy(alpha = 0.14f) else TelegramBlue.copy(alpha = 0.08f)
    val accentBar = if (isOutgoing) Color.White else TelegramBlue
    val siteColor = if (isOutgoing) Color.White else TelegramBlue
    val titleColor = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val descColor = if (isOutgoing) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(cardBg)
            .clickable { openPreviewSafeHttpUrl(context, webPage.url) }
            .padding(8.dp)
            .testTag("webpage_preview_card"),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(if (previewBitmap != null) 88.dp else 54.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentBar),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            val site = webPage.siteName?.takeIf { it.isNotBlank() }
                ?: runCatching { Uri.parse(webPage.url).host }.getOrNull()
                ?: webPage.displayUrl
            if (!site.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = site,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = siteColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = strings.openLinkDesc,
                        tint = siteColor,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            if (!webPage.title.isNullOrBlank()) {
                Text(
                    text = webPage.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!webPage.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = webPage.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = descColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (previewBitmap != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = webPage.title ?: site ?: strings.openLinkDesc,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(118.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
            }
        }
    }
}

@Composable
fun LocationMessageCard(
    location: GeoLocationInfo,
    isOutgoing: Boolean,
    strings: AFgramStrings,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cardBg = if (isOutgoing) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer
    val primaryText = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryText = if (isOutgoing) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant
    val coordLabel = String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .clickable {
                val label = location.title ?: coordLabel
                val geoUri = Uri.parse(
                    "geo:${location.latitude},${location.longitude}?q=${location.latitude},${location.longitude}(${Uri.encode(label)})",
                )
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                }
            }
            .testTag("location_card"),
    ) {
        // Stylized Map Header with Pin
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .background(if (isOutgoing) Color(0xFF1E5F8A) else Color(0xFFD9ECFA)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 28.dp.toPx()
                val roadColor = if (isOutgoing) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f)
                var x = step
                while (x < size.width) {
                    drawLine(roadColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2f)
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(roadColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
                    y += step
                }
                drawLine(roadColor, Offset(0f, size.height * 0.7f), Offset(size.width, size.height * 0.3f), strokeWidth = 4f)
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFFE53935),
                shadowElevation = 3.dp,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = strings.mediaLocation,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = location.title?.takeIf { it.isNotBlank() } ?: strings.mediaLocation,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!location.address.isNullOrBlank()) {
                Text(
                    text = location.address,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${strings.openInMapsButton} • $coordLabel",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = if (isOutgoing) Color(0xFFD6F2FF) else TelegramBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ContactMessageCard(
    contact: ContactCardInfo,
    isOutgoing: Boolean,
    strings: AFgramStrings,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cardBg = if (isOutgoing) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer
    val primaryText = if (isOutgoing) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryText = if (isOutgoing) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .clickable(enabled = contact.phoneNumber.isNotBlank()) {
                val telUri = Uri.parse("tel:${Uri.encode(contact.phoneNumber)}")
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_DIAL, telUri))
                }
            }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("contact_card"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PeerAvatar(
            title = contact.fullName,
            initials = computeInitials(contact.fullName),
            colorIndex = avatarColorIndexFor(if (contact.userId != 0L) contact.userId else contact.phoneNumber.hashCode().toLong()),
            bitmap = null,
            size = 42.dp,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.fullName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (contact.phoneNumber.isNotBlank()) {
                Text(
                    text = contact.phoneNumber,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (contact.phoneNumber.isNotBlank()) {
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = CircleShape,
                color = if (isOutgoing) Color.White.copy(alpha = 0.22f) else TelegramBlue.copy(alpha = 0.14f),
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = strings.callContactButton,
                        tint = if (isOutgoing) Color.White else TelegramBlue,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

private fun openPreviewSafeHttpUrl(context: android.content.Context, rawUrl: String) {
    val trimmed = rawUrl.trim()
    val normalized = if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }
    val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return
    val scheme = uri.scheme?.lowercase(Locale.US)
    if (scheme != "http" && scheme != "https") return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
}
