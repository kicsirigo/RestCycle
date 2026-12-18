package com.restcycle.app.ui.screen

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import com.restcycle.app.RestCycleApplication
import com.restcycle.app.R
import com.restcycle.app.domain.calculator.SleepCycleCalculator
import com.restcycle.app.domain.model.SleepFactorTag
import com.restcycle.app.domain.model.SleepMode
import com.restcycle.app.domain.model.SleepOption
import com.restcycle.app.domain.model.SleepQualityMood
import com.restcycle.app.domain.model.SleepSessionRecord
import com.restcycle.app.domain.model.SleepUiState
import com.restcycle.app.platform.audio.AmbientSoundMode
import com.restcycle.app.platform.audio.AmbientSoundPackManager
import com.restcycle.app.platform.audio.AmbientSoundService
import com.restcycle.app.platform.audio.AmbientSoundStateHolder
import com.restcycle.app.platform.audio.SoundMixPreset
import com.restcycle.app.platform.reminder.BedtimeReminderScheduler
import com.restcycle.app.platform.update.GitHubUpdateChecker
import com.restcycle.app.platform.update.InstallLaunchResult
import com.restcycle.app.platform.update.UpdateUiState
import com.restcycle.app.platform.widget.RestCycleWidgetProvider
import com.restcycle.app.ui.RestCycleTestTags
import com.restcycle.app.ui.components.AmbientSoundDialog
import com.restcycle.app.ui.components.BreathingExerciseDialog
import com.restcycle.app.ui.components.CelestialHeader
import com.restcycle.app.ui.components.CelestialLandscapeScene
import com.restcycle.app.ui.components.HapticTimeWheel
import com.restcycle.app.ui.components.LatencySlider
import com.restcycle.app.ui.components.ModeSegmentedBar
import com.restcycle.app.ui.components.OnboardingOverlay
import com.restcycle.app.ui.components.PowerNapInertiaTooltip
import com.restcycle.app.ui.components.PowerNapPresetCard
import com.restcycle.app.ui.components.RestCycleIcons
import com.restcycle.app.ui.components.SettingsDialog
import com.restcycle.app.ui.components.SleepOptionCard
import com.restcycle.app.ui.components.SleepTrackerDialog
import com.restcycle.app.ui.components.rememberPressScale
import com.restcycle.app.ui.theme.AppLanguage
import com.restcycle.app.ui.theme.AppThemeStyle
import com.restcycle.app.ui.theme.AtmosphereTheme
import com.restcycle.app.ui.theme.TabularTextStyles
import com.restcycle.app.ui.theme.TimeFormatPreference
import com.restcycle.app.ui.util.formatClockTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalTime
import java.util.Locale

@Composable
fun RestCycleScreen(
    uiState: SleepUiState,
    currentClockTime: LocalTime,
    onSelectMode: (SleepMode) -> Unit,
    onSelectTime: (LocalTime) -> Unit,
    onUpdateSleepLatency: (Int) -> Unit,
    onUpdateNapLatency: (Int) -> Unit,
    onHighlightOption: (String) -> Unit,
    onLaunchAlarm: (time: LocalTime, message: String) -> Boolean,
    onLaunchTimer: (durationSeconds: Int, message: String) -> Boolean,
    modifier: Modifier = Modifier,
    themeStyle: AppThemeStyle = AppThemeStyle.TOKYO_NIGHT,
    timeFormatPreference: TimeFormatPreference = TimeFormatPreference.SYSTEM,
    onSelectThemeStyle: (AppThemeStyle) -> Unit = {},
    onSelectTimeFormatPreference: (TimeFormatPreference) -> Unit = {},
    appLanguage: AppLanguage = AppLanguage.SYSTEM,
    onSelectAppLanguage: (AppLanguage) -> Unit = {},
    pureAmoledNight: Boolean = false,
    onTogglePureAmoledNight: (Boolean) -> Unit = {},
    caffeineCutoffHours: Int = 8,
    onSelectCaffeineCutoffHours: (Int) -> Unit = {},
    bedtimeReminderEnabled: Boolean = false,
    onToggleBedtimeReminder: (Boolean) -> Unit = {},
    activeSleepStartMillis: Long = 0L,
    sleepHistory: List<SleepSessionRecord> = emptyList(),
    onStartSleepSession: () -> Unit = {},
    onCompleteSleepSession: (SleepQualityMood) -> Unit = {},
    onCancelSleepSession: () -> Unit = {},
    onDeleteSleepRecord: (SleepSessionRecord) -> Unit = {},
    onAddManualSleep: (startEpochMillis: Long, endEpochMillis: Long, mood: SleepQualityMood) -> Unit = { _, _, _ -> },
    onCompleteSleepSessionWithTags: ((SleepQualityMood, Set<SleepFactorTag>) -> Unit)? = null,
    onAddManualSleepWithTags: ((startEpochMillis: Long, endEpochMillis: Long, mood: SleepQualityMood, tags: Set<SleepFactorTag>) -> Unit)? = null,
    savedSoundMixes: List<SoundMixPreset> = emptyList(),
    onSaveSoundMix: (String, Map<AmbientSoundMode, Float>) -> Unit = { _, _ -> },
    onDeleteSoundMix: (String) -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    backupStatusEvent: Pair<Int, String>? = null,
    openBreathingTrigger: Int = 0,
    showOnboarding: Boolean = false,
    onCompleteOnboarding: () -> Unit = {}
) {
    val baseContext = LocalContext.current
    val baseConfiguration = LocalConfiguration.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleBedtimeReminder(true)
        }
    }
    val requestBedtimeReminderToggle: (Boolean) -> Unit = { enabled ->
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                baseContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onToggleBedtimeReminder(true)
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            onToggleBedtimeReminder(enabled)
        }
    }
    val localizedContext = remember(baseContext, baseConfiguration, appLanguage) {
        val tag = appLanguage.languageTag
        if (tag == null) {
            baseContext
        } else {
            val locale = Locale.forLanguageTag(tag)
            val config = Configuration(baseConfiguration).apply {
                setLocale(locale)
                setLayoutDirection(locale)
            }
            baseContext.createConfigurationContext(config)
        }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
        LocalResources provides localizedContext.resources
    ) {
        val palette = AtmosphereTheme.palette
        val context = LocalContext.current
        val resources = LocalResources.current
        val view = LocalView.current
        val coroutineScope = rememberCoroutineScope()
        val downloadScope = remember(baseContext) {
            (baseContext.applicationContext as? RestCycleApplication)?.container?.applicationScope
                ?: coroutineScope
        }
        val snackbarHostState = remember { SnackbarHostState() }
        var snackbarJob by remember { mutableStateOf<Job?>(null) }
        var showSettings by rememberSaveable { mutableStateOf(false) }
        var showBreathing by rememberSaveable { mutableStateOf(false) }
        var showSleepTracker by rememberSaveable { mutableStateOf(false) }
        var replayOnboarding by rememberSaveable { mutableStateOf(false) }
        var showSoundPicker by rememberSaveable { mutableStateOf(false) }
        val ambientPlaybackState by AmbientSoundStateHolder.state.collectAsStateWithLifecycle()
        val ambientSoundMode = ambientPlaybackState.mode
        val soundPackStatuses by AmbientSoundPackManager.statuses.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) {
            AmbientSoundPackManager.refreshStatuses(baseContext)
        }
        var updateUiState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
        var updateDownloadJob by remember { mutableStateOf<Job?>(null) }
        val installedVersionName = remember(context) { resolveInstalledVersionName(context) }
        val clockUnavailableMessage = stringResource(R.string.clock_app_unavailable)

        LaunchedEffect(backupStatusEvent?.first) {
            val msg = backupStatusEvent?.second ?: return@LaunchedEffect
            snackbarJob?.cancel()
            snackbarJob = coroutineScope.launch {
                snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            }
        }

        LaunchedEffect(openBreathingTrigger) {
            if (openBreathingTrigger > 0) {
                showBreathing = true
            }
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        val latestActiveSleepStart by rememberUpdatedState(activeSleepStartMillis)
        var pausedWhileSleeping by rememberSaveable { mutableStateOf(false) }
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> {
                        if (latestActiveSleepStart > 0L) {
                            pausedWhileSleeping = true
                        }
                    }
                    Lifecycle.Event.ON_RESUME -> {
                        val activeStart = latestActiveSleepStart
                        if (pausedWhileSleeping &&
                            activeStart > 0L &&
                            (System.currentTimeMillis() - activeStart) >= AUTO_WAKE_PROMPT_MIN_ELAPSED_MS
                        ) {
                            showSleepTracker = true
                        }
                        pausedWhileSleeping = false
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        val activeBedtimeForHelpers: LocalTime? = when (uiState.mode) {
            SleepMode.WAKE_UP_AT -> uiState.options.firstOrNull { it.id == uiState.highlightedOptionId }?.targetTime
                ?: uiState.options.firstOrNull()?.targetTime
            SleepMode.GO_TO_BED_AT -> uiState.selectedTime
            SleepMode.SLEEP_NOW, SleepMode.POWER_NAP -> null
        }

        LaunchedEffect(bedtimeReminderEnabled, activeBedtimeForHelpers, uiState.is24HourFormat) {
            if (bedtimeReminderEnabled && activeBedtimeForHelpers != null) {
                val formatted = formatClockTime(activeBedtimeForHelpers, uiState.is24HourFormat)
                BedtimeReminderScheduler.scheduleReminder(
                    context = baseContext,
                    bedtime = activeBedtimeForHelpers,
                    formattedBedtime = formatted
                )
            } else if (!bedtimeReminderEnabled) {
                BedtimeReminderScheduler.cancelReminder(baseContext)
            }
        }

        LaunchedEffect(uiState.sleepLatencyMinutes, uiState.is24HourFormat) {
            runCatching {
                RestCycleWidgetProvider.refreshAllWidgets(
                    context = baseContext,
                    sleepLatencyMinutes = uiState.sleepLatencyMinutes,
                    is24HourFormat = uiState.is24HourFormat
                )
            }
        }

    fun notifyMissingClockIfFailed(launched: Boolean) {
        if (!launched) {
            snackbarJob?.cancel()
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarJob = coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = clockUnavailableMessage,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    val skyGradient = Brush.verticalGradient(
        0.00f to palette.backgroundGlow,
        0.20f to palette.backgroundTop,
        0.50f to palette.backgroundMid,
        1.00f to palette.backgroundBottom
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(skyGradient)
            .testTag(RestCycleTestTags.SCREEN_ROOT)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp)
        ) {
            val isLiveMode = uiState.mode == SleepMode.SLEEP_NOW || uiState.mode == SleepMode.POWER_NAP
            val upperZoneWeight = if (isLiveMode) 0.56f else 0.50f
            val lowerZoneWeight = 1f - upperZoneWeight

            // Upper Zone: Celestial Header + Non-Scrolling Responsive Result Cards
            Column(
                modifier = Modifier
                    .weight(upperZoneWeight)
                    .fillMaxWidth()
                    .background(Color.Transparent)
            ) {
                CelestialHeader(
                    skyPhase = uiState.activeSkyPhase,
                    mode = uiState.mode,
                    ambientSoundMode = ambientSoundMode,
                    onOpenSoundPicker = { showSoundPicker = true },
                    onOpenSleepHistory = { showSleepTracker = true },
                    onOpenSettings = { showSettings = true }
                )

                Spacer(modifier = Modifier.height(6.dp))

                val fontScale = LocalConfiguration.current.fontScale
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Transparent)
                        .testTag(RestCycleTestTags.UPPER_RESULTS_ZONE)
                        .padding(bottom = 4.dp)
                ) {
                    val availableHeight = maxHeight
                    val needsEmergencyScroll = availableHeight < 180.dp || fontScale > 1.35f
                    val compactCards = availableHeight < 255.dp
                    val cardGap = when {
                        availableHeight >= 295.dp -> 8.dp
                        availableHeight >= 245.dp -> 6.dp
                        else -> 5.dp
                    }

                    if (uiState.mode == SleepMode.POWER_NAP) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (needsEmergencyScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                            verticalArrangement = Arrangement.spacedBy(cardGap)
                        ) {
                            uiState.options.forEach { option ->
                                val isHighlighted = option.id == uiState.highlightedOptionId
                                PowerNapPresetCard(
                                    option = option,
                                    isHighlighted = isHighlighted,
                                    is24HourFormat = uiState.is24HourFormat,
                                    compact = compactCards,
                                    onSelect = { onHighlightOption(option.id) },
                                    onSetAlarm = { targetOption ->
                                        val alarmMessage = resources.getString(R.string.alarm_label_nap)
                                        notifyMissingClockIfFailed(
                                            onLaunchAlarm(targetOption.targetTime, alarmMessage)
                                        )
                                    },
                                    onSetTimer = { targetOption ->
                                        val durationMinutes = targetOption.countdownMinutesFromNow
                                            ?: (uiState.napLatencyMinutes + targetOption.durationMinutes).toLong()
                                        val durationSeconds = (durationMinutes * 60L).toInt()
                                        val timerMessage = resources.getString(targetOption.labelResId)
                                        notifyMissingClockIfFailed(
                                            onLaunchTimer(durationSeconds, timerMessage)
                                        )
                                    },
                                    modifier = if (needsEmergencyScroll) {
                                        Modifier.fillMaxWidth()
                                    } else {
                                        Modifier
                                            .fillMaxWidth()
                                            .weight(if (isHighlighted) 1.55f else 1f)
                                    }
                                )
                            }
                            PowerNapInertiaTooltip()
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (needsEmergencyScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                            verticalArrangement = Arrangement.spacedBy(cardGap)
                        ) {
                            uiState.options.forEachIndexed { index, option ->
                                val isHighlighted = option.id == uiState.highlightedOptionId
                                val untilBedtimeMinutes = if (uiState.mode == SleepMode.WAKE_UP_AT) {
                                    val nowMin = currentClockTime.hour * 60 + currentClockTime.minute
                                    val targetMin = option.targetTime.hour * 60 + option.targetTime.minute
                                    ((targetMin - nowMin + 1440) % 1440).toLong()
                                } else {
                                    null
                                }
                                val cardEntrance = remember(uiState.mode, option.id) { Animatable(0f) }
                                LaunchedEffect(uiState.mode, option.id) {
                                    kotlinx.coroutines.delay(index * 32L)
                                    cardEntrance.animateTo(
                                        targetValue = 1f,
                                        animationSpec = spring(
                                            dampingRatio = 0.78f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                                SleepOptionCard(
                                    option = option,
                                    isHighlighted = isHighlighted,
                                    is24HourFormat = uiState.is24HourFormat,
                                    untilBedtimeMinutes = untilBedtimeMinutes,
                                    compact = compactCards,
                                    onSelect = { onHighlightOption(option.id) },
                                    onSetAlarm = { targetOption ->
                                        val alarmMessage = resources.getString(
                                            alarmMessageResForMode(uiState.mode)
                                        )
                                        notifyMissingClockIfFailed(
                                            onLaunchAlarm(targetOption.targetTime, alarmMessage)
                                        )
                                    },
                                    modifier = (if (needsEmergencyScroll) {
                                        Modifier.fillMaxWidth()
                                    } else {
                                        Modifier
                                            .fillMaxWidth()
                                            .weight(if (isHighlighted) 1.18f else 1f)
                                    }).graphicsLayer {
                                        val p = cardEntrance.value
                                        alpha = 0.35f + 0.65f * p
                                        translationY = (1f - p) * 18f
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Thumb-Zone Controls (strictly transparent over root sky gradient)
            Column(
                modifier = Modifier
                    .weight(lowerZoneWeight)
                    .fillMaxWidth()
                    .background(Color.Transparent)
                    .testTag(RestCycleTestTags.THUMB_CONTROLS_ZONE)
                    .padding(top = 6.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top context action / status pill (+ Caffeine Cutoff, Sleep Tracker & History pills) inside thumb zone
                val isSleeping = activeSleepStartMillis > 0L
                val onSleepActionClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    if (isSleeping) {
                        showSleepTracker = true
                    } else {
                        onStartSleepSession()
                    }
                }
                when (uiState.mode) {
                    SleepMode.WAKE_UP_AT -> {
                        val formattedWake = formatClockTime(uiState.selectedTime, uiState.is24HourFormat)
                        val caffeineCutoffTime = activeBedtimeForHelpers
                            ?.takeIf { caffeineCutoffHours > 0 }
                            ?.minusHours(caffeineCutoffHours.toLong())
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    val message = resources.getString(R.string.alarm_label_wakeup)
                                    notifyMissingClockIfFailed(onLaunchAlarm(uiState.selectedTime, message))
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = palette.pillContainer,
                                    contentColor = palette.textPrimary
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 36.dp)
                                    .testTag(RestCycleTestTags.WAKE_ALARM_BTN)
                            ) {
                                Icon(
                                    imageVector = RestCycleIcons.Alarm,
                                    contentDescription = null,
                                    tint = palette.accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_wake_alarm),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = formattedWake,
                                    style = TabularTextStyles.headerLiveClock,
                                    color = palette.accentText
                                )
                            }
                            if (caffeineCutoffTime != null) {
                                CaffeineCutoffPill(
                                    cutoffTime = caffeineCutoffTime,
                                    is24HourFormat = uiState.is24HourFormat
                                )
                            }
                            SleepSessionPill(
                                isSleeping = isSleeping,
                                compact = true,
                                onClick = onSleepActionClick
                            )
                        }
                    }

                    SleepMode.GO_TO_BED_AT -> {
                        val formattedBedtime = formatClockTime(uiState.selectedTime, uiState.is24HourFormat)
                        val caffeineCutoffTime = uiState.selectedTime
                            .takeIf { caffeineCutoffHours > 0 }
                            ?.minusHours(caffeineCutoffHours.toLong())
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.pillContainer,
                                border = BorderStroke(1.dp, palette.borderSubtle)
                            ) {
                                Text(
                                    text = stringResource(R.string.planned_bedtime_label, formattedBedtime),
                                    style = TabularTextStyles.headerLiveClock,
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            if (caffeineCutoffTime != null) {
                                CaffeineCutoffPill(
                                    cutoffTime = caffeineCutoffTime,
                                    is24HourFormat = uiState.is24HourFormat
                                )
                            }
                            SleepSessionPill(
                                isSleeping = isSleeping,
                                compact = true,
                                onClick = onSleepActionClick
                            )
                        }
                    }

                    SleepMode.SLEEP_NOW, SleepMode.POWER_NAP -> {
                        val formattedNow = formatClockTime(currentClockTime, uiState.is24HourFormat)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.pillContainer,
                                border = BorderStroke(1.dp, palette.borderSubtle)
                            ) {
                                Text(
                                    text = stringResource(R.string.sleep_now_current_time_label, formattedNow),
                                    style = TabularTextStyles.headerLiveClock,
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            SleepSessionPill(
                                isSleeping = isSleeping,
                                compact = false,
                                onClick = onSleepActionClick
                            )
                        }
                    }
                }

                // Middle thumb area: HapticTimeWheel + Quick Chips in wheel modes, reactive scenic landscape in live modes
                val modeTransition = remember { Animatable(1f) }
                var previousMiddleMode by remember { mutableStateOf(uiState.mode) }
                LaunchedEffect(uiState.mode) {
                    if (previousMiddleMode != uiState.mode) {
                        previousMiddleMode = uiState.mode
                        modeTransition.snapTo(0f)
                        modeTransition.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = modeTransition.value
                            alpha = 0.25f + 0.75f * p
                            val s = 0.96f + 0.04f * p
                            scaleX = s
                            scaleY = s
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (uiState.mode == SleepMode.WAKE_UP_AT || uiState.mode == SleepMode.GO_TO_BED_AT) {
                        val compactWheel = maxHeight < 170.dp
                        val wheelItemHeight = if (compactWheel) 34.dp else 42.dp
                        val presets = if (uiState.mode == SleepMode.WAKE_UP_AT) {
                            WAKE_UP_PRESET_TIMES
                        } else {
                            GO_TO_BED_PRESET_TIMES
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (compactWheel) 4.dp else 8.dp)
                        ) {
                            HapticTimeWheel(
                                selectedTime = uiState.selectedTime,
                                is24HourFormat = uiState.is24HourFormat,
                                onTimeChange = onSelectTime,
                                itemHeight = wheelItemHeight
                            )
                            QuickTimePresetRow(
                                presets = presets,
                                selectedTime = uiState.selectedTime,
                                is24HourFormat = uiState.is24HourFormat,
                                onSelectPreset = { preset ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    onSelectTime(preset)
                                }
                            )
                        }
                    } else {
                        val hintRes = if (uiState.mode == SleepMode.SLEEP_NOW) {
                            R.string.sleep_now_hint
                        } else {
                            R.string.power_nap_hint
                        }
                        CelestialLandscapeScene(
                            skyPhase = uiState.activeSkyPhase,
                            hintText = stringResource(id = hintRes),
                            onOpenBreathing = { showBreathing = true },
                            ambientSoundMode = ambientSoundMode,
                            onCycleAmbientSound = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 4.dp)
                        )
                    }
                }

                // Latency slider + Bottom 4-mode segmented switcher
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (uiState.mode == SleepMode.POWER_NAP) {
                        LatencySlider(
                            labelResId = R.string.latency_nap_label,
                            minutes = uiState.napLatencyMinutes,
                            maxMinutes = SleepCycleCalculator.MAX_NAP_LATENCY_MINUTES,
                            onLatencyChange = onUpdateNapLatency
                        )
                    } else {
                        LatencySlider(
                            labelResId = R.string.latency_sleep_label,
                            minutes = uiState.sleepLatencyMinutes,
                            maxMinutes = SleepCycleCalculator.MAX_SLEEP_LATENCY_MINUTES,
                            onLatencyChange = onUpdateSleepLatency
                        )
                    }

                    ModeSegmentedBar(
                        selectedMode = uiState.mode,
                        onModeSelected = onSelectMode
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 64.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = palette.cardSurfaceHighlighted,
                contentColor = palette.textPrimary
            )
        }

        if (showSettings) {
            SettingsDialog(
                themeStyle = themeStyle,
                timeFormatPreference = timeFormatPreference,
                onSelectTheme = onSelectThemeStyle,
                onSelectTimeFormat = onSelectTimeFormatPreference,
                onDismiss = { showSettings = false },
                appLanguage = appLanguage,
                onSelectLanguage = onSelectAppLanguage,
                pureAmoledNight = pureAmoledNight,
                onTogglePureAmoledNight = onTogglePureAmoledNight,
                caffeineCutoffHours = caffeineCutoffHours,
                onSelectCaffeineCutoffHours = onSelectCaffeineCutoffHours,
                bedtimeReminderEnabled = bedtimeReminderEnabled,
                onToggleBedtimeReminder = requestBedtimeReminderToggle,
                installedVersionName = installedVersionName,
                updateUiState = updateUiState,
                onCheckForUpdates = {
                    if (updateUiState !is UpdateUiState.Checking) {
                        updateUiState = UpdateUiState.Checking
                        coroutineScope.launch {
                            updateUiState = GitHubUpdateChecker.checkForUpdate(installedVersionName)
                        }
                    }
                },
                onDownloadUpdate = { releaseInfo ->
                    val appContext = baseContext.applicationContext
                    updateDownloadJob?.cancel()
                    updateUiState = UpdateUiState.Downloading(releaseInfo)
                    updateDownloadJob = downloadScope.launch {
                        val apkFile = GitHubUpdateChecker.downloadUpdateWithProgress(
                            context = appContext,
                            info = releaseInfo
                        ) { pct, downloaded, total ->
                            updateUiState = UpdateUiState.Downloading(
                                info = releaseInfo,
                                progressPercent = pct,
                                downloadedBytes = downloaded,
                                totalBytes = total
                            )
                        }
                        if (apkFile != null) {
                            val launchResult = GitHubUpdateChecker.launchApkInstaller(appContext, apkFile)
                            updateUiState = UpdateUiState.ReadyToInstall(
                                info = releaseInfo,
                                apkFilePath = apkFile.absolutePath,
                                needsInstallPermission = launchResult == InstallLaunchResult.OPENED_PERMISSION_SETTINGS
                            )
                        } else {
                            updateUiState = UpdateUiState.Error
                        }
                    }
                },
                onCancelDownload = {
                    val activeInfo = (updateUiState as? UpdateUiState.Downloading)?.info
                    updateDownloadJob?.cancel()
                    updateDownloadJob = null
                    updateUiState = if (activeInfo != null) {
                        UpdateUiState.UpdateAvailable(activeInfo)
                    } else {
                        UpdateUiState.Idle
                    }
                },
                onInstallUpdate = { releaseInfo, apkFilePath ->
                    val apkFile = File(apkFilePath)
                    val launchResult = GitHubUpdateChecker.launchApkInstaller(baseContext, apkFile)
                    updateUiState = when (launchResult) {
                        InstallLaunchResult.FAILED -> UpdateUiState.UpdateAvailable(releaseInfo)
                        InstallLaunchResult.OPENED_PERMISSION_SETTINGS -> UpdateUiState.ReadyToInstall(
                            info = releaseInfo,
                            apkFilePath = apkFilePath,
                            needsInstallPermission = true
                        )
                        InstallLaunchResult.LAUNCHED_INSTALLER -> UpdateUiState.ReadyToInstall(
                            info = releaseInfo,
                            apkFilePath = apkFilePath,
                            needsInstallPermission = false
                        )
                    }
                },
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onReplayOnboarding = {
                    showSettings = false
                    replayOnboarding = true
                }
            )
        }

        if (showBreathing && !showOnboarding && !replayOnboarding) {
            BreathingExerciseDialog(
                onDismiss = { showBreathing = false },
                ambientSoundMode = ambientSoundMode,
                onCycleAmbientSound = { showSoundPicker = true }
            )
        }

        if (showSoundPicker) {
            AmbientSoundDialog(
                playbackState = ambientPlaybackState,
                onSelectSound = { mode ->
                    if (mode == AmbientSoundMode.OFF) {
                        AmbientSoundService.stop(baseContext)
                    } else {
                        AmbientSoundService.toggleLayer(baseContext, mode)
                    }
                },
                onVolumeChange = { vol ->
                    AmbientSoundService.updateVolume(baseContext, vol)
                },
                onLayerVolumeChange = { mode, vol ->
                    AmbientSoundService.updateLayerVolume(mode, vol)
                },
                onSelectTimerMinutes = { mins ->
                    AmbientSoundService.updateTimer(baseContext, mins)
                },
                onDismiss = { showSoundPicker = false },
                packStatuses = soundPackStatuses,
                onDownloadPack = { mode ->
                    val appContext = baseContext.applicationContext
                    AmbientSoundPackManager.startDownload(
                        context = appContext,
                        scope = downloadScope,
                        mode = mode,
                        onCompleted = {
                            val current = AmbientSoundStateHolder.state.value
                            if (current.activeLayers.containsKey(mode) || current.mode == mode) {
                                val layers = current.activeLayers.ifEmpty { mapOf(mode to 0.80f) }
                                AmbientSoundService.applyMix(appContext, layers)
                            }
                        }
                    )
                },
                onCancelDownload = { mode ->
                    AmbientSoundPackManager.cancelDownload(baseContext, mode)
                },
                onDeletePack = { mode ->
                    val current = AmbientSoundStateHolder.state.value
                    val wasPlayingThisMode = current.activeLayers.containsKey(mode) || current.mode == mode
                    AmbientSoundPackManager.deletePack(baseContext, mode)
                    if (wasPlayingThisMode) {
                        val remaining = current.activeLayers - mode
                        if (remaining.isEmpty()) {
                            AmbientSoundService.stop(baseContext)
                        } else {
                            AmbientSoundService.applyMix(baseContext, remaining)
                        }
                    }
                },
                savedMixes = savedSoundMixes,
                onApplyMix = { layers ->
                    AmbientSoundService.applyMix(baseContext, layers)
                },
                onSaveCurrentMix = onSaveSoundMix,
                onDeleteSavedMix = onDeleteSoundMix
            )
        }

        if (showSleepTracker) {
            SleepTrackerDialog(
                activeSleepStartMillis = activeSleepStartMillis,
                sleepHistory = sleepHistory,
                is24HourFormat = uiState.is24HourFormat,
                onStartSleep = {
                    onStartSleepSession()
                },
                onCompleteSleepWithMood = { mood ->
                    onCompleteSleepSession(mood)
                    showSleepTracker = false
                },
                onCompleteSleepWithTags = { mood, tags ->
                    if (onCompleteSleepSessionWithTags != null) {
                        onCompleteSleepSessionWithTags(mood, tags)
                    } else {
                        onCompleteSleepSession(mood)
                    }
                    showSleepTracker = false
                },
                onCancelSleep = {
                    onCancelSleepSession()
                },
                onDeleteRecord = onDeleteSleepRecord,
                sleepLatencyMinutes = uiState.sleepLatencyMinutes,
                onAddManualSleep = onAddManualSleep,
                onAddManualSleepWithTags = { start, end, mood, tags ->
                    if (onAddManualSleepWithTags != null) {
                        onAddManualSleepWithTags(start, end, mood, tags)
                    } else {
                        onAddManualSleep(start, end, mood)
                    }
                },
                onDismiss = { showSleepTracker = false }
            )
        }

        AnimatedVisibility(
            visible = showOnboarding || replayOnboarding,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(220))
        ) {
            OnboardingOverlay(
                sleepLatencyMinutes = uiState.sleepLatencyMinutes,
                themeStyle = themeStyle,
                pureAmoledNight = pureAmoledNight,
                caffeineCutoffHours = caffeineCutoffHours,
                bedtimeReminderEnabled = bedtimeReminderEnabled,
                is24HourFormat = uiState.is24HourFormat,
                onUpdateSleepLatency = onUpdateSleepLatency,
                onSelectThemeStyle = onSelectThemeStyle,
                onTogglePureAmoledNight = onTogglePureAmoledNight,
                onSelectCaffeineCutoffHours = onSelectCaffeineCutoffHours,
                onToggleBedtimeReminder = requestBedtimeReminderToggle,
                onFinish = {
                    replayOnboarding = false
                    onCompleteOnboarding()
                }
            )
        }
    }
    }
}

private const val AUTO_WAKE_PROMPT_MIN_ELAPSED_MS = 20L * 60_000L

@Composable
private fun SleepSessionPill(
    isSleeping: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val palette = AtmosphereTheme.palette
    val actionLabel = stringResource(if (isSleeping) R.string.action_woke_up else R.string.action_start_sleep)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberPressScale(interactionSource, pressedScale = 0.90f)
    val breathingTransition = rememberInfiniteTransition(label = "sleepPillBreath")
    val pulseAlpha by breathingTransition.animateFloat(
        initialValue = if (isSleeping) 0.55f else 0.38f,
        targetValue = if (isSleeping) 1.0f else 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isSleeping) 1800 else 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sleepPillPulseAlpha"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isSleeping) palette.accent else palette.accent.copy(alpha = 0.16f),
        animationSpec = tween(240),
        label = "sleepPillBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSleeping) palette.onAccent else palette.accentText,
        animationSpec = tween(240),
        label = "sleepPillFg"
    )
    val borderColor = if (isSleeping) {
        palette.accent.copy(alpha = pulseAlpha)
    } else {
        palette.accent.copy(alpha = pulseAlpha * 0.75f)
    }
    val shape = RoundedCornerShape(50)
    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(width = if (isSleeping) 1.5.dp else 1.2.dp, color = borderColor),
        modifier = Modifier
            .defaultMinSize(minWidth = if (compact) 52.dp else 0.dp, minHeight = 40.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(RestCycleTestTags.SLEEP_TRACKER_BUTTON)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (compact) {
                AnimatedContent(
                    targetState = isSleeping,
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.72f))
                            .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.72f))
                    },
                    label = "sleepIconMorph"
                ) { sleeping ->
                    Icon(
                        imageVector = if (sleeping) RestCycleIcons.Sun else RestCycleIcons.Moon,
                        contentDescription = actionLabel,
                        tint = contentColor,
                        modifier = Modifier
                            .padding(horizontal = 15.dp, vertical = 10.dp)
                            .size(19.dp)
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    AnimatedContent(
                        targetState = isSleeping,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.72f))
                                .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.72f))
                        },
                        label = "sleepFullIconMorph"
                    ) { sleeping ->
                        Icon(
                            imageVector = if (sleeping) RestCycleIcons.Sun else RestCycleIcons.Moon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = actionLabel,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CaffeineCutoffPill(
    cutoffTime: LocalTime,
    is24HourFormat: Boolean
) {
    val palette = AtmosphereTheme.palette
    val formatted = formatClockTime(cutoffTime, is24HourFormat)
    Surface(
        shape = RoundedCornerShape(50),
        color = palette.pillContainer,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .semantics(mergeDescendants = true) {}
            .testTag(RestCycleTestTags.CAFFEINE_CUTOFF_PILL)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = RestCycleIcons.Coffee,
                contentDescription = stringResource(R.string.settings_caffeine_label),
                tint = palette.textSecondary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.caffeine_cutoff_label, formatted),
                style = TabularTextStyles.headerLiveClock,
                color = palette.textSecondary,
                maxLines = 1
            )
        }
    }
}

private val WAKE_UP_PRESET_TIMES = listOf(
    LocalTime.of(6, 0),
    LocalTime.of(6, 30),
    LocalTime.of(7, 0),
    LocalTime.of(7, 30)
)

private val GO_TO_BED_PRESET_TIMES = listOf(
    LocalTime.of(22, 0),
    LocalTime.of(22, 30),
    LocalTime.of(23, 0),
    LocalTime.of(0, 0)
)

@Composable
private fun QuickTimePresetRow(
    presets: List<LocalTime>,
    selectedTime: LocalTime,
    is24HourFormat: Boolean,
    onSelectPreset: (LocalTime) -> Unit
) {
    val palette = AtmosphereTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag(RestCycleTestTags.QUICK_TIME_CHIPS_ROW),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        presets.forEach { preset ->
            val isSelected = selectedTime == preset
            val key = String.format(Locale.US, "%02d%02d", preset.hour, preset.minute)
            val label = formatClockTime(preset, is24HourFormat)
            val shape = RoundedCornerShape(50)
            val chipInteraction = remember { MutableInteractionSource() }
            val chipScale = rememberPressScale(chipInteraction, pressedScale = 0.90f)
            Surface(
                shape = shape,
                color = if (isSelected) palette.accent.copy(alpha = 0.20f) else Color.Transparent,
                border = null,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = chipScale
                        scaleY = chipScale
                    }
                    .clip(shape)
                    .clickable(
                        interactionSource = chipInteraction,
                        indication = null
                    ) { onSelectPreset(preset) }
                    .testTag(RestCycleTestTags.quickTimeChip(key))
            ) {
                Text(
                    text = label,
                    style = TabularTextStyles.cardDuration,
                    color = if (isSelected) palette.textPrimary else palette.textSecondary,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private fun alarmMessageResForMode(mode: SleepMode): Int = when (mode) {
    SleepMode.WAKE_UP_AT -> R.string.alarm_label_bedtime
    SleepMode.SLEEP_NOW, SleepMode.GO_TO_BED_AT -> R.string.alarm_label_wakeup
    SleepMode.POWER_NAP -> R.string.alarm_label_nap
}

private fun resolveInstalledVersionName(context: Context): String {
    return try {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        packageInfo.versionName?.takeIf { it.isNotBlank() } ?: "1.9.0"
    } catch (_: Exception) {
        "1.9.0"
    }
}
