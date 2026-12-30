package com.example.ui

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CameraAngle
import com.example.data.CostBreakdown
import com.example.data.CostEstimator
import com.example.data.StoryMediaStore
import com.example.data.StoryProject
import com.example.data.StoryScene
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TealSecondary

@Composable
fun StoryboardSection(
    project: StoryProject,
    generatingSceneId: String?,
    isBatchGenerating: Boolean,
    batchProgressLabel: String,
    mediaStore: StoryMediaStore,
    imageRevision: Int,
    onGenerateSceneImage: (String) -> Unit,
    onGenerateAllMissing: () -> Unit,
    onToggleAnimate: (String) -> Unit,
    onSaveScene: (StoryScene) -> Unit,
    onAddSceneAfter: (Int) -> Unit,
    onDeleteScene: (String) -> Unit,
    onPreviewNarration: (String) -> Unit
) {
    var editingScene by remember { mutableStateOf<StoryScene?>(null) }
    var showBatchCostDialog by remember { mutableStateOf(false) }

    val pendingCost = remember(project) {
        CostEstimator.estimateForProject(project, onlyPendingAssets = true)
    }
    val hasMissingAssets = pendingCost.pendingSceneImages > 0 || pendingCost.pendingCharacterPortraits > 0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Batch generate bar + live cost summary
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = StudioSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${project.scenes.size} सीन • कुल ${project.actualDurationSec} सेकंड",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Animate चालू: ${project.animatedSceneCount} सीन • बाकी फोटो: ${pendingCost.pendingSceneImages}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hasMissingAssets) {
                            Button(
                                onClick = { showBatchCostDialog = true },
                                enabled = !isBatchGenerating && generatingSceneId == null,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SaffronPrimary,
                                    contentColor = StudioObsidian
                                ),
                                modifier = Modifier.testTag("generate_all_scenes_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("सभी फोटो बनाएं", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }

                    if (isBatchGenerating) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp)),
                            color = SaffronPrimary,
                            trackColor = StudioSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = batchProgressLabel.ifBlank { "3D इमेज बन रही हैं..." },
                            style = MaterialTheme.typography.bodySmall,
                            color = TealSecondary
                        )
                    }
                }
            }
        }

        itemsIndexed(project.scenes, key = { _, scene -> scene.sceneId }) { index, scene ->
            val isGeneratingThis = generatingSceneId == scene.sceneId
            val hasImage = scene.imageFileName.isNotBlank() &&
                mediaStore.getFile(project.id, scene.imageFileName) != null

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioSurface,
                border = BorderStroke(
                    width = if (scene.animateWithVeo) 1.5.dp else 1.dp,
                    color = if (scene.animateWithVeo) TealSecondary.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .testTag("scene_card_${scene.sceneNumber}")
            ) {
                Column {
                    // 16:9 3D scene image preview area
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    ) {
                        when {
                            isGeneratingThis -> {
                                ShimmerBox("3D सीन ${scene.sceneNumber} बन रहा है (30-60s)...", Modifier.fillMaxSize())
                            }
                            hasImage -> {
                                LocalFileImage(
                                    mediaStore = mediaStore,
                                    projectId = project.id,
                                    fileName = scene.imageFileName,
                                    revision = imageRevision,
                                    contentDescription = scene.title,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFF1A1A2F), Color(0xFF281D31))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            Icons.Rounded.MovieFilter,
                                            contentDescription = null,
                                            tint = SaffronPrimary.copy(alpha = 0.75f),
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "सीन ${scene.sceneNumber} की 3D फोटो अभी नहीं बनी",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Top badges overlay
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = StudioObsidian.copy(alpha = 0.8f)
                            ) {
                                Text(
                                    text = "सीन ${scene.sceneNumber} • ${scene.durationSec}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SaffronPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = StudioObsidian.copy(alpha = 0.8f)
                            ) {
                                Text(
                                    text = scene.cameraEnum().labelHi,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Subtitle preview strip at bottom of frame
                        if (scene.subtitleHi.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.68f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = scene.subtitleHi,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    maxLines = 2
                                )
                            }
                        }
                    }

                    // Scene details + controls
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = scene.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onPreviewNarration(scene.narrationHi) }) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = "हिंदी आवाज़ सुनें", tint = TealSecondary)
                            }
                            IconButton(onClick = { editingScene = scene }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "सीन Edit करें", tint = SaffronPrimary)
                            }
                            IconButton(onClick = { onDeleteScene(scene.sceneId) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "सीन हटाएं", tint = Color(0xFFFF6B6B))
                            }
                        }

                        Text(
                            text = scene.narrationHi,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (scene.characterIds.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                scene.characterIds.forEach { cid ->
                                    val name = project.characters.firstOrNull { it.charId == cid }?.name ?: cid
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = TealSecondary.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TealSecondary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Animate (Veo) toggle row
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StudioSurfaceElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        Icons.Rounded.SlowMotionVideo,
                                        contentDescription = null,
                                        tint = if (scene.animateWithVeo) TealSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Animate (Veo मोशन क्लिप)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (scene.animateWithVeo) TealSecondary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "अनुमानित ${CostBreakdown.formatInr(CostBreakdown.VEO_CLIP_ESTIMATE_USD)} • MP4 में स्मूद कैमरा मोशन",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = scene.animateWithVeo,
                                    onCheckedChange = { onToggleAnimate(scene.sceneId) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = StudioObsidian,
                                        checkedTrackColor = TealSecondary
                                    ),
                                    modifier = Modifier.testTag("animate_switch_${scene.sceneNumber}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onGenerateSceneImage(scene.sceneId) },
                                enabled = !isBatchGenerating && generatingSceneId == null,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SaffronPrimary,
                                    contentColor = StudioObsidian
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gen_scene_image_${scene.sceneNumber}")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (hasImage) "3D फोटो फिर से बनाएं"
                                    else "3D फोटो बनाएं (${CostBreakdown.formatInr(CostBreakdown.IMAGE_GEN_UNIT_USD)})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            OutlinedButton(
                                onClick = { onAddSceneAfter(index) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "अगला सीन जोड़ें", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    editingScene?.let { scene ->
        SceneEditorDialog(
            initial = scene,
            allCharacters = project.characters,
            onSave = { updated ->
                onSaveScene(updated)
                editingScene = null
            },
            onDismiss = { editingScene = null }
        )
    }

    if (showBatchCostDialog) {
        CostConfirmDialog(
            title = "सभी 3D फोटो बनाएं",
            breakdown = pendingCost,
            confirmLabel = "हाँ, बनाना शुरू करें",
            onConfirm = {
                showBatchCostDialog = false
                onGenerateAllMissing()
            },
            onDismiss = { showBatchCostDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SceneEditorDialog(
    initial: StoryScene,
    allCharacters: List<com.example.data.StoryCharacter>,
    onSave: (StoryScene) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var narration by remember { mutableStateOf(initial.narrationHi) }
    var subtitle by remember { mutableStateOf(initial.subtitleHi) }
    var setting by remember { mutableStateOf(initial.settingAndLighting) }
    var action by remember { mutableStateOf(initial.actionDescription) }
    var veoMotion by remember { mutableStateOf(initial.veoMotionPrompt) }
    var camera by remember { mutableStateOf(initial.cameraEnum()) }
    var duration by remember { mutableFloatStateOf(initial.durationSec.toFloat()) }
    var selectedCharIds by remember { mutableStateOf(initial.characterIds.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("सीन ${initial.sceneNumber} Edit करें") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("सीन का शीर्षक") })
                OutlinedTextField(
                    value = narration,
                    onValueChange = { narration = it },
                    label = { Text("हिंदी आवाज़ (Narration)") },
                    minLines = 3
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("हिंदी Subtitle (छोटी लाइन)") },
                    minLines = 2
                )

                Text("लंबाई: ${duration.toInt()} सेकंड", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = duration,
                    onValueChange = { duration = it },
                    valueRange = 5f..14f,
                    steps = 8
                )

                Text("कैमरा एंगल", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CameraAngle.entries.forEach { angle ->
                        FilterChip(
                            selected = camera == angle,
                            onClick = { camera = angle },
                            label = { Text(angle.labelHi, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SaffronPrimary,
                                selectedLabelColor = StudioObsidian
                            )
                        )
                    }
                }

                if (allCharacters.isNotEmpty()) {
                    Text("इस सीन में दिखने वाले किरदार (लॉक रहेंगे)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        allCharacters.forEach { ch ->
                            val checked = ch.charId in selectedCharIds
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    selectedCharIds = if (checked) selectedCharIds - ch.charId
                                    else selectedCharIds + ch.charId
                                },
                                label = { Text(ch.name, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TealSecondary,
                                    selectedLabelColor = StudioObsidian
                                )
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = setting,
                    onValueChange = { setting = it },
                    label = { Text("माहौल व लाइटिंग (English)") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = action,
                    onValueChange = { action = it },
                    label = { Text("किरदार क्या कर रहा है (Action)") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = veoMotion,
                    onValueChange = { veoMotion = it },
                    label = { Text("Veo Motion प्रॉम्प्ट") },
                    minLines = 2
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            title = title.trim().ifBlank { initial.title },
                            narrationHi = narration.trim(),
                            subtitleHi = subtitle.trim(),
                            durationSec = duration.toInt().coerceIn(5, 14),
                            cameraAngle = camera.name,
                            characterIds = selectedCharIds.toList(),
                            settingAndLighting = setting.trim(),
                            actionDescription = action.trim(),
                            veoMotionPrompt = veoMotion.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = StudioObsidian)
            ) { Text("सीन सेव करें") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("बंद करें") }
        }
    )
}
