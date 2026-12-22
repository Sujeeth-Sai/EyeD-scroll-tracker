package com.example.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.tracking.DebugSnapshot
import com.example.tracking.DetectionConfig
import com.example.ui.components.EyeDCard
import com.example.ui.theme.EyeDTheme
import com.example.util.TimeFormatters

@Composable
fun DebugScreen(
    snapshot: DebugSnapshot,
    onClear: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = EyeDTheme.colors

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .testTag("debug_screen_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Text(
                        text = "Detection Debug",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            val report = buildString {
                                appendLine("EyeD Detection Snapshot")
                                appendLine("Package: ${snapshot.currentPackage}")
                                appendLine("Class: ${snapshot.currentClassName}")
                                appendLine("Detected: ${snapshot.detectionApp} (active=${snapshot.detectionActive})")
                                appendLine("Reason: ${snapshot.detectionReason}")
                                appendLine("Matched IDs: ${snapshot.matchedViewIds.joinToString()}")
                                appendLine("Excluded IDs: ${snapshot.excludedViewIds.joinToString()}")
                                appendLine("Observed IDs (${snapshot.observedViewIds.size}):")
                                snapshot.observedViewIds.forEach { appendLine("  - $it") }
                            }
                            clipboard?.setPrimaryClip(ClipData.newPlainText("EyeD Debug", report))
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy snapshot")
                    }
                    IconButton(onClick = onClear) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear debug snapshot")
                    }
                }
            }

            item {
                EyeDCard {
                    Text(
                        text = "Live state (in-memory only)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    DebugRow("Service enabled", if (snapshot.serviceEnabled) "Yes" else "No")
                    DebugRow("Service connected", if (snapshot.serviceConnected) "Connected" else "Disconnected")
                    DebugRow(
                        "Last event",
                        if (snapshot.lastEventTimeMs > 0L) {
                            TimeFormatters.formatStartTime(snapshot.lastEventTimeMs)
                        } else "None yet"
                    )
                    DebugRow("Current package", snapshot.currentPackage)
                    DebugRow("Window class", snapshot.currentClassName)
                    DebugRow("Detection result", "${snapshot.detectionApp} (${if (snapshot.detectionActive) "COUNTING" else "IDLE"})")
                    DebugRow("Reason", snapshot.detectionReason)
                    DebugRow("Active timer", "${snapshot.activeSessionSeconds}s · ${snapshot.activeVideosInSession} videos")
                    DebugRow("Last swipe", snapshot.lastSwipeReason)
                    DebugRow("Rules version", "Reels ${DetectionConfig.Reels.RULES_VERSION} / Shorts ${DetectionConfig.Shorts.RULES_VERSION}")
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.limitUnderContainer,
                    border = BorderStroke(1.dp, ext.limitUnder.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Privacy guarantee: only structural resource view IDs are inspected here. Message text, captions, usernames, and typed input are never read or displayed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (snapshot.matchedViewIds.isNotEmpty()) {
                item {
                    SectionHeader("Matched player IDs (${snapshot.matchedViewIds.size})")
                }
                items(snapshot.matchedViewIds) { id ->
                    ViewIdChip(id = id, accent = ext.limitUnder)
                }
            }

            if (snapshot.excludedViewIds.isNotEmpty()) {
                item {
                    SectionHeader("Excluded surface IDs (${snapshot.excludedViewIds.size})")
                }
                items(snapshot.excludedViewIds) { id ->
                    ViewIdChip(id = id, accent = ext.limitNear)
                }
            }

            item {
                SectionHeader("Observed structural view IDs (${snapshot.observedViewIds.size})")
            }

            if (snapshot.observedViewIds.isEmpty()) {
                item {
                    EyeDCard {
                        Text(
                            text = "No view IDs captured yet. Enable EyeD Accessibility, open Instagram Reels or YouTube Shorts, then return here to inspect the live structural IDs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.secondaryText
                        )
                    }
                }
            } else {
                items(snapshot.observedViewIds) { id ->
                    ViewIdChip(id = id, accent = ext.secondaryText)
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun DebugRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = EyeDTheme.colors.secondaryText,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = EyeDTheme.colors.secondaryText,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun ViewIdChip(id: String, accent: androidx.compose.ui.graphics.Color) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Text(
            text = id,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
