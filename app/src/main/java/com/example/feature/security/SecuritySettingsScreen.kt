package com.example.feature.security

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.core.security.SecurityCryptoManager
import com.example.ui.MamoUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.LocalMamoColors

@Composable
fun SecuritySettingsScreen(
    state: MamoUiState.Ready,
    onSetPin: (String, Boolean) -> Unit,
    onDisablePin: (String, (Boolean) -> Unit) -> Unit,
    onUpdateOptions: (biometricEnabled: Boolean?, autoLockSeconds: Int?, hideSensitiveContent: Boolean?) -> Unit,
    onBanner: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val bioAvailable = remember { SecurityCryptoManager.isBiometricAvailable(context) }

    var showSetPinDialog by remember { mutableStateOf(false) }
    var showDisablePinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.securityTitle, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
        }

        item {
            GlassCard(cornerRadius = 20.dp, elevated = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = mamo.goldBright)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.security.pinEnabled) strings.changePinBtn else strings.enablePinBtn,
                            style = MaterialTheme.typography.titleMedium,
                            color = mamo.textPrimary
                        )
                        Text(strings.pinDigitsHint, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GoldPrimaryButton(
                        text = if (state.security.pinEnabled) strings.changePinBtn else strings.enablePinBtn,
                        icon = Icons.Default.Lock,
                        onClick = {
                            pinInput = ""
                            pinConfirm = ""
                            errorMsg = null
                            showSetPinDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (state.security.pinEnabled) {
                        OutlinedButton(
                            onClick = {
                                pinInput = ""
                                errorMsg = null
                                showDisablePinDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.disablePinBtn, color = mamo.danger)
                        }
                    }
                }
            }
        }

        if (bioAvailable && state.security.pinEnabled) {
            item {
                GlassCard(cornerRadius = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null, tint = mamo.goldBright)
                            Text(strings.enableBiometricLabel, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                        }
                        Switch(
                            checked = state.security.biometricEnabled,
                            onCheckedChange = { onUpdateOptions(it, null, null) }
                        )
                    }
                }
            }
        }

        item {
            GlassCard(cornerRadius = 18.dp) {
                Text(strings.autoLockLabel, style = MaterialTheme.typography.titleMedium, color = mamo.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30 to "30s", 120 to "2m", 300 to "5m", 0 to "Off").forEach { (sec, label) ->
                        FilterChip(
                            selected = state.security.autoLockSeconds == sec,
                            onClick = { onUpdateOptions(null, sec, null) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        item {
            GlassCard(cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.hideSensitiveRecents,
                        style = MaterialTheme.typography.bodyLarge,
                        color = mamo.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = state.security.hideSensitiveContent,
                        onCheckedChange = { onUpdateOptions(null, null, it) }
                    )
                }
            }
        }
    }

    if (showSetPinDialog) {
        AlertDialog(
            onDismissRequest = { showSetPinDialog = false },
            title = { Text(strings.createPinPrompt, color = mamo.goldBright) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text(strings.createPinPrompt) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pinConfirm,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pinConfirm = it },
                        label = { Text(strings.confirmPinPrompt) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorMsg != null) {
                        Text(errorMsg!!, color = mamo.danger, style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            confirmButton = {
                GoldPrimaryButton(
                    text = strings.save,
                    onClick = {
                        when {
                            !SecurityCryptoManager.isValidPinFormat(pinInput) -> errorMsg = strings.pinLengthError
                            pinInput != pinConfirm -> errorMsg = strings.pinMismatchError
                            else -> {
                                onSetPin(pinInput, state.security.biometricEnabled && bioAvailable)
                                showSetPinDialog = false
                            }
                        }
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showSetPinDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showDisablePinDialog) {
        AlertDialog(
            onDismissRequest = { showDisablePinDialog = false },
            title = { Text(strings.disablePinBtn, color = mamo.danger) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pinInput = it },
                        label = { Text(strings.enterPinPrompt) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorMsg != null) {
                        Text(errorMsg!!, color = mamo.danger, style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDisablePin(pinInput) { ok ->
                            if (ok) {
                                showDisablePinDialog = false
                            } else {
                                errorMsg = strings.wrongPinError
                            }
                        }
                    }
                ) { Text(strings.disablePinBtn) }
            },
            dismissButton = { TextButton(onClick = { showDisablePinDialog = false }) { Text(strings.cancel) } }
        )
    }
}
