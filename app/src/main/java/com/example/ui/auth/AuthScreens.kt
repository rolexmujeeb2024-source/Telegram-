package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CountryOption
import com.example.i18n.AFgramStrings
import com.example.i18n.AppLanguage
import com.example.services.telegram.SentCodeDelivery
import com.example.ui.components.CountryPickerBottomSheet
import com.example.ui.components.OtpCodeField
import com.example.ui.components.TelegramQrCodeCard
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainerDark
import com.example.ui.theme.WarningContainerLight

@Composable
fun AuthFlowRoot(
    state: AFgramUiState,
    strings: AFgramStrings,
    onLanguageSelected: (AppLanguage) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onCountrySelected: (CountryOption) -> Unit,
    onPhoneInputChanged: (String) -> Unit,
    onSubmitPhone: () -> Unit,
    onOtpChanged: (String) -> Unit,
    onSubmitOtp: () -> Unit,
    onResendOtp: () -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSubmitTwoFa: () -> Unit,
    onOpenQrLogin: () -> Unit,
    onRefreshQr: () -> Unit,
    onBackToPhone: () -> Unit,
    onBackFromTwoFa: () -> Unit,
) {
    val isDark = when (state.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val glowColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.13f)
    val bgColor = MaterialTheme.colorScheme.background
    val isRtl = state.language.isRtl

    var showCountrySheet by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.08f),
                        radius = size.maxDimension * 0.65f,
                    ),
                    radius = size.maxDimension * 0.65f,
                    center = Offset(size.width * 0.5f, size.height * 0.08f),
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: Back button (when needed) + Language Switcher + Theme Toggle
            AuthTopBar(
                authStep = state.authStep,
                language = state.language,
                isDark = isDark,
                strings = strings,
                onBack = {
                    when (state.authStep) {
                        AuthStep.CODE, AuthStep.QR -> onBackToPhone()
                        AuthStep.TWO_FA -> onBackFromTwoFa()
                        else -> Unit
                    }
                },
                onLanguageSelected = onLanguageSelected,
                onToggleTheme = { onToggleTheme(isDark) },
            )

            // Main scrollable animated content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                // Step indicator for Phone -> Code -> 2FA
                AnimatedVisibility(
                    visible = state.authStep != AuthStep.QR,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    AuthStepProgress(
                        currentStep = state.authStep,
                        strings = strings,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Smooth horizontal + fade transitions between auth steps
                AnimatedContent(
                    targetState = state.authStep,
                    transitionSpec = {
                        val goingForward = targetState.ordinal >= initialState.ordinal
                        val dir = if (isRtl) -1 else 1
                        val enterOffset = if (goingForward) 1 * dir else -1 * dir
                        val exitOffset = if (goingForward) -1 * dir else 1 * dir
                        (slideInHorizontally(animationSpec = tween(260)) { it / 3 * enterOffset } +
                            fadeIn(animationSpec = tween(220))) togetherWith
                            (slideOutHorizontally(animationSpec = tween(220)) { it / 3 * exitOffset } +
                                fadeOut(animationSpec = tween(180)))
                    },
                    label = "authStepTransition",
                    modifier = Modifier.fillMaxWidth(),
                ) { step ->
                    when (step) {
                        AuthStep.PHONE -> PhoneAuthScreen(
                            state = state,
                            strings = strings,
                            isDark = isDark,
                            onOpenCountryPicker = { showCountrySheet = true },
                            onPhoneInputChanged = onPhoneInputChanged,
                            onSubmitPhone = onSubmitPhone,
                            onOpenQrLogin = onOpenQrLogin,
                        )

                        AuthStep.CODE -> {
                            BackHandler { onBackToPhone() }
                            CodeAuthScreen(
                                state = state,
                                strings = strings,
                                onOtpChanged = onOtpChanged,
                                onSubmitOtp = onSubmitOtp,
                                onResendOtp = onResendOtp,
                                onEditPhone = onBackToPhone,
                            )
                        }

                        AuthStep.TWO_FA -> {
                            BackHandler { onBackFromTwoFa() }
                            TwoFaAuthScreen(
                                state = state,
                                strings = strings,
                                onPasswordChanged = onPasswordChanged,
                                onSubmitTwoFa = onSubmitTwoFa,
                            )
                        }

                        AuthStep.QR -> {
                            BackHandler { onBackToPhone() }
                            QrAuthScreen(
                                state = state,
                                strings = strings,
                                isDark = isDark,
                                onRefreshQr = onRefreshQr,
                                onBackToPhone = onBackToPhone,
                            )
                        }

                        AuthStep.AUTHENTICATED -> Unit
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Unofficial client footer notice
            UnofficialNoticeFooter(text = strings.unofficialNotice)
            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    if (showCountrySheet) {
        CountryPickerBottomSheet(
            selectedCountry = state.selectedCountry,
            language = state.language,
            strings = strings,
            onSelect = onCountrySelected,
            onDismiss = { showCountrySheet = false },
        )
    }
}

@Composable
private fun AuthTopBar(
    authStep: AuthStep,
    language: AppLanguage,
    isDark: Boolean,
    strings: AFgramStrings,
    onBack: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (authStep != AuthStep.PHONE) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("auth_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.backButton,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Spacer(modifier = Modifier.width(8.dp))
        }

        LanguageSwitcherPill(
            selected = language,
            onSelect = onLanguageSelected,
        )

        IconButton(
            onClick = onToggleTheme,
            modifier = Modifier
                .size(48.dp)
                .testTag("theme_toggle_button"),
        ) {
            Icon(
                imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                contentDescription = if (isDark) strings.lightTheme else strings.darkTheme,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun LanguageSwitcherPill(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppLanguage.entries.forEach { lang ->
                val isSelected = lang == selected
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onSelect(lang) }
                        .testTag("lang_switch_${lang.code}"),
                ) {
                    Text(
                        text = lang.shortLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthStepProgress(
    currentStep: AuthStep,
    strings: AFgramStrings,
) {
    val activeIndex = when (currentStep) {
        AuthStep.PHONE -> 0
        AuthStep.CODE -> 1
        AuthStep.TWO_FA -> 2
        else -> 0
    }
    val labels = listOf(strings.stepPhone, strings.stepCode, strings.stepTwoFa)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { idx, label ->
            val isCompleted = idx < activeIndex
            val isCurrent = idx == activeIndex
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isCurrent || isCompleted -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${idx + 1}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isCurrent || isCompleted) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (idx < labels.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .width(24.dp),
                    thickness = 1.5.dp,
                    color = if (idx < activeIndex) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun PhoneAuthScreen(
    state: AFgramUiState,
    strings: AFgramStrings,
    isDark: Boolean,
    onOpenCountryPicker: () -> Unit,
    onPhoneInputChanged: (String) -> Unit,
    onSubmitPhone: () -> Unit,
    onOpenQrLogin: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // AFgram Brand Emblem
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 8.dp,
            border = BorderStroke(3.dp, MaterialTheme.colorScheme.surface),
            modifier = Modifier.size(82.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.afgram_launcher_fg_1797387404028),
                contentDescription = strings.appName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = strings.signInTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = strings.signInSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        // Setup notice when Secrets panel keys aren't configured yet
        if (!state.isApiConfigured) {
            Spacer(modifier = Modifier.height(16.dp))
            ApiCredentialsBanner(strings = strings, isDark = isDark)
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Main Auth Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                // Country Picker Row
                Text(
                    text = strings.countryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !state.isLoading) { onOpenCountryPicker() }
                        .testTag("country_picker_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = state.selectedCountry.flag,
                                fontSize = 22.sp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = state.selectedCountry.localizedName(state.language),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = state.selectedCountry.dialCode,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = strings.countryLabel,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Phone Number Field (LTR for digits)
                Text(
                    text = strings.phoneNumberLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = state.phoneInput,
                        onValueChange = onPhoneInputChanged,
                        enabled = !state.isLoading,
                        isError = state.error is AuthUiError.PhoneInvalid,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("phone_number_input"),
                        placeholder = {
                            Text(
                                text = state.selectedCountry.sampleHint,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            )
                        },
                        leadingIcon = {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.padding(start = 8.dp),
                            ) {
                                Text(
                                    text = state.selectedCountry.dialCode,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        },
                        trailingIcon = {
                            if (state.phoneInput.isNotEmpty() && !state.isLoading) {
                                IconButton(onClick = { onPhoneInputChanged("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear phone number",
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(onNext = { onSubmitPhone() }),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    )
                }

                // Error & Flood Wait Banner
                AuthErrorBanner(
                    error = state.error,
                    floodWaitSeconds = state.floodWaitSeconds,
                    strings = strings,
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Primary Next Button
                val canSubmit = !state.isLoading && state.floodWaitSeconds == 0 && state.phoneInput.any { it.isDigit() }
                Button(
                    onClick = onSubmitPhone,
                    enabled = canSubmit,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(vertical = 15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("phone_next_button"),
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (state.isMigratingDc) strings.migratingDc else strings.connectingToTelegram,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    } else {
                        Text(
                            text = strings.nextButton,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // QR Code Login Secondary Action
        OutlinedButton(
            onClick = onOpenQrLogin,
            enabled = !state.isLoading,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("qr_login_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.QrCode2,
                contentDescription = strings.logInWithQrButton,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = strings.logInWithQrButton,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun CodeAuthScreen(
    state: AFgramUiState,
    strings: AFgramStrings,
    onOtpChanged: (String) -> Unit,
    onSubmitOtp: () -> Unit,
    onResendOtp: () -> Unit,
    onEditPhone: () -> Unit,
) {
    val delivery = state.sentCodeInfo?.delivery ?: SentCodeDelivery.APP
    val codeLength = state.sentCodeInfo?.codeLength ?: 5
    val deliveryIcon = when (delivery) {
        SentCodeDelivery.APP -> Icons.Outlined.MarkEmailRead
        SentCodeDelivery.SMS -> Icons.Outlined.Sms
        SentCodeDelivery.CALL -> Icons.Rounded.Call
        SentCodeDelivery.OTHER -> Icons.Outlined.PhoneAndroid
    }
    val deliveryText = when (delivery) {
        SentCodeDelivery.APP -> strings.codeSentViaApp
        SentCodeDelivery.SMS -> strings.codeSentViaSms
        SentCodeDelivery.CALL -> strings.codeSentViaCall
        SentCodeDelivery.OTHER -> strings.codeSentGeneric
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = deliveryIcon,
                    contentDescription = strings.verifyCodeTitle,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = strings.verifyCodeTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Phone number chip with Edit button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = state.fullPhoneNumber,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            TextButton(
                onClick = onEditPhone,
                modifier = Modifier.testTag("edit_phone_button"),
            ) {
                Text(
                    text = strings.editPhoneNumber,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Text(
            text = deliveryText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Spacer(modifier = Modifier.height(22.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OtpCodeField(
                    code = state.otpCode,
                    length = codeLength,
                    isError = state.error is AuthUiError.CodeInvalid || state.error is AuthUiError.CodeExpired,
                    enabled = !state.isLoading && state.floodWaitSeconds == 0,
                    onCodeChange = onOtpChanged,
                    onDone = onSubmitOtp,
                )

                AuthErrorBanner(
                    error = state.error,
                    floodWaitSeconds = state.floodWaitSeconds,
                    strings = strings,
                )

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onSubmitOtp,
                    enabled = !state.isLoading && state.floodWaitSeconds == 0 && state.otpCode.length >= codeLength,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("verify_otp_button"),
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(
                            text = strings.verifyButton,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Resend timer / Resend button
                if (state.resendCountdownSeconds > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.resendCodeIn.format(state.resendCountdownSeconds),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    TextButton(
                        onClick = onResendOtp,
                        enabled = !state.isLoading && state.floodWaitSeconds == 0,
                        modifier = Modifier.testTag("resend_code_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.resendCodeButton,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TwoFaAuthScreen(
    state: AFgramUiState,
    strings: AFgramStrings,
    onPasswordChanged: (String) -> Unit,
    onSubmitTwoFa: () -> Unit,
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val hint = state.twoFaInfo?.hint

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = strings.twoFaTitle,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = strings.twoFaTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = strings.twoFaSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        if (!hint.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${strings.passwordHintPrefix}$hint",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                OutlinedTextField(
                    value = state.passwordInput,
                    onValueChange = onPasswordChanged,
                    enabled = !state.isLoading && state.floodWaitSeconds == 0,
                    isError = state.error is AuthUiError.PasswordInvalid,
                    singleLine = true,
                    label = { Text(strings.passwordLabel) },
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            modifier = Modifier.testTag("toggle_password_visibility"),
                        ) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = "Toggle password visibility",
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSubmitTwoFa() }),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("two_fa_password_input"),
                )

                AuthErrorBanner(
                    error = state.error,
                    floodWaitSeconds = state.floodWaitSeconds,
                    strings = strings,
                )

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onSubmitTwoFa,
                    enabled = !state.isLoading && state.floodWaitSeconds == 0 && state.passwordInput.isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("two_fa_submit_button"),
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(
                            text = strings.signInButton,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QrAuthScreen(
    state: AFgramUiState,
    strings: AFgramStrings,
    isDark: Boolean,
    onRefreshQr: () -> Unit,
    onBackToPhone: () -> Unit,
) {
    val pulseTransition = rememberInfiniteTransition(label = "qrPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "qrPulseAlpha",
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = strings.qrTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = strings.qrSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        if (!state.isApiConfigured) {
            Spacer(modifier = Modifier.height(14.dp))
            ApiCredentialsBanner(strings = strings, isDark = isDark)
        }

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(232.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center,
                ) {
                    val qrUrl = state.qrLoginUrl
                    when {
                        qrUrl != null -> {
                            TelegramQrCodeCard(content = qrUrl, size = 228.dp)
                        }

                        state.isQrLoading -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = strings.qrRefreshing,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }

                        else -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCode2,
                                    contentDescription = strings.qrTitle,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.size(64.dp),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                TextButton(
                                    onClick = onRefreshQr,
                                    modifier = Modifier.testTag("qr_retry_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.qrRefreshButton)
                                }
                            }
                        }
                    }
                }

                if (state.qrLoginUrl != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = pulseAlpha)),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.qrExpiresInSeconds > 0) {
                                "${strings.qrWaitingApproval} (${strings.qrExpiresIn.format(state.qrExpiresInSeconds)})"
                            } else {
                                strings.qrWaitingApproval
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                AuthErrorBanner(
                    error = state.error,
                    floodWaitSeconds = state.floodWaitSeconds,
                    strings = strings,
                )

                Spacer(modifier = Modifier.height(18.dp))

                // 3 clear scan steps
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QrInstructionRow(number = "1", text = strings.qrStep1)
                    QrInstructionRow(number = "2", text = strings.qrStep2)
                    QrInstructionRow(number = "3", text = strings.qrStep3)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onBackToPhone,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("back_to_phone_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.PhoneAndroid,
                contentDescription = strings.logInWithPhoneButton,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = strings.logInWithPhoneButton,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun QrInstructionRow(number: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ApiCredentialsBanner(
    strings: AFgramStrings,
    isDark: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) WarningContainerDark else WarningContainerLight,
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("missing_api_credentials_banner"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = strings.errMissingApiTitle,
                tint = WarningAmber,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = strings.errMissingApiTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = strings.errMissingApiBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AuthErrorBanner(
    error: AuthUiError?,
    floodWaitSeconds: Int,
    strings: AFgramStrings,
) {
    AnimatedVisibility(
        visible = error != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        val message = when (error) {
            AuthUiError.PhoneInvalid -> strings.errPhoneInvalid
            AuthUiError.CodeInvalid -> strings.errCodeInvalid
            AuthUiError.CodeExpired -> strings.errCodeExpired
            AuthUiError.PasswordInvalid -> strings.errPasswordInvalid
            is AuthUiError.FloodWait -> {
                val secs = if (floodWaitSeconds > 0) floodWaitSeconds else error.remainingSeconds
                strings.errFloodWait.format(formatDuration(secs))
            }
            AuthUiError.SignUpRequired -> strings.errSignUpRequired
            AuthUiError.MissingApiCredentials -> strings.errMissingApiBody
            AuthUiError.Network -> strings.errNetwork
            is AuthUiError.Generic -> "${strings.errGenericPrefix}${error.raw}"
            null -> ""
        }

        if (message.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_error_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (error is AuthUiError.FloodWait) {
                            Icons.Rounded.Schedule
                        } else {
                            Icons.Rounded.ErrorOutline
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
    }
}

@Composable
fun UnofficialNoticeFooter(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("unofficial_notice_text"),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )
    }
}

private fun formatDuration(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) {
        String.format("%d:%02d", minutes, seconds)
    } else {
        "${seconds}s"
    }
}
