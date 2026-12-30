package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.StoryMediaStore
import com.example.data.StoryProject
import com.example.data.StoryScene
import com.example.data.SubtitleStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

private const val TAG = "Mp4Exporter"
private const val VIDEO_WIDTH = 1280
private const val VIDEO_HEIGHT = 720
private const val FPS = 15
private const val AUDIO_SAMPLE_RATE = 44100
private const val AUDIO_BITRATE = 96_000
private const val VIDEO_BITRATE = 2_400_000

data class ExportResult(
    val internalFile: File,
    val galleryUri: Uri?,
    val durationSec: Int,
    val hasVoiceover: Boolean
)

/**
 * Compiles all storyboard scenes into a real HD H.264 + AAC MP4 file with:
 * - Generated 3D scene images (or stylized storyboard cards if an image wasn't generated yet)
 * - Smooth Ken Burns camera motion on scenes marked "Animate"
 * - Crisp burned-in Hindi Devanagari subtitles rendered using bundled Noto Sans Devanagari
 * - Mixed Hindi TextToSpeech voiceover + procedural mood-matched background music
 * - Automatic save to Movies/VishalAI via scoped MediaStore (zero storage permissions!)
 */
class Mp4Exporter(
    private val context: Context,
    private val mediaStore: StoryMediaStore,
    private val voiceSynthesizer: HindiVoiceSynthesizer
) {

    private val hindiTypeface: Typeface by lazy {
        try {
            ResourcesCompat.getFont(context, R.font.noto_sans_devanagari) ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }
    }

    suspend fun exportProject(
        project: StoryProject,
        onProgress: (progress: Float, labelHi: String) -> Unit
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        try {
            if (project.scenes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("कम से कम 1 सीन होना ज़रूरी है।"))
            }

            onProgress(0.05f, "हिंदी आवाज़ तैयार हो रही है...")
            val audioCacheDir = mediaStore.audioCacheDir(project.id)
            val sceneStartSamples = IntArray(project.scenes.size)
            val totalDurationSec = project.scenes.sumOf { it.durationSec.coerceIn(4, 20) }
            val totalAudioSamples = totalDurationSec * AUDIO_SAMPLE_RATE

            val mixedAudio = FloatArray(totalAudioSamples)
            var voiceSuccessCount = 0

            // 1. Mix background music first
            if (project.musicEnabled && project.musicVolume > 0.01) {
                val musicPcm = MusicSynthesizer.generateMoodPcm(
                    mood = project.musicMoodEnum(),
                    durationSec = totalDurationSec,
                    volume = project.musicVolume.toFloat().coerceIn(0.05f, 0.7f)
                )
                val limit = musicPcm.size.coerceAtMost(mixedAudio.size)
                for (i in 0 until limit) {
                    mixedAudio[i] += musicPcm[i].toFloat() / Short.MAX_VALUE
                }
            }

            // 2. Synthesize & mix Hindi voiceover per scene with gentle music ducking
            var runningSample = 0
            project.scenes.forEachIndexed { idx, scene ->
                sceneStartSamples[idx] = runningSample
                val sceneSamples = scene.durationSec.coerceIn(4, 20) * AUDIO_SAMPLE_RATE
                if (project.voiceEnabled && scene.narrationHi.isNotBlank()) {
                    onProgress(
                        0.06f + 0.24f * (idx.toFloat() / project.scenes.size),
                        "सीन ${idx + 1}/${project.scenes.size} की हिंदी आवाज़ बन रही है..."
                    )
                    val wavFile = File(audioCacheDir, "scene_${idx + 1}.wav")
                    val ok = voiceSynthesizer.synthesizeToWav(
                        text = scene.narrationHi,
                        outputFile = wavFile,
                        speed = project.voiceSpeed.toFloat(),
                        pitch = project.voicePitch.toFloat()
                    )
                    if (ok) {
                        val voicePcm = decodeWavToMono44k(wavFile)
                        if (voicePcm.isNotEmpty()) {
                            voiceSuccessCount++
                            val mixLen = voicePcm.size.coerceAtMost((totalAudioSamples - runningSample).coerceAtLeast(0))
                            // Duck music slightly while narration plays
                            for (i in 0 until mixLen) {
                                val target = runningSample + i
                                mixedAudio[target] = mixedAudio[target] * 0.42f +
                                    (voicePcm[i].toFloat() / Short.MAX_VALUE) * 0.92f
                            }
                        }
                    }
                }
                runningSample += sceneSamples
            }

            val finalPcm = ShortArray(totalAudioSamples) { i ->
                (mixedAudio[i].coerceIn(-0.98f, 0.98f) * Short.MAX_VALUE).toInt().toShort()
            }

            // 3. Load scene bitmaps
            onProgress(0.32f, "सीन इमेज लोड हो रही हैं...")
            val sceneBitmaps = project.scenes.map { scene ->
                if (scene.imageFileName.isNotBlank()) {
                    mediaStore.loadBitmap(project.id, scene.imageFileName, maxDimension = 1280)
                } else {
                    null
                }
            }

            // 4. Prepare output MP4 path
            val safeTitle = project.title
                .replace(Regex("[^a-zA-Z0-9_]"), "_")
                .trim('_')
                .ifBlank { "story3d" }
                .take(28)
            val fileName = "${safeTitle}_${System.currentTimeMillis()}.mp4"
            val outputFile = File(mediaStore.exportsDir(), fileName)
            if (outputFile.exists()) outputFile.delete()

            // 5. Encode H.264 video + AAC audio via MediaCodec & MediaMuxer
            encodeMp4(
                outputFile = outputFile,
                project = project,
                sceneBitmaps = sceneBitmaps,
                pcmAudio = finalPcm,
                onProgress = { videoFrac ->
                    onProgress(
                        0.34f + videoFrac * 0.60f,
                        "MP4 वीडियो रेंडर हो रहा है (${(videoFrac * 100).toInt()}%)..."
                    )
                }
            )

            // 6. Save copy to Movies/VishalAI via scoped MediaStore
            onProgress(0.96f, "गैलरी में सेव हो रहा है...")
            val galleryUri = saveToGallery(outputFile, fileName)
            onProgress(1.0f, "वीडियो तैयार है!")

            Result.success(
                ExportResult(
                    internalFile = outputFile,
                    galleryUri = galleryUri,
                    durationSec = totalDurationSec,
                    hasVoiceover = voiceSuccessCount > 0
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "MP4 export failed", e)
            Result.failure(e)
        }
    }

    private fun encodeMp4(
        outputFile: File,
        project: StoryProject,
        sceneBitmaps: List<Bitmap?>,
        pcmAudio: ShortArray,
        onProgress: (Float) -> Unit
    ) {
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        val videoColorFormat = pickYuvColorFormat()
        val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, VIDEO_WIDTH, VIDEO_HEIGHT).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, videoColorFormat)
            setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }
        val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        videoEncoder.start()

        val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, AUDIO_SAMPLE_RATE, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        audioEncoder.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        audioEncoder.start()

        var videoTrackIdx = -1
        var audioTrackIdx = -1
        var muxerStarted = false

        val videoInfo = MediaCodec.BufferInfo()
        val audioInfo = MediaCodec.BufferInfo()

        fun drainEncoders(endVideo: Boolean = false, endAudio: Boolean = false) {
            var videoDone = !endVideo
            var audioDone = !endAudio
            while (true) {
                if (muxerStarted && !videoDone) {
                    val outIdx = videoEncoder.dequeueOutputBuffer(videoInfo, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endVideo) videoDone = true
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                        outIdx >= 0 -> {
                            val buf = videoEncoder.getOutputBuffer(outIdx)
                            if (buf != null && videoInfo.size > 0 && videoInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                                buf.position(videoInfo.offset)
                                buf.limit(videoInfo.offset + videoInfo.size)
                                muxer.writeSampleData(videoTrackIdx, buf, videoInfo)
                            }
                            videoEncoder.releaseOutputBuffer(outIdx, false)
                            if (videoInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) videoDone = true
                        }
                    }
                } else if (!muxerStarted) {
                    val vIdx = videoEncoder.dequeueOutputBuffer(videoInfo, 0)
                    if (vIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && videoTrackIdx == -1) {
                        videoTrackIdx = muxer.addTrack(videoEncoder.outputFormat)
                    } else if (vIdx >= 0) {
                        videoEncoder.releaseOutputBuffer(vIdx, false)
                    }
                    val aIdx = audioEncoder.dequeueOutputBuffer(audioInfo, 0)
                    if (aIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && audioTrackIdx == -1) {
                        audioTrackIdx = muxer.addTrack(audioEncoder.outputFormat)
                    } else if (aIdx >= 0) {
                        audioEncoder.releaseOutputBuffer(aIdx, false)
                    }
                    if (videoTrackIdx != -1 && audioTrackIdx != -1) {
                        muxer.start()
                        muxerStarted = true
                    } else if (!endVideo && !endAudio) {
                        break
                    }
                }

                if (muxerStarted && !audioDone) {
                    val outIdx = audioEncoder.dequeueOutputBuffer(audioInfo, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endAudio) audioDone = true
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                        outIdx >= 0 -> {
                            val buf = audioEncoder.getOutputBuffer(outIdx)
                            if (buf != null && audioInfo.size > 0 && audioInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                                buf.position(audioInfo.offset)
                                buf.limit(audioInfo.offset + audioInfo.size)
                                muxer.writeSampleData(audioTrackIdx, buf, audioInfo)
                            }
                            audioEncoder.releaseOutputBuffer(outIdx, false)
                            if (audioInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) audioDone = true
                        }
                    }
                }

                if (videoDone && audioDone) break
            }
        }

        val frameBitmap = Bitmap.createBitmap(VIDEO_WIDTH, VIDEO_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frameBitmap)
        val pixels = IntArray(VIDEO_WIDTH * VIDEO_HEIGHT)
        val yuvBytes = ByteArray(VIDEO_WIDTH * VIDEO_HEIGHT * 3 / 2)
        val useSemiPlanar = videoColorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar

        val totalFrames = project.scenes.sumOf { it.durationSec.coerceIn(4, 20) * FPS }
        var globalFrame = 0
        var audioOffset = 0
        val audioBytesPerSample = 2
        val totalAudioSamples = pcmAudio.size

        fun pushAudioUntil(targetVideoPtsUs: Long) {
            val targetSample = ((targetVideoPtsUs * AUDIO_SAMPLE_RATE) / 1_000_000L).toInt()
                .coerceAtMost(totalAudioSamples)
            while (audioOffset < targetSample) {
                val inIdx = audioEncoder.dequeueInputBuffer(10_000)
                if (inIdx < 0) {
                    drainEncoders()
                    continue
                }
                val inBuf = audioEncoder.getInputBuffer(inIdx) ?: break
                inBuf.clear()
                val maxSamples = (inBuf.capacity() / audioBytesPerSample).coerceAtMost(1024)
                val count = (targetSample - audioOffset).coerceAtMost(maxSamples)
                inBuf.order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until count) {
                    inBuf.putShort(pcmAudio[audioOffset + i])
                }
                val ptsUs = (audioOffset.toLong() * 1_000_000L) / AUDIO_SAMPLE_RATE
                audioEncoder.queueInputBuffer(inIdx, 0, count * audioBytesPerSample, ptsUs, 0)
                audioOffset += count
                drainEncoders()
            }
        }

        try {
            project.scenes.forEachIndexed { sceneIdx, scene ->
                val sceneFrames = scene.durationSec.coerceIn(4, 20) * FPS
                val bmp = sceneBitmaps.getOrNull(sceneIdx)

                for (f in 0 until sceneFrames) {
                    val sceneProgress = f.toFloat() / sceneFrames.coerceAtLeast(1)
                    renderSceneFrame(
                        canvas = canvas,
                        project = project,
                        scene = scene,
                        sceneIndex = sceneIdx,
                        bitmap = bmp,
                        progress = sceneProgress
                    )

                    frameBitmap.getPixels(pixels, 0, VIDEO_WIDTH, 0, 0, VIDEO_WIDTH, VIDEO_HEIGHT)
                    convertArgbToYuv420(pixels, yuvBytes, VIDEO_WIDTH, VIDEO_HEIGHT, useSemiPlanar)

                    val ptsUs = (globalFrame.toLong() * 1_000_000L) / FPS
                    var queued = false
                    while (!queued) {
                        val inIdx = videoEncoder.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val inBuf = videoEncoder.getInputBuffer(inIdx)
                            inBuf?.clear()
                            inBuf?.put(yuvBytes)
                            videoEncoder.queueInputBuffer(inIdx, 0, yuvBytes.size, ptsUs, 0)
                            queued = true
                        }
                        drainEncoders()
                    }
                    pushAudioUntil(ptsUs + (1_000_000L / FPS))

                    globalFrame++
                    if (globalFrame % 6 == 0 || globalFrame == totalFrames) {
                        onProgress(globalFrame.toFloat() / totalFrames.coerceAtLeast(1))
                    }
                }
            }

            // Flush remaining audio
            pushAudioUntil((totalAudioSamples.toLong() * 1_000_000L) / AUDIO_SAMPLE_RATE)

            // Queue EOS for video & audio
            while (true) {
                val vIn = videoEncoder.dequeueInputBuffer(10_000)
                if (vIn >= 0) {
                    val eosPts = (globalFrame.toLong() * 1_000_000L) / FPS
                    videoEncoder.queueInputBuffer(vIn, 0, 0, eosPts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    break
                }
                drainEncoders()
            }
            while (true) {
                val aIn = audioEncoder.dequeueInputBuffer(10_000)
                if (aIn >= 0) {
                    val eosPts = (audioOffset.toLong() * 1_000_000L) / AUDIO_SAMPLE_RATE
                    audioEncoder.queueInputBuffer(aIn, 0, 0, eosPts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    break
                }
                drainEncoders()
            }
            drainEncoders(endVideo = true, endAudio = true)
        } finally {
            frameBitmap.recycle()
            try {
                videoEncoder.stop()
                videoEncoder.release()
            } catch (_: Exception) {
            }
            try {
                audioEncoder.stop()
                audioEncoder.release()
            } catch (_: Exception) {
            }
            try {
                if (muxerStarted) muxer.stop()
                muxer.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun renderSceneFrame(
        canvas: Canvas,
        project: StoryProject,
        scene: StoryScene,
        sceneIndex: Int,
        bitmap: Bitmap?,
        progress: Float
    ) {
        if (bitmap != null && !bitmap.isRecycled) {
            // Smooth Ken Burns zoom/pan for animated or cinematic feel
            val isZoomIn = sceneIndex % 2 == 0
            val zoomRange = if (scene.animateWithVeo) 0.14f else 0.05f
            val scale = if (isZoomIn) 1f + zoomRange * progress else (1f + zoomRange) - zoomRange * progress

            val baseScale = maxOf(
                VIDEO_WIDTH.toFloat() / bitmap.width,
                VIDEO_HEIGHT.toFloat() / bitmap.height
            ) * scale
            val drawW = bitmap.width * baseScale
            val drawH = bitmap.height * baseScale
            val panX = if (scene.animateWithVeo) {
                ((progress - 0.5f) * (drawW - VIDEO_WIDTH) * 0.45f)
            } else 0f
            val left = (VIDEO_WIDTH - drawW) / 2f - panX
            val top = (VIDEO_HEIGHT - drawH) / 2f

            canvas.drawColor(Color.parseColor("#0E0E16"))
            val dst = RectF(left, top, left + drawW, top + drawH)
            canvas.drawBitmap(bitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))

            // Subtle warm sparkle drift for Veo-flagged animated scenes
            if (scene.animateWithVeo) {
                val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(120, 255, 224, 130)
                }
                for (i in 0 until 12) {
                    val sx = ((i * 119 + progress * 90f) % VIDEO_WIDTH)
                    val sy = VIDEO_HEIGHT - (((i * 97 + progress * 220f) % VIDEO_HEIGHT))
                    canvas.drawCircle(sx, sy, 2.5f + (i % 3), sparkPaint)
                }
            }
        } else {
            // Stylized storyboard fallback card when image wasn't generated yet
            val grad = LinearGradient(
                0f, 0f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(),
                Color.parseColor("#18182E"), Color.parseColor("#2B1F2E"),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(), Paint().apply { shader = grad })

            val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FF9F2E")
                textSize = 34f
                typeface = hindiTypeface
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("सीन ${scene.sceneNumber} • ${scene.cameraEnum().labelHi}", VIDEO_WIDTH / 2f, 270f, badgePaint)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 56f
                typeface = Typeface.create(hindiTypeface, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(scene.title.take(36), VIDEO_WIDTH / 2f, 355f, titlePaint)
        }

        // Subtle scene fade-in/out on first & last 8% of scene
        val fadeAlpha = when {
            progress < 0.06f -> ((1f - progress / 0.06f) * 180).toInt()
            progress > 0.94f -> (((progress - 0.94f) / 0.06f) * 180).toInt()
            else -> 0
        }.coerceIn(0, 220)
        if (fadeAlpha > 0) {
            canvas.drawColor(Color.argb(fadeAlpha, 14, 14, 22))
        }

        // Burned-in Hindi subtitles using StaticLayout for crisp Devanagari shaping
        if (project.subtitlesEnabled) {
            val subtitleText = scene.subtitleHi.ifBlank { scene.narrationHi.take(100) }.trim()
            if (subtitleText.isNotBlank()) {
                drawSubtitle(canvas, subtitleText, project.subtitleStyleEnum())
            }
        }
    }

    private fun drawSubtitle(canvas: Canvas, text: String, style: SubtitleStyle) {
        val textColor = when (style) {
            SubtitleStyle.YELLOW_BOLD -> Color.parseColor("#FFE15A")
            SubtitleStyle.CINEMA_BAR -> Color.WHITE
            SubtitleStyle.MINIMAL_BOX -> Color.parseColor("#F7F5F2")
        }
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = if (style == SubtitleStyle.YELLOW_BOLD) 38f else 34f
            typeface = Typeface.create(hindiTypeface, Typeface.BOLD)
            setShadowLayer(6f, 0f, 3f, Color.argb(210, 0, 0, 0))
        }
        val maxWidth = (VIDEO_WIDTH * 0.82f).toInt()
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.15f)
            .setMaxLines(2)
            .build()

        val padH = 34f
        val padV = 18f
        val boxTop = VIDEO_HEIGHT - 56f - layout.height - padV * 2
        val boxLeft = (VIDEO_WIDTH - maxWidth) / 2f - padH
        val boxRect = RectF(boxLeft, boxTop, boxLeft + maxWidth + padH * 2, boxTop + layout.height + padV * 2)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when (style) {
                SubtitleStyle.CINEMA_BAR -> Color.argb(190, 10, 10, 18)
                SubtitleStyle.YELLOW_BOLD -> Color.argb(135, 10, 10, 18)
                SubtitleStyle.MINIMAL_BOX -> Color.argb(165, 24, 24, 38)
            }
        }
        canvas.drawRoundRect(boxRect, 20f, 20f, bgPaint)

        canvas.save()
        canvas.translate((VIDEO_WIDTH - maxWidth) / 2f, boxTop + padV)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun pickYuvColorFormat(): Int {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val info = list.codecInfos.firstOrNull {
            it.isEncoder && it.supportedTypes.any { t -> t.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) }
        } ?: return MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
        val caps = info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val preferred = listOf(
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
        )
        return preferred.firstOrNull { caps.colorFormats.contains(it) }
            ?: MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
    }

    private fun convertArgbToYuv420(
        argb: IntArray,
        yuv: ByteArray,
        width: Int,
        height: Int,
        semiPlanar: Boolean
    ) {
        val frameSize = width * height
        var yIndex = 0
        var uIndex = frameSize
        var vIndex = frameSize + frameSize / 4
        var uvIndex = frameSize

        for (j in 0 until height) {
            for (i in 0 until width) {
                val c = argb[j * width + i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIndex++] = y.coerceIn(0, 255).toByte()

                if (j % 2 == 0 && i % 2 == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    if (semiPlanar) {
                        yuv[uvIndex++] = u.coerceIn(0, 255).toByte()
                        yuv[uvIndex++] = v.coerceIn(0, 255).toByte()
                    } else {
                        yuv[uIndex++] = u.coerceIn(0, 255).toByte()
                        yuv[vIndex++] = v.coerceIn(0, 255).toByte()
                    }
                }
            }
        }
    }

    private fun decodeWavToMono44k(wavFile: File): ShortArray {
        return try {
            val bytes = FileInputStream(wavFile).use { it.readBytes() }
            if (bytes.size <= 44) return ShortArray(0)
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val channels = bb.getShort(22).toInt().coerceAtLeast(1)
            val srcRate = bb.getInt(24).coerceAtLeast(8000)

            // Find "data" chunk offset safely
            var pos = 12
            var dataOffset = 44
            var dataSize = bytes.size - 44
            while (pos + 8 < bytes.size) {
                val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
                val chunkSize = bb.getInt(pos + 4)
                if (chunkId == "data") {
                    dataOffset = pos + 8
                    dataSize = chunkSize.coerceAtMost(bytes.size - dataOffset)
                    break
                }
                pos += 8 + chunkSize.coerceAtLeast(0)
            }
            if (dataSize <= 0) return ShortArray(0)

            val frameCount = dataSize / (2 * channels)
            val mono = ShortArray(frameCount)
            for (i in 0 until frameCount) {
                var sum = 0
                for (ch in 0 until channels) {
                    val idx = dataOffset + (i * channels + ch) * 2
                    if (idx + 1 < bytes.size) {
                        sum += bb.getShort(idx).toInt()
                    }
                }
                mono[i] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }

            if (abs(srcRate - AUDIO_SAMPLE_RATE) < 50) return mono

            val outLen = ((mono.size.toLong() * AUDIO_SAMPLE_RATE) / srcRate).toInt().coerceAtLeast(1)
            ShortArray(outLen) { i ->
                val srcPos = (i.toDouble() * srcRate) / AUDIO_SAMPLE_RATE
                val idx0 = srcPos.toInt().coerceIn(0, mono.lastIndex)
                val idx1 = (idx0 + 1).coerceAtMost(mono.lastIndex)
                val frac = srcPos - idx0
                (mono[idx0] * (1.0 - frac) + mono[idx1] * frac).toInt().toShort()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse WAV ${wavFile.name}", e)
            ShortArray(0)
        }
    }

    private fun saveToGallery(mp4File: File, displayName: String): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/VishalAI")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    mp4File.inputStream().use { inp -> inp.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore save failed (internal MP4 still ready)", e)
            null
        }
    }
}
