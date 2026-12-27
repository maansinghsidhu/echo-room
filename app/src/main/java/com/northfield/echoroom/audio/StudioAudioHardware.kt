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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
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
                return@withContext AudioCaptureResult.Failure("Audio input hardware unavailable on this device.")
            }

            val recPair = createAudioRecord(context, preferUnprocessed, sampleRate, minBuf * 2)
                ?: return@withContext AudioCaptureResult.Failure("Microphone permission missing or audio input busy.")
            val (recorder, usedUnprocessed) = recPair

            try {
                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    AudioCaptureResult.Failure("Unable to start microphone stream.")
                } else {
                    readClapWindow(
                        recorder = recorder,
                        sampleRate = sampleRate,
                        maxWaitMs = maxWaitMs,
                        usedUnprocessed = usedUnprocessed,
                        onLevelUpdate = onLevelUpdate,
                        scope = this,
                    )
                }
            } catch (sec: SecurityException) {
                AudioCaptureResult.Failure("Microphone permission denied: ${sec.message ?: "check Settings"}")
            } catch (err: IllegalStateException) {
                AudioCaptureResult.Failure("Audio capture interrupted: ${err.message ?: "hardware error"}")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }

    private fun readClapWindow(
        recorder: AudioRecord,
        sampleRate: Int,
        maxWaitMs: Long,
        usedUnprocessed: Boolean,
        onLevelUpdate: (Float) -> Unit,
        scope: CoroutineScope,
    ): AudioCaptureResult {
        val frameSize = 1024
        val readBuf = ShortArray(frameSize)
        val ringBuffer = FloatArray(sampleRate * 2)
        var writePos = 0
        var triggered = false
        var postTriggerSamples = 0
        val postTriggerTarget = (sampleRate * 1.15f).toInt()
        var maxPeak = 0f
        val startMs = System.currentTimeMillis()
        var keepReading = true

        while (scope.isActive && keepReading) {
            val read = recorder.read(readBuf, 0, frameSize)
            if (read <= 0) {
                keepReading = false
            } else {
                val framePeak = copyNormalizedFrame(readBuf, read, ringBuffer, writePos)
                writePos = (writePos + read).coerceAtMost(ringBuffer.size)
                maxPeak = max(maxPeak, framePeak)
                onLevelUpdate(computeFrameDbfs(readBuf, read))

                if (!triggered && framePeak >= 0.24f) {
                    triggered = true
                    writePos = copyNormalizedFrameReset(readBuf, read, ringBuffer)
                } else if (triggered) {
                    postTriggerSamples += read
                    if (postTriggerSamples >= postTriggerTarget || writePos >= ringBuffer.size) {
                        keepReading = false
                    }
                } else if (writePos >= ringBuffer.size - frameSize) {
                    writePos = 0
                }

                if (!triggered && System.currentTimeMillis() - startMs > maxWaitMs) {
                    return AudioCaptureResult.Failure(
                        "No clap transient within 5s. Clap near mic or run Studio Reference Impulse.",
                    )
                }
            }
        }

        val captured = ringBuffer.copyOf(writePos.coerceAtLeast(2048))
        val peakDb = (20f * log10(maxPeak.coerceAtLeast(1e-5f))).coerceIn(-80f, 0f)
        return AudioCaptureResult.Success(captured, usedUnprocessed, peakDb)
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

            val recPair = createAudioRecord(context, preferUnprocessed, sampleRate, minRecBuf * 2)
                ?: return@withContext AudioCaptureResult.Failure("Microphone permission missing or audio input busy.")
            val (recorder, usedUnprocessed) = recPair
            val track = createSweepAudioTrack(sampleRate, sweepPcm.size * 2)
            if (track == null) {
                runCatching { recorder.release() }
                return@withContext AudioCaptureResult.Failure("Audio output track unavailable.")
            }

            try {
                executeSweepCapture(recorder, track, sweepPcm, sampleRate, usedUnprocessed, onLevelUpdate)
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

    private suspend fun executeSweepCapture(
        recorder: AudioRecord,
        track: AudioTrack,
        sweepPcm: ShortArray,
        sampleRate: Int,
        usedUnprocessed: Boolean,
        onLevelUpdate: (Float) -> Unit,
    ): AudioCaptureResult =
        coroutineScope {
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

            var active = true
            while (isActive && pos < captureTarget && active) {
                val n = recorder.read(readBuf, 0, minOf(readBuf.size, captureTarget - pos))
                if (n <= 0) {
                    active = false
                } else {
                    val framePeak = copyNormalizedFrame(readBuf, n, captured, pos)
                    pos += n
                    maxPeak = max(maxPeak, framePeak)
                    onLevelUpdate(computeFrameDbfs(readBuf, n))
                }
            }
            playJob.join()

            val ir = AcousticDspEngine.deconvolveRecordedSweep(captured.copyOf(pos), sampleRate)
            val peakDb = (20f * log10(maxPeak.coerceAtLeast(1e-5f))).coerceIn(-80f, 0f)
            AudioCaptureResult.Success(ir, usedUnprocessed, peakDb)
        }

    private fun copyNormalizedFrame(
        readBuf: ShortArray,
        count: Int,
        dest: FloatArray,
        offset: Int,
    ): Float {
        var peak = 0f
        var idx = offset
        for (i in 0 until count) {
            if (idx >= dest.size) break
            val norm = readBuf[i] / Short.MAX_VALUE.toFloat()
            dest[idx++] = norm
            val a = abs(norm)
            if (a > peak) peak = a
        }
        return peak
    }

    private fun copyNormalizedFrameReset(
        readBuf: ShortArray,
        count: Int,
        dest: FloatArray,
    ): Int {
        var idx = 0
        for (i in 0 until count) {
            if (idx >= dest.size) break
            dest[idx++] = readBuf[i] / Short.MAX_VALUE.toFloat()
        }
        return idx
    }

    private fun computeFrameDbfs(
        readBuf: ShortArray,
        count: Int,
    ): Float {
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = readBuf[i] / Short.MAX_VALUE.toFloat()
            sumSq += v * v
        }
        val rms = sqrt(sumSq / max(1, count)).toFloat().coerceAtLeast(1e-5f)
        return (20f * log10(rms)).coerceIn(-80f, 0f)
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
