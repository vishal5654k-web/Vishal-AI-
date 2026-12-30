package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StoryProjectRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("कृपया पहले Google से साइन इन करें।")
    }

    private fun projectsRef(uid: String) =
        db.collection("users").document(uid).collection("projects")

    fun observeProjects(): Flow<List<StoryProject>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/projects"
        emitAll(
            projectsRef(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> docToProject(doc) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createProject(project: StoryProject): Result<StoryProject> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val projectId = project.id.ifBlank { "proj_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            val docRef = projectsRef(uid).document(projectId)
            docPath = docRef.path

            val payload = buildCreateMap(uid, project)
            docRef.set(payload).await()
            Result.success(project.copy(id = projectId, userId = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(project: StoryProject): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "Project ID must not be blank for update." }
            val docRef = projectsRef(uid).document(project.id)
            docPath = docRef.path

            val payload = buildUpdateMap(project)
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "Project ID must not be blank." }
            val docRef = projectsRef(uid).document(projectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun buildCreateMap(uid: String, project: StoryProject): Map<String, Any> {
        val base = buildUpdateMap(project).toMutableMap()
        base["userId"] = uid
        base["createdAt"] = FieldValue.serverTimestamp()
        return base.filterValues { it != null }
    }

    private fun buildUpdateMap(project: StoryProject): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "title" to project.title.trim().ifBlank { "मेरी 3D कहानी" }.take(200),
            "scriptInput" to project.scriptInput.take(6000),
            "logline" to project.logline.take(1000),
            "moral" to project.moral.take(500),
            "style" to project.styleEnum().name,
            "targetDurationSec" to project.targetDurationSec.coerceIn(15, 180),
            "musicMood" to project.musicMoodEnum().name,
            "musicEnabled" to project.musicEnabled,
            "musicVolume" to project.musicVolume.coerceIn(0.0, 1.0),
            "voiceEnabled" to project.voiceEnabled,
            "voiceSpeed" to project.voiceSpeed.coerceIn(0.5, 1.8),
            "voicePitch" to project.voicePitch.coerceIn(0.6, 1.5),
            "subtitlesEnabled" to project.subtitlesEnabled,
            "subtitleStyle" to project.subtitleStyleEnum().name,
            "status" to project.statusEnum().name,
            "characters" to project.characters.take(12).map { it.toMap() },
            "scenes" to project.scenes.take(20).map { it.toMap() },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (project.lastExportFileName.isNotBlank()) {
            map["lastExportFileName"] = project.lastExportFileName.take(300)
        }
        return map
    }

    private fun docToProject(doc: DocumentSnapshot): StoryProject? {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val rawChars = (data["characters"] as? List<*>)
            ?.mapNotNull { it as? Map<*, *> }
            ?.map { StoryCharacter.fromMap(it) }
            ?: emptyList()
        val rawScenes = (data["scenes"] as? List<*>)
            ?.mapNotNull { it as? Map<*, *> }
            ?.map { StoryScene.fromMap(it) }
            ?.sortedBy { it.sceneNumber }
            ?: emptyList()
        return StoryProject(
            id = doc.id,
            userId = (data["userId"] as? String).orEmpty(),
            title = (data["title"] as? String).orEmpty(),
            scriptInput = (data["scriptInput"] as? String).orEmpty(),
            logline = (data["logline"] as? String).orEmpty(),
            moral = (data["moral"] as? String).orEmpty(),
            style = (data["style"] as? String) ?: StoryStyle.PIXAR_3D.name,
            targetDurationSec = (data["targetDurationSec"] as? Number)?.toInt() ?: 60,
            musicMood = (data["musicMood"] as? String) ?: MusicMood.MAGIC.name,
            musicEnabled = (data["musicEnabled"] as? Boolean) ?: true,
            musicVolume = (data["musicVolume"] as? Number)?.toDouble() ?: 0.25,
            voiceEnabled = (data["voiceEnabled"] as? Boolean) ?: true,
            voiceSpeed = (data["voiceSpeed"] as? Number)?.toDouble() ?: 1.0,
            voicePitch = (data["voicePitch"] as? Number)?.toDouble() ?: 1.0,
            subtitlesEnabled = (data["subtitlesEnabled"] as? Boolean) ?: true,
            subtitleStyle = (data["subtitleStyle"] as? String) ?: SubtitleStyle.CINEMA_BAR.name,
            status = (data["status"] as? String) ?: ProjectStatus.DRAFT.name,
            characters = rawChars,
            scenes = rawScenes,
            lastExportFileName = (data["lastExportFileName"] as? String).orEmpty(),
            createdAt = data["createdAt"] as? com.google.firebase.Timestamp,
            updatedAt = data["updatedAt"] as? com.google.firebase.Timestamp
        )
    }
}
