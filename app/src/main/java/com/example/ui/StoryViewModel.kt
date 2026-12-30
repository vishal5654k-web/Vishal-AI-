package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CharacterPromptBuilder
import com.example.data.MusicMood
import com.example.data.ProjectStatus
import com.example.data.StoryAiRepository
import com.example.data.StoryCharacter
import com.example.data.StoryMediaStore
import com.example.data.StoryProject
import com.example.data.StoryProjectRepository
import com.example.data.StoryScene
import com.example.data.StoryStyle
import com.example.data.SubtitleStyle
import com.example.media.ExportResult
import com.example.media.HindiVoiceSynthesizer
import com.example.media.Mp4Exporter
import com.example.media.MusicSynthesizer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private const val TAG = "StoryViewModel"

enum class MainTab { CREATE, STUDIO, LIBRARY }
enum class StudioSection { STORYBOARD, CHARACTERS, AUDIO, EXPORT }

sealed interface ProjectsUiState {
    data object Loading : ProjectsUiState
    data class Success(val projects: List<StoryProject>) : ProjectsUiState
    data class Error(val message: String) : ProjectsUiState
}

data class StudioUiState(
    val activeTab: MainTab = MainTab.CREATE,
    val activeStudioSection: StudioSection = StudioSection.STORYBOARD,
    val draftScript: String = "",
    val draftDurationSec: Int = 60,
    val draftStyle: StoryStyle = StoryStyle.PIXAR_3D,
    val activeProject: StoryProject? = null,
    val isGeneratingStoryboard: Boolean = false,
    val storyboardProgressText: String = "",
    val generatingCharacterId: String? = null,
    val generatingSceneId: String? = null,
    val isBatchGenerating: Boolean = false,
    val batchProgressLabel: String = "",
    val isExportingMp4: Boolean = false,
    val exportProgress: Float = 0f,
    val exportStatusLabel: String = "",
    val lastExportResult: ExportResult? = null,
    val previewMusicPlaying: Boolean = false,
    val imageRevision: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class StoryViewModel(
    private val projectRepository: StoryProjectRepository,
    private val aiRepository: StoryAiRepository,
    val mediaStore: StoryMediaStore,
    private val voiceSynthesizer: HindiVoiceSynthesizer,
    private val mp4Exporter: Mp4Exporter
) : ViewModel() {

    val projectsState: StateFlow<ProjectsUiState> = projectRepository.observeProjects()
        .map<List<StoryProject>, ProjectsUiState> { ProjectsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.e(TAG, "Projects stream failed", root)
            emit(ProjectsUiState.Error(root.message ?: "कहानियाँ लोड नहीं हो सकीं।"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ProjectsUiState.Loading
        )

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectStudioSection(section: StudioSection) {
        _uiState.update { it.copy(activeStudioSection = section) }
    }

    fun updateDraftScript(text: String) {
        _uiState.update { it.copy(draftScript = text) }
    }

    fun updateDraftDuration(seconds: Int) {
        _uiState.update { it.copy(draftDurationSec = seconds.coerceIn(30, 60)) }
    }

    fun updateDraftStyle(style: StoryStyle) {
        _uiState.update { it.copy(draftStyle = style) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun openProject(project: StoryProject) {
        _uiState.update {
            it.copy(
                activeProject = project,
                activeTab = MainTab.STUDIO,
                activeStudioSection = StudioSection.STORYBOARD,
                lastExportResult = resolveExistingExport(project)
            )
        }
    }

    private fun resolveExistingExport(project: StoryProject): ExportResult? {
        val file = mediaStore.getExportFile(project.lastExportFileName) ?: return null
        return ExportResult(
            internalFile = file,
            galleryUri = null,
            durationSec = project.actualDurationSec.coerceAtLeast(1),
            hasVoiceover = project.voiceEnabled
        )
    }

    fun generateStoryboardFromDraft() {
        val state = _uiState.value
        val script = state.draftScript.trim()
        if (script.length < 10) {
            _uiState.update { it.copy(errorMessage = "कृपया कम से कम 10 अक्षर की कहानी या आइडिया लिखें।") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingStoryboard = true,
                    storyboardProgressText = "कहानी की संरचना तैयार हो रही है...",
                    errorMessage = null
                )
            }
            val result = aiRepository.generateStoryboard(
                ideaOrScript = script,
                targetDurationSec = state.draftDurationSec,
                style = state.draftStyle,
                onProgressText = { partial ->
                    _uiState.update {
                        it.copy(storyboardProgressText = "AI कहानी और किरदार लॉक कर रहा है (${partial.length} अक्षर)...")
                    }
                }
            )
            result.fold(
                onSuccess = { generated ->
                    val newProject = StoryProject(
                        id = "proj_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                        title = generated.title,
                        scriptInput = script,
                        logline = generated.logline,
                        moral = generated.moral,
                        style = state.draftStyle.name,
                        targetDurationSec = state.draftDurationSec,
                        musicMood = generated.recommendedMusicMood.name,
                        status = ProjectStatus.STORYBOARD_READY.name,
                        characters = generated.characters,
                        scenes = generated.scenes
                    )
                    val saveResult = projectRepository.createProject(newProject)
                    val savedProject = saveResult.getOrDefault(newProject)
                    _uiState.update {
                        it.copy(
                            isGeneratingStoryboard = false,
                            storyboardProgressText = "",
                            activeProject = savedProject,
                            activeTab = MainTab.STUDIO,
                            activeStudioSection = StudioSection.STORYBOARD,
                            statusMessage = "कहानी और ${savedProject.scenes.size} सीन का Storyboard तैयार है!",
                            errorMessage = saveResult.exceptionOrNull()?.localizedMessage
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isGeneratingStoryboard = false,
                            storyboardProgressText = "",
                            errorMessage = error.localizedMessage ?: "Storyboard नहीं बन सका। कृपया दोबारा प्रयास करें।"
                        )
                    }
                }
            )
        }
    }

    private fun commitProjectEdit(updated: StoryProject, message: String? = null) {
        _uiState.update { it.copy(activeProject = updated) }
        if (updated.id.isBlank()) return
        viewModelScope.launch {
            val result = projectRepository.updateProject(updated)
            if (result.isFailure) {
                _uiState.update {
                    it.copy(errorMessage = "बदलाव सेव नहीं हो सका: ${result.exceptionOrNull()?.localizedMessage}")
                }
            } else if (message != null) {
                _uiState.update { it.copy(statusMessage = message) }
            }
        }
    }

    fun updateProjectTitle(title: String) {
        val proj = _uiState.value.activeProject ?: return
        commitProjectEdit(proj.copy(title = title))
    }

    fun updateProjectStyle(style: StoryStyle) {
        val proj = _uiState.value.activeProject ?: return
        val refreshed = CharacterPromptBuilder.refreshProjectPrompts(proj.copy(style = style.name))
        commitProjectEdit(refreshed, "स्टाइल बदला गया — सभी प्रॉम्प्ट अपडेट हो गए।")
    }

    fun updateCharacter(updatedChar: StoryCharacter) {
        val proj = _uiState.value.activeProject ?: return
        val newChars = proj.characters.map { if (it.charId == updatedChar.charId) updatedChar else it }
        val refreshed = CharacterPromptBuilder.refreshProjectPrompts(proj.copy(characters = newChars))
        commitProjectEdit(refreshed, "किरदार '${updatedChar.name}' के सभी सीन प्रॉम्प्ट अपडेट हुए।")
    }

    fun addCharacter(name: String, role: String, faceAndHair: String, outfitAndColors: String, props: String) {
        val proj = _uiState.value.activeProject ?: return
        if (proj.characters.size >= 12) {
            _uiState.update { it.copy(errorMessage = "अधिकतम 12 किरदार जोड़े जा सकते हैं।") }
            return
        }
        val idx = proj.characters.size
        val charId = "char_${System.currentTimeMillis().toString().takeLast(5)}"
        val newChar = StoryCharacter(
            charId = charId,
            name = name.trim().ifBlank { "नया किरदार" },
            role = role.trim().ifBlank { "किरदार" },
            faceAndHair = faceAndHair.trim(),
            outfitAndColors = outfitAndColors.trim(),
            signatureProps = props.trim(),
            consistencyToken = CharacterPromptBuilder.createConsistencyToken(name, idx)
        )
        val refreshed = CharacterPromptBuilder.refreshProjectPrompts(
            proj.copy(characters = proj.characters + newChar)
        )
        commitProjectEdit(refreshed, "नया किरदार जोड़ा गया।")
    }

    fun updateScene(updatedScene: StoryScene) {
        val proj = _uiState.value.activeProject ?: return
        val newScenes = proj.scenes.map { if (it.sceneId == updatedScene.sceneId) updatedScene else it }
        val refreshed = CharacterPromptBuilder.refreshProjectPrompts(proj.copy(scenes = newScenes))
        commitProjectEdit(refreshed, "सीन ${updatedScene.sceneNumber} सेव हुआ।")
    }

    fun toggleSceneAnimate(sceneId: String) {
        val proj = _uiState.value.activeProject ?: return
        val newScenes = proj.scenes.map { scene ->
            if (scene.sceneId == sceneId) {
                scene.copy(
                    animateWithVeo = !scene.animateWithVeo,
                    veoMotionPrompt = scene.veoMotionPrompt.ifBlank {
                        CharacterPromptBuilder.buildDefaultVeoMotionPrompt(scene)
                    }
                )
            } else scene
        }
        commitProjectEdit(proj.copy(scenes = newScenes))
    }

    fun addSceneAfter(index: Int) {
        val proj = _uiState.value.activeProject ?: return
        if (proj.scenes.size >= 20) {
            _uiState.update { it.copy(errorMessage = "अधिकतम 20 सीन जोड़े जा सकते हैं।") }
            return
        }
        val insertPos = (index + 1).coerceIn(0, proj.scenes.size)
        val newScene = StoryScene(
            sceneId = "scene_${System.currentTimeMillis().toString().takeLast(6)}",
            sceneNumber = insertPos + 1,
            title = "नया सीन",
            durationSec = 8,
            narrationHi = "कहानी आगे बढ़ती है...",
            subtitleHi = "कहानी आगे बढ़ती है...",
            characterIds = proj.characters.take(1).map { it.charId }
        )
        val mutable = proj.scenes.toMutableList()
        mutable.add(insertPos, newScene)
        val refreshed = CharacterPromptBuilder.refreshProjectPrompts(proj.copy(scenes = mutable))
        commitProjectEdit(refreshed, "नया सीन जोड़ा गया।")
    }

    fun deleteScene(sceneId: String) {
        val proj = _uiState.value.activeProject ?: return
        if (proj.scenes.size <= 1) {
            _uiState.update { it.copy(errorMessage = "कम से कम 1 सीन रहना ज़रूरी है।") }
            return
        }
        val filtered = proj.scenes.filterNot { it.sceneId == sceneId }
        val refreshed = CharacterPromptBuilder.refreshProjectPrompts(proj.copy(scenes = filtered))
        commitProjectEdit(refreshed, "सीन हटाया गया।")
    }

    fun updateAudioSubtitleSettings(
        voiceEnabled: Boolean? = null,
        voiceSpeed: Double? = null,
        voicePitch: Double? = null,
        subtitlesEnabled: Boolean? = null,
        subtitleStyle: SubtitleStyle? = null,
        musicEnabled: Boolean? = null,
        musicMood: MusicMood? = null,
        musicVolume: Double? = null
    ) {
        val proj = _uiState.value.activeProject ?: return
        val updated = proj.copy(
            voiceEnabled = voiceEnabled ?: proj.voiceEnabled,
            voiceSpeed = voiceSpeed ?: proj.voiceSpeed,
            voicePitch = voicePitch ?: proj.voicePitch,
            subtitlesEnabled = subtitlesEnabled ?: proj.subtitlesEnabled,
            subtitleStyle = (subtitleStyle ?: proj.subtitleStyleEnum()).name,
            musicEnabled = musicEnabled ?: proj.musicEnabled,
            musicMood = (musicMood ?: proj.musicMoodEnum()).name,
            musicVolume = musicVolume ?: proj.musicVolume
        )
        commitProjectEdit(updated)
    }

    fun generateCharacterPortrait(charId: String) {
        val proj = _uiState.value.activeProject ?: return
        val target = proj.characters.firstOrNull { it.charId == charId } ?: return
        if (_uiState.value.generatingCharacterId != null || _uiState.value.isBatchGenerating) return

        viewModelScope.launch {
            _uiState.update { it.copy(generatingCharacterId = charId, errorMessage = null) }
            val result = aiRepository.generateCharacterPortrait(target, proj.styleEnum())
            result.fold(
                onSuccess = { bitmap ->
                    val fileName = "char_${target.charId}_${System.currentTimeMillis()}.jpg"
                    mediaStore.saveBitmap(proj.id, fileName, bitmap)
                    val latestProj = _uiState.value.activeProject ?: proj
                    val updatedChars = latestProj.characters.map {
                        if (it.charId == charId) it.copy(portraitFileName = fileName) else it
                    }
                    _uiState.update {
                        it.copy(
                            generatingCharacterId = null,
                            imageRevision = it.imageRevision + 1,
                            statusMessage = "${target.name} का 3D रेफरेंस पोर्ट्रेट तैयार है!"
                        )
                    }
                    commitProjectEdit(latestProj.copy(characters = updatedChars))
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            generatingCharacterId = null,
                            errorMessage = error.localizedMessage ?: "किरदार की फोटो नहीं बन सकी।"
                        )
                    }
                }
            )
        }
    }

    fun generateSceneImage(sceneId: String) {
        val proj = _uiState.value.activeProject ?: return
        val idx = proj.scenes.indexOfFirst { it.sceneId == sceneId }
        if (idx == -1) return
        if (_uiState.value.generatingSceneId != null || _uiState.value.isBatchGenerating) return

        viewModelScope.launch {
            generateSceneImageInternal(proj, idx)
        }
    }

    private suspend fun generateSceneImageInternal(proj: StoryProject, idx: Int): Boolean {
        val scene = proj.scenes.getOrNull(idx) ?: return false
        val prevScene = if (idx > 0) proj.scenes.getOrNull(idx - 1) else null
        _uiState.update { it.copy(generatingSceneId = scene.sceneId, errorMessage = null) }

        // Load cached character reference bitmaps for multimodal identity consistency!
        val refBitmaps = scene.characterIds.mapNotNull { cid ->
            val ch = proj.characters.firstOrNull { it.charId == cid } ?: return@mapNotNull null
            if (ch.portraitFileName.isBlank()) return@mapNotNull null
            mediaStore.loadBitmap(proj.id, ch.portraitFileName, maxDimension = 768)
        }

        val result = aiRepository.generateSceneImage(
            scene = scene,
            allCharacters = proj.characters,
            style = proj.styleEnum(),
            previousScene = prevScene,
            characterRefBitmaps = refBitmaps
        )

        return result.fold(
            onSuccess = { bitmap ->
                val fileName = "scene_${scene.sceneId}_${System.currentTimeMillis()}.jpg"
                mediaStore.saveBitmap(proj.id, fileName, bitmap)
                val latestProj = _uiState.value.activeProject ?: proj
                val updatedScenes = latestProj.scenes.map {
                    if (it.sceneId == scene.sceneId) it.copy(imageFileName = fileName) else it
                }
                val updatedProj = latestProj.copy(scenes = updatedScenes)
                _uiState.update {
                    it.copy(
                        generatingSceneId = null,
                        imageRevision = it.imageRevision + 1,
                        activeProject = updatedProj,
                        statusMessage = "सीन ${scene.sceneNumber} की 3D फोटो बन गई!"
                    )
                }
                projectRepository.updateProject(updatedProj)
                true
            },
            onFailure = { error ->
                _uiState.update {
                    it.copy(
                        generatingSceneId = null,
                        errorMessage = "सीन ${scene.sceneNumber}: ${error.localizedMessage ?: "फोटो नहीं बन सकी।"}"
                    )
                }
                false
            }
        )
    }

    fun generateAllMissingAssets() {
        val proj = _uiState.value.activeProject ?: return
        if (_uiState.value.isBatchGenerating) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBatchGenerating = true, errorMessage = null) }
            try {
                // Step 1: Character reference portraits first for maximum consistency
                val missingChars = proj.characters.filter { it.portraitFileName.isBlank() }
                for ((i, ch) in missingChars.withIndex()) {
                    _uiState.update {
                        it.copy(batchProgressLabel = "किरदार ${i + 1}/${missingChars.size}: ${ch.name}...")
                    }
                    val current = _uiState.value.activeProject ?: proj
                    val res = aiRepository.generateCharacterPortrait(ch, current.styleEnum())
                    res.onSuccess { bitmap ->
                        val fname = "char_${ch.charId}_${System.currentTimeMillis()}.jpg"
                        mediaStore.saveBitmap(current.id, fname, bitmap)
                        val updatedChars = current.characters.map {
                            if (it.charId == ch.charId) it.copy(portraitFileName = fname) else it
                        }
                        val nextProj = current.copy(characters = updatedChars)
                        _uiState.update { it.copy(activeProject = nextProj, imageRevision = it.imageRevision + 1) }
                        projectRepository.updateProject(nextProj)
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isBatchGenerating = false,
                                batchProgressLabel = "",
                                errorMessage = "${ch.name}: ${err.localizedMessage ?: "पोर्ट्रेट नहीं बन सका।"}"
                            )
                        }
                        return@launch
                    }
                }

                // Step 2: Generate each missing 3D scene frame using character references
                val latestAfterChars = _uiState.value.activeProject ?: proj
                val missingIndices = latestAfterChars.scenes.mapIndexedNotNull { idx, s ->
                    if (s.imageFileName.isBlank()) idx else null
                }
                for ((pos, idx) in missingIndices.withIndex()) {
                    val current = _uiState.value.activeProject ?: latestAfterChars
                    _uiState.update {
                        it.copy(batchProgressLabel = "सीन फोटो ${pos + 1}/${missingIndices.size} बन रही है...")
                    }
                    val ok = generateSceneImageInternal(current, idx)
                    if (!ok) {
                        _uiState.update { it.copy(isBatchGenerating = false, batchProgressLabel = "") }
                        return@launch
                    }
                }

                _uiState.update {
                    it.copy(
                        isBatchGenerating = false,
                        batchProgressLabel = "",
                        statusMessage = "सभी किरदार और 3D सीन फोटो तैयार हैं!"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _uiState.update { it.copy(isBatchGenerating = false, batchProgressLabel = "") }
            }
        }
    }

    fun previewHindiNarration(text: String) {
        val proj = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val ok = voiceSynthesizer.speakPreview(
                text = text,
                speed = proj.voiceSpeed.toFloat(),
                pitch = proj.voicePitch.toFloat()
            )
            if (!ok) {
                _uiState.update {
                    it.copy(errorMessage = "फ़ोन में हिंदी TTS आवाज़ उपलब्ध नहीं है। Settings से हिंदी वॉइस पैक डाउनलोड करें।")
                }
            }
        }
    }

    fun stopVoicePreview() {
        voiceSynthesizer.stop()
    }

    fun toggleMusicPreview() {
        val proj = _uiState.value.activeProject ?: return
        if (_uiState.value.previewMusicPlaying) {
            MusicSynthesizer.stopPreview()
            _uiState.update { it.copy(previewMusicPlaying = false) }
        } else {
            MusicSynthesizer.startPreview(
                scope = viewModelScope,
                mood = proj.musicMoodEnum(),
                volume = proj.musicVolume.toFloat().coerceAtLeast(0.2f)
            )
            _uiState.update { it.copy(previewMusicPlaying = true) }
        }
    }

    fun exportMp4() {
        val proj = _uiState.value.activeProject ?: return
        if (_uiState.value.isExportingMp4) return

        MusicSynthesizer.stopPreview()
        voiceSynthesizer.stop()

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExportingMp4 = true,
                    exportProgress = 0.02f,
                    exportStatusLabel = "MP4 बनाने की तैयारी...",
                    errorMessage = null,
                    previewMusicPlaying = false
                )
            }
            val result = mp4Exporter.exportProject(proj) { progress, label ->
                _uiState.update {
                    it.copy(exportProgress = progress, exportStatusLabel = label)
                }
            }
            result.fold(
                onSuccess = { export ->
                    val updatedProj = proj.copy(
                        status = ProjectStatus.EXPORTED.name,
                        lastExportFileName = export.internalFile.name
                    )
                    _uiState.update {
                        it.copy(
                            isExportingMp4 = false,
                            exportProgress = 1f,
                            exportStatusLabel = "MP4 तैयार है!",
                            lastExportResult = export,
                            activeProject = updatedProj,
                            statusMessage = if (export.galleryUri != null) {
                                "MP4 वीडियो Movies/VishalAI में Save हो गया!"
                            } else {
                                "MP4 वीडियो तैयार है! Share या Play करें।"
                            }
                        )
                    }
                    projectRepository.updateProject(updatedProj)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isExportingMp4 = false,
                            exportProgress = 0f,
                            exportStatusLabel = "",
                            errorMessage = "MP4 बनाने में त्रुटि: ${error.localizedMessage ?: "अज्ञात त्रुटि"}"
                        )
                    }
                }
            )
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val res = projectRepository.deleteProject(projectId)
            if (res.isSuccess) {
                mediaStore.deleteProjectMedia(projectId)
                _uiState.update { state ->
                    state.copy(
                        activeProject = if (state.activeProject?.id == projectId) null else state.activeProject,
                        statusMessage = "कहानी हटाई गई।"
                    )
                }
            } else {
                _uiState.update { it.copy(errorMessage = "कहानी हटाई नहीं जा सकी।") }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        MusicSynthesizer.stopPreview()
        voiceSynthesizer.release()
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val mediaStore = StoryMediaStore(appContext)
                val voice = HindiVoiceSynthesizer(appContext)
                val exporter = Mp4Exporter(appContext, mediaStore, voice)
                StoryViewModel(
                    projectRepository = StoryProjectRepository(appContext),
                    aiRepository = StoryAiRepository(),
                    mediaStore = mediaStore,
                    voiceSynthesizer = voice,
                    mp4Exporter = exporter
                )
            }
        }
    }
}
