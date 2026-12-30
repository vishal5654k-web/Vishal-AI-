package com.example.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ProjectStatus
import com.example.data.StoryMediaStore
import com.example.data.StoryProject
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TealSecondary

@Composable
fun LibraryScreen(
    projectsState: ProjectsUiState,
    mediaStore: StoryMediaStore,
    imageRevision: Int,
    onOpenProject: (StoryProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onCreateNewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Text(
                    text = "मेरी कहानियाँ",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "आपके खाते में सुरक्षित सभी 3D Story प्रोजेक्ट",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (projectsState) {
            is ProjectsUiState.Loading -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = SaffronPrimary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("कहानियाँ लोड हो रही हैं...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            is ProjectsUiState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = StudioSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                    ) {
                        Text(
                            text = projectsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }

            is ProjectsUiState.Success -> {
                if (projectsState.projects.isEmpty()) {
                    item {
                        EmptyStudioCard(
                            titleHi = "अभी कोई कहानी नहीं है",
                            subtitleHi = "अपनी पहली 1-मिनट की 3D कार्टून कहानी बनाएं और यहीं से कभी भी Edit करें।",
                            ctaLabel = "नई कहानी बनाएं",
                            onCtaClick = onCreateNewClick,
                            modifier = Modifier.widthIn(max = 640.dp)
                        )
                    }
                } else {
                    items(projectsState.projects, key = { it.id }) { project ->
                        val statusColor = when (project.statusEnum()) {
                            ProjectStatus.EXPORTED -> SuccessGreen
                            ProjectStatus.STORYBOARD_READY -> TealSecondary
                            ProjectStatus.DRAFT -> SaffronPrimary
                        }
                        val firstImage = project.scenes.firstOrNull { it.imageFileName.isNotBlank() }?.imageFileName.orEmpty()

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = StudioSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .clickable { onOpenProject(project) }
                                .testTag("project_card_${project.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (firstImage.isNotBlank()) {
                                    LocalFileImage(
                                        mediaStore = mediaStore,
                                        projectId = project.id,
                                        fileName = firstImage,
                                        revision = imageRevision,
                                        contentDescription = project.title,
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = StudioSurfaceElevated,
                                        modifier = Modifier.size(72.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Movie,
                                            contentDescription = null,
                                            tint = SaffronPrimary,
                                            modifier = Modifier.padding(20.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = project.title.ifBlank { "मेरी 3D कहानी" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    if (project.logline.isNotBlank()) {
                                        Text(
                                            text = project.logline,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = statusColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = project.statusEnum().labelHi,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        MetaBadge(Icons.Rounded.Schedule, "${project.actualDurationSec}s")
                                        MetaBadge(Icons.Rounded.Face, "${project.characters.size}")
                                        if (project.animatedSceneCount > 0) {
                                            MetaBadge(Icons.Rounded.SlowMotionVideo, "${project.animatedSceneCount}")
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { onDeleteProject(project.id) },
                                    modifier = Modifier.testTag("delete_project_${project.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "कहानी हटाएं",
                                        tint = Color(0xFFFF6B6B)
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

@Composable
private fun MetaBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
