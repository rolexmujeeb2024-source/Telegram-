package com.example.ui.settings

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AFgramStrings
import com.example.services.telegram.TelegramPhotoRef
import com.example.ui.messenger.MessengerUiState
import com.example.ui.messenger.PeerAvatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val MAX_BIO_LENGTH = 70

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyProfileScreen(
    state: MessengerUiState,
    strings: AFgramStrings,
    onBack: () -> Unit,
    onLoadProfile: () -> Unit,
    onCheckUsername: (String, String?) -> Unit,
    onResetUsernameCheck: () -> Unit,
    onSaveProfile: (firstName: String, lastName: String, bio: String, username: String) -> Unit,
    onUploadPhoto: (Bitmap) -> Unit,
    onDeletePhoto: (TelegramPhotoRef) -> Unit,
    onRequestPhotoMedia: (TelegramPhotoRef) -> Unit,
    onShowCopiedFeedback: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        onLoadProfile()
    }
    DisposableEffect(Unit) {
        onDispose { onResetUsernameCheck() }
    }

    val user = state.selfProfile?.user ?: state.currentUser
    val remoteFirst = user?.firstName.orEmpty()
    val remoteLast = user?.lastName.orEmpty()
    val remoteBio = state.selfProfile?.about.orEmpty()
    val remoteUsername = user?.username.orEmpty()

    var firstName by remember(user?.id) { mutableStateOf(remoteFirst) }
    var lastName by remember(user?.id) { mutableStateOf(remoteLast) }
    var bio by remember(state.selfProfile?.about) { mutableStateOf(remoteBio) }
    var username by remember(user?.username) { mutableStateOf(remoteUsername) }
    var initializedFromFull by remember { mutableStateOf(false) }

    LaunchedEffect(state.selfProfile) {
        val full = state.selfProfile
        if (full != null && !initializedFromFull) {
            firstName = full.user?.firstName ?: firstName
            lastName = full.user?.lastName ?: lastName
            bio = full.about.take(MAX_BIO_LENGTH)
            username = full.user?.username.orEmpty()
            initializedFromFull = true
        }
    }

    LaunchedEffect(username) {
        val trimmed = username.trim().removePrefix("@")
        if (trimmed != remoteUsername) {
            delay(350L)
            onCheckUsername(trimmed, remoteUsername)
        } else {
            onResetUsernameCheck()
        }
    }

    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var inspectedPhotoRef by remember { mutableStateOf<TelegramPhotoRef?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }.getOrNull()
                }
                if (bmp != null) {
                    pendingCropBitmap = bmp
                }
            }
        }
    }

    val selfAvatar = remember(user?.id, user?.photoId, state.avatarBitmaps, state.photoBitmaps, state.selfProfile) {
        val latestRef = state.selfProfile?.profilePhotos?.firstOrNull()
        val fullLatest = latestRef?.let { state.photoBitmaps[it.cacheKey] }
        fullLatest ?: user?.let { u ->
            u.photoId?.let { state.avatarBitmaps["u:${u.id}_$it"] }
                ?: state.avatarBitmaps.entries.firstOrNull { it.key.startsWith("u:${u.id}_") }?.value
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.myProfileTitle, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backButton)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (!state.isSavingProfile) {
                                onSaveProfile(firstName, lastName, bio, username)
                            }
                        },
                        enabled = !state.isSavingProfile && firstName.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_save_button"),
                    ) {
                        if (state.isSavingProfile) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = strings.saveChangesButton,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (state.isLoadingProfile) {
                    item {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                // Avatar & Change Photo Header
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val name = user?.displayName ?: strings.appName
                            Box(contentAlignment = Alignment.BottomEnd) {
                                PeerAvatar(
                                    title = name,
                                    initials = name.take(2).uppercase(),
                                    colorIndex = (user?.id ?: 4L).toInt(),
                                    bitmap = selfAvatar,
                                    size = 96.dp,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        }
                                        .testTag("profile_change_photo_fab"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.CameraAlt,
                                            contentDescription = strings.changePhotoAction,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier.testTag("profile_change_photo_button"),
                            ) {
                                Text(strings.changePhotoAction)
                            }
                        }
                    }
                }

                // Profile Photo History
                val historyPhotos = state.selfProfile?.profilePhotos.orEmpty()
                if (historyPhotos.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = strings.profilePhotoHistoryTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(historyPhotos, key = { it.id }) { ref ->
                                        LaunchedEffect(ref.cacheKey) {
                                            onRequestPhotoMedia(ref)
                                        }
                                        val bmp = state.photoBitmaps[ref.cacheKey] ?: state.blurredThumbs[ref.cacheKey]
                                        Box(
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                                .border(
                                                    width = 2.dp,
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                                    shape = CircleShape,
                                                )
                                                .clickable { inspectedPhotoRef = ref }
                                                .testTag("profile_photo_history_${ref.id}"),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = strings.profilePhotoHistoryTitle,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Editable Fields (First Name, Last Name, Bio w/ 70-char limit, @username)
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = firstName,
                                onValueChange = { firstName = it.take(64) },
                                label = { Text(strings.firstNameLabel) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_first_name_input"),
                            )
                            OutlinedTextField(
                                value = lastName,
                                onValueChange = { lastName = it.take(64) },
                                label = { Text(strings.lastNameLabel) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_last_name_input"),
                            )
                            OutlinedTextField(
                                value = bio,
                                onValueChange = { if (it.length <= MAX_BIO_LENGTH) bio = it },
                                label = { Text(strings.bioLabel) },
                                placeholder = { Text(strings.bioHint) },
                                supportingText = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        Text("${bio.length}/$MAX_BIO_LENGTH")
                                    }
                                },
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_bio_input"),
                            )

                            val cleanUsername = username.trim().removePrefix("@")
                            val showCheckStatus = cleanUsername.isNotEmpty() && cleanUsername != remoteUsername
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(32) },
                                label = { Text(strings.usernameLabel) },
                                prefix = { Text("@") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.AlternateEmail, contentDescription = null)
                                },
                                trailingIcon = {
                                    when {
                                        state.isCheckingSelfUsername -> {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        }
                                        showCheckStatus && state.usernameAvailable == true -> {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF22C55E))
                                        }
                                        showCheckStatus && state.usernameAvailable == false -> {
                                            Icon(Icons.Rounded.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                },
                                supportingText = {
                                    if (state.isCheckingSelfUsername) {
                                        Text(strings.usernameChecking)
                                    } else if (showCheckStatus && state.usernameAvailable == true) {
                                        Text(
                                            text = String.format(strings.usernameAvailable, cleanUsername),
                                            color = Color(0xFF22C55E),
                                        )
                                    } else if (showCheckStatus && state.usernameAvailable == false) {
                                        Text(
                                            text = if (cleanUsername.length < 5) strings.errUsernameInvalid else strings.errUsernameOccupied,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                },
                                isError = showCheckStatus && state.usernameAvailable == false && !state.isCheckingSelfUsername,
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_username_input"),
                            )
                        }
                    }
                }

                // Phone Number (Tap to copy)
                if (!user?.phone.isNullOrBlank()) {
                    val formattedPhone = formatPhoneDisplay(user?.phone)
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    clipboard.setText(AnnotatedString(formattedPhone))
                                    onShowCopiedFeedback()
                                }
                                .testTag("profile_phone_copy_card"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Phone,
                                    contentDescription = strings.phoneLabel,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = formattedPhone,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${strings.phoneLabel} • ${strings.tapToCopyHint}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = strings.tapToCopyHint,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingCropBitmap?.let { srcBmp ->
        CircularPhotoCropDialog(
            sourceBitmap = srcBmp,
            strings = strings,
            onDismiss = { pendingCropBitmap = null },
            onApplyCropped = { cropped ->
                pendingCropBitmap = null
                onUploadPhoto(cropped)
            },
        )
    }

    inspectedPhotoRef?.let { ref ->
        val bmp = state.photoBitmaps[ref.cacheKey] ?: state.blurredThumbs[ref.cacheKey]
        AlertDialog(
            onDismissRequest = { inspectedPhotoRef = null },
            title = { Text(strings.profilePhotoHistoryTitle) },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(200.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        CircularProgressIndicator()
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        inspectedPhotoRef = null
                        onDeletePhoto(ref)
                    },
                    modifier = Modifier.testTag("delete_profile_photo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.deletePhotoButton, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedPhotoRef = null }) {
                    Text(strings.closeButtonDesc)
                }
            },
        )
    }
}

@Composable
private fun CircularPhotoCropDialog(
    sourceBitmap: Bitmap,
    strings: AFgramStrings,
    onDismiss: () -> Unit,
    onApplyCropped: (Bitmap) -> Unit,
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .testTag("circular_photo_crop_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = strings.cropPhotoTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .size(260.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .onSizeChanged { viewportSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val maxShift = viewportSize.width * 0.45f * zoom
                                offset = Offset(
                                    x = (offset.x + dragAmount.x).coerceIn(-maxShift, maxShift),
                                    y = (offset.y + dragAmount.y).coerceIn(-maxShift, maxShift),
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = sourceBitmap.asImageBitmap(),
                        contentDescription = strings.cropPhotoTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = zoom,
                                scaleY = zoom,
                                translationX = offset.x,
                                translationY = offset.y,
                            ),
                    )
                    // Circular mask overlay
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
                    ) {
                        drawRect(Color.Black.copy(alpha = 0.56f))
                        val radius = min(size.width, size.height) * 0.44f
                        drawCircle(
                            color = Color.Transparent,
                            radius = radius,
                            center = center,
                            blendMode = BlendMode.Clear,
                        )
                        drawCircle(
                            color = Color.White,
                            radius = radius,
                            center = center,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Slider(
                    value = zoom,
                    onValueChange = { zoom = it },
                    valueRange = 1f..3f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("crop_zoom_slider"),
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(strings.cancelButton)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val cropped = renderCroppedSquareBitmap(
                                src = sourceBitmap,
                                zoom = zoom,
                                panOffset = offset,
                                viewportPx = max(1, viewportSize.width),
                            )
                            onApplyCropped(cropped)
                        },
                        modifier = Modifier.testTag("crop_apply_button"),
                    ) {
                        Text(strings.applyCropButton)
                    }
                }
            }
        }
    }
}

private fun renderCroppedSquareBitmap(
    src: Bitmap,
    zoom: Float,
    panOffset: Offset,
    viewportPx: Int,
): Bitmap {
    val outSize = 512
    val out = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    canvas.drawColor(android.graphics.Color.BLACK)

    val vp = viewportPx.toFloat().coerceAtLeast(1f)
    val circleDiameterRatio = 0.88f
    val circlePx = vp * circleDiameterRatio

    val baseScale = max(vp / src.width.toFloat(), vp / src.height.toFloat())
    val displayedW = src.width * baseScale * zoom
    val displayedH = src.height * baseScale * zoom
    val centerX = vp / 2f + panOffset.x
    val centerY = vp / 2f + panOffset.y
    val leftInVp = centerX - displayedW / 2f
    val topInVp = centerY - displayedH / 2f

    val cropLeftInVp = (vp - circlePx) / 2f
    val cropTopInVp = (vp - circlePx) / 2f

    val srcPerVpPx = 1f / (baseScale * zoom)
    val srcLeft = ((cropLeftInVp - leftInVp) * srcPerVpPx).roundToInt().coerceIn(0, max(0, src.width - 1))
    val srcTop = ((cropTopInVp - topInVp) * srcPerVpPx).roundToInt().coerceIn(0, max(0, src.height - 1))
    val srcSide = (circlePx * srcPerVpPx).roundToInt().coerceIn(1, max(1, min(src.width - srcLeft, src.height - srcTop)))

    val srcRect = Rect(srcLeft, srcTop, (srcLeft + srcSide).coerceAtMost(src.width), (srcTop + srcSide).coerceAtMost(src.height))
    val dstRect = Rect(0, 0, outSize, outSize)
    canvas.drawBitmap(src, srcRect, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    return out
}
