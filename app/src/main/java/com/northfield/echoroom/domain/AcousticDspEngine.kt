package com.northfield.echoroom.domain

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object AcousticDspEngine {
    const val SAMPLE_RATE = 48000
    private const val SWEEP_DURATION_SEC = 2.4f
    private const val SWEEP_START_HZ = 20.0
    private const val SWEEP_END_HZ = 18000.0
    private const val DECAY_MIN_RT60 = 0.08f
    private const val DECAY_MAX_RT60 = 4.50f
    private const val CURVE_POINTS = 32

    fun generateLogSineSweepPcm(
        sampleRate: Int = SAMPLE_RATE,
        durationSeconds: Float = SWEEP_DURATION_SEC,
        amplitude: Float = 0.72f,
    ): ShortArray {
        val totalSamples = (sampleRate * durationSeconds).toInt().coerceAtLeast(1024)
        val output = ShortArray(totalSamples)
        val k = ln(SWEEP_END_HZ / SWEEP_START_HZ)
        val fadeSamples = (sampleRate * 0.04f).toInt().coerceAtLeast(1)

        for (i in 0 until totalSamples) {
            val tNorm = i.toDouble() / totalSamples.toDouble()
            val phase = 2.0 * PI * SWEEP_START_HZ * durationSeconds * (exp(tNorm * k) - 1.0) / k
            val env =
                when {
                    i < fadeSamples -> 0.5 * (1.0 - cos(PI * i / fadeSamples))
                    i > totalSamples - fadeSamples -> 0.5 * (1.0 - cos(PI * (totalSamples - i) / fadeSamples))
                    else -> 1.0
                }
            val sample = (sin(phase) * env * amplitude * Short.MAX_VALUE).toInt()
            output[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return output
    }

    fun generateSweepWavBytes(
        sampleRate: Int = SAMPLE_RATE,
        durationSeconds: Float = SWEEP_DURATION_SEC,
    ): ByteArray {
        val pcm = generateLogSineSweepPcm(sampleRate, durationSeconds)
        val dataBytes = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataBytes)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(1) // Mono
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataBytes)

        val wav = ByteArray(44 + dataBytes)
        header.array().copyInto(wav)
        val dataBuf = ByteBuffer.wrap(wav, 44, dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in pcm) {
            dataBuf.putShort(sample)
        }
        return wav
    }

    fun analyzeImpulseResponse(
        impulseSamples: FloatArray,
        sampleRate: Int = SAMPLE_RATE,
        calibration: MicCalibrationCurve? = null,
    ): List<BandDecayMetrics> {
        val aligned = alignToImpulsePeak(impulseSamples)
        return OctaveBand.entries.map { band ->
            val filtered = bandpassBiquad(aligned, sampleRate, band.centerHz.toDouble())
            val calOffsetDb = calibration?.let { interpolateCalibrationOffset(it, band.centerHz.toFloat()) } ?: 0f
            computeBandMetrics(band, filtered, sampleRate, calOffsetDb)
        }
    }

    fun deconvolveRecordedSweep(
        recordedSamples: FloatArray,
        sampleRate: Int = SAMPLE_RATE,
        durationSeconds: Float = SWEEP_DURATION_SEC,
    ): FloatArray {
        val sweep = generateLogSineSweepPcm(sampleRate, durationSeconds)
        val fftSize = nextPowerOfTwo(max(recordedSamples.size, sweep.size) * 2).coerceAtMost(262_144)
        val recRe = FloatArray(fftSize)
        val recIm = FloatArray(fftSize)
        val invRe = FloatArray(fftSize)
        val invIm = FloatArray(fftSize)

        val recCopyLen = min(recordedSamples.size, fftSize)
        for (i in 0 until recCopyLen) {
            recRe[i] = recordedSamples[i]
        }

        // Farina inverse filter: time-reversed sweep with -6 dB/octave decay envelope
        val k = ln(SWEEP_END_HZ / SWEEP_START_HZ)
        val nSweep = min(sweep.size, fftSize)
        for (i in 0 until nSweep) {
            val revIdx = sweep.size - 1 - i
            val tNorm = revIdx.toDouble() / sweep.size.toDouble()
            val ampCorrection = exp(-tNorm * k).toFloat()
            invRe[i] = (sweep[revIdx] / Short.MAX_VALUE.toFloat()) * ampCorrection
        }

        radix2Fft(recRe, recIm, invert = false)
        radix2Fft(invRe, invIm, invert = false)

        val outRe = FloatArray(fftSize)
        val outIm = FloatArray(fftSize)
        for (i in 0 until fftSize) {
            outRe[i] = recRe[i] * invRe[i] - recIm[i] * invIm[i]
            outIm[i] = recRe[i] * invIm[i] + recIm[i] * invRe[i]
        }
        radix2Fft(outRe, outIm, invert = true)

        val irLen = min(sampleRate * 2, fftSize)
        val ir = FloatArray(irLen)
        var peakIdx = 0
        var peakAbs = 0f
        for (i in outRe.indices) {
            val v = kotlin.math.abs(outRe[i])
            if (v > peakAbs) {
                peakAbs = v
                peakIdx = i
            }
        }
        val norm = if (peakAbs > 1e-6f) 1f / peakAbs else 1f
        for (i in 0 until irLen) {
            val src = (peakIdx + i) % fftSize
            ir[i] = outRe[src] * norm
        }
        return ir
    }

    fun synthesizeStudioImpulse(
        room: RoomDimensions,
        sampleRate: Int = SAMPLE_RATE,
    ): FloatArray {
        val durationSec = 1.6f
        val n = (sampleRate * durationSec).toInt()
        val ir = FloatArray(n)
        val sabineBase = calculateSabineRt60(room)
        ir[0] = 1.0f

        val modes = RoomGeometrySolver.solveModes(room, maxFreqHz = 280f)
        val rng = java.util.Random((room.lengthFt * 100 + room.widthFt * 10 + room.heightFt).toLong())
        for (i in 1 until n) {
            val t = i.toFloat() / sampleRate.toFloat()
            val decayBroadband = exp(-6.907755f * t / sabineBase)
            val noise = (rng.nextFloat() * 2f - 1f) * decayBroadband * 0.16f
            var modalSum = 0f
            for (m in modes.take(4)) {
                val modalDecay = exp(-6.907755f * t / (sabineBase * 1.38f))
                modalSum += sin(2.0 * PI * m.frequencyHz * t).toFloat() * modalDecay * 0.045f
            }
            ir[i] = noise + modalSum
        }
        return ir
    }

    fun calculateSabineRt60(room: RoomDimensions): Float {
        val lenM = room.lengthFt * 0.3048f
        val widM = room.widthFt * 0.3048f
        val hgtM = room.heightFt * 0.3048f
        val volume = (lenM * widM * hgtM).coerceAtLeast(1f)
        val area = 2f * (lenM * widM + lenM * hgtM + widM * hgtM)
        val alpha = room.sabineAbsorptionAlpha.coerceIn(0.05f, 0.85f)
        return (0.161f * volume / (area * alpha)).coerceIn(DECAY_MIN_RT60, DECAY_MAX_RT60)
    }

    fun computeBandMetrics(
        band: OctaveBand,
        samples: FloatArray,
        sampleRate: Int,
        calOffsetDb: Float = 0f,
    ): BandDecayMetrics {
        if (samples.isEmpty()) {
            return BandDecayMetrics(band, 0.35f, 0.32f, 0.34f, 0.35f, 35f, List(CURVE_POINTS) { -it * 1.8f })
        }

        val tailStart = (samples.size * 0.85f).toInt().coerceAtLeast(1)
        var tailPower = 0.0
        for (i in tailStart until samples.size) {
            tailPower += samples[i] * samples[i]
        }
        val noiseFloor = (tailPower / max(1, samples.size - tailStart)).coerceAtLeast(1e-12)

        val energy = DoubleArray(samples.size)
        var peakPower = 1e-12
        for (i in samples.indices) {
            val e = (samples[i] * samples[i]).toDouble()
            energy[i] = max(0.0, e - noiseFloor * 0.85)
            if (e > peakPower) peakPower = e
        }

        val snrDb = (10.0 * log10(peakPower / noiseFloor)).toFloat().coerceIn(5f, 75f)
        val edc = DoubleArray(samples.size)
        var running = 0.0
        for (i in samples.indices.reversed()) {
            running += energy[i]
            edc[i] = running
        }

        val maxEdc = edc.firstOrNull()?.coerceAtLeast(1e-12) ?: 1e-12
        val dbCurve = FloatArray(samples.size)
        for (i in samples.indices) {
            val rawDb = 10.0 * log10((edc[i] / maxEdc).coerceAtLeast(1e-8))
            dbCurve[i] = (rawDb + calOffsetDb * 0.05).toFloat().coerceIn(-75f, 0f)
        }

        val edt = regressRt60(dbCurve, sampleRate, upperDb = -0.5f, lowerDb = -10f, multiplier = 6f)
        val t20 = regressRt60(dbCurve, sampleRate, upperDb = -5f, lowerDb = -25f, multiplier = 3f)
        val t30 = regressRt60(dbCurve, sampleRate, upperDb = -5f, lowerDb = -35f, multiplier = 2f)

        val rt60 =
            when {
                snrDb >= 42f -> t30
                snrDb >= 28f -> t20
                else -> edt
            }.coerceIn(DECAY_MIN_RT60, DECAY_MAX_RT60)

        val sampledCurve = downsampleCurve(dbCurve, CURVE_POINTS)
        return BandDecayMetrics(
            band = band,
            rt60Seconds = rt60,
            edtSeconds = edt,
            t20Seconds = t20,
            t30Seconds = t30,
            snrDb = snrDb,
            schroederCurveDb = sampledCurve,
        )
    }

    fun interpolateCalibrationOffset(
        curve: MicCalibrationCurve,
        freqHz: Float,
    ): Float {
        val sorted = curve.points.sortedBy { it.frequencyHz }
        return when {
            sorted.isEmpty() -> 0f
            freqHz <= sorted.first().frequencyHz -> sorted.first().offsetDb
            freqHz >= sorted.last().frequencyHz -> sorted.last().offsetDb
            else -> {
                var result = 0f
                for (i in 0 until sorted.lastIndex) {
                    val a = sorted[i]
                    val b = sorted[i + 1]
                    if (freqHz in a.frequencyHz..b.frequencyHz) {
                        val span = (b.frequencyHz - a.frequencyHz).coerceAtLeast(1e-4f)
                        val t = (freqHz - a.frequencyHz) / span
                        result = a.offsetDb + t * (b.offsetDb - a.offsetDb)
                        break
                    }
                }
                result
            }
        }
    }

    private fun alignToImpulsePeak(samples: FloatArray): FloatArray {
        var maxIdx = 0
        var maxVal = 0f
        for (i in samples.indices) {
            val absV = kotlin.math.abs(samples[i])
            if (absV > maxVal) {
                maxVal = absV
                maxIdx = i
            }
        }
        return if (samples.isEmpty() || maxVal < 1e-6f) {
            samples
        } else {
            val sliced = samples.copyOfRange(maxIdx, samples.size)
            for (i in sliced.indices) {
                sliced[i] = sliced[i] / maxVal
            }
            sliced
        }
    }

    private fun bandpassBiquad(
        input: FloatArray,
        sampleRate: Int,
        centerHz: Double,
        q: Double = 1.414,
    ): FloatArray {
        val omega = 2.0 * PI * centerHz / sampleRate.toDouble()
        val sinW = sin(omega)
        val cosW = cos(omega)
        val alpha = sinW / (2.0 * q)

        val b0 = alpha
        val b1 = 0.0
        val b2 = -alpha
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosW
        val a2 = 1.0 - alpha

        val nb0 = b0 / a0
        val nb1 = b1 / a0
        val nb2 = b2 / a0
        val na1 = a1 / a0
        val na2 = a2 / a0

        val out = FloatArray(input.size)
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        for (i in input.indices) {
            val x0 = input[i].toDouble()
            val y0 = nb0 * x0 + nb1 * x1 + nb2 * x2 - na1 * y1 - na2 * y2
            out[i] = y0.toFloat()
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
        }
        return out
    }

    private fun regressRt60(
        dbCurve: FloatArray,
        sampleRate: Int,
        upperDb: Float,
        lowerDb: Float,
        multiplier: Float,
    ): Float {
        var startIdx = -1
        var endIdx = -1
        for (i in dbCurve.indices) {
            if (startIdx == -1 && dbCurve[i] <= upperDb) startIdx = i
            if (startIdx != -1 && dbCurve[i] <= lowerDb) {
                endIdx = i
                break
            }
        }
        if (startIdx == -1) startIdx = 0
        if (endIdx <= startIdx + 2) {
            endIdx = (dbCurve.size * 0.6f).toInt().coerceAtLeast(startIdx + 3).coerceAtMost(dbCurve.lastIndex)
        }

        var sumX = 0.0
        var sumY = 0.0
        var sumXX = 0.0
        var sumXY = 0.0
        val count = (endIdx - startIdx + 1).toDouble()
        for (i in startIdx..endIdx) {
            val x = i.toDouble() / sampleRate.toDouble()
            val y = dbCurve[i].toDouble()
            sumX += x
            sumY += y
            sumXX += x * x
            sumXY += x * y
        }
        val denom = count * sumXX - sumX * sumX
        val result =
            if (kotlin.math.abs(denom) < 1e-9) {
                0.40f
            } else {
                val slope = (count * sumXY - sumX * sumY) / denom
                if (slope >= -1.0) {
                    DECAY_MAX_RT60
                } else {
                    val spanDb = kotlin.math.abs(upperDb - lowerDb)
                    val tSpan = spanDb / kotlin.math.abs(slope)
                    (tSpan * multiplier).toFloat().coerceIn(DECAY_MIN_RT60, DECAY_MAX_RT60)
                }
            }
        return result
    }

    private fun downsampleCurve(
        dbCurve: FloatArray,
        points: Int,
    ): List<Float> {
        if (dbCurve.isEmpty()) return emptyList()
        val limitIdx = dbCurve.indexOfFirst { it <= -60f }.let { if (it > 8) it else dbCurve.lastIndex }
        return List(points) { idx ->
            val pos = (idx.toFloat() / (points - 1).coerceAtLeast(1) * limitIdx).toInt().coerceIn(0, dbCurve.lastIndex)
            dbCurve[pos]
        }
    }

    private fun nextPowerOfTwo(v: Int): Int {
        var n = 1
        while (n < v) n = n shl 1
        return n
    }

    internal fun radix2Fft(
        re: FloatArray,
        im: FloatArray,
        invert: Boolean,
    ) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]
                re[i] = re[j]
                re[j] = tr
                val ti = im[i]
                im[i] = im[j]
                im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = 2.0 * PI / len * if (invert) 1.0 else -1.0
            val wLenRe = cos(ang).toFloat()
            val wLenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                for (k in 0 until len / 2) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + len / 2] * wRe - im[i + k + len / 2] * wIm
                    val vIm = re[i + k + len / 2] * wIm + im[i + k + len / 2] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + len / 2] = uRe - vRe
                    im[i + k + len / 2] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
        if (invert) {
            val invN = 1f / n
            for (i in 0 until n) {
                re[i] *= invN
                im[i] *= invN
            }
        }
    }
}
