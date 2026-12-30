package com.example.ui

import android.content.Intent
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.example.data.CostEstimator
import com.example.data.MusicMood
import com.example.data.StoryProject
import com.example.data.SubtitleStyle
import com.example.media.ExportResult
import com.example.ui.theme.CoralTertiary
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TealSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioSection(
    project: StoryProject,
    musicPlaying: Boolean,
    onUpdateSettings: (
        voiceEnabled: Boolean?,
        voiceSpeed: Double?,
        voicePitch: Double?,
        subtitlesEnabled: Boolean?,
        subtitleStyle: SubtitleStyle?,
        musicEnabled: Boolean?,
        musicMood: MusicMood?,
        musicVolume: Double?
    ) -> Unit,
    onPreviewVoice: (String) -> Unit,
    onToggleMusicPreview: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hindi Voiceover Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = SaffronPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("हिंदी आवाज़ (Voiceover)", style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(
                            checked = project.voiceEnabled,
                            onCheckedChange = {
                                onUpdateSettings(it, null, null, null, null, null, null, null)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = SaffronPrimary, checkedThumbColor = StudioObsidian)
                        )
                    }

                    Text(
                        text = "बोलने की गति: ${"%.2f".format(project.voiceSpeed)}x",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = project.voiceSpeed.toFloat(),
                        onValueChange = {
                            onUpdateSettings(null, it.toDouble(), null, null, null, null, null, null)
                        },
                        valueRange = 0.7f..1.4f
                    )

                    Text(
                        text = "आवाज़ की टोन (Pitch): ${"%.2f".format(project.voicePitch)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = project.voicePitch.toFloat(),
                        onValueChange = {
                            onUpdateSettings(null, null, it.toDouble(), null, null, null, null, null)
                        },
                        valueRange = 0.8f..1.3f
                    )

                    val sampleLine = project.scenes.firstOrNull()?.narrationHi
                        ?: "नमस्ते! आपकी जादुई 3D कहानी अब शुरू होती है।"
                    OutlinedButton(
                        onClick = { onPreviewVoice(sampleLine) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("हिंदी आवाज़ सुनें (सीन 1)")
                    }
                }
            }
        }

        // Subtitles Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = TealSecondary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("हिंदी Subtitles (MP4 में जुड़ेंगे)", style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(
                            checked = project.subtitlesEnabled,
                            onCheckedChange = {
                                onUpdateSettings(null, null, null, it, null, null, null, null)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = TealSecondary, checkedThumbColor = StudioObsidian)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleStyle.entries.forEach { style ->
                            val selected = project.subtitleStyleEnum() == style
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdateSettings(null, null, null, null, style, null, null, null)
                                },
                                label = { Text(style.labelHi) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TealSecondary,
                                    selectedLabelColor = StudioObsidian
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    // Live Subtitle preview box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF12121D))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val previewBg = when (project.subtitleStyleEnum()) {
                            SubtitleStyle.CINEMA_BAR -> Color.Black.copy(alpha = 0.78f)
                            SubtitleStyle.YELLOW_BOLD -> Color.Black.copy(alpha = 0.55f)
                            SubtitleStyle.MINIMAL_BOX -> Color(0xFF23233A)
                        }
                        val previewColor = if (project.subtitleStyleEnum() == SubtitleStyle.YELLOW_BOLD) {
                            Color(0xFFFFE15A)
                        } else Color.White

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(previewBg)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = project.scenes.firstOrNull()?.subtitleHi?.ifBlank { "आरव सुनहरी सुबह जंगल की ओर निकला।" }
                                    ?: "आरव सुनहरी सुबह जंगल की ओर निकला।",
                                style = MaterialTheme.typography.titleSmall,
                                color = previewColor
                            )
                        }
                    }
                }
            }
        }

        // Background Music Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = CoralTertiary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("बैकग्राउंड म्यूज़िक", style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(
                            checked = project.musicEnabled,
                            onCheckedChange = {
                                onUpdateSettings(null, null, null, null, null, it, null, null)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = CoralTertiary, checkedThumbColor = StudioObsidian)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MusicMood.entries.forEach { mood ->
                            val selected = project.musicMoodEnum() == mood
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdateSettings(null, null, null, null, null, null, mood, null)
                                },
                                label = { Text(mood.labelHi) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CoralTertiary,
                                    selectedLabelColor = StudioObsidian
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "म्यूज़िक आवाज़: ${(project.musicVolume * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = project.musicVolume.toFloat(),
                        onValueChange = {
                            onUpdateSettings(null, null, null, null, null, null, null, it.toDouble())
                        },
                        valueRange = 0.05f..0.7f
                    )

                    Button(
                        onClick = onToggleMusicPreview,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CoralTertiary.copy(alpha = 0.2f),
                            contentColor = CoralTertiary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            if (musicPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (musicPlaying) "म्यूज़िक बंद करें" else "म्यूज़िक सुनें (${project.musicMoodEnum().labelHi})")
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun ExportSection(
    project: StoryProject,
    isExporting: Boolean,
    exportProgress: Float,
    exportStatusLabel: String,
    lastExportResult: ExportResult?,
    onExportClick: () -> Unit
) {
    val context = LocalContext.current
    val totalEstimate = remember(project) {
        CostEstimator.estimateForProject(project, onlyPendingAssets = false)
    }
    val generatedPhotosCount = project.scenes.count { it.imageFileName.isNotBlank() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Readiness summary card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "MP4 वीडियो सारांश",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SummaryItem("कुल सीन", "${project.scenes.size} सीन (${project.actualDurationSec} सेकंड)")
                    SummaryItem("तैयार 3D फोटो", "$generatedPhotosCount / ${project.scenes.size} सीन")
                    SummaryItem("Animate (मोशन क्लिप)", "${project.animatedSceneCount} सीन")
                    SummaryItem("हिंदी आवाज़", if (project.voiceEnabled) "चालू (${"%.1f".format(project.voiceSpeed)}x)" else "बंद")
                    SummaryItem("हिंदी Subtitles", if (project.subtitlesEnabled) project.subtitleStyleEnum().labelHi else "बंद")
                    SummaryItem("बैकग्राउंड म्यूज़िक", if (project.musicEnabled) project.musicMoodEnum().labelHi else "बंद")
                    SummaryItem("वीडियो क्वालिटी", "1280×720 HD • H.264 + AAC MP4")
                }
            }
        }

        // Pre-export full cost breakdown
        item {
            CostEstimateCard(
                breakdown = totalEstimate,
                title = "पूरी कहानी का अनुमानित खर्च",
                noteHi = "MP4 जोड़ना, हिंदी आवाज़, Subtitles और Music पूरी तरह फ़ोन में होते हैं — इसका खर्च ₹0 है।",
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            )
        }

        // Export action button & progress
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(
                        onClick = onExportClick,
                        enabled = !isExporting,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SaffronPrimary,
                            contentColor = StudioObsidian
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("export_mp4_button")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = StudioObsidian,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("MP4 वीडियो बन रहा है...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Rounded.MovieCreation, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("MP4 वीडियो बनाएं और Save करें", fontWeight = FontWeight.Bold)
                        }
                    }

                    if (isExporting) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { exportProgress.coerceIn(0f, 1f) },
                            color = TealSecondary,
                            trackColor = StudioSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = exportStatusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = TealSecondary
                        )
                    }
                }
            }
        }

        // Exported Video Preview Player & Share
        if (lastExportResult != null && lastExportResult.internalFile.exists()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = StudioSurface,
                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "MP4 वीडियो तैयार है!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SuccessGreen
                                )
                                Text(
                                    text = if (lastExportResult.galleryUri != null) {
                                        "Movies/VishalAI गैलरी में Save हो गया (${lastExportResult.durationSec}s)"
                                    } else {
                                        "फ़ाइल तैयार: ${lastExportResult.internalFile.name}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    val controller = MediaController(ctx)
                                    controller.setAnchorView(this)
                                    setMediaController(controller)
                                    setVideoPath(lastExportResult.internalFile.absolutePath)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = false
                                        seekTo(200)
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(14.dp))
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = {
                                val shareUri = lastExportResult.galleryUri ?: FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    lastExportResult.internalFile
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "video/mp4"
                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "MP4 शेयर करें"))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("share_mp4_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("MP4 वीडियो शेयर करें")
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun SummaryItem(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
