package com.northfield.echoroom.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import com.northfield.echoroom.domain.AcousticDspEngine
import java.io.File
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AudioCaptureResult {
    data class Success(
        val samples: FloatArray,
        val usedUnprocessedSource: Boolean,
        val peakDbfs: Float,
    ) : AudioCaptureResult

    data class Failure(
        val message: String,
    ) : AudioCaptureResult
}

object StudioAudioHardware {
    fun supportsUnprocessedAudio(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return am.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
    }

    fun writeSweepWavToCache(context: Context): File {
        val outDir = File(context.cacheDir, "echoroom_exports").apply { mkdirs() }
        val file = File(outDir, "echoroom_log_sweep_48k.wav")
        file.writeBytes(AcousticDspEngine.generateSweepWavBytes())
        return file
    }

    @SuppressLint("MissingPermission")
    suspend fun captureClapImpulse(
        context: Context,
        preferUnprocessed: Boolean,
        maxWaitMs: Long = 5000L,
        onLevelUpdate: (Float) -> Unit,
    ): AudioCaptureResult =
        withContext(Dispatchers.IO) {
            val sampleRate = AcousticDspEngine.SAMPLE_RATE
            val minBuf =
                AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            if (minBuf <= 0) {
                return@withContext AudioCaptureResult.Failure(
                    "Audio input hardware unavailable on this device.",
                )
            }

            val (recorder, usedUnprocessed) = createAudioRecord(context, preferUnprocessed, sampleRate, minBuf * 2)
                ?: return@withContext AudioCaptureResult.Failure(
                    "Microphone permission missing or audio input busy.",
                )

            try {
                val frameSize = 1024
                val readBuf = ShortArray(frameSize)
                val ringBuffer = FloatArray(sampleRate * 2)
                var writePos = 0
                var triggered = false
                var postTriggerSamples = 0
                val postTriggerTarget = (sampleRate * 1.15f).toInt()
                var maxPeak = 0f
                val startMs = System.currentTimeMillis()

                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    return@withContext AudioCaptureResult.Failure("Unable to start microphone stream.")
                }

                while (isActive) {
                    val read = recorder.read(readBuf, 0, frameSize)
                    if (read <= 0) break

                    var sumSq = 0.0
                    var framePeak = 0f
                    for (i in 0 until read) {
                        val norm = readBuf[i] / Short.MAX_VALUE.toFloat()
                        sumSq += norm * norm
                        val a = abs(norm)
                        if (a > framePeak) framePeak = a
                        if (a > maxPeak) maxPeak = a
                        if (writePos < ringBuffer.size) {
                            ringBuffer[writePos++] = norm
                        }
                    }

                    val rms = sqrt(sumSq / max(1, read)).toFloat().coerceAtLeast(1e-5f)
                    val dbfs = (20f * log10(rms)).coerceIn(-80f, 0f)
                    onLevelUpdate(dbfs)

                    if (!triggered && framePeak >= 0.24f) {
                        triggered = true
                        writePos = 0
                        for (i in 0 until read) {
                            ringBuffer[writePos++] = readBuf[i] / Short.MAX_VALUE.toFloat()
                        }
                    } else if (triggered) {
                        postTriggerSamples += read
                        if (postTriggerSamples >= postTriggerTarget || writePos >= ringBuffer.size) {
                            break
                        }
                    } else if (writePos >= ringBuffer.size - frameSize) {
                        // Keep rolling headroom before clap arrives
                        writePos = 0
                    }

                    if (!triggered && System.currentTimeMillis() - startMs > maxWaitMs) {
                        return@withContext AudioCaptureResult.Failure(
                            "No clap transient detected within 5s. Clap sharply near the mic or run Studio Demo Impulse.",
                        )
                    }
                }

                val captured = ringBuffer.copyOf(writePos.coerceAtLeast(2048))
                val peakDb = (20f * log10(maxPeak.coerceAtLeast(1e-5f))).coerceIn(-80f, 0f)
                AudioCaptureResult.Success(captured, usedUnprocessed, peakDb)
            } catch (sec: SecurityException) {
                AudioCaptureResult.Failure("Microphone permission denied: ${sec.message ?: "check Settings"}")
            } catch (err: IllegalStateException) {
                AudioCaptureResult.Failure("Audio capture interrupted: ${err.message ?: "hardware error"}")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }

    @SuppressLint("MissingPermission")
    suspend fun playAndCaptureLogSweep(
        context: Context,
        preferUnprocessed: Boolean,
        onLevelUpdate: (Float) -> Unit,
    ): AudioCaptureResult =
        withContext(Dispatchers.IO) {
            val sampleRate = AcousticDspEngine.SAMPLE_RATE
            val sweepPcm = AcousticDspEngine.generateLogSineSweepPcm(sampleRate)
            val minRecBuf =
                AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            if (minRecBuf <= 0) {
                return@withContext AudioCaptureResult.Failure("Audio hardware unavailable for sweep capture.")
            }

            val (recorder, usedUnprocessed) = createAudioRecord(context, preferUnprocessed, sampleRate, minRecBuf * 2)
                ?: return@withContext AudioCaptureResult.Failure(
                    "Microphone permission missing or audio input busy.",
                )

            val track = createSweepAudioTrack(sampleRate, sweepPcm.size * 2)
                ?: run {
                    runCatching { recorder.release() }
                    return@withContext AudioCaptureResult.Failure("Audio output track unavailable.")
                }

            try {
                val captureTarget = sweepPcm.size + (sampleRate * 1.0f).toInt()
                val captured = FloatArray(captureTarget)
                var pos = 0
                var maxPeak = 0f
                val readBuf = ShortArray(1024)

                recorder.startRecording()
                val playJob =
                    launch {
                        delay(120)
                        track.play()
                        track.write(sweepPcm, 0, sweepPcm.size)
                    }

                while (isActive && pos < captureTarget) {
                    val n = recorder.read(readBuf, 0, minOf(readBuf.size, captureTarget - pos))
                    if (n <= 0) break
                    var sumSq = 0.0
                    for (i in 0 until n) {
                        val v = readBuf[i] / Short.MAX_VALUE.toFloat()
                        captured[pos++] = v
                        sumSq += v * v
                        val a = abs(v)
                        if (a > maxPeak) maxPeak = a
                    }
                    val rms = sqrt(sumSq / max(1, n)).toFloat().coerceAtLeast(1e-5f)
                    onLevelUpdate((20f * log10(rms)).coerceIn(-80f, 0f))
                }
                playJob.join()

                val ir = AcousticDspEngine.deconvolveRecordedSweep(captured.copyOf(pos), sampleRate)
                val peakDb = (20f * log10(maxPeak.coerceAtLeast(1e-5f))).coerceIn(-80f, 0f)
                AudioCaptureResult.Success(ir, usedUnprocessed, peakDb)
            } catch (sec: SecurityException) {
                AudioCaptureResult.Failure("Microphone permission denied: ${sec.message ?: "check Settings"}")
            } catch (err: IllegalStateException) {
                AudioCaptureResult.Failure("Sweep measurement failed: ${err.message ?: "hardware error"}")
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(
        context: Context,
        preferUnprocessed: Boolean,
        sampleRate: Int,
        bufferBytes: Int,
    ): Pair<AudioRecord, Boolean>? {
        val candidates =
            buildList {
                if (preferUnprocessed && supportsUnprocessedAudio(context)) {
                    add(MediaRecorder.AudioSource.UNPROCESSED to true)
                }
                add(MediaRecorder.AudioSource.VOICE_RECOGNITION to false)
                add(MediaRecorder.AudioSource.MIC to false)
            }

        for ((source, isUnprocessed) in candidates) {
            val rec =
                runCatching {
                    AudioRecord(
                        source,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferBytes,
                    )
                }.getOrNull()
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                return rec to isUnprocessed
            }
            runCatching { rec?.release() }
        }
        return null
    }

    private fun createSweepAudioTrack(
        sampleRate: Int,
        bufferBytes: Int,
    ): AudioTrack? =
        runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes.coerceAtLeast(4096))
                .build()
        }.getOrNull()
}
