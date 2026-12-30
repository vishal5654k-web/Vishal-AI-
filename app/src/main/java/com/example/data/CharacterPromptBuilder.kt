package com.example.data

/**
 * Deterministic prompt-engineering engine that guarantees 3D cartoon characters
 * maintain consistent face, hair, clothing colors, proportions, and signature props
 * across every generated storyboard frame and reference sheet.
 */
object CharacterPromptBuilder {

    /**
     * Generates a compact stable visual token like `ARAV-SAFFRON-01`
     * used as an identity anchor across all scenes referencing the character.
     */
    fun createConsistencyToken(name: String, index: Int): String {
        val clean = name
            .uppercase()
            .replace(Regex("[^A-Z0-9]"), "")
            .take(8)
            .ifBlank { "CHAR" }
        val suffix = (index + 1).toString().padStart(2, '0')
        return "${clean}_${suffix}_LOCK"
    }

    /**
     * Builds the canonical Character Master Prompt used both to render the
     * character's reference turnaround portrait and to lock identity inside scene prompts.
     */
    fun buildCharacterMasterPrompt(
        character: StoryCharacter,
        style: StoryStyle
    ): String {
        val token = character.consistencyToken.ifBlank { createConsistencyToken(character.name, 0) }
        return buildString {
            append("[CHARACTER_ID: ").append(token).append("] ")
            append(character.name.ifBlank { "Main Character" })
            if (character.ageAndSpecies.isNotBlank()) {
                append(", ").append(character.ageAndSpecies.trim())
            }
            if (character.bodyProportions.isNotBlank()) {
                append(". Proportions: ").append(character.bodyProportions.trim())
            }
            if (character.faceAndHair.isNotBlank()) {
                append(". Face & Hair (LOCKED): ").append(character.faceAndHair.trim())
            }
            if (character.outfitAndColors.isNotBlank()) {
                append(". Outfit & Exact Colors (LOCKED): ").append(character.outfitAndColors.trim())
            }
            if (character.signatureProps.isNotBlank()) {
                append(". Signature Props: ").append(character.signatureProps.trim())
            }
            if (character.expressionStyle.isNotBlank()) {
                append(". Expression: ").append(character.expressionStyle.trim())
            }
            append(". Style Anchor: ").append(style.stylePromptAnchor)
        }.trim()
    }

    /**
     * Builds the character reference portrait prompt (square 1:1 studio turntable shot)
     * ideal for multimodal image-to-image consistency reference in later scenes.
     */
    fun buildPortraitPrompt(
        character: StoryCharacter,
        style: StoryStyle
    ): String {
        val lockedBlock = character.masterPrompt.ifBlank {
            buildCharacterMasterPrompt(character, style)
        }
        return buildString {
            append("Clean studio 3D character reference portrait, full upper-body centered front 3/4 view, ")
            append("neutral soft warm studio backdrop so face, hair, and outfit colors read unmistakably clearly. ")
            append(lockedBlock)
            append(". Crisp rim lighting, balanced friendly posture, no background clutter, no text, no watermark.")
        }
    }

    /**
     * Builds the final consistent 3D image prompt for a storyboard scene by injecting:
     * 1. Locked global 3D style anchor
     * 2. Verbatim locked Character Anchor Blocks for every character appearing in the scene
     * 3. Shot composition & camera angle directive
     * 4. Environment, lighting, and continuity note from the previous scene
     * 5. Specific action and framing description
     */
    fun buildSceneImagePrompt(
        scene: StoryScene,
        allCharacters: List<StoryCharacter>,
        style: StoryStyle,
        previousScene: StoryScene? = null,
        hasAttachedCharacterRefs: Boolean = false
    ): String {
        val matchedCharacters = scene.characterIds.mapNotNull { id ->
            allCharacters.firstOrNull { it.charId == id }
        }

        return buildString {
            append(style.stylePromptAnchor).append(". ")

            if (hasAttachedCharacterRefs && matchedCharacters.isNotEmpty()) {
                append("REFERENCE CONSISTENCY RULE: Match the exact face, hairstyle, skin/fur tone, ")
                append("clothing colors, accessories, and body proportions shown in the attached character ")
                append("reference portrait(s). Do not alter any outfit colors or facial traits. ")
            }

            if (matchedCharacters.isNotEmpty()) {
                append("CHARACTERS IN THIS SCENE (STRICT IDENTITY LOCK — KEEP IDENTICAL TO ALL OTHER SCENES): ")
                matchedCharacters.forEachIndexed { idx, character ->
                    if (idx > 0) append(" | ")
                    val token = character.consistencyToken.ifBlank {
                        createConsistencyToken(character.name, idx)
                    }
                    append("[").append(token).append(": ")
                    append(character.name)
                    if (character.ageAndSpecies.isNotBlank()) append(", ${character.ageAndSpecies}")
                    if (character.faceAndHair.isNotBlank()) append(", face/hair: ${character.faceAndHair}")
                    if (character.outfitAndColors.isNotBlank()) append(", wearing EXACTLY ${character.outfitAndColors}")
                    if (character.signatureProps.isNotBlank()) append(", with ${character.signatureProps}")
                    if (character.bodyProportions.isNotBlank()) append(", proportions: ${character.bodyProportions}")
                    append("]")
                }
                append(". ")
            }

            append("CAMERA & FRAMING: ").append(scene.cameraEnum().promptDirective).append(". ")

            if (scene.settingAndLighting.isNotBlank()) {
                append("ENVIRONMENT & LIGHTING: ").append(scene.settingAndLighting.trim()).append(". ")
            }

            if (previousScene != null && previousScene.settingAndLighting.isNotBlank()) {
                append("CONTINUITY: Keep visual color grading and world design cohesive with the previous scene (")
                append(previousScene.settingAndLighting.take(110).trim())
                append("). ")
            }

            if (scene.actionDescription.isNotBlank()) {
                append("ACTION: ").append(scene.actionDescription.trim()).append(". ")
            } else if (scene.visualPrompt.isNotBlank()) {
                append("SCENE DETAIL: ").append(scene.visualPrompt.trim()).append(". ")
            }

            if (scene.narrationHi.isNotBlank()) {
                append("EMOTIONAL STORY BEAT: ").append(scene.title.ifBlank { "Story moment" }).append(". ")
            }

            append("Cinematic 16:9 composition, rich depth of field, natural animated expressions, no text, no subtitles, no watermark.")
        }.trim()
    }

    /**
     * Generates a descriptive cinematic motion prompt for Veo / Animate mode
     * derived from camera angle and character action.
     */
    fun buildDefaultVeoMotionPrompt(scene: StoryScene): String {
        val cameraMotion = when (scene.cameraEnum()) {
            CameraAngle.WIDE_SHOT -> "Smooth slow cinematic crane glide forward"
            CameraAngle.MEDIUM_SHOT -> "Gentle lateral dolly tracking shot"
            CameraAngle.MEDIUM_CLOSE_UP -> "Subtle emotional push-in toward eyes"
            CameraAngle.LOW_ANGLE_HERO -> "Slow heroic upward tilt with gentle push-in"
            CameraAngle.OVER_SHOULDER -> "Subtle floating parallax shift past shoulder"
        }
        val actionHint = scene.actionDescription.ifBlank { scene.title.ifBlank { "gentle expressive character movement" } }
        return "$cameraMotion, $actionHint, subtle floating ambient dust motes, natural blinking and hair/cloth motion, stable character design, 24fps animated film feel."
    }

    /**
     * Re-syncs every character's masterPrompt and every scene's composite visualPrompt
     * after the user edits a character trait or switches visual style.
     */
    fun refreshProjectPrompts(project: StoryProject): StoryProject {
        val style = project.styleEnum()
        val updatedChars = project.characters.mapIndexed { index, ch ->
            val token = ch.consistencyToken.ifBlank { createConsistencyToken(ch.name, index) }
            val updatedChar = ch.copy(consistencyToken = token)
            updatedChar.copy(masterPrompt = buildCharacterMasterPrompt(updatedChar, style))
        }
        val updatedScenes = project.scenes.mapIndexed { index, scene ->
            val prev = if (index > 0) project.scenes[index - 1] else null
            val composedPrompt = buildSceneImagePrompt(scene, updatedChars, style, prev)
            val motionPrompt = scene.veoMotionPrompt.ifBlank { buildDefaultVeoMotionPrompt(scene) }
            scene.copy(
                sceneNumber = index + 1,
                visualPrompt = composedPrompt,
                veoMotionPrompt = motionPrompt
            )
        }
        return project.copy(characters = updatedChars, scenes = updatedScenes)
    }
}
