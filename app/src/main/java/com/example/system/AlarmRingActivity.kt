package com.example.system

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.example.core.audio.LocalMediaPlayerManager
import com.example.core.audio.ProceduralSoundEngine
import com.example.core.i18n.ArabicStrings
import com.example.core.i18n.EnglishStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.MamoDatabase
import com.example.data.repository.MamoRepository
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryBackdrop
import com.example.ui.theme.LocalMamoColors
import com.example.ui.theme.MamoLifeTheme
import kotlinx.coroutines.launch

class AlarmRingActivity : ComponentActivity() {

    private var playerManager: LocalMediaPlayerManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val alarmId = intent.getLongExtra(AlarmTriggerReceiver.EXTRA_ALARM_ID, -1L)
        val initialLabel = intent.getStringExtra(AlarmTriggerReceiver.EXTRA_ALARM_LABEL).orEmpty()
        val repo = MamoRepository(MamoDatabase.getInstance(applicationContext))
        playerManager = LocalMediaPlayerManager(applicationContext)

        setContent {
            var isArabic by remember { mutableStateOf(true) }
            var label by remember { mutableStateOf(initialLabel.ifBlank { "MAMO LIFE" }) }
            var snoozeMinutes by remember { mutableIntStateOf(10) }

            LaunchedEffect(alarmId) {
                val settings = repo.getSettingsOnce()
                isArabic = settings.languageCode == "ar"
                val alarm = repo.getAlarmById(alarmId)
                if (alarm != null) {
                    label = alarm.label
                    snoozeMinutes = alarm.snoozeMinutes
                    if (!alarm.customAudioUri.isNullOrBlank()) {
                        val played = playerManager?.playUri(alarm.customAudioUri, alarm.volume, looping = true) == true
                        if (!played) ProceduralSoundEngine.playBuiltInTone(alarm.toneKey, alarm.volume)
                    } else {
                        ProceduralSoundEngine.playBuiltInTone(alarm.toneKey, alarm.volume)
                    }
                }
            }

            val strings = if (isArabic) ArabicStrings else EnglishStrings

            MamoLifeTheme(darkTheme = true) {
                LuxuryBackdrop {
                    val mamo = LocalMamoColors.current
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = mamo.goldAccent.copy(alpha = 0.18f),
                            modifier = Modifier.size(92.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Alarm,
                                    contentDescription = label,
                                    tint = mamo.goldBright,
                                    modifier = Modifier.size(46.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = DateTimeUtils.formatClockDigital(System.currentTimeMillis()),
                            style = MaterialTheme.typography.displayLarge,
                            color = mamo.goldBright
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.headlineMedium,
                                color = mamo.textPrimary,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(36.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    playerManager?.stop()
                                    AlarmScheduler.scheduleSnooze(applicationContext, alarmId, label, snoozeMinutes)
                                    NotificationHelper.cancelAlarmNotification(applicationContext, alarmId)
                                    finish()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                            ) {
                                Icon(Icons.Default.Snooze, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("${strings.snoozeAction} ($snoozeMinutes${strings.minutesShort})")
                            }

                            GoldPrimaryButton(
                                text = strings.dismissAction,
                                icon = Icons.Default.Close,
                                onClick = {
                                    playerManager?.stop()
                                    lifecycleScope.launch {
                                        NotificationHelper.cancelAlarmNotification(applicationContext, alarmId)
                                    }
                                    finish()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        playerManager?.stop()
        super.onDestroy()
    }
}
