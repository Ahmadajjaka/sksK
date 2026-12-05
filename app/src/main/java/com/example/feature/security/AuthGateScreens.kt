package com.example.feature.security

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.core.i18n.LocalStrings
import com.example.core.security.SecurityCryptoManager
import com.example.data.local.entity.AppSecurityEntity
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryBackdrop
import com.example.ui.components.MamoEmblemBadge
import com.example.ui.theme.*

@Composable
fun FirstLaunchOnboardingScreen(
    onComplete: (name: String, pin: String?, biometricEnabled: Boolean) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val biometricHardwareReady = remember { SecurityCryptoManager.isBiometricAvailable(context) }

    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var stepConfirm by remember { mutableStateOf(false) }
    var enableBiometric by remember { mutableStateOf(biometricHardwareReady) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LuxuryBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MamoEmblemBadge(sizeDp = 64.dp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "M A M O",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = CinzelDisplayFont,
                    letterSpacing = 6.sp
                ),
                color = mamo.goldBright
            )
            Text(
                text = "— L I F E —",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = CinzelDisplayFont,
                    letterSpacing = 4.sp
                ),
                color = mamo.goldAccent
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.welcomeFirstRun,
                style = MaterialTheme.typography.headlineMedium,
                color = mamo.goldBright,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.splashSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = mamo.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                elevated = true
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.yourNameLabel) },
                    placeholder = { Text(strings.namePlaceholder) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = strings.yourNameLabel,
                            tint = mamo.goldAccent
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_name_input")
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = if (!stepConfirm) strings.createPinPrompt else strings.confirmPinPrompt,
                    style = MaterialTheme.typography.titleMedium,
                    color = mamo.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = strings.pinDigitsHint,
                    style = MaterialTheme.typography.labelMedium,
                    color = mamo.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                val activeValue = if (!stepConfirm) pin else confirmPin
                PinDotsIndicator(
                    filledCount = activeValue.length,
                    totalDots = maxOf(5, activeValue.length)
                )

                AnimatedVisibility(visible = errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = mamo.danger,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                LuxuryPinKeypad(
                    onDigit = { d ->
                        errorMsg = null
                        if (!stepConfirm) {
                            if (pin.length < 8) pin += d
                        } else {
                            if (confirmPin.length < 8) confirmPin += d
                        }
                    },
                    onBackspace = {
                        errorMsg = null
                        if (!stepConfirm) {
                            if (pin.isNotEmpty()) pin = pin.dropLast(1)
                        } else {
                            if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                        }
                    }
                )

                if (biometricHardwareReady && pin.length >= 4) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.enableBiometricLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = mamo.textPrimary
                        )
                        Switch(
                            checked = enableBiometric,
                            onCheckedChange = { enableBiometric = it }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { onComplete(name, null, false) },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, mamo.glassBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("onboarding_skip_button")
                    ) {
                        Text(strings.skipForNow, color = mamo.textSecondary)
                    }

                    GoldPrimaryButton(
                        text = strings.continueAction,
                        onClick = {
                            if (pin.isEmpty() && !stepConfirm) {
                                onComplete(name, null, false)
                            } else if (!stepConfirm) {
                                if (!SecurityCryptoManager.isValidPinFormat(pin)) {
                                    errorMsg = strings.pinLengthError
                                } else {
                                    stepConfirm = true
                                }
                            } else {
                                if (confirmPin != pin) {
                                    errorMsg = strings.pinMismatchError
                                    confirmPin = ""
                                } else {
                                    onComplete(name, pin, enableBiometric)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("onboarding_continue_button")
                    )
                }
            }
        }
    }
}

@Composable
fun LockScreen(
    userName: String,
    security: AppSecurityEntity,
    onVerifyPin: (String) -> Boolean,
    onBiometricSuccess: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    var enteredPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val biometricAvailable = remember(security.biometricEnabled) {
        security.biometricEnabled && SecurityCryptoManager.isBiometricAvailable(context)
    }

    val triggerBiometric = {
        val activity = context as? FragmentActivity
        if (activity != null) {
            SecurityCryptoManager.launchBiometricPrompt(
                activity = activity,
                title = strings.biometricPromptTitle,
                subtitle = strings.biometricPromptSubtitle,
                negativeButtonText = strings.usePinFallback,
                onSuccess = onBiometricSuccess,
                onError = { msg -> errorMsg = msg }
            )
        }
    }

    LaunchedEffect(biometricAvailable) {
        if (biometricAvailable) {
            triggerBiometric()
        }
    }

    LuxuryBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            MamoEmblemBadge(sizeDp = 64.dp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "M A M O",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = CinzelDisplayFont,
                    letterSpacing = 6.sp
                ),
                color = mamo.goldBright
            )
            Text(
                text = "— L I F E —",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = CinzelDisplayFont,
                    letterSpacing = 4.sp
                ),
                color = mamo.goldAccent
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.welcomeBack,
                style = MaterialTheme.typography.headlineMedium,
                color = mamo.goldBright
            )
            Text(
                text = strings.splashSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = mamo.textSecondary
            )

            Spacer(modifier = Modifier.height(22.dp))

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                elevated = true
            ) {
                if (userName.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = mamo.backgroundTop.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, mamo.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = userName,
                                style = MaterialTheme.typography.titleMedium,
                                color = mamo.textPrimary
                            )
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = strings.yourNameLabel,
                                tint = mamo.goldAccent
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                }

                Text(
                    text = strings.enterPinPrompt,
                    style = MaterialTheme.typography.titleMedium,
                    color = mamo.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                val targetLen = security.pinLength.coerceIn(4, 8)
                PinDotsIndicator(
                    filledCount = enteredPin.length,
                    totalDots = targetLen
                )

                AnimatedVisibility(visible = errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = mamo.danger,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                LuxuryPinKeypad(
                    onDigit = { digit ->
                        errorMsg = null
                        if (enteredPin.length < targetLen) {
                            val next = enteredPin + digit
                            enteredPin = next
                            if (next.length == targetLen) {
                                val ok = onVerifyPin(next)
                                if (!ok) {
                                    errorMsg = strings.wrongPinError
                                    enteredPin = ""
                                }
                            }
                        }
                    },
                    onBackspace = {
                        errorMsg = null
                        if (enteredPin.isNotEmpty()) {
                            enteredPin = enteredPin.dropLast(1)
                        }
                    }
                )

                if (biometricAvailable) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            mamo.goldAccent.copy(alpha = 0.25f),
                                            mamo.backgroundTop.copy(alpha = 0.8f)
                                        )
                                    )
                                )
                                .border(2.dp, mamo.goldBright, CircleShape)
                                .clickable(onClick = triggerBiometric)
                                .testTag("biometric_unlock_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = strings.unlockWithBiometric,
                                tint = mamo.goldBright,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.unlockWithBiometric,
                            style = MaterialTheme.typography.labelLarge,
                            color = mamo.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PinDotsIndicator(
    filledCount: Int,
    totalDots: Int
) {
    val mamo = LocalMamoColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(totalDots) { idx ->
            val filled = idx < filledCount
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (filled) mamo.goldBright else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = if (filled) mamo.goldBright else mamo.textSecondary.copy(alpha = 0.7f),
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
fun LuxuryPinKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9")
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { digit ->
                    KeypadCircleButton(label = digit, onClick = { onDigit(digit) })
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.size(64.dp))
            KeypadCircleButton(label = "0", onClick = { onDigit("0") })
            val mamo = LocalMamoColors.current
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBackspace)
                    .testTag("pin_backspace_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Backspace",
                    tint = mamo.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun KeypadCircleButton(
    label: String,
    onClick: () -> Unit
) {
    val mamo = LocalMamoColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(),
        label = "keypadScale"
    )

    Box(
        modifier = Modifier
            .size(64.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        mamo.glassSurfaceElevated,
                        mamo.backgroundTop.copy(alpha = 0.85f)
                    )
                )
            )
            .border(1.dp, mamo.glassBorder, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag("pin_key_$label"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = mamo.textPrimary
        )
    }
}
