package com.example.ui.screens.settings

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.components.EyeDCard
import com.example.ui.theme.EyeDTheme

@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EyeDTheme.colors
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        text = "Privacy Policy",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item {
                EyeDCard {
                    PolicySection(
                        title = "100% offline by design",
                        body = "EyeD does not request the INTERNET permission. No accounts, no servers, no analytics, no crash reporters, and no ads exist anywhere in this app. Your data physically cannot leave your device unless you choose to export a CSV file."
                    )
                    Spacer(Modifier.height(14.dp))
                    PolicySection(
                        title = "What EyeD reads",
                        body = "The AccessibilityService is strictly restricted in Android's configuration to com.instagram.android and com.google.android.youtube. EyeD checks only structural metadata: package name, screen class name, view resource IDs, and scroll event counts."
                    )
                    Spacer(Modifier.height(14.dp))
                    PolicySection(
                        title = "What EyeD NEVER reads or stores",
                        body = "EyeD never reads, stores, or logs direct messages, comments, video captions, search queries, usernames, passwords, or anything you type. Debug view IDs are kept purely in memory while the app is open and are never saved."
                    )
                    Spacer(Modifier.height(14.dp))
                    PolicySection(
                        title = "Data stored locally",
                        body = "Only session summaries are stored in an on-device Room database: app type (Reels or Shorts), start time, end time, duration, video swipe count, local date, hour of day, and timezone ID. Cloud auto-backup is disabled."
                    )
                    Spacer(Modifier.height(14.dp))
                    PolicySection(
                        title = "Your control",
                        body = "You can turn off Accessibility tracking anytime in Android Settings, export your history as CSV, or permanently erase all stored records with one tap in Settings → Delete all data."
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Effective: December 2026",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.secondaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun PolicySection(title: String, body: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = EyeDTheme.colors.secondaryText
        )
    }
}
