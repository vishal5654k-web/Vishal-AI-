package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CostBreakdown
import com.example.data.StoryCharacter
import com.example.data.StoryMediaStore
import com.example.data.StoryProject
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TealSecondary

@Composable
fun CharactersSection(
    project: StoryProject,
    generatingCharacterId: String?,
    isBusy: Boolean,
    mediaStore: StoryMediaStore,
    imageRevision: Int,
    onGeneratePortrait: (String) -> Unit,
    onSaveCharacter: (StoryCharacter) -> Unit,
    onAddCharacter: (name: String, role: String, faceAndHair: String, outfitAndColors: String, props: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var editingChar by remember { mutableStateOf<StoryCharacter?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = TealSecondary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, TealSecondary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = TealSecondary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "एक जैसे किरदार लॉक हैं",
                            style = MaterialTheme.typography.titleSmall,
                            color = TealSecondary
                        )
                        Text(
                            text = "हर किरदार का पोर्ट्रेट बनाएं — सीन बनाते समय ऐप उसे रेफरेंस इमेज की तरह भेजता है ताकि चेहरा व कपड़े हर सीन में वही रहें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        items(project.characters, key = { it.charId }) { character ->
            val isGeneratingThis = generatingCharacterId == character.charId
            val hasPortrait = character.portraitFileName.isNotBlank() &&
                mediaStore.getFile(project.id, character.portraitFileName) != null

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .testTag("character_card_${character.charId}")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            when {
                                isGeneratingThis -> {
                                    ShimmerBox("3D बन रहा है...", Modifier.fillMaxSize())
                                }
                                hasPortrait -> {
                                    LocalFileImage(
                                        mediaStore = mediaStore,
                                        projectId = project.id,
                                        fileName = character.portraitFileName,
                                        revision = imageRevision,
                                        contentDescription = character.name,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    Surface(
                                        color = StudioSurfaceElevated,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.Face,
                                                contentDescription = null,
                                                tint = SaffronPrimary,
                                                modifier = Modifier.size(38.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = character.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = character.role.ifBlank { "मुख्य किरदार" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SaffronPrimary
                                    )
                                }
                                IconButton(onClick = { editingChar = character }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "किरदार Edit करें")
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = StudioSurfaceElevated
                            ) {
                                Text(
                                    text = "ID: ${character.consistencyToken.ifBlank { character.charId }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TealSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    if (character.faceAndHair.isNotBlank()) {
                        TraitLine("चेहरा व बाल:", character.faceAndHair)
                    }
                    if (character.outfitAndColors.isNotBlank()) {
                        TraitLine("कपड़े व रंग:", character.outfitAndColors)
                    }
                    if (character.signatureProps.isNotBlank()) {
                        TraitLine("पहचान प्रॉप्स:", character.signatureProps)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onGeneratePortrait(character.charId) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SaffronPrimary,
                                contentColor = StudioObsidian
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gen_portrait_${character.charId}")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (hasPortrait) "फिर से बनाएं (${CostBreakdown.formatInr(CostBreakdown.IMAGE_GEN_UNIT_USD)})"
                                else "3D पोर्ट्रेट (${CostBreakdown.formatInr(CostBreakdown.IMAGE_GEN_UNIT_USD)})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(character.masterPrompt))
                                onShowMessage("किरदार का लॉक प्रॉम्प्ट कॉपी हो गया।")
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "प्रॉम्प्ट कॉपी", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .height(48.dp)
                    .testTag("add_character_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("नया किरदार जोड़ें")
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    editingChar?.let { char ->
        CharacterEditorDialog(
            initial = char,
            onSave = { updated ->
                onSaveCharacter(updated)
                editingChar = null
            },
            onDismiss = { editingChar = null }
        )
    }

    if (showAddDialog) {
        AddCharacterDialog(
            onAdd = { n, r, f, o, p ->
                onAddCharacter(n, r, f, o, p)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun TraitLine(label: String, value: String) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = "$label ",
            style = MaterialTheme.typography.labelSmall,
            color = SaffronPrimary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CharacterEditorDialog(
    initial: StoryCharacter,
    onSave: (StoryCharacter) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var role by remember { mutableStateOf(initial.role) }
    var faceAndHair by remember { mutableStateOf(initial.faceAndHair) }
    var outfit by remember { mutableStateOf(initial.outfitAndColors) }
    var props by remember { mutableStateOf(initial.signatureProps) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("किरदार Edit करें (लॉक प्रॉम्प्ट)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("नाम (हिंदी)") })
                OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("भूमिका") })
                OutlinedTextField(
                    value = faceAndHair,
                    onValueChange = { faceAndHair = it },
                    label = { Text("चेहरा व बाल (English में बेहतर)") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = outfit,
                    onValueChange = { outfit = it },
                    label = { Text("कपड़े व exact रंग") },
                    minLines = 2
                )
                OutlinedTextField(
                    value = props,
                    onValueChange = { props = it },
                    label = { Text("खास वस्तु / Props") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim().ifBlank { initial.name },
                            role = role.trim(),
                            faceAndHair = faceAndHair.trim(),
                            outfitAndColors = outfit.trim(),
                            signatureProps = props.trim()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = StudioObsidian)
            ) { Text("सेव व सभी सीन अपडेट") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("बंद करें") }
        }
    )
}

@Composable
private fun AddCharacterDialog(
    onAdd: (name: String, role: String, faceAndHair: String, outfitAndColors: String, props: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("दोस्त") }
    var face by remember { mutableStateOf("") }
    var outfit by remember { mutableStateOf("") }
    var props by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("नया 3D किरदार जोड़ें") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("नाम") })
                OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("भूमिका") })
                OutlinedTextField(value = face, onValueChange = { face = it }, label = { Text("चेहरा व बाल") })
                OutlinedTextField(value = outfit, onValueChange = { outfit = it }, label = { Text("कपड़े व रंग") })
                OutlinedTextField(value = props, onValueChange = { props = it }, label = { Text("खास प्रॉप्स") })
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, role, face, outfit, props) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary, contentColor = StudioObsidian)
            ) { Text("जोड़ें") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}
