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
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import com.example.ui.components.BotanicalLeafDivider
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
    val biometricHardwareReady = remember { SecurityCryptoManager.isBiometricAvailable(context) }

    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var stepConfirm by remember { mutableStateOf(false) }
    var enableBiometric by remember { mutableStateOf(biometricHardwareReady) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    CompositionLocalProvider(LocalMamoColors provides DeepEmeraldSplashColors) {
        val mamo = LocalMamoColors.current
        LuxuryBackdrop(forceDeepEmeraldSplash = true) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MamoEmblemBadge(sizeDp = 64.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.brandHeader,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color(0xFFEFFFF9)
                )
                Spacer(modifier = Modifier.height(6.dp))
                BotanicalLeafDivider(lineColor = Color(0xFFB3F7DE))
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = strings.welcomeFirstRun,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFFF3FFF9),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.splashSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = mamo.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp)) {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 28.dp),
                        cornerRadius = 28.dp,
                        elevated = true,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 42.dp, bottom = 22.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(strings.yourNameLabel) },
                            placeholder = { Text(strings.namePlaceholder) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.PersonOutline,
                                    contentDescription = strings.yourNameLabel,
                                    tint = mamo.goldBright
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = EmeraldMintBright,
                                unfocusedBorderColor = EmeraldMintBright.copy(alpha = 0.4f),
                                focusedLabelColor = EmeraldMintBright,
                                unfocusedLabelColor = Color(0xFFB3D5CA)
                            ),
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
                            totalDots = maxOf(6, activeValue.length)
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
                                shape = RoundedCornerShape(26.dp),
                                border = BorderStroke(1.dp, EmeraldMintBright.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("onboarding_skip_button")
                            ) {
                                Text(strings.skipForNow, color = mamo.textPrimary)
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

                    // Circular floating emerald person avatar overlapping top of card (Mockup 9)
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .align(Alignment.TopCenter)
                            .shadow(12.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFF1F745F), Color(0xFF0A3B30))
                                )
                            )
                            .border(1.5.dp, EmeraldMintBright.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = strings.yourNameLabel,
                            tint = Color(0xFFD2FFF0),
                            modifier = Modifier.size(30.dp)
                        )
                    }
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

    CompositionLocalProvider(LocalMamoColors provides DeepEmeraldSplashColors) {
        val mamo = LocalMamoColors.current
        LuxuryBackdrop(forceDeepEmeraldSplash = true) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                MamoEmblemBadge(sizeDp = 64.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.brandHeader,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color(0xFFEFFFF9)
                )
                Spacer(modifier = Modifier.height(6.dp))
                BotanicalLeafDivider(lineColor = Color(0xFFB3F7DE))
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = strings.welcomeBack,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color(0xFFF3FFF9),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.splashSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = mamo.textSecondary
                )

                Spacer(modifier = Modifier.height(18.dp))

                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp)) {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 28.dp),
                        cornerRadius = 28.dp,
                        elevated = true,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 42.dp, bottom = 22.dp)
                    ) {
                        // Name pill matching Mockup 9
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF0A392E).copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, EmeraldMintBright.copy(alpha = 0.42f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PersonOutline,
                                    contentDescription = strings.yourNameLabel,
                                    tint = Color(0xFFD2FFF0)
                                )
                                Text(
                                    text = userName.ifBlank { strings.yourNameLabel },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFEFFFF9)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = strings.enterPinPrompt,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFEFFFF9),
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
                            Spacer(modifier = Modifier.height(18.dp))
                            HorizontalDivider(color = EmeraldMintBright.copy(alpha = 0.18f))
                            Spacer(modifier = Modifier.height(16.dp))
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
                                                    EmeraldMintBright.copy(alpha = 0.28f),
                                                    Color(0xFF062822).copy(alpha = 0.85f)
                                                )
                                            )
                                        )
                                        .border(2.dp, Color(0xFFC8FFF0), CircleShape)
                                        .clickable(onClick = triggerBiometric)
                                        .testTag("biometric_unlock_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = strings.unlockWithBiometric,
                                        tint = Color(0xFFE7FFF7),
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = strings.unlockWithBiometric,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFEFFFF9)
                                )
                            }
                        }
                    }

                    // Circular floating person avatar overlapping top of Lock Card (Mockup 9)
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .align(Alignment.TopCenter)
                            .shadow(12.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFF1F745F), Color(0xFF0A3B30))
                                )
                            )
                            .border(1.5.dp, EmeraldMintBright.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = strings.yourNameLabel,
                            tint = Color(0xFFD2FFF0),
                            modifier = Modifier.size(30.dp)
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
                        Color(0xFF1A5B4C).copy(alpha = 0.78f),
                        Color(0xFF072A22).copy(alpha = 0.90f)
                    )
                )
            )
            .border(1.dp, EmeraldMintBright.copy(alpha = 0.36f), CircleShape)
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
