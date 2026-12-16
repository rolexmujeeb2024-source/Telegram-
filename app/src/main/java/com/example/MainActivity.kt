package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.i18n.Translations
import com.example.services.telegram.NotificationHelper
import com.example.ui.auth.AuthFlowRoot
import com.example.ui.auth.AuthStep
import com.example.ui.auth.AuthViewModel
import com.example.ui.messenger.MessengerRoot
import com.example.ui.messenger.MessengerViewModel
import com.example.ui.theme.AFgramTheme

data class NotificationLaunchTarget(
    val peerKindName: String,
    val peerId: Long,
    val accessHash: Long,
)

class MainActivity : ComponentActivity() {
    private var notificationLaunchTarget by mutableStateOf<NotificationLaunchTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        notificationLaunchTarget = extractNotificationTarget(intent)
        setContent {
            AFgramApp(
                notificationLaunchTarget = notificationLaunchTarget,
                onConsumeNotificationLaunchTarget = { notificationLaunchTarget = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationLaunchTarget = extractNotificationTarget(intent)
    }

    private fun extractNotificationTarget(intent: Intent?): NotificationLaunchTarget? {
        val kind = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_PEER_KIND) ?: return null
        val id = intent.getLongExtra(NotificationHelper.EXTRA_OPEN_PEER_ID, 0L)
        val hash = intent.getLongExtra(NotificationHelper.EXTRA_OPEN_PEER_HASH, 0L)
        if (id == 0L) return null
        return NotificationLaunchTarget(kind, id, hash)
    }
}

@Composable
fun AFgramApp(
    viewModel: AuthViewModel = viewModel(),
    messengerViewModel: MessengerViewModel = viewModel(),
    notificationLaunchTarget: NotificationLaunchTarget? = null,
    onConsumeNotificationLaunchTarget: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = Translations.get(state.language)
    val layoutDirection = if (state.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> messengerViewModel.setAppForegroundState(true)
                Lifecycle.Event.ON_PAUSE -> messengerViewModel.setAppForegroundState(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.authStep, state.authenticatedUser?.id) {
        if (state.authStep == AuthStep.AUTHENTICATED) {
            messengerViewModel.attachSession(
                client = viewModel.telegramClientInstance,
                user = state.authenticatedUser,
            )
        } else {
            messengerViewModel.detachSession()
        }
    }

    LaunchedEffect(state.authStep, notificationLaunchTarget) {
        val target = notificationLaunchTarget ?: return@LaunchedEffect
        if (state.authStep == AuthStep.AUTHENTICATED) {
            messengerViewModel.openChatFromNotification(
                peerKindName = target.peerKindName,
                peerId = target.peerId,
                accessHash = target.accessHash,
            )
            onConsumeNotificationLaunchTarget()
        }
    }

    LaunchedEffect(state.settings) {
        messengerViewModel.syncAppSettings(state.settings)
    }

    AFgramTheme(
        themeMode = state.settings.themeMode,
        accentPreset = state.settings.accentPreset,
        isRtl = state.language.isRtl,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            val rootStage = when {
                state.isRestoringSession -> 0
                state.authStep == AuthStep.AUTHENTICATED -> 2
                else -> 1
            }

            Crossfade(
                targetState = rootStage,
                animationSpec = tween(if (state.settings.animationsEnabled) 260 else 0),
                label = "afgramRootStage",
            ) { stage ->
                when (stage) {
                    0 -> SessionRestoreSplash(message = strings.restoringSession)
                    2 -> MessengerRoot(
                        messengerViewModel = messengerViewModel,
                        strings = strings,
                        language = state.language,
                        themeMode = state.settings.themeMode,
                        appSettings = state.settings,
                        connectedDcId = state.connectedDcId,
                        isLoggingOut = state.isLoggingOut,
                        onLanguageSelected = viewModel::setLanguage,
                        onToggleTheme = viewModel::toggleTheme,
                        onUpdateSettings = viewModel::updateSettings,
                        onUserProfileUpdated = viewModel::applyUserProfileUpdate,
                        onLogOut = viewModel::logOut,
                    )
                    else -> AuthFlowRoot(
                        state = state,
                        strings = strings,
                        onLanguageSelected = viewModel::setLanguage,
                        onToggleTheme = viewModel::toggleTheme,
                        onCountrySelected = viewModel::selectCountry,
                        onPhoneInputChanged = viewModel::onPhoneInputChanged,
                        onSubmitPhone = viewModel::submitPhoneNumber,
                        onOtpChanged = viewModel::onOtpChanged,
                        onSubmitOtp = viewModel::submitOtpCode,
                        onResendOtp = viewModel::resendOtpCode,
                        onPasswordChanged = viewModel::onPasswordInputChanged,
                        onSubmitTwoFa = viewModel::submitTwoFaPassword,
                        onOpenQrLogin = viewModel::openQrLogin,
                        onRefreshQr = viewModel::refreshQrCode,
                        onBackToPhone = viewModel::navigateBackToPhone,
                        onBackFromTwoFa = viewModel::navigateBackFromTwoFa,
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionRestoreSplash(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
