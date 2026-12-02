package cn.satinau.wear17plus.ui.particle

import kotlin.math.PI
import kotlin.math.abs

object ParticleCloudEncoder {
    private const val MASK30 = 0x2a5c396d
    const val FRAME_MS = 720L
    const val STEADY_MS = 460L
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val INV_TWO_PI_10 = 10f / TWO_PI
    private const val INV_TWO_PI_20 = 20f / TWO_PI
    private const val RAD_TO_DEG = (180.0 / PI).toFloat()
    val ANCHOR_DEGS = floatArrayOf(0f, 110f, 250f)

    private fun crc12Bits(bits18: ByteArray): Int {
        var crc = 0
        for (i in 0 until 18) {
            val bit = bits18[i].toInt() xor ((crc ushr 11) and 1)
            crc = ((crc shl 1) and 0xfff) xor (if (bit != 0) 0x80f else 0)
        }
        return crc
    }

    private fun encodeFrame30(frameId: Int, chunk16: Int): ByteArray {
        val bits18 = ByteArray(18)
        bits18[0] = ((frameId ushr 1) and 1).toByte()
        bits18[1] = (frameId and 1).toByte()
        for (i in 0 until 16) {
            bits18[2 + i] = ((chunk16 ushr (15 - i)) and 1).toByte()
        }
        val crc = crc12Bits(bits18)
        val bits30 = ByteArray(30)
        bits18.copyInto(bits30, 0, 0, 18)
        for (i in 0 until 12) {
            bits30[18 + i] = ((crc ushr (11 - i)) and 1).toByte()
        }
        for (i in 0 until 30) {
            bits30[i] = (bits30[i].toInt() xor ((MASK30 ushr (29 - i)) and 1)).toByte()
        }
        return bits30
    }

    fun encodeSessionFrames(sidHex: String, proofHex: String): Array<ByteArray> {
        val cleanSid = sidHex.lowercase().filter { it in '0'..'9' || it in 'a'..'f' }
        val cleanProof = proofHex.lowercase().filter { it in '0'..'9' || it in 'a'..'f' }
        require(cleanSid.length == 10 && cleanProof.length == 6) {
            "Invalid sid or opticalProof"
        }
        val total64 = (cleanSid.toULong(16) shl 24) or cleanProof.toULong(16)
        return Array(4) { id ->
            val shift = (3 - id) * 16
            val chunk = ((total64 shr shift) and 0xffffUL).toInt()
            encodeFrame30(id, chunk)
        }
    }

    fun toPolarityFrames(frames: Array<ByteArray>): Array<FloatArray> =
        Array(frames.size) { f ->
            val src = frames[f]
            FloatArray(src.size) { i -> if (src[i].toInt() == 1) 1f else -1f }
        }

    fun smoothstep(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun sampleRingBlended(
        bits0: FloatArray,
        bits1: FloatArray,
        blend: Float,
        a: Float,
        count: Int,
        invTwoPiTimesCount: Float,
        offset: Int
    ): Float {
        val f = a * invTwoPiTimesCount
        var i0 = f.toInt()
        if (i0 >= count) i0 = 0
        val i1 = if (i0 + 1 == count) 0 else i0 + 1
        val local = f - i0
        val frac = if (local < 0.75f) 0f else smoothstep((local - 0.75f) * 4f)
        val idx0 = offset + i0
        val idx1 = offset + i1
        val s0 = bits0[idx0] + (bits0[idx1] - bits0[idx0]) * frac
        if (blend <= 0f) return s0
        val s1 = bits1[idx0] + (bits1[idx1] - bits1[idx0]) * frac
        return s0 + (s1 - s0) * blend
    }

    private fun sampleAnchor(a: Float): Float {
        val deg = a * RAD_TO_DEG
        var best = -1f
        for (i in 0 until 3) {
            var diff = deg - ANCHOR_DEGS[i]
            if (diff > 180f) diff -= 360f
            else if (diff < -180f) diff += 360f
            val d = abs(diff)
            if (d < 20f) {
                val v = 1f - 2f * smoothstep((d - 10f) * 0.1f)
                if (v > best) best = v
            }
        }
        return best
    }

    fun sampleBlendedFrame(
        bits0: FloatArray,
        bits1: FloatArray,
        blend: Float,
        rNorm: Float,
        relAng: Float
    ): Float {
        var a = relAng % TWO_PI
        if (a < 0f) a += TWO_PI

        if (rNorm < 0.44f) {
            return sampleRingBlended(bits0, bits1, blend, a, 10, INV_TWO_PI_10, 0)
        }
        if (rNorm < 0.56f) {
            val k = smoothstep((rNorm - 0.44f) / 0.12f)
            val r0 = sampleRingBlended(bits0, bits1, blend, a, 10, INV_TWO_PI_10, 0)
            val r1 = sampleRingBlended(bits0, bits1, blend, a, 20, INV_TWO_PI_20, 10)
            return r0 + (r1 - r0) * k
        }
        if (rNorm < 0.74f) {
            return sampleRingBlended(bits0, bits1, blend, a, 20, INV_TWO_PI_20, 10)
        }
        if (rNorm < 0.82f) {
            val k = smoothstep((rNorm - 0.74f) / 0.08f)
            val r1 = sampleRingBlended(bits0, bits1, blend, a, 20, INV_TWO_PI_20, 10)
            val anc = sampleAnchor(a)
            return r1 + (anc - r1) * k
        }
        return sampleAnchor(a)
    }
}
