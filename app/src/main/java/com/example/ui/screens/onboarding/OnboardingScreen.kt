package com.example.ui.screens.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.EyeDCard
import com.example.ui.components.PermissionCheckIcon
import com.example.ui.theme.EyeDTheme
import com.example.util.PermissionStatus
import com.example.util.PermissionUtils
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    permissionStatus: PermissionStatus,
    consentAccepted: Boolean,
    onConsentChange: (Boolean) -> Unit,
    onRefreshPermissions: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EyeDTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val pagerState = rememberPagerState(pageCount = { 3 })
    var showRestrictedSteps by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.example.ui.components.EyeDWordmark()
                if (pagerState.currentPage < 2) {
                    TextButton(onClick = {
                        scope.launch { pagerState.animateScrollToPage(2) }
                    }) {
                        Text("Skip")
                    }
                } else {
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.testTag("onboarding_skip_finish")
                    ) {
                        Text("Done")
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> IntroPage(
                        imageRes = R.drawable.img_onboarding_track,
                        title = "See your scrolling clearly",
                        body = "EyeD counts ONLY the time you spend inside Instagram Reels and YouTube Shorts — never your Home feed, DMs, search, or long-form videos."
                    )
                    1 -> PrivacyPage()
                    else -> PermissionsPage(
                        permissionStatus = permissionStatus,
                        consentAccepted = consentAccepted,
                        showRestrictedSteps = showRestrictedSteps,
                        onToggleRestrictedSteps = { showRestrictedSteps = !showRestrictedSteps },
                        onConsentChange = onConsentChange,
                        onEnableAccessibility = {
                            if (consentAccepted) {
                                PermissionUtils.openAccessibilitySettings(context)
                            }
                        },
                        onEnableNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                PermissionUtils.openNotificationSettings(context)
                            }
                        },
                        onDisableBatteryOpt = {
                            PermissionUtils.openBatteryOptimizationSettings(context)
                        },
                        onOpenAppInfo = {
                            PermissionUtils.openAppInfoSettings(context)
                        }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Page indicator dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (selected) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else ext.cardBorder
                            )
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (pagerState.currentPage < 2) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onFinish()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_primary_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = when {
                        pagerState.currentPage == 0 -> "Continue"
                        pagerState.currentPage == 1 -> "Set up permissions"
                        permissionStatus.accessibilityEnabled -> "Open EyeD"
                        else -> "Continue to app"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun IntroPage(
    imageRes: Int,
    title: String,
    body: String
) {
    val ext = EyeDTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = title,
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(24.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(28.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = ext.secondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

@Composable
private fun PrivacyPage() {
    val ext = EyeDTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_onboarding_privacy),
            contentDescription = "Private offline tracking",
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(24.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Private to the bone",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        EyeDCard {
            PromiseBullet(Icons.Rounded.Lock, "Zero internet permission. Nothing ever leaves your phone.")
            Spacer(Modifier.height(10.dp))
            PromiseBullet(Icons.Rounded.Visibility, "Only checks Reels & Shorts player structure — never DMs, captions, usernames, or typed text.")
            Spacer(Modifier.height(10.dp))
            PromiseBullet(Icons.Rounded.Security, "No accounts, no ads, no analytics. Delete everything anytime with one tap.")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Supportive, calm awareness — never shame.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.secondaryText
        )
    }
}

@Composable
private fun PromiseBullet(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = EyeDTheme.colors.limitUnder,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PermissionsPage(
    permissionStatus: PermissionStatus,
    consentAccepted: Boolean,
    showRestrictedSteps: Boolean,
    onToggleRestrictedSteps: () -> Unit,
    onConsentChange: (Boolean) -> Unit,
    onEnableAccessibility: () -> Unit,
    onEnableNotifications: () -> Unit,
    onDisableBatteryOpt: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    val ext = EyeDTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_onboarding_ready),
            contentDescription = "Setup permissions",
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .clip(RoundedCornerShape(20.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Quick setup",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Each checkmark lights up live when granted.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.secondaryText
        )
        Spacer(Modifier.height(12.dp))

        // Explicit prominent disclosure consent checkbox before opening Accessibility
        Surface(
            onClick = { onConsentChange(!consentAccepted) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                if (consentAccepted) ext.limitUnder.copy(alpha = 0.5f) else ext.cardBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("accessibility_consent_card")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Checkbox(
                    checked = consentAccepted,
                    onCheckedChange = onConsentChange,
                    modifier = Modifier.testTag("accessibility_consent_checkbox")
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "I understand EyeD uses Android Accessibility solely on Instagram and YouTube to detect the Reels/Shorts player and count swipes locally on this device. No text or messages are ever read.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        PermissionActionCard(
            icon = Icons.Rounded.Visibility,
            title = "1. Accessibility service",
            subtitle = if (consentAccepted) "Required · Tap to open Accessibility settings" else "Accept the consent box above first",
            granted = permissionStatus.accessibilityEnabled,
            enabled = consentAccepted,
            onClick = onEnableAccessibility
        )

        if (permissionStatus.needsRestrictedSettingsHint) {
            Spacer(Modifier.height(8.dp))
            Surface(
                onClick = onToggleRestrictedSteps,
                shape = RoundedCornerShape(16.dp),
                color = ext.limitNearContainer,
                border = BorderStroke(1.dp, ext.limitNear.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Android 13+ sideloaded? \"Allow restricted settings\"",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.limitNear
                    )
                    if (showRestrictedSteps) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "1. Open App Info below.\n2. Tap ⋮ (top-right) → Allow restricted settings.\n3. Return and turn on EyeD in Accessibility.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = onOpenAppInfo) {
                            Text("Open App Info")
                        }
                    } else {
                        Text(
                            text = "Tap to expand 3-step guide if the toggle is greyed out.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.secondaryText
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        PermissionActionCard(
            icon = Icons.Rounded.NotificationsActive,
            title = "2. Notifications",
            subtitle = "Optional · For 80%/100% goals & break reminders",
            granted = permissionStatus.notificationsGranted,
            enabled = true,
            onClick = onEnableNotifications
        )

        Spacer(Modifier.height(8.dp))
        PermissionActionCard(
            icon = Icons.Rounded.BatteryChargingFull,
            title = "3. Unrestricted battery",
            subtitle = "Recommended · Stops Android from pausing EyeD",
            granted = permissionStatus.batteryOptimizationIgnored,
            enabled = true,
            onClick = onDisableBatteryOpt
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PermissionActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val ext = EyeDTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (granted) ext.limitUnder.copy(alpha = 0.45f) else ext.cardBorder.copy(alpha = 0.7f)
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) ext.limitUnder else if (enabled) MaterialTheme.colorScheme.onSurface else ext.secondaryText.copy(alpha = 0.4f),
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else ext.secondaryText
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.secondaryText
                )
            }
            Spacer(Modifier.width(8.dp))
            PermissionCheckIcon(granted = granted)
        }
    }
}
