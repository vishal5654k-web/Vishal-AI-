package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.ceil

private const val TAG = "StoryAiRepository"
private const val PRIMARY_TEXT_TIMEOUT_MS = 25_000L
private const val FALLBACK_TEXT_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeneratedStoryboard(
    val title: String,
    val logline: String,
    val moral: String,
    val recommendedMusicMood: MusicMood,
    val characters: List<StoryCharacter>,
    val scenes: List<StoryScene>
)

class StoryAiRepository {

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy short story title in Hindi Devanagari script"),
            "logline" to Schema.string(description = "One sentence Hindi summary of the story"),
            "moral" to Schema.string(description = "Heartwarming moral or takeaway in Hindi Devanagari"),
            "recommendedMusicMood" to Schema.enumeration(
                values = listOf("ADVENTURE", "MAGIC", "HAPPY", "EMOTIONAL", "MYSTERY"),
                description = "Best matching background music mood"
            ),
            "characters" to Schema.array(
                description = "2 to 4 recurring 3D cartoon characters with locked visual descriptions for cross-scene consistency",
                items = Schema.obj(
                    properties = mapOf(
                        "charId" to Schema.string(description = "Short unique slug id like char_1, char_2"),
                        "name" to Schema.string(description = "Character name in Hindi Devanagari"),
                        "role" to Schema.string(description = "Role in Hindi like मुख्य किरदार, दोस्त, दादी"),
                        "ageAndSpecies" to Schema.string(description = "English description: age, gender or animal species"),
                        "faceAndHair" to Schema.string(description = "Detailed LOCKED English description of face shape, eye color, skin/fur tone, hairstyle"),
                        "outfitAndColors" to Schema.string(description = "Detailed LOCKED English description of clothing garments and exact colors"),
                        "signatureProps" to Schema.string(description = "English description of one unforgettable accessory or prop"),
                        "bodyProportions" to Schema.string(description = "English description of stylized 3D proportions and height"),
                        "expressionStyle" to Schema.string(description = "English description of signature facial personality")
                    )
                )
            ),
            "scenes" to Schema.array(
                description = "Sequential storyboard scenes summing exactly to the target duration",
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer(description = "1-based scene number"),
                        "title" to Schema.string(description = "Short scene title in Hindi Devanagari"),
                        "durationSec" to Schema.integer(description = "Scene duration in seconds between 6 and 12"),
                        "narrationHi" to Schema.string(description = "Natural engaging Hindi Devanagari voiceover line readable within durationSec"),
                        "subtitleHi" to Schema.string(description = "Concise Hindi subtitle line (max 10-12 words) matching narration"),
                        "cameraAngle" to Schema.enumeration(
                            values = listOf("WIDE_SHOT", "MEDIUM_SHOT", "MEDIUM_CLOSE_UP", "LOW_ANGLE_HERO", "OVER_SHOULDER"),
                            description = "Cinematic shot framing"
                        ),
                        "settingAndLighting" to Schema.string(description = "Detailed English description of environment, time of day, and lighting mood"),
                        "actionDescription" to Schema.string(description = "Detailed English description of what characters do and their emotion"),
                        "characterIds" to Schema.array(
                            items = Schema.string(),
                            description = "Exact charId strings of characters visible in this scene"
                        ),
                        "veoMotionPrompt" to Schema.string(description = "English cinematic camera and subject motion description for animating this frame")
                    )
                )
            )
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are an award-winning 3D animated storytelling director for Indian audiences (similar to Pixar and Magic Light AI).
            Your job is to transform the user's Hindi, Hinglish, or English story idea/script into:
            1. A heartwarming, tightly paced story with natural Hindi (Devanagari) narration and crisp subtitles.
            2. A LOCKED 3D Character Bible in rich, concrete English so image generation models render the EXACT SAME character face, hair, clothing colors, proportions, and props in every single scene.
            3. A scene-by-scene storyboard whose scene durations sum closely to the user's requested target duration (e.g. 60 seconds = 6 to 8 scenes of 7-10 seconds each).
            
            Strict rules:
            - Keep narrationHi vivid, warm, family-friendly, and short enough to be spoken comfortably in durationSec seconds (~2 words per second in Hindi).
            - Avoid vague descriptions like "nice clothes" or "cute face". Specify EXACT colors, garment cuts, eye shapes, fur/skin tones, hair curls/braids, and signature props in English.
            - Always reuse exact charId values from the characters array inside each scene's characterIds array.
            - Keep visual style consistent and culturally authentic.
            - Never include markdown formatting or commentary outside the JSON schema.
            """.trimIndent()
        )
    }

    private fun buildStoryboardConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = storyboardSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStoryboardModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildStoryboardConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackStoryboardModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildStoryboardConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    // Zero-config 1:1 1K portrait model for reliable character reference sheets
    private val characterPortraitModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    // 16:9 1K widescreen model for storyboard cinematic frames
    private val sceneImageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TEXT_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TEXT_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TEXT_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateStoryboard(
        ideaOrScript: String,
        targetDurationSec: Int,
        style: StoryStyle,
        onProgressText: (String) -> Unit = {}
    ): Result<GeneratedStoryboard> {
        return try {
            val targetScenes = ceil(targetDurationSec / 8.5).toInt().coerceIn(4, 9)
            val prompt = """
                User story idea or script:
                "$ideaOrScript"
                
                Requirements:
                - Target total video duration: $targetDurationSec seconds
                - Target number of scenes: $targetScenes scenes (durations must sum to ~${targetDurationSec}s)
                - Visual 3D style: ${style.labelHi} (${style.stylePromptAnchor})
                - Language for title, logline, moral, role, scene titles, narrationHi, subtitleHi: natural Hindi (Devanagari).
                - Language for character visual consistency attributes, settingAndLighting, actionDescription, veoMotionPrompt: vivid detailed English.
                - Ensure every character has completely distinct colors and silhouette so they never blur together and stay 100% consistent across all scenes.
            """.trimIndent()

            val jsonString = runWithFallback(
                primary = primaryStoryboardModel,
                fallback = fallbackStoryboardModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onProgressText(buffer.toString())
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI से खाली उत्तर मिला। कृपया दोबारा कोशिश करें।"))
            }

            Result.success(parseStoryboardJson(jsonString, style, targetDurationSec))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Storyboard generation timed out", e)
            Result.failure(Exception("कहानी बनाने में समय समाप्त हो गया। कृपया दोबारा प्रयास करें।", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Storyboard generation failed", e)
            Result.failure(e)
        }
    }

    private fun parseStoryboardJson(
        rawJson: String,
        style: StoryStyle,
        targetDurationSec: Int
    ): GeneratedStoryboard {
        val root = JSONObject(rawJson)
        val title = root.optString("title", "जादुई 3D कहानी").ifBlank { "जादुई 3D कहानी" }
        val logline = root.optString("logline", "")
        val moral = root.optString("moral", "")
        val musicMood = MusicMood.fromRaw(root.optString("recommendedMusicMood"))

        val charArray = root.optJSONArray("characters")
        val characters = mutableListOf<StoryCharacter>()
        if (charArray != null) {
            for (i in 0 until charArray.length().coerceAtMost(8)) {
                val obj = charArray.optJSONObject(i) ?: continue
                val charId = obj.optString("charId", "char_${i + 1}").ifBlank { "char_${i + 1}" }
                val name = obj.optString("name", "किरदार ${i + 1}").ifBlank { "किरदार ${i + 1}" }
                val token = CharacterPromptBuilder.createConsistencyToken(name, i)
                val baseChar = StoryCharacter(
                    charId = charId,
                    name = name,
                    role = obj.optString("role", "किरदार"),
                    ageAndSpecies = obj.optString("ageAndSpecies", ""),
                    faceAndHair = obj.optString("faceAndHair", ""),
                    outfitAndColors = obj.optString("outfitAndColors", ""),
                    signatureProps = obj.optString("signatureProps", ""),
                    bodyProportions = obj.optString("bodyProportions", ""),
                    expressionStyle = obj.optString("expressionStyle", ""),
                    consistencyToken = token
                )
                characters.add(
                    baseChar.copy(
                        masterPrompt = CharacterPromptBuilder.buildCharacterMasterPrompt(baseChar, style)
                    )
                )
            }
        }

        val sceneArray = root.optJSONArray("scenes")
        val rawScenes = mutableListOf<StoryScene>()
        if (sceneArray != null) {
            for (i in 0 until sceneArray.length().coerceAtMost(14)) {
                val obj = sceneArray.optJSONObject(i) ?: continue
                val idsJson = obj.optJSONArray("characterIds")
                val charIds = mutableListOf<String>()
                if (idsJson != null) {
                    for (j in 0 until idsJson.length()) {
                        val id = idsJson.optString(j)
                        if (id.isNotBlank() && characters.any { it.charId == id }) {
                            charIds.add(id)
                        }
                    }
                }
                if (charIds.isEmpty() && characters.isNotEmpty() && i == 0) {
                    charIds.add(characters.first().charId)
                }

                val duration = obj.optInt("durationSec", 8).coerceIn(5, 14)
                val baseScene = StoryScene(
                    sceneId = "scene_${i + 1}",
                    sceneNumber = i + 1,
                    title = obj.optString("title", "सीन ${i + 1}").ifBlank { "सीन ${i + 1}" },
                    durationSec = duration,
                    narrationHi = obj.optString("narrationHi", ""),
                    subtitleHi = obj.optString("subtitleHi", "").ifBlank {
                        obj.optString("narrationHi", "").take(90)
                    },
                    cameraAngle = CameraAngle.fromRaw(obj.optString("cameraAngle")).name,
                    settingAndLighting = obj.optString("settingAndLighting", ""),
                    actionDescription = obj.optString("actionDescription", ""),
                    characterIds = charIds,
                    animateWithVeo = false,
                    veoMotionPrompt = obj.optString("veoMotionPrompt", "")
                )
                rawScenes.add(baseScene)
            }
        }

        // Normalize total duration to stay very close to targetDurationSec
        val normalizedScenes = normalizeDurations(rawScenes, targetDurationSec)
        val composedScenes = normalizedScenes.mapIndexed { index, scene ->
            val prev = if (index > 0) normalizedScenes[index - 1] else null
            scene.copy(
                sceneNumber = index + 1,
                visualPrompt = CharacterPromptBuilder.buildSceneImagePrompt(
                    scene = scene,
                    allCharacters = characters,
                    style = style,
                    previousScene = prev,
                    hasAttachedCharacterRefs = false
                ),
                veoMotionPrompt = scene.veoMotionPrompt.ifBlank {
                    CharacterPromptBuilder.buildDefaultVeoMotionPrompt(scene)
                }
            )
        }

        return GeneratedStoryboard(
            title = title,
            logline = logline,
            moral = moral,
            recommendedMusicMood = musicMood,
            characters = characters,
            scenes = composedScenes
        )
    }

    private fun normalizeDurations(scenes: List<StoryScene>, targetSec: Int): List<StoryScene> {
        if (scenes.isEmpty()) return scenes
        val total = scenes.sumOf { it.durationSec }.coerceAtLeast(1)
        if (total in (targetSec - 4)..(targetSec + 4)) return scenes

        val ratio = targetSec.toDouble() / total.toDouble()
        val adjusted = scenes.map { scene ->
            scene.copy(durationSec = (scene.durationSec * ratio).toInt().coerceIn(5, 14))
        }.toMutableList()
        val diff = targetSec - adjusted.sumOf { it.durationSec }
        if (diff != 0 && adjusted.isNotEmpty()) {
            val last = adjusted.last()
            adjusted[adjusted.lastIndex] = last.copy(
                durationSec = (last.durationSec + diff).coerceIn(5, 15)
            )
        }
        return adjusted
    }

    suspend fun generateCharacterPortrait(
        character: StoryCharacter,
        style: StoryStyle
    ): Result<Bitmap> {
        return try {
            val prompt = CharacterPromptBuilder.buildPortraitPrompt(character, style)
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = characterPortraitModel.generateContent(prompt)
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(Exception("मॉडल ने किरदार की इमेज नहीं भेजी।"))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Character portrait timed out", e)
            Result.failure(Exception("किरदार की 3D इमेज बनाने में 60 सेकंड से अधिक समय लगा। कृपया पुनः प्रयास करें।", e))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Image quota exceeded", e)
            Result.failure(Exception("इमेज जनरेशन लिमिट पूरी हो गई है (Blaze प्लान / Quota जांचें)।", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Character portrait generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateSceneImage(
        scene: StoryScene,
        allCharacters: List<StoryCharacter>,
        style: StoryStyle,
        previousScene: StoryScene?,
        characterRefBitmaps: List<Bitmap>
    ): Result<Bitmap> {
        return try {
            val promptText = CharacterPromptBuilder.buildSceneImagePrompt(
                scene = scene,
                allCharacters = allCharacters,
                style = style,
                previousScene = previousScene,
                hasAttachedCharacterRefs = characterRefBitmaps.isNotEmpty()
            )
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = if (characterRefBitmaps.isNotEmpty()) {
                    sceneImageModel.generateContent(
                        content {
                            characterRefBitmaps.take(3).forEach { ref ->
                                image(ref)
                            }
                            text(promptText)
                        }
                    )
                } else {
                    sceneImageModel.generateContent(promptText)
                }
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(Exception("मॉडल ने सीन की 3D फोटो नहीं भेजी।"))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Scene image timed out", e)
            Result.failure(Exception("सीन फोटो बनाने में 60 सेकंड से अधिक समय लगा। कृपया पुनः प्रयास करें।", e))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Scene image quota exceeded", e)
            Result.failure(Exception("इमेज जनरेशन लिमिट पूरी हो गई है (Blaze प्लान / Quota जांचें)।", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Scene image generation failed", e)
            Result.failure(e)
        }
    }
}
