package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CostEstimator
import com.example.data.StoryStyle
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TealSecondary

private data class StarterIdea(val label: String, val script: String)

private val STARTER_IDEAS = listOf(
    StarterIdea(
        label = "जादुई आम का पेड़",
        script = "एक छोटे से गाँव में आरव नाम के 8 साल के बच्चे को जंगल में एक चमकता हुआ जादुई आम का पेड़ मिलता है। जब वह अपनी पहली सुनहरी आम को भूखे बूढ़े दादा के साथ बाँटता है, तो पूरा पेड़ रोशनी से चमक उठता है और गाँव में खुशियाँ लौट आती हैं।"
    ),
    StarterIdea(
        label = "नन्हे रॉकेट की चाँद यात्रा",
        script = "मीरा और उसका छोटा नीला रोबोट टिंकू कार्डबोर्ड से एक खिलौना रॉकेट बनाते हैं। रात को एक टूटता तारा उस रॉकेट को असली जादुई यान बना देता है और दोनों चाँद के चमकते झरने की सैर पर निकल पड़ते हैं।"
    ),
    StarterIdea(
        label = "चालाक लोमड़ी और प्यारी चिड़िया",
        script = "सुनहरे जंगल में एक चालाक लोमड़ी को नन्हीं गौरैया की सुंदर बांसुरी मिल जाती है। जब जंगल के सभी जानवर उदास होते हैं, तो लोमड़ी अपनी गलती मानकर बांसुरी लौटा देती है और दोनों मिलकर मधुर संगीत से पूरा जंगल जगा देते हैं।"
    )
)

@Composable
fun CreateStoryScreen(
    uiState: StudioUiState,
    onScriptChange: (String) -> Unit,
    onDurationChange: (Int) -> Unit,
    onStyleChange: (StoryStyle) -> Unit,
    onGenerateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val costEstimate = remember(uiState.draftDurationSec) {
        CostEstimator.estimateFromDuration(
            targetDurationSec = uiState.draftDurationSec,
            estimatedCharacters = 2,
            includeVeoForAll = false
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .aspectRatio(16f / 7.5f)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                val preview = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_studio_hero_1798533519500)
                } else null
                AsyncImage(
                    model = R.drawable.img_studio_hero_1798533519500,
                    contentDescription = "Vishal AI studio banner",
                    placeholder = preview,
                    error = preview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(StudioObsidian.copy(alpha = 0.88f), Color.Transparent)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp)
                        .fillMaxWidth(0.75f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = TealSecondary.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "1-मिनट MVP वर्ज़न",
                            style = MaterialTheme.typography.labelSmall,
                            color = TealSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "अपनी कहानी को 3D मूवी में बदलें",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "लॉक किए हुए किरदार, हिंदी आवाज़ व MP4",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFDCD9F0)
                    )
                }
            }
        }

        // Script / Idea input card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "1. आइडिया या स्क्रिप्ट लिखें",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "हिंदी, Hinglish या English में लिखें — AI हिंदी कहानी और Storyboard बना देगा।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.draftScript,
                        onValueChange = onScriptChange,
                        placeholder = {
                            Text(
                                "उदा: एक छोटे बच्चे को जंगल में जादुई आम का पेड़ मिलता है...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SaffronPrimary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedContainerColor = StudioSurfaceElevated,
                            unfocusedContainerColor = StudioSurfaceElevated
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("story_script_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "तैयार उदाहरण आज़माएं:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(STARTER_IDEAS) { idea ->
                            SuggestionChip(
                                onClick = { onScriptChange(idea.script) },
                                label = {
                                    Text(
                                        idea.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = StudioSurfaceElevated,
                                    labelColor = SaffronPrimary
                                ),
                                border = BorderStroke(1.dp, SaffronPrimary.copy(alpha = 0.35f))
                            )
                        }
                    }
                }
            }
        }

        // Duration selector (1-minute MVP focus)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = TealSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "2. वीडियो की लंबाई चुनें",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(30 to "30 सेकंड", 45 to "45 सेकंड", 60 to "1 मिनट").forEach { (sec, label) ->
                            val selected = uiState.draftDurationSec == sec
                            FilterChip(
                                selected = selected,
                                onClick = { onDurationChange(sec) },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SaffronPrimary,
                                    selectedLabelColor = StudioObsidian,
                                    selectedLeadingIconColor = StudioObsidian,
                                    containerColor = StudioSurfaceElevated
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("duration_chip_$sec")
                            )
                        }
                    }
                }
            }
        }

        // Visual Style picker
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Text(
                    text = "3. 3D कार्टून स्टाइल चुनें",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(StoryStyle.entries) { style ->
                        val selected = uiState.draftStyle == style
                        val drawableRes = when (style) {
                            StoryStyle.PIXAR_3D -> R.drawable.img_style_pixar_1798533520185
                            StoryStyle.FAIRY_TALE -> R.drawable.img_style_fairy_1798533521788
                            StoryStyle.CARTOON_BRIGHT -> R.drawable.img_studio_hero_1798533519500
                        }
                        val preview = if (LocalInspectionMode.current) painterResource(drawableRes) else null

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) SaffronPrimary.copy(alpha = 0.14f) else StudioSurface,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) SaffronPrimary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .width(188.dp)
                                .clickable { onStyleChange(style) }
                                .testTag("style_card_${style.name.lowercase()}")
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 3f)
                                ) {
                                    AsyncImage(
                                        model = drawableRes,
                                        contentDescription = style.labelHi,
                                        placeholder = preview,
                                        error = preview,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = SaffronPrimary,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .size(22.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = style.labelHi,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) SaffronPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = style.subtitleHi,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pre-generation Cost Estimate Card
        item {
            CostEstimateCard(
                breakdown = costEstimate,
                title = "4. अनुमानित खर्च (${uiState.draftDurationSec}s वीडियो)",
                noteHi = "पहले सिर्फ़ Storyboard (${com.example.data.CostBreakdown.formatInr(com.example.data.CostBreakdown.STORYBOARD_GEN_USD)}) बनेगा। 3D फोटो और Animate चुनने पर ही अतिरिक्त खर्च जुड़ेगा।",
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            )
        }

        // Primary CTA button
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = onGenerateClick,
                    enabled = !uiState.isGeneratingStoryboard,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SaffronPrimary,
                        contentColor = StudioObsidian
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("generate_storyboard_button")
                ) {
                    if (uiState.isGeneratingStoryboard) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = StudioObsidian,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "AI Storyboard बना रहा है...",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "कहानी और Storyboard बनाएं",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                if (uiState.isGeneratingStoryboard && uiState.storyboardProgressText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = uiState.storyboardProgressText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TealSecondary
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
