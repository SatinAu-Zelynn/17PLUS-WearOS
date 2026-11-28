package cn.satinau.plus17wear.ui.particle

object ParticleCloudEncoder {
    private const val MASK30 = 0x2a5c396d
    const val FRAME_MS = 720L
    const val STEADY_MS = 460L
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

    fun smoothstep(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    // 连续插值采样单帧极坐标色相场 [-1, +1]
    fun sampleFrameSmooth(bits: ByteArray, rNorm: Float, relAng: Float): Float {
        val twoPi = (Math.PI * 2.0).toFloat()
        val a = ((relAng % twoPi) + twoPi) % twoPi

        fun sampleRing(count: Int, offset: Int): Float {
            val f = (a / twoPi) * count
            val fFloor = kotlin.math.floor(f.toDouble()).toInt()
            val i0 = ((fFloor % count) + count) % count
            val i1 = (i0 + 1) % count
            val local = f - fFloor
            val frac = if (local < 0.75f) 0f else smoothstep((local - 0.75f) / 0.25f)
            val v0 = if (bits[offset + i0].toInt() == 1) 1f else -1f
            val v1 = if (bits[offset + i1].toInt() == 1) 1f else -1f
            return v0 + (v1 - v0) * frac
        }

        fun sampleAnchor(): Float {
            val deg = (a * 180f / Math.PI.toFloat())
            var best = -1f
            for (anc in ANCHOR_DEGS) {
                val d = kotlin.math.abs((((deg - anc + 540f) % 360f + 360f) % 360f) - 180f)
                if (d < 20f) {
                    val v = 1f - 2f * smoothstep((d - 10f) / 10f)
                    if (v > best) best = v
                }
            }
            return best
        }

        if (rNorm < 0.44f) return sampleRing(10, 0)
        if (rNorm < 0.56f) {
            val k = smoothstep((rNorm - 0.44f) / 0.12f)
            return sampleRing(10, 0) * (1f - k) + sampleRing(20, 10) * k
        }
        if (rNorm < 0.74f) return sampleRing(20, 10)
        if (rNorm < 0.82f) {
            val k = smoothstep((rNorm - 0.74f) / 0.08f)
            return sampleRing(20, 10) * (1f - k) + sampleAnchor() * k
        }
        return sampleAnchor()
    }
}
