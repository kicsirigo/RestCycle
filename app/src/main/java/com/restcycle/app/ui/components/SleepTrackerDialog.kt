package com.restcycle.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.restcycle.app.R
import com.restcycle.app.domain.model.SleepFactorTag
import com.restcycle.app.domain.model.SleepHistoryCodec
import com.restcycle.app.domain.model.SleepQualityMood
import com.restcycle.app.domain.model.SleepSessionRecord
import com.restcycle.app.domain.model.WeeklySleepSummary
import com.restcycle.app.ui.RestCycleTestTags
import com.restcycle.app.ui.theme.AtmosphereTheme
import com.restcycle.app.ui.theme.TabularTextStyles
import com.restcycle.app.ui.util.formatClockTime
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTrackerDialog(
    activeSleepStartMillis: Long,
    sleepHistory: List<SleepSessionRecord>,
    is24HourFormat: Boolean,
    onStartSleep: () -> Unit,
    onCompleteSleepWithMood: (SleepQualityMood) -> Unit,
    onCancelSleep: () -> Unit,
    onDeleteRecord: (SleepSessionRecord) -> Unit = {},
    sleepLatencyMinutes: Int = 15,
    onAddManualSleep: (startEpochMillis: Long, endEpochMillis: Long, mood: SleepQualityMood) -> Unit = { _, _, _ -> },
    onCompleteSleepWithTags: ((SleepQualityMood, Set<SleepFactorTag>) -> Unit)? = null,
    onAddManualSleepWithTags: ((startEpochMillis: Long, endEpochMillis: Long, mood: SleepQualityMood, tags: Set<SleepFactorTag>) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = AtmosphereTheme.palette
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        if (configuration.locales.isEmpty) Locale.getDefault() else configuration.locales[0]
    }
    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zoneId) }
    val currentMonth = remember(today) { YearMonth.from(today) }

    var displayedMonth by remember { mutableStateOf(currentMonth) }
    var selectedDate by remember { mutableStateOf(today) }
    var selectedTrackerTab by remember { mutableStateOf(0) } // 0 = Calendar, 1 = Insights

    val sessionsByDate = remember(sleepHistory, zoneId) {
        sleepHistory.groupBy { record ->
            Instant.ofEpochMilli(record.endEpochMillis).atZone(zoneId).toLocalDate()
        }
    }

    val isSleeping = activeSleepStartMillis > 0L
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = palette.cardSurface,
        scrimColor = Color.Black.copy(alpha = 0.55f),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = palette.borderSubtle,
                width = 36.dp,
                height = 4.dp
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp)
                .testTag(RestCycleTestTags.SLEEP_TRACKER_DIALOG),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.sleep_tracker_title),
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.accentText)
                    ) {
                        Text(
                            text = stringResource(R.string.action_close),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Active Sleep Controls or Start Sleep Button
                if (isSleeping) {
                    val nowMillis = System.currentTimeMillis().coerceAtLeast(activeSleepStartMillis)
                    val elapsedMinutes = ((nowMillis - activeSleepStartMillis) / 60_000L).toInt().coerceAtLeast(0)
                    val startTime = Instant.ofEpochMilli(activeSleepStartMillis)
                        .atZone(zoneId)
                        .toLocalTime()
                    val formattedStart = formatClockTime(startTime, is24HourFormat)
                    val elapsedText = formatDurationCompact(elapsedMinutes)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.sleep_sleeping_since, formattedStart),
                                style = TabularTextStyles.cardDuration,
                                color = palette.accentText
                            )
                            Text(
                                text = stringResource(R.string.sleep_elapsed_label, elapsedText),
                                style = TabularTextStyles.cardDuration,
                                color = palette.textSecondary
                            )
                        }

                        if (elapsedMinutes < 15) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.accent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(RestCycleTestTags.CALENDAR_SHORT_SESSION_NOTICE)
                            ) {
                                Text(
                                    text = stringResource(R.string.sleep_short_session_warning, elapsedMinutes),
                                    color = palette.textPrimary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }

                        var wakeSelectedTags by remember { mutableStateOf<Set<SleepFactorTag>>(emptySet()) }
                        SleepFactorTagSelector(
                            selectedTags = wakeSelectedTags,
                            onToggleTag = { tag ->
                                wakeSelectedTags = if (tag in wakeSelectedTags) {
                                    wakeSelectedTags - tag
                                } else {
                                    wakeSelectedTags + tag
                                }
                            }
                        )

                        Text(
                            text = stringResource(R.string.sleep_wakeup_question),
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        SleepQualityMood.entries.chunked(2).forEach { rowMoods ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowMoods.forEach { mood ->
                                    val shape = RoundedCornerShape(14.dp)
                                    Surface(
                                        shape = shape,
                                        color = palette.pillContainer,
                                        border = BorderStroke(1.dp, palette.borderSubtle),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(shape)
                                            .testTag(RestCycleTestTags.sleepMoodOption(mood.name))
                                            .clickable(role = Role.Button) {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                if (onCompleteSleepWithTags != null) {
                                                    onCompleteSleepWithTags(mood, wakeSelectedTags)
                                                } else {
                                                    onCompleteSleepWithMood(mood)
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = RestCycleIcons.forMood(mood),
                                                contentDescription = null,
                                                tint = palette.textPrimary,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(mood.labelResId),
                                                color = palette.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onCancelSleep()
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (elapsedMinutes < 15) palette.cardSurfaceHighlighted else palette.pillContainer,
                                contentColor = palette.textSecondary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.sleep_cancel_session),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    FilledTonalButton(
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onStartSleep()
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(RestCycleTestTags.START_SLEEP_DIALOG_BTN)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = RestCycleIcons.Moon,
                                contentDescription = null,
                                tint = palette.onAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_start_sleep),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.65f))

                // All-Time Stats Row
                val totalNights = sleepHistory.size
                val allTimeAvgMinutes = if (sleepHistory.isNotEmpty()) {
                    sleepHistory.map { it.durationMinutes }.average().roundToInt()
                } else {
                    0
                }
                val streakDays = remember(sleepHistory, today, zoneId) {
                    SleepHistoryCodec.computeCurrentStreakDays(sleepHistory, today, zoneId)
                }
                val avgDurationText = if (sleepHistory.isEmpty()) "—" else formatDurationCompact(allTimeAvgMinutes)

                // Unified 3-Column Stats Strip (clean, low-noise visual hierarchy)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.pillContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalendarStatCard(
                            label = stringResource(R.string.calendar_stat_total_nights),
                            value = totalNights.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(palette.borderSubtle.copy(alpha = 0.5f))
                        )
                        CalendarStatCard(
                            label = stringResource(R.string.calendar_stat_avg_sleep),
                            value = avgDurationText,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(palette.borderSubtle.copy(alpha = 0.5f))
                        )
                        CalendarStatCard(
                            label = stringResource(R.string.calendar_stat_streak),
                            value = streakDays.toString(),
                            leadingIcon = if (streakDays > 0) RestCycleIcons.Flame else null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Clean 2-tab switcher (Calendar | Insights) to avoid stacked-box overload
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.pillContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            0 to stringResource(R.string.calendar_tab_calendar),
                            1 to stringResource(R.string.calendar_tab_insights)
                        ).forEach { (tabIdx, tabLabel) ->
                            val active = selectedTrackerTab == tabIdx
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = if (active) palette.cardSurfaceHighlighted else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable(role = Role.Tab) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        selectedTrackerTab = tabIdx
                                    }
                            ) {
                                Text(
                                    text = tabLabel,
                                    color = if (active) palette.textPrimary else palette.textSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                if (selectedTrackerTab == 1) {
                // Weekly 7-Day Sleep Trend, Sleep Debt & Consistency Card
                val weeklySummary = remember(sleepHistory, today, zoneId) {
                    SleepHistoryCodec.computeWeeklySummary(sleepHistory, today, zoneId)
                }
                if (sleepHistory.isNotEmpty()) {
                    WeeklySleepChartCard(
                        summary = weeklySummary,
                        locale = locale
                    )
                }

                // Personal Sleep Cycle Pattern Insight (#3)
                val cycleInsight = remember(sleepHistory) {
                    SleepHistoryCodec.computeBestCycleInsight(sleepHistory)
                }
                if (cycleInsight != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(RestCycleTestTags.CALENDAR_INSIGHT_CARD)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = RestCycleIcons.Sparkles,
                                contentDescription = null,
                                tint = palette.accentText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(
                                    R.string.calendar_cycle_insight,
                                    cycleInsight.bestCycles,
                                    cycleInsight.refreshedPercent,
                                    cycleInsight.sampleCount
                                ),
                                color = palette.accentText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Sleep Factor Correlation Insight
                val factorInsight = remember(sleepHistory) {
                    SleepHistoryCodec.computeFactorInsight(sleepHistory)
                }
                if (factorInsight != null) {
                    val tagName = stringResource(factorInsight.tag.labelResId)
                    val insightText = stringResource(
                        if (factorInsight.isPositive) {
                            R.string.sleep_factor_insight_positive
                        } else {
                            R.string.sleep_factor_insight_negative
                        },
                        tagName,
                        factorInsight.refreshedPercent,
                        factorInsight.sampleCount
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.pillContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = RestCycleIcons.forSleepFactor(factorInsight.tag),
                                contentDescription = null,
                                tint = palette.accentText,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = insightText,
                                color = palette.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                } else {
                // Clean Grouped Calendar Card (borderless empty cells + animated month slide)
                val monthFormatter = remember(locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale) }
                val monthLabel = remember(displayedMonth, monthFormatter, locale) {
                    displayedMonth.atDay(1).format(monthFormatter)
                        .replaceFirstChar { ch ->
                            if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
                        }
                }
                val canGoNext = displayedMonth < currentMonth

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.pillContainer.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MonthNavButton(
                                symbol = "‹",
                                contentDesc = stringResource(R.string.cd_prev_month),
                                enabled = true,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    displayedMonth = displayedMonth.minusMonths(1)
                                    selectedDate = if (displayedMonth == currentMonth) today else displayedMonth.atDay(1)
                                },
                                modifier = Modifier.testTag(RestCycleTestTags.CALENDAR_PREV_MONTH)
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = monthLabel,
                                    color = palette.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag(RestCycleTestTags.CALENDAR_MONTH_LABEL)
                                )
                                if (displayedMonth != currentMonth || selectedDate != today) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = palette.accent.copy(alpha = 0.18f),
                                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                displayedMonth = currentMonth
                                                selectedDate = today
                                            }
                                    ) {
                                        Text(
                                            text = stringResource(R.string.calendar_today),
                                            color = palette.accentText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            MonthNavButton(
                                symbol = "›",
                                contentDesc = stringResource(R.string.cd_next_month),
                                enabled = canGoNext,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    if (canGoNext) {
                                        displayedMonth = displayedMonth.plusMonths(1)
                                        selectedDate = if (displayedMonth == currentMonth) today else displayedMonth.atDay(1)
                                    }
                                },
                                modifier = Modifier.testTag(RestCycleTestTags.CALENDAR_NEXT_MONTH)
                            )
                        }

                        // Weekday Headers (Mon..Sun)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            DayOfWeek.entries.forEach { dow ->
                                val shortName = dow.getDisplayName(TextStyle.SHORT_STANDALONE, locale)
                                    .trimEnd('.')
                                    .take(2)
                                Text(
                                    text = shortName,
                                    color = palette.textSecondary.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Animated Month Calendar Grid (slides left/right on month change)
                        AnimatedContent(
                            targetState = displayedMonth,
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                (slideInHorizontally(tween(240)) { w -> (w * 0.25f * dir).toInt() } + fadeIn(tween(200)))
                                    .togetherWith(slideOutHorizontally(tween(180)) { w -> (-w * 0.25f * dir).toInt() } + fadeOut(tween(160)))
                            },
                            label = "calendarMonthSlide"
                        ) { targetMonth ->
                            val firstDayOfMonth = targetMonth.atDay(1)
                            val leadingEmpty = firstDayOfMonth.dayOfWeek.value - 1
                            val daysInMonth = targetMonth.lengthOfMonth()
                            val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7
                            val monthCells = (0 until totalCells).map { slot ->
                                val dayNum = slot - leadingEmpty + 1
                                if (dayNum in 1..daysInMonth) targetMonth.atDay(dayNum) else null
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                monthCells.chunked(7).forEach { weekDates ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        weekDates.forEach { cellDate ->
                                            if (cellDate == null) {
                                                Spacer(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(44.dp)
                                                )
                                            } else {
                                                val daySessions = sessionsByDate[cellDate].orEmpty()
                                                val latestMood = daySessions.firstOrNull()?.mood
                                                val isSelected = cellDate == selectedDate
                                                val isToday = cellDate == today
                                                val isFuture = cellDate > today
                                                val cellShape = RoundedCornerShape(14.dp)
                                                val selectedScale by animateFloatAsState(
                                                    targetValue = if (isSelected) 1.04f else 1f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMedium
                                                    ),
                                                    label = "calDayScale_${cellDate.dayOfMonth}"
                                                )

                                                Surface(
                                                    shape = cellShape,
                                                    color = when {
                                                        isSelected -> palette.accent
                                                        latestMood != null -> palette.accent.copy(alpha = 0.20f)
                                                        else -> Color.Transparent
                                                    },
                                                    border = when {
                                                        isSelected -> null
                                                        isToday -> BorderStroke(1.5.dp, palette.accent)
                                                        else -> null
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(44.dp)
                                                        .graphicsLayer {
                                                            scaleX = selectedScale
                                                            scaleY = selectedScale
                                                        }
                                                        .alpha(if (isFuture) 0.32f else 1f)
                                                        .clip(cellShape)
                                                        .testTag(RestCycleTestTags.calendarDayCell(cellDate.toString()))
                                                        .clickable {
                                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                            selectedDate = cellDate
                                                        }
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(vertical = 4.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Text(
                                                            text = cellDate.dayOfMonth.toString(),
                                                            style = TabularTextStyles.cardDuration.copy(fontSize = 13.sp),
                                                            fontWeight = if (isSelected || isToday || latestMood != null) {
                                                                FontWeight.Bold
                                                            } else {
                                                                FontWeight.Medium
                                                            },
                                                            color = when {
                                                                isSelected -> palette.onAccent
                                                                isToday -> palette.accentText
                                                                else -> palette.textPrimary
                                                            }
                                                        )
                                                        if (latestMood != null) {
                                                            Icon(
                                                                imageVector = RestCycleIcons.forMood(latestMood),
                                                                contentDescription = stringResource(latestMood.labelResId),
                                                                tint = if (isSelected) palette.onAccent else palette.accentText,
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                        } else if (isToday) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .padding(top = 2.dp)
                                                                    .size(4.dp)
                                                                    .clip(CircleShape)
                                                                    .background(if (isSelected) palette.onAccent else palette.accent)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.65f))

                // Selected Day Details
                val selectedDateLabel = remember(selectedDate, locale) {
                    selectedDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
                }
                val selectedDayRecords = sessionsByDate[selectedDate].orEmpty()
                val canLogForSelectedDay = !selectedDate.isAfter(today)
                var showManualForm by remember { mutableStateOf(false) }
                var manualBedtime by remember { mutableStateOf(LocalTime.of(23, 0)) }
                var manualWaketime by remember { mutableStateOf(LocalTime.of(6, 45)) }
                var manualMood by remember { mutableStateOf(SleepQualityMood.RESTED) }
                var manualTags by remember { mutableStateOf<Set<SleepFactorTag>>(emptySet()) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedDateLabel,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (canLogForSelectedDay) {
                        val pillShape = RoundedCornerShape(50)
                        Surface(
                            shape = pillShape,
                            color = if (showManualForm) palette.accent.copy(alpha = 0.22f) else palette.pillContainer,
                            border = BorderStroke(1.dp, if (showManualForm) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .clip(pillShape)
                                .clickable {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    showManualForm = !showManualForm
                                }
                                .testTag(RestCycleTestTags.CALENDAR_ADD_MANUAL_BTN)
                        ) {
                            Text(
                                text = stringResource(R.string.calendar_add_manual),
                                color = if (showManualForm) palette.accentText else palette.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showManualForm && canLogForSelectedDay,
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                ) {
                    val bedDate = if (manualBedtime.isAfter(manualWaketime)) {
                        selectedDate.minusDays(1)
                    } else {
                        selectedDate
                    }
                    val startEpochMillis = ZonedDateTime.of(bedDate, manualBedtime, zoneId).toInstant().toEpochMilli()
                    val endEpochMillis = ZonedDateTime.of(selectedDate, manualWaketime, zoneId).toInstant().toEpochMilli()
                    val (previewDuration, previewCycles) = SleepHistoryCodec.computeDurationAndCycles(
                        startEpochMillis = startEpochMillis,
                        endEpochMillis = endEpochMillis,
                        sleepLatencyMinutes = sleepLatencyMinutes
                    )
                    ManualSleepEntryCard(
                        bedtime = manualBedtime,
                        waketime = manualWaketime,
                        is24HourFormat = is24HourFormat,
                        selectedMood = manualMood,
                        selectedTags = manualTags,
                        previewDurationMinutes = previewDuration,
                        previewCycles = previewCycles,
                        onSetBedtime = { manualBedtime = it },
                        onSetWaketime = { manualWaketime = it },
                        onSelectMood = {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            manualMood = it
                        },
                        onToggleTag = { tag ->
                            manualTags = if (tag in manualTags) manualTags - tag else manualTags + tag
                        },
                        onSave = {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            if (onAddManualSleepWithTags != null) {
                                onAddManualSleepWithTags(startEpochMillis, endEpochMillis, manualMood, manualTags)
                            } else {
                                onAddManualSleep(startEpochMillis, endEpochMillis, manualMood)
                            }
                            manualTags = emptySet()
                            showManualForm = false
                        }
                    )
                }

                if (selectedDayRecords.isEmpty()) {
                    Text(
                        text = if (sleepHistory.isEmpty()) {
                            stringResource(R.string.sleep_history_empty)
                        } else {
                            stringResource(R.string.calendar_no_entries_for_day)
                        },
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        selectedDayRecords.forEach { record ->
                            SleepHistoryRow(
                                record = record,
                                is24HourFormat = is24HourFormat,
                                zoneId = zoneId,
                                onDelete = { onDeleteRecord(record) }
                            )
                        }
                    }
                }

                // Viewed Month Summary Footer
                val monthRecords = sleepHistory.filter { record ->
                    YearMonth.from(Instant.ofEpochMilli(record.endEpochMillis).atZone(zoneId).toLocalDate()) == displayedMonth
                }
                if (monthRecords.isNotEmpty()) {
                    val monthAvgMins = monthRecords.map { it.durationMinutes }.average().roundToInt()
                    Text(
                        text = stringResource(
                            R.string.calendar_month_summary,
                            monthRecords.size,
                            formatDurationCompact(monthAvgMins)
                        ),
                        style = TabularTextStyles.cardDuration.copy(fontSize = 11.sp),
                        color = palette.accentText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                }
        }
    }
}

@Composable
private fun CalendarStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val palette = AtmosphereTheme.palette
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = value,
                style = TabularTextStyles.cardDuration.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = palette.accentText,
                maxLines = 1
            )
        }
        Text(
            text = label,
            color = palette.textSecondary,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MonthNavButton(
    symbol: String,
    contentDesc: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AtmosphereTheme.palette
    val shape = CircleShape
    Surface(
        shape = shape,
        color = palette.pillContainer,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .size(38.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(shape)
            .semantics { contentDescription = contentDesc }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SleepHistoryRow(
    record: SleepSessionRecord,
    is24HourFormat: Boolean,
    zoneId: ZoneId,
    onDelete: () -> Unit
) {
    val palette = AtmosphereTheme.palette
    val view = LocalView.current
    val startClock = Instant.ofEpochMilli(record.startEpochMillis).atZone(zoneId).toLocalTime()
    val endClock = Instant.ofEpochMilli(record.endEpochMillis).atZone(zoneId).toLocalTime()
    val timeRange = "${formatClockTime(startClock, is24HourFormat)} → ${formatClockTime(endClock, is24HourFormat)}"
    val durationText = formatDurationCompact(record.durationMinutes)
    val metaText = if (record.cycles > 0) {
        stringResource(R.string.sleep_history_entry_meta, record.cycles, durationText)
    } else {
        durationText
    }
    val deleteDesc = stringResource(R.string.calendar_delete_entry)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.pillContainer,
        border = BorderStroke(1.dp, palette.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = RestCycleIcons.forMood(record.mood),
                    contentDescription = stringResource(record.mood.labelResId),
                    tint = palette.accentText,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "${stringResource(record.mood.labelResId)} • $timeRange",
                        style = TabularTextStyles.cardDuration,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = metaText,
                        style = TabularTextStyles.cardDuration,
                        color = palette.textSecondary
                    )
                    if (record.tags.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            record.tags.take(4).forEach { tag ->
                                Icon(
                                    imageVector = RestCycleIcons.forSleepFactor(tag),
                                    contentDescription = stringResource(tag.labelResId),
                                    tint = palette.accentText,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    val filled = record.cycles.coerceIn(0, 6)
                    for (i in 1..6) {
                        Box(
                            modifier = Modifier
                                .size(width = 6.dp, height = 10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (i <= filled) palette.accent else palette.borderSubtle.copy(alpha = 0.45f)
                                )
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = deleteDesc }
                        .testTag(RestCycleTestTags.deleteSleepRecordBtn(record.endEpochMillis))
                        .clickable(role = Role.Button) {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onDelete()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✕",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun formatDurationCompact(totalMinutes: Int): String {
    val safe = totalMinutes.coerceAtLeast(0)
    val hours = safe / 60
    val mins = safe % 60
    return if (hours == 0) {
        stringResource(R.string.duration_minutes_only, mins)
    } else {
        stringResource(R.string.duration_hours_minutes, hours, String.format(Locale.US, "%02d", mins))
    }
}

private enum class ManualTimeField { BEDTIME, WAKETIME }

@Composable
private fun ManualSleepEntryCard(
    bedtime: LocalTime,
    waketime: LocalTime,
    is24HourFormat: Boolean,
    selectedMood: SleepQualityMood,
    selectedTags: Set<SleepFactorTag> = emptySet(),
    previewDurationMinutes: Int,
    previewCycles: Int,
    onSetBedtime: (LocalTime) -> Unit,
    onSetWaketime: (LocalTime) -> Unit,
    onSelectMood: (SleepQualityMood) -> Unit,
    onToggleTag: (SleepFactorTag) -> Unit = {},
    onSave: () -> Unit
) {
    val palette = AtmosphereTheme.palette
    val view = LocalView.current
    var activeField by remember { mutableStateOf(ManualTimeField.BEDTIME) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.pillContainer,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(RestCycleTestTags.CALENDAR_MANUAL_FORM)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ManualTimeStepperRow(
                label = stringResource(R.string.calendar_manual_bedtime),
                timeText = formatClockTime(bedtime, is24HourFormat),
                selected = activeField == ManualTimeField.BEDTIME,
                rowTag = RestCycleTestTags.MANUAL_BED_ROW,
                minusTag = RestCycleTestTags.MANUAL_BED_MINUS,
                plusTag = RestCycleTestTags.MANUAL_BED_PLUS,
                onSelectRow = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    activeField = ManualTimeField.BEDTIME
                },
                onMinus = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    activeField = ManualTimeField.BEDTIME
                    onSetBedtime(bedtime.minusMinutes(1))
                },
                onPlus = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    activeField = ManualTimeField.BEDTIME
                    onSetBedtime(bedtime.plusMinutes(1))
                }
            )
            ManualTimeStepperRow(
                label = stringResource(R.string.calendar_manual_waketime),
                timeText = formatClockTime(waketime, is24HourFormat),
                selected = activeField == ManualTimeField.WAKETIME,
                rowTag = RestCycleTestTags.MANUAL_WAKE_ROW,
                minusTag = RestCycleTestTags.MANUAL_WAKE_MINUS,
                plusTag = RestCycleTestTags.MANUAL_WAKE_PLUS,
                onSelectRow = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    activeField = ManualTimeField.WAKETIME
                },
                onMinus = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    activeField = ManualTimeField.WAKETIME
                    onSetWaketime(waketime.minusMinutes(1))
                },
                onPlus = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    activeField = ManualTimeField.WAKETIME
                    onSetWaketime(waketime.plusMinutes(1))
                }
            )

            key(activeField) {
                HapticTimeWheel(
                    selectedTime = if (activeField == ManualTimeField.BEDTIME) bedtime else waketime,
                    is24HourFormat = is24HourFormat,
                    onTimeChange = { updated ->
                        if (activeField == ManualTimeField.BEDTIME) {
                            onSetBedtime(updated)
                        } else {
                            onSetWaketime(updated)
                        }
                    },
                    itemHeight = 32.dp,
                    wheelTestTag = RestCycleTestTags.MANUAL_TIME_WHEEL,
                    hourTestTag = RestCycleTestTags.MANUAL_WHEEL_HOUR,
                    minuteTestTag = RestCycleTestTags.MANUAL_WHEEL_MINUTE,
                    amPmTestTag = RestCycleTestTags.MANUAL_WHEEL_AM_PM
                )
            }

            SleepFactorTagSelector(
                selectedTags = selectedTags,
                onToggleTag = onToggleTag
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.calendar_manual_quality),
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SleepQualityMood.entries.forEach { mood ->
                        val isSelected = mood == selectedMood
                        val shape = RoundedCornerShape(10.dp)
                        Surface(
                            shape = shape,
                            color = if (isSelected) palette.accent.copy(alpha = 0.24f) else palette.cardSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) palette.accent else palette.borderSubtle
                            ),
                            modifier = Modifier
                                .clip(shape)
                                .clickable(role = Role.RadioButton) { onSelectMood(mood) }
                                .testTag(RestCycleTestTags.manualMoodOption(mood.name))
                        ) {
                            Icon(
                                imageVector = RestCycleIcons.forMood(mood),
                                contentDescription = stringResource(mood.labelResId),
                                tint = if (isSelected) palette.accentText else palette.textPrimary,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .size(16.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        R.string.sleep_history_entry_meta,
                        previewCycles,
                        formatDurationCompact(previewDurationMinutes)
                    ),
                    style = TabularTextStyles.cardDuration,
                    color = palette.accentText
                )
                FilledTonalButton(
                    onClick = onSave,
                    enabled = previewDurationMinutes > 0,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.testTag(RestCycleTestTags.CALENDAR_MANUAL_SAVE_BTN)
                ) {
                    Text(
                        text = stringResource(R.string.calendar_manual_save),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualTimeStepperRow(
    label: String,
    timeText: String,
    selected: Boolean,
    rowTag: String,
    minusTag: String,
    plusTag: String,
    onSelectRow: () -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    val palette = AtmosphereTheme.palette
    val rowShape = RoundedCornerShape(10.dp)
    Surface(
        shape = rowShape,
        color = if (selected) palette.accent.copy(alpha = 0.14f) else Color.Transparent,
        border = BorderStroke(
            1.dp,
            if (selected) palette.accent else palette.borderSubtle.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .clickable(role = Role.Button, onClick = onSelectRow)
            .testTag(rowTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = if (selected) palette.accentText else palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.cardSurface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = "$label -1 min" }
                        .clickable(role = Role.Button, onClick = onMinus)
                        .testTag(minusTag)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("−", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = timeText,
                    style = TabularTextStyles.headerLiveClock,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = CircleShape,
                    color = palette.cardSurface,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .semantics { contentDescription = "$label +1 min" }
                        .clickable(role = Role.Button, onClick = onPlus)
                        .testTag(plusTag)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("+", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklySleepChartCard(
    summary: WeeklySleepSummary,
    locale: Locale
) {
    val palette = AtmosphereTheme.palette
    val maxScaleMinutes = maxOf(
        540,
        summary.days.maxOfOrNull { it.totalMinutes } ?: 540
    ).toFloat()
    val targetMinutes = 450f

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.pillContainer.copy(alpha = 0.58f),
        border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.weekly_chart_title),
                    color = palette.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val debtText = if (summary.sleepDebtMinutes <= 0) {
                        stringResource(R.string.weekly_debt_balanced)
                    } else {
                        stringResource(
                            R.string.weekly_debt_label,
                            formatDurationCompact(summary.sleepDebtMinutes)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = debtText,
                            style = TabularTextStyles.cardDuration.copy(fontSize = 10.sp),
                            color = palette.accentText,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    summary.consistencyPercent?.let { pct ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.cardSurface
                        ) {
                            Text(
                                text = stringResource(R.string.weekly_consistency_label, pct),
                                style = TabularTextStyles.cardDuration.copy(fontSize = 10.sp),
                                color = palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // 7-day animated Canvas bar chart with 7.5h dashed target line
            val barColor = palette.accent
            val emptyBarColor = palette.borderSubtle.copy(alpha = 0.35f)
            val targetLineColor = palette.accentText.copy(alpha = 0.55f)
            val animatedFractions = summary.days.map { pt ->
                animateFloatAsState(
                    targetValue = (pt.totalMinutes / maxScaleMinutes).coerceIn(0f, 1f),
                    animationSpec = spring(
                        dampingRatio = 0.80f,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "weeklyBar_${pt.date}"
                ).value
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
            ) {
                val count = summary.days.size.coerceAtLeast(1)
                val slotW = size.width / count
                val barW = (slotW * 0.44f).coerceAtMost(24.dp.toPx())
                val targetY = size.height * (1f - (targetMinutes / maxScaleMinutes).coerceIn(0.1f, 0.95f))

                drawLine(
                    color = targetLineColor,
                    start = Offset(0f, targetY),
                    end = Offset(size.width, targetY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )

                animatedFractions.forEachIndexed { idx, frac ->
                    val cx = slotW * idx + slotW * 0.5f
                    val left = cx - barW * 0.5f
                    if (frac <= 0.01f) {
                        val stubH = 4.dp.toPx()
                        drawRoundRect(
                            color = emptyBarColor,
                            topLeft = Offset(left, size.height - stubH),
                            size = Size(barW, stubH),
                            cornerRadius = CornerRadius(barW * 0.4f, barW * 0.4f)
                        )
                    } else {
                        val barH = (size.height * frac).coerceAtLeast(6.dp.toPx())
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(barW * 0.4f, barW * 0.4f)
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                summary.days.forEach { pt ->
                    val label = pt.date.dayOfWeek
                        .getDisplayName(TextStyle.SHORT_STANDALONE, locale)
                        .trimEnd('.')
                        .take(2)
                    Text(
                        text = label,
                        color = palette.textSecondary,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SleepFactorTagSelector(
    selectedTags: Set<SleepFactorTag>,
    onToggleTag: (SleepFactorTag) -> Unit
) {
    val palette = AtmosphereTheme.palette
    val view = LocalView.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = stringResource(R.string.sleep_factors_label),
            color = palette.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SleepFactorTag.entries.forEach { tag ->
                val isSelected = tag in selectedTags
                val shape = RoundedCornerShape(50)
                Surface(
                    shape = shape,
                    color = if (isSelected) palette.accent.copy(alpha = 0.22f) else palette.cardSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) palette.accent else palette.borderSubtle
                    ),
                    modifier = Modifier
                        .clip(shape)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onToggleTag(tag)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = RestCycleIcons.forSleepFactor(tag),
                            contentDescription = null,
                            tint = if (isSelected) palette.accentText else palette.textSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = stringResource(tag.labelResId),
                            color = if (isSelected) palette.accentText else palette.textPrimary,
                            fontSize = 10.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
