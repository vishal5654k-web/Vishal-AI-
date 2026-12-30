package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CostBreakdown
import com.example.data.CostEstimator
import com.example.data.MusicMood
import com.example.data.StoryCharacter
import com.example.data.StoryMediaStore
import com.example.data.StoryScene
import com.example.data.SubtitleStyle
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TealSecondary

@Composable
fun StudioScreen(
    uiState: StudioUiState,
    mediaStore: StoryMediaStore,
    onSelectSection: (StudioSection) -> Unit,
    onGoToCreate: () -> Unit,
    onGenerateCharacterPortrait: (String) -> Unit,
    onSaveCharacter: (StoryCharacter) -> Unit,
    onAddCharacter: (String, String, String, String, String) -> Unit,
    onGenerateSceneImage: (String) -> Unit,
    onGenerateAllMissing: () -> Unit,
    onToggleAnimate: (String) -> Unit,
    onSaveScene: (StoryScene) -> Unit,
    onAddSceneAfter: (Int) -> Unit,
    onDeleteScene: (String) -> Unit,
    onPreviewNarration: (String) -> Unit,
    onToggleMusicPreview: () -> Unit,
    onUpdateAudioSettings: (
        Boolean?, Double?, Double?, Boolean?, SubtitleStyle?, Boolean?, MusicMood?, Double?
    ) -> Unit,
    onExportMp4: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val project = uiState.activeProject
    if (project == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EmptyStudioCard(
                titleHi = "स्टूडियो अभी खाली है",
                subtitleHi = "नई कहानी बनाएं या लाइब्रेरी से कोई पुरानी कहानी खोलें ताकि आप सीन और किरदार Edit कर सकें।",
                ctaLabel = "नई कहानी बनाएं",
                onCtaClick = onGoToCreate
            )
        }
        return
    }

    val est = CostEstimator.estimateForProject(project, onlyPendingAssets = false)

    Column(modifier = modifier.fillMaxSize()) {
        // Project header strip
        Surface(color = StudioSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.title.ifBlank { "मेरी 3D कहानी" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${project.styleEnum().labelHi} • ${project.actualDurationSec}s • ${project.scenes.size} सीन",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = SaffronPrimary.copy(alpha = 0.16f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "अनुमान ${CostBreakdown.formatInr(est.totalUsd)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SaffronPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val sections = StudioSection.entries
                val selectedIdx = sections.indexOf(uiState.activeStudioSection)
                ScrollableTabRow(
                    selectedTabIndex = selectedIdx,
                    containerColor = StudioSurface,
                    contentColor = SaffronPrimary,
                    edgePadding = 0.dp,
                    indicator = { positions ->
                        if (selectedIdx in positions.indices) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(positions[selectedIdx]),
                                color = SaffronPrimary
                            )
                        }
                    },
                    divider = {}
                ) {
                    sections.forEach { section ->
                        val label = when (section) {
                            StudioSection.STORYBOARD -> "Storyboard (${project.scenes.size})"
                            StudioSection.CHARACTERS -> "किरदार (${project.characters.size})"
                            StudioSection.AUDIO -> "आवाज़ & Music"
                            StudioSection.EXPORT -> "MP4 Save"
                        }
                        Tab(
                            selected = uiState.activeStudioSection == section,
                            onClick = { onSelectSection(section) },
                            text = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (uiState.activeStudioSection == section) SaffronPrimary
                                    else TealSecondary.copy(alpha = 0.72f)
                                )
                            }
                        )
                    }
                }
            }
        }

        // Active studio tab content
        when (uiState.activeStudioSection) {
            StudioSection.STORYBOARD -> StoryboardSection(
                project = project,
                generatingSceneId = uiState.generatingSceneId,
                isBatchGenerating = uiState.isBatchGenerating,
                batchProgressLabel = uiState.batchProgressLabel,
                mediaStore = mediaStore,
                imageRevision = uiState.imageRevision,
                onGenerateSceneImage = onGenerateSceneImage,
                onGenerateAllMissing = onGenerateAllMissing,
                onToggleAnimate = onToggleAnimate,
                onSaveScene = onSaveScene,
                onAddSceneAfter = onAddSceneAfter,
                onDeleteScene = onDeleteScene,
                onPreviewNarration = onPreviewNarration
            )

            StudioSection.CHARACTERS -> CharactersSection(
                project = project,
                generatingCharacterId = uiState.generatingCharacterId,
                isBusy = uiState.isBatchGenerating || uiState.generatingCharacterId != null || uiState.generatingSceneId != null,
                mediaStore = mediaStore,
                imageRevision = uiState.imageRevision,
                onGeneratePortrait = onGenerateCharacterPortrait,
                onSaveCharacter = onSaveCharacter,
                onAddCharacter = onAddCharacter,
                onShowMessage = onShowMessage
            )

            StudioSection.AUDIO -> AudioSection(
                project = project,
                musicPlaying = uiState.previewMusicPlaying,
                onUpdateSettings = onUpdateAudioSettings,
                onPreviewVoice = onPreviewNarration,
                onToggleMusicPreview = onToggleMusicPreview
            )

            StudioSection.EXPORT -> ExportSection(
                project = project,
                isExporting = uiState.isExportingMp4,
                exportProgress = uiState.exportProgress,
                exportStatusLabel = uiState.exportStatusLabel,
                lastExportResult = uiState.lastExportResult,
                onExportClick = onExportMp4
            )
        }
    }
}
