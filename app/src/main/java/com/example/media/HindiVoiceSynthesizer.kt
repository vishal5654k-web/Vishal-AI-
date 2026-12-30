package com.example.media

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

private const val TAG = "HindiVoiceSynth"

/**
 * Wraps Android TextToSpeech configured for Hindi (`hi-IN`) to both preview narration live
 * and synthesize real WAV audio files for mixing into the exported MP4.
 */
class HindiVoiceSynthesizer(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pendingInitCallbacks = mutableListOf<((Boolean) -> Unit)>()

    val isHindiReady: Boolean
        get() = ready

    suspend fun ensureInitialized(): Boolean = suspendCancellableCoroutine { cont ->
        if (ready && tts != null) {
            cont.resume(true)
            return@suspendCancellableCoroutine
        }
        synchronized(this) {
            pendingInitCallbacks.add { ok ->
                if (cont.isActive) cont.resume(ok)
            }
            if (tts == null) {
                tts = TextToSpeech(appContext) { status ->
                    val ok = status == TextToSpeech.SUCCESS
                    if (ok) {
                        val hindiLocale = Locale("hi", "IN")
                        val langResult = tts?.setLanguage(hindiLocale)
                        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                            langResult == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            Log.w(TAG, "hi-IN voice missing; trying default Hindi/Indian locale fallback")
                            tts?.setLanguage(Locale("hi"))
                        }
                    } else {
                        Log.e(TAG, "TextToSpeech init failed with status=$status")
                    }
                    synchronized(this) {
                        ready = ok
                        val callbacks = pendingInitCallbacks.toList()
                        pendingInitCallbacks.clear()
                        callbacks.forEach { it(ok) }
                    }
                }
            }
        }
    }

    suspend fun speakPreview(
        text: String,
        speed: Float = 1.0f,
        pitch: Float = 1.0f
    ): Boolean {
        if (text.isBlank()) return false
        if (!ensureInitialized()) return false
        val engine = tts ?: return false
        engine.setSpeechRate(speed.coerceIn(0.5f, 1.8f))
        engine.setPitch(pitch.coerceIn(0.6f, 1.5f))
        val id = "prev_${UUID.randomUUID()}"
        val res = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        return res == TextToSpeech.SUCCESS
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    suspend fun synthesizeToWav(
        text: String,
        outputFile: File,
        speed: Float = 1.0f,
        pitch: Float = 1.0f
    ): Boolean = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext false
        if (!ensureInitialized()) return@withContext false
        val engine = tts ?: return@withContext false

        if (outputFile.exists()) outputFile.delete()
        outputFile.parentFile?.mkdirs()

        engine.setSpeechRate(speed.coerceIn(0.5f, 1.8f))
        engine.setPitch(pitch.coerceIn(0.6f, 1.5f))

        val utteranceId = "tts_${UUID.randomUUID()}"
        val result = withTimeoutOrNull(18_000L) {
            suspendCancellableCoroutine<Boolean> { cont: CancellableContinuation<Boolean> ->
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        if (id == utteranceId && cont.isActive) {
                            cont.resume(outputFile.exists() && outputFile.length() > 44L)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId && cont.isActive) {
                            cont.resume(false)
                        }
                    }

                    override fun onError(id: String?, errorCode: Int) {
                        Log.w(TAG, "TTS synth error code=$errorCode for $id")
                        if (id == utteranceId && cont.isActive) {
                            cont.resume(false)
                        }
                    }
                })
                val status = engine.synthesizeToFile(text, null, outputFile, utteranceId)
                if (status != TextToSpeech.SUCCESS && cont.isActive) {
                    cont.resume(false)
                }
            }
        }
        result == true
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        } finally {
            tts = null
            ready = false
        }
    }
}
