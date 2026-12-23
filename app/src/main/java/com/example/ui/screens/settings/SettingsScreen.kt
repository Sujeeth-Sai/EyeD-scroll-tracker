package com.example.ui.screens.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.prefs.ThemeMode
import com.example.data.prefs.UserPreferences
import com.example.ui.components.EyeDCard
import com.example.ui.components.PermissionCheckIcon
import com.example.ui.theme.EyeDTheme
import com.example.util.PermissionStatus
import com.example.util.PermissionUtils
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    permissionStatus: PermissionStatus,
    onDailyLimitChange: (Int) -> Unit,
    onContinuousReminderEnabledChange: (Boolean) -> Unit,
    onContinuousReminderMinutesChange: (Int) -> Unit,
    onEscalatingNudgesEnabledChange: (Boolean) -> Unit,
    onTrackReelsEnabledChange: (Boolean) -> Unit,
    onTrackShortsEnabledChange: (Boolean) -> Unit,
    onSnoozeNudges: (Int) -> Unit,
    onMuteNudgesToday: () -> Unit,
    onResumeNudges: () -> Unit,
    onPauseForUpi: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onExportCsv: (android.net.Uri) -> Unit,
    onDeleteAllData: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenDebugScreen: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onRefreshPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val ext = EyeDTheme.colors

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRestrictedDialog by remember { mutableStateOf(false) }
    var sliderDailyLimit by remember(preferences.dailyLimitMinutes) {
        mutableFloatStateOf(preferences.dailyLimitMinutes.toFloat())
    }
    var sliderBreakMins by remember(preferences.continuousReminderMinutes) {
        mutableFloatStateOf(preferences.continuousReminderMinutes.toFloat())
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onExportCsv(uri)
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .testTag("settings_screen_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Daily Goal & Reminders
            item {
                SectionLabel("Wellbeing goals")
                EyeDCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily limit",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Gentle alerts at 80% and 100%",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.secondaryText
                            )
                        }
                        Text(
                            text = "${sliderDailyLimit.roundToInt()} min",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Slider(
                        value = sliderDailyLimit,
                        onValueChange = { sliderDailyLimit = it },
                        onValueChangeFinished = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDailyLimitChange(sliderDailyLimit.roundToInt())
                        },
                        valueRange = 10f..180f,
                        steps = 33, // 5-minute increments
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("daily_limit_slider")
                    )

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(15, 30, 45, 60, 90).forEach { preset ->
                            val active = sliderDailyLimit.roundToInt() == preset
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    sliderDailyLimit = preset.toFloat()
                                    onDailyLimitChange(preset)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("daily_limit_preset_$preset"),
                                shape = RoundedCornerShape(50),
                                color = if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                    else ext.cardBorder.copy(alpha = 0.5f)
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${preset}m",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (active) MaterialTheme.colorScheme.primary else ext.secondaryText
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = ext.cardBorder.copy(alpha = 0.5f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Continuous scrolling reminder",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (preferences.continuousReminderEnabled) {
                                    "Check-in every ${sliderBreakMins.roundToInt()} min of nonstop Reels/Shorts"
                                } else {
                                    "Turned off"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.secondaryText
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = preferences.continuousReminderEnabled,
                            onCheckedChange = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onContinuousReminderEnabledChange(it)
                            },
                            modifier = Modifier.testTag("continuous_reminder_switch")
                        )
                    }

                    if (preferences.continuousReminderEnabled) {
                        Spacer(Modifier.height(6.dp))
                        Slider(
                            value = sliderBreakMins,
                            onValueChange = { sliderBreakMins = it },
                            onValueChangeFinished = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onContinuousReminderMinutesChange(sliderBreakMins.roundToInt())
                            },
                            valueRange = 5f..60f,
                            steps = 10, // 5-minute increments
                            modifier = Modifier.testTag("continuous_reminder_slider")
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = ext.cardBorder.copy(alpha = 0.5f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Smart escalating nudges",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Follow up every 10 min past your limit with snooze buttons",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.secondaryText
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = preferences.escalatingNudgesEnabled,
                            onCheckedChange = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onEscalatingNudgesEnabledChange(it)
                            },
                            modifier = Modifier.testTag("escalating_nudges_switch")
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    val todayKey = com.example.data.repository.SessionRepository.todayDateKey()
                    val mutedToday = preferences.nudgesMutedDate == todayKey
                    val snoozedNow = preferences.nudgesSnoozedUntilMs > System.currentTimeMillis()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (mutedToday || snoozedNow) {
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onResumeNudges()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_resume_nudges"),
                                shape = RoundedCornerShape(50),
                                color = ext.limitUnderContainer,
                                border = BorderStroke(1.dp, ext.limitUnder.copy(alpha = 0.4f))
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (mutedToday) "Muted today · Resume" else "Snoozed · Resume",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = ext.limitUnder
                                    )
                                }
                            }
                        } else {
                            QuickActionChip("Snooze 10m", Modifier.weight(1f)) { onSnoozeNudges(10) }
                            QuickActionChip("Snooze 30m", Modifier.weight(1f)) { onSnoozeNudges(30) }
                            QuickActionChip("Mute today", Modifier.weight(1f)) { onMuteNudgesToday() }
                        }
                    }
                }
            }

            // Per-app tracking toggles (Reels & Shorts only)
            item {
                SectionLabel("Tracked apps")
                EyeDCard {
                    TrackedAppToggleRow(
                        icon = Icons.Rounded.PlayCircle,
                        tint = ext.reels,
                        title = "Instagram Reels",
                        subtitle = if (preferences.trackReelsEnabled) "Counting time & swipes in Reels" else "Paused — Reels won't be counted",
                        checked = preferences.trackReelsEnabled,
                        testTag = "toggle_track_reels",
                        onCheckedChange = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTrackReelsEnabledChange(it)
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = ext.cardBorder.copy(alpha = 0.5f)
                    )
                    TrackedAppToggleRow(
                        icon = Icons.Rounded.SmartDisplay,
                        tint = ext.shorts,
                        title = "YouTube Shorts",
                        subtitle = if (preferences.trackShortsEnabled) "Counting time & swipes in Shorts" else "Paused — Shorts won't be counted",
                        checked = preferences.trackShortsEnabled,
                        testTag = "toggle_track_shorts",
                        onCheckedChange = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTrackShortsEnabledChange(it)
                        }
                    )
                    if (!preferences.trackReelsEnabled && !preferences.trackShortsEnabled) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Both apps are paused. Turn one back on whenever you're ready to track again.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.limitNear
                        )
                    }
                }
            }

            // Theme selector
            item {
                SectionLabel("Appearance")
                EyeDCard {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_selector")
                    ) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = preferences.themeMode == mode,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onThemeModeChange(mode)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ThemeMode.entries.size
                                )
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }
            }

            // Permission status
            item {
                SectionLabel("Tracking & permissions")
                EyeDCard {
                    PermissionStatusRow(
                        icon = Icons.Rounded.Visibility,
                        title = "Accessibility service",
                        subtitle = if (permissionStatus.accessibilityEnabled) "Active on Reels & Shorts only" else "Required for tracking",
                        granted = permissionStatus.accessibilityEnabled,
                        onClick = { PermissionUtils.openAccessibilitySettings(context) }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = ext.cardBorder.copy(alpha = 0.5f)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.AccountBalance,
                        title = if (permissionStatus.accessibilityEnabled) "Pause for UPI & banking apps" else "UPI mode ready (paused)",
                        subtitle = if (permissionStatus.accessibilityEnabled) {
                            "UPI apps block active sideloaded Accessibility services. Tap to turn it off in 1 tap (or add the EyeD Pause Quick Settings tile)."
                        } else {
                            "Accessibility is off so UPI apps work normally. Tap to turn EyeD back on when you're done."
                        },
                        tint = if (permissionStatus.accessibilityEnabled) ext.limitNear else ext.limitUnder,
                        testTag = "upi_pause_row",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (permissionStatus.accessibilityEnabled) {
                                onPauseForUpi()
                            } else {
                                PermissionUtils.openAccessibilitySettings(context)
                            }
                        }
                    )
                    if (permissionStatus.needsRestrictedSettingsHint && !permissionStatus.accessibilityEnabled) {
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            onClick = { showRestrictedDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            color = ext.limitNearContainer,
                            border = BorderStroke(1.dp, ext.limitNear.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = ext.limitNear,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Sideloaded on Android 13+? Tap for \"Allow restricted settings\" steps.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = ext.cardBorder.copy(alpha = 0.5f)
                    )
                    PermissionStatusRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Notifications",
                        subtitle = if (permissionStatus.notificationsGranted) "Limit & break reminders enabled" else "Optional — tap to allow",
                        granted = permissionStatus.notificationsGranted,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionStatus.notificationsGranted) {
                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                PermissionUtils.openNotificationSettings(context)
                            }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = ext.cardBorder.copy(alpha = 0.5f)
                    )
                    PermissionStatusRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "Unrestricted battery",
                        subtitle = if (permissionStatus.batteryOptimizationIgnored) "Protected from background stops" else "Recommended for reliable tracking",
                        granted = permissionStatus.batteryOptimizationIgnored,
                        onClick = { PermissionUtils.openBatteryOptimizationSettings(context) }
                    )
                }
            }

            // Data & Privacy
            item {
                SectionLabel("Your data & diagnostics")
                EyeDCard {
                    SettingsActionRow(
                        icon = Icons.Rounded.FileDownload,
                        title = "Export CSV",
                        subtitle = "Save all sessions to a local spreadsheet file",
                        onClick = {
                            exportLauncher.launch("eyed_scroll_history.csv")
                        },
                        testTag = "export_csv_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = ext.cardBorder.copy(alpha = 0.5f)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.PrivacyTip,
                        title = "Privacy policy",
                        subtitle = "100% offline · zero network permission",
                        onClick = onOpenPrivacyPolicy,
                        testTag = "privacy_policy_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = ext.cardBorder.copy(alpha = 0.5f)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.BugReport,
                        title = "Detection debug screen",
                        subtitle = "Live package, view IDs, and rule match result",
                        onClick = onOpenDebugScreen,
                        testTag = "debug_screen_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = ext.cardBorder.copy(alpha = 0.5f)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.Refresh,
                        title = "Replay setup guide",
                        subtitle = "Walk through onboarding and permissions again",
                        onClick = onOpenOnboarding,
                        testTag = "replay_onboarding_row"
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        color = ext.cardBorder.copy(alpha = 0.5f)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.DeleteOutline,
                        title = "Delete all data",
                        subtitle = "Permanently wipe every recorded session",
                        tint = ext.limitOver,
                        onClick = { showDeleteDialog = true },
                        testTag = "delete_data_row"
                    )
                }
            }

            item {
                Text(
                    text = "EyeD v1.0.0 · Fully offline on-device tracking",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.secondaryText,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete all scrolling data?") },
            text = {
                Text("This permanently clears all saved Reels and Shorts sessions from this device. Your preferences stay intact.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDeleteAllData()
                    },
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text("Delete all", color = ext.limitOver)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showRestrictedDialog) {
        AlertDialog(
            onDismissRequest = { showRestrictedDialog = false },
            title = { Text("Allow restricted settings") },
            text = {
                Text(
                    "On Android 13 and newer, apps installed from an APK outside Google Play need one extra step:\n\n" +
                        "1. Tap \"Open App Info\" below.\n" +
                        "2. Tap the three-dot menu (⋮) in the top-right corner.\n" +
                        "3. Choose \"Allow restricted settings\" and confirm.\n" +
                        "4. Return and enable EyeD in Accessibility settings."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRestrictedDialog = false
                    PermissionUtils.openAppInfoSettings(context)
                }) {
                    Text("Open App Info")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestrictedDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = EyeDTheme.colors.secondaryText,
        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = EyeDTheme.colors.secondaryText
            )
        }
        Spacer(Modifier.width(8.dp))
        PermissionCheckIcon(granted = granted)
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color? = null,
    testTag: String,
    onClick: () -> Unit
) {
    val labelColor = tint ?: MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = labelColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = EyeDTheme.colors.secondaryText
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = EyeDTheme.colors.secondaryText,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, EyeDTheme.colors.cardBorder.copy(alpha = 0.5f))
    ) {
        Box(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TrackedAppToggleRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) tint else EyeDTheme.colors.secondaryText,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = EyeDTheme.colors.secondaryText
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
