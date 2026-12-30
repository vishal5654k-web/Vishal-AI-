package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StoryStyle(
    val labelHi: String,
    val subtitleHi: String,
    val stylePromptAnchor: String
) {
    PIXAR_3D(
        labelHi = "3D Pixar स्टाइल",
        subtitleHi = "मुलायम लाइटिंग, सिनेमा जैसा लुक",
        stylePromptAnchor = "Stylized 3D animated feature film frame, Pixar and DreamWorks inspired character appeal, rich subsurface scattering skin shading, soft volumetric rim lighting, tactile fabric textures, vivid cinematic color grading, expressive oversized eyes, ultra clean global illumination, 16:9 widescreen framing, zero text, zero watermark, zero logo"
    ),
    FAIRY_TALE(
        labelHi = "जादुई परी कथा",
        subtitleHi = "चमकती रोशनी, सपनों जैसा जंगल",
        stylePromptAnchor = "Whimsical 3D storybook fairytale animation frame, enchanting warm dusk atmosphere, glowing fireflies and golden stardust particles, velvety rounded shapes, painterly depth of field, magical Indian folkloric charm, tactile wood and silk textures, 16:9 widescreen composition, zero text, zero watermark, zero logo"
    ),
    CARTOON_BRIGHT(
        labelHi = "चटपटा कार्टून",
        subtitleHi = "रंगीन, बच्चों का पसंदीदा",
        stylePromptAnchor = "Bright cheerful 3D kids cartoon animation frame, crisp vibrant color palette, bouncy rounded clay-like stylized proportions, warm daylight soft shadows, playful expressive poses, clean uncluttered storybook backgrounds, 16:9 widescreen framing, zero text, zero watermark, zero logo"
    );

    companion object {
        fun fromRaw(raw: String?): StoryStyle =
            entries.firstOrNull { it.name == raw } ?: PIXAR_3D
    }
}

enum class MusicMood(val labelHi: String, val descriptionHi: String) {
    ADVENTURE("रोमांचक", "जोशीली यात्रा और खोज की धुन"),
    MAGIC("जादुई", "चमकती घंटियाँ और परी-कथा संगीत"),
    HAPPY("खुशमिज़ाज", "हल्की और मज़ेदार कार्टून धुन"),
    EMOTIONAL("भावुक", "दिल छूने वाला कोमल संगीत"),
    MYSTERY("रहस्यमयी", "हल्का सस्पेंस और जिज्ञासा");

    companion object {
        fun fromRaw(raw: String?): MusicMood =
            entries.firstOrNull { it.name == raw } ?: MAGIC
    }
}

enum class SubtitleStyle(val labelHi: String) {
    CINEMA_BAR("सिनेमा पट्टी"),
    YELLOW_BOLD("पीला कैप्शन"),
    MINIMAL_BOX("साफ़ बॉक्स");

    companion object {
        fun fromRaw(raw: String?): SubtitleStyle =
            entries.firstOrNull { it.name == raw } ?: CINEMA_BAR
    }
}

enum class CameraAngle(val labelHi: String, val promptDirective: String) {
    WIDE_SHOT(
        labelHi = "वाइड शॉट",
        promptDirective = "Wide establishing cinematic shot showing full environment and character placement"
    ),
    MEDIUM_SHOT(
        labelHi = "मीडियम शॉट",
        promptDirective = "Medium waist-up shot capturing body posture, costume details, and natural interaction"
    ),
    MEDIUM_CLOSE_UP(
        labelHi = "क्लोज़-अप",
        promptDirective = "Expressive medium close-up highlighting facial emotion, sparkling eyes, and rim light"
    ),
    LOW_ANGLE_HERO(
        labelHi = "हीरो एंगल",
        promptDirective = "Subtle low-angle hero perspective creating wonder and cinematic depth"
    ),
    OVER_SHOULDER(
        labelHi = "ओवर-शोल्डर",
        promptDirective = "Over-the-shoulder storytelling shot leading the viewer's eye toward the focal point"
    );

    companion object {
        fun fromRaw(raw: String?): CameraAngle =
            entries.firstOrNull { it.name == raw } ?: MEDIUM_SHOT
    }
}

enum class ProjectStatus(val labelHi: String) {
    DRAFT("ड्राफ्ट"),
    STORYBOARD_READY("Storyboard तैयार"),
    EXPORTED("MP4 सेव हुआ");

    companion object {
        fun fromRaw(raw: String?): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class StoryCharacter(
    val charId: String = "",
    val name: String = "",
    val role: String = "",
    val ageAndSpecies: String = "",
    val faceAndHair: String = "",
    val outfitAndColors: String = "",
    val signatureProps: String = "",
    val bodyProportions: String = "",
    val expressionStyle: String = "",
    val consistencyToken: String = "",
    val masterPrompt: String = "",
    val portraitFileName: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "charId" to charId.take(64),
        "name" to name.take(120),
        "role" to role.take(120),
        "ageAndSpecies" to ageAndSpecies.take(160),
        "faceAndHair" to faceAndHair.take(400),
        "outfitAndColors" to outfitAndColors.take(400),
        "signatureProps" to signatureProps.take(300),
        "bodyProportions" to bodyProportions.take(250),
        "expressionStyle" to expressionStyle.take(250),
        "consistencyToken" to consistencyToken.take(64),
        "masterPrompt" to masterPrompt.take(1200),
        "portraitFileName" to portraitFileName.take(240)
    )

    companion object {
        fun fromMap(map: Map<*, *>): StoryCharacter = StoryCharacter(
            charId = (map["charId"] as? String).orEmpty(),
            name = (map["name"] as? String).orEmpty(),
            role = (map["role"] as? String).orEmpty(),
            ageAndSpecies = (map["ageAndSpecies"] as? String).orEmpty(),
            faceAndHair = (map["faceAndHair"] as? String).orEmpty(),
            outfitAndColors = (map["outfitAndColors"] as? String).orEmpty(),
            signatureProps = (map["signatureProps"] as? String).orEmpty(),
            bodyProportions = (map["bodyProportions"] as? String).orEmpty(),
            expressionStyle = (map["expressionStyle"] as? String).orEmpty(),
            consistencyToken = (map["consistencyToken"] as? String).orEmpty(),
            masterPrompt = (map["masterPrompt"] as? String).orEmpty(),
            portraitFileName = (map["portraitFileName"] as? String).orEmpty()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class StoryScene(
    val sceneId: String = "",
    val sceneNumber: Int = 1,
    val title: String = "",
    val durationSec: Int = 8,
    val narrationHi: String = "",
    val subtitleHi: String = "",
    val cameraAngle: String = CameraAngle.MEDIUM_SHOT.name,
    val settingAndLighting: String = "",
    val actionDescription: String = "",
    val characterIds: List<String> = emptyList(),
    val visualPrompt: String = "",
    val animateWithVeo: Boolean = false,
    val veoMotionPrompt: String = "",
    val imageFileName: String = ""
) {
    fun cameraEnum(): CameraAngle = CameraAngle.fromRaw(cameraAngle)

    fun toMap(): Map<String, Any> = mapOf(
        "sceneId" to sceneId.take(64),
        "sceneNumber" to sceneNumber,
        "title" to title.take(160),
        "durationSec" to durationSec.coerceIn(4, 20),
        "narrationHi" to narrationHi.take(800),
        "subtitleHi" to subtitleHi.take(240),
        "cameraAngle" to CameraAngle.fromRaw(cameraAngle).name,
        "settingAndLighting" to settingAndLighting.take(500),
        "actionDescription" to actionDescription.take(600),
        "characterIds" to characterIds.take(8).map { it.take(64) },
        "visualPrompt" to visualPrompt.take(1600),
        "animateWithVeo" to animateWithVeo,
        "veoMotionPrompt" to veoMotionPrompt.take(600),
        "imageFileName" to imageFileName.take(240)
    )

    companion object {
        fun fromMap(map: Map<*, *>): StoryScene {
            val rawCharIds = (map["characterIds"] as? List<*>)
                ?.mapNotNull { it as? String }
                ?: emptyList()
            return StoryScene(
                sceneId = (map["sceneId"] as? String).orEmpty(),
                sceneNumber = (map["sceneNumber"] as? Number)?.toInt() ?: 1,
                title = (map["title"] as? String).orEmpty(),
                durationSec = (map["durationSec"] as? Number)?.toInt()?.coerceIn(4, 20) ?: 8,
                narrationHi = (map["narrationHi"] as? String).orEmpty(),
                subtitleHi = (map["subtitleHi"] as? String).orEmpty(),
                cameraAngle = (map["cameraAngle"] as? String) ?: CameraAngle.MEDIUM_SHOT.name,
                settingAndLighting = (map["settingAndLighting"] as? String).orEmpty(),
                actionDescription = (map["actionDescription"] as? String).orEmpty(),
                characterIds = rawCharIds,
                visualPrompt = (map["visualPrompt"] as? String).orEmpty(),
                animateWithVeo = (map["animateWithVeo"] as? Boolean) ?: false,
                veoMotionPrompt = (map["veoMotionPrompt"] as? String).orEmpty(),
                imageFileName = (map["imageFileName"] as? String).orEmpty()
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class StoryProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val scriptInput: String = "",
    val logline: String = "",
    val moral: String = "",
    val style: String = StoryStyle.PIXAR_3D.name,
    val targetDurationSec: Int = 60,
    val musicMood: String = MusicMood.MAGIC.name,
    val musicEnabled: Boolean = true,
    val musicVolume: Double = 0.25,
    val voiceEnabled: Boolean = true,
    val voiceSpeed: Double = 1.0,
    val voicePitch: Double = 1.0,
    val subtitlesEnabled: Boolean = true,
    val subtitleStyle: String = SubtitleStyle.CINEMA_BAR.name,
    val status: String = ProjectStatus.DRAFT.name,
    val characters: List<StoryCharacter> = emptyList(),
    val scenes: List<StoryScene> = emptyList(),
    val lastExportFileName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun styleEnum(): StoryStyle = StoryStyle.fromRaw(style)
    fun musicMoodEnum(): MusicMood = MusicMood.fromRaw(musicMood)
    fun subtitleStyleEnum(): SubtitleStyle = SubtitleStyle.fromRaw(subtitleStyle)
    fun statusEnum(): ProjectStatus = ProjectStatus.fromRaw(status)

    val actualDurationSec: Int
        get() = scenes.sumOf { it.durationSec }

    val animatedSceneCount: Int
        get() = scenes.count { it.animateWithVeo }
}
