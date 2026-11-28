package cn.satinau.plus17wear.ui.particle

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class CloudRenderState { LOADING, PENDING, SCANNED, CONFIRMED }

private class Particle(
    var x: Float,
    var y: Float,
    var z: Float,
    var wx: Float,
    var wy: Float,
    var wz: Float,
    val tx: Float,
    val ty: Float,
    val tz: Float,
    val baseR: Float,
    val seed: Float,
    val size: Float,
    val alphaBase: Float,
    var colorVal: Float = 0f
)

private fun buildParticleSprites(): Array<ImageBitmap> {
    val levels = 17
    val s = 18
    val half = s / 2f
    return Array(levels) { i ->
        val t = i.toFloat() / (levels - 1)
        val r: Int
        val g: Int
        val b: Int
        if (t < 0.5f) {
            val k = t * 2f
            r = (148f + (88f - 148f) * k).roundToInt()
            g = (152f + (202f - 152f) * k).roundToInt()
            b = (245f + (236f - 245f) * k).roundToInt()
        } else {
            val k = (t - 0.5f) * 2f
            r = (88f + (74f - 88f) * k).roundToInt()
            g = (202f + (250f - 202f) * k).roundToInt()
            b = (236f + (202f - 236f) * k).roundToInt()
        }

        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                half, half, half,
                intArrayOf(
                    AndroidColor.argb(255, r, g, b),
                    AndroidColor.argb(217, r, g, b),
                    AndroidColor.argb(77, r, g, b),
                    AndroidColor.argb(0, r, g, b)
                ),
                floatArrayOf(0f, 0.38f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), paint)
        bmp.asImageBitmap()
    }
}

private fun createDenseCloud(count: Int): Array<Particle> {
    val rng = Random(System.nanoTime())
    val checkCount = (count * 0.76f).toInt()
    val leftCount = (checkCount * 0.36f).toInt()
    val aPt = floatArrayOf(-0.38f, 0.03f, 0f)
    val bPt = floatArrayOf(-0.10f, 0.31f, 0f)
    val cPt = floatArrayOf(0.42f, -0.29f, 0f)

    return Array(count) { i ->
        val u = rng.nextFloat()
        val v = rng.nextFloat()
        val theta = u * (PI * 2.0).toFloat()
        val phi = acos((2.0 * v - 1.0).coerceIn(-1.0, 1.0)).toFloat()
        val baseR = 0.16f + rng.nextFloat().pow(0.56f) * 0.80f

        val x = sin(phi) * cos(theta)
        val y = cos(phi)
        val z = sin(phi) * sin(theta)

        val tx: Float
        val ty: Float
        val tz: Float
        if (i < checkCount) {
            val isLeft = i < leftCount
            val segT = if (isLeft) i.toFloat() / leftCount else (i - leftCount).toFloat() / (checkCount - leftCount)
            val p0 = if (isLeft) aPt else bPt
            val p1 = if (isLeft) bPt else cPt
            val cx0 = p0[0] + (p1[0] - p0[0]) * segT
            val cy0 = p0[1] + (p1[1] - p0[1]) * segT
            val cz0 = p0[2] + (p1[2] - p0[2]) * segT

            val tubeAng = rng.nextFloat() * (PI * 2.0).toFloat()
            val tubePhi = acos((2.0 * rng.nextFloat() - 1.0).coerceIn(-1.0, 1.0)).toFloat()
            val tubeR = rng.nextFloat().pow(0.6f) * 0.078f
            tx = cx0 + tubeR * sin(tubePhi) * cos(tubeAng)
            ty = cy0 + tubeR * cos(tubePhi)
            tz = cz0 + tubeR * sin(tubePhi) * sin(tubeAng)
        } else {
            val ringAng = ((i - checkCount).toFloat() / (count - checkCount)) * (PI * 2.0).toFloat()
            val ringR = 0.78f + (rng.nextFloat() - 0.5f) * 0.055f
            tx = cos(ringAng) * ringR
            ty = sin(ringAng) * ringR
            tz = (rng.nextFloat() - 0.5f) * 0.09f
        }

        val isCore = i < (count * 0.78f).toInt()
        Particle(
            x = x, y = y, z = z,
            wx = x * baseR, wy = y * baseR, wz = z * baseR,
            tx = tx, ty = ty, tz = tz,
            baseR = baseR,
            seed = rng.nextFloat() * (PI * 2.0).toFloat(),
            // 适配手表高刷性能：2200 颗粒子配合微增半径保持与网页端一致的光学填充密度
            size = if (isCore) 1.8f + rng.nextFloat() * 1.3f else 2.9f + rng.nextFloat() * 1.4f,
            alphaBase = if (isCore) 0.58f + rng.nextFloat() * 0.32f else 0.74f + rng.nextFloat() * 0.26f
        )
    }
}

@Composable
fun ParticleCloudCanvas(
    sidHex: String?,
    proofHex: String?,
    renderState: CloudRenderState,
    modifier: Modifier = Modifier
) {
    val sprites = remember { buildParticleSprites() }
    val particles = remember { createDenseCloud(2200) }
    val frames = remember(sidHex, proofHex) {
        if (!sidHex.isNullOrBlank() && !proofHex.isNullOrBlank()) {
            runCatching { ParticleCloudEncoder.encodeSessionFrames(sidHex, proofHex) }
                .getOrElse { Array(4) { ByteArray(30) } }
        } else {
            Array(4) { ByteArray(30) }
        }
    }

    val startNanos = remember { System.nanoTime() }
    var lastFrameNanos by remember { mutableLongStateOf(startNanos) }
    var frameTickNanos by remember { mutableLongStateOf(startNanos) }
    var confirmStartMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(renderState) {
        if (renderState == CloudRenderState.CONFIRMED && confirmStartMs == 0L) {
            confirmStartMs = System.currentTimeMillis()
        } else if (renderState != CloudRenderState.CONFIRMED) {
            confirmStartMs = 0L
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now ->
                frameTickNanos = now
            }
        }
    }

    Canvas(modifier = modifier) {
        val nowNanos = frameTickNanos
        val dt = ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = nowNanos
        val t = (nowNanos - startNanos) / 1_000_000_000f
        val nowMs = System.currentTimeMillis()

        val side = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = side * 0.485f
        val scale = side / 432f

        // 纯深色背景（与网页端 #04060a 一致，保证手机端摄像头暗区定位准确）
        drawRect(Color(0xFF04060A))

        // 球心柔和底雾
        drawCircle(
            brush = Brush.radialGradient(
                0f to Color(0x3830D4BC),
                0.55f to Color(0x246856D8),
                1f to Color.Transparent,
                center = Offset(cx, cy),
                radius = radius * 0.96f
            ),
            radius = radius * 0.96f,
            center = Offset(cx, cy),
            blendMode = BlendMode.Plus
        )

        val isScanned = renderState == CloudRenderState.SCANNED
        val isConfirmed = renderState == CloudRenderState.CONFIRMED
        val speedMul = when {
            isScanned -> 1.55f
            isConfirmed -> 1.6f
            else -> 1.0f
        }

        val cycleTotal = (ParticleCloudEncoder.FRAME_MS * 4L).toFloat()
        val cyclePos = (nowMs % (ParticleCloudEncoder.FRAME_MS * 4L)).toFloat() / ParticleCloudEncoder.FRAME_MS.toFloat()
        val fIdx0 = floor(cyclePos.toDouble()).toInt() % 4
        val fIdx1 = (fIdx0 + 1) % 4
        val inFrameMs = (cyclePos - floor(cyclePos.toDouble()).toFloat()) * ParticleCloudEncoder.FRAME_MS.toFloat()
        val blend = if (inFrameMs <= ParticleCloudEncoder.STEADY_MS) {
            0f
        } else {
            ParticleCloudEncoder.smoothstep(
                (inFrameMs - ParticleCloudEncoder.STEADY_MS) /
                    (ParticleCloudEncoder.FRAME_MS - ParticleCloudEncoder.STEADY_MS).toFloat()
            )
        }
        val bits0 = frames[fIdx0]
        val bits1 = frames[fIdx1]

        val ax = t * 0.22f * speedMul
        val ay = t * 0.31f * speedMul
        val az = sin(t * 0.16f) * 0.38f
        val cxA = cos(ax); val sxA = sin(ax)
        val cyA = cos(ay); val syA = sin(ay)
        val czA = cos(az); val szA = sin(az)

        val codePhi = sin(t * 0.14f) * 0.45f
        val focal = 2.7f
        val colorLerp = (dt * 11f).coerceAtMost(1f)
        val maxSpriteIdx = sprites.size - 1

        val confirmElapsed = if (isConfirmed && confirmStartMs > 0L) (nowMs - confirmStartMs) / 1000f else 0f
        val yaw = sin(confirmElapsed * 1.7f) * 0.28f
        val pitch = cos(confirmElapsed * 1.2f) * 0.14f
        val cyC = cos(yaw); val syC = sin(yaw)
        val cpC = cos(pitch); val spC = sin(pitch)
        val morphLerp = 1f - exp(-dt * 5.8f)

        val kFreq = 2.4f
        val fullStep = 0.18f * speedMul * dt

        for (p in particles) {
            val x3: Float
            val y3: Float
            val z2: Float

            if (!isConfirmed) {
                val a1 = kFreq * p.x + 0.32f * t; val b1 = kFreq * p.y - 0.26f * t
                val a2 = kFreq * p.y + 0.29f * t; val b2 = kFreq * p.z + 0.23f * t
                val a3 = kFreq * p.z - 0.27f * t; val b3 = kFreq * p.x + 0.20f * t

                val gx = kFreq * cos(a1) * cos(b1) - kFreq * sin(a3) * sin(b3)
                val gy = -kFreq * sin(a1) * sin(b1) + kFreq * cos(a2) * cos(b2)
                val gz = -kFreq * sin(a2) * sin(b2) + kFreq * cos(a3) * cos(b3)

                p.x += (p.y * gz - p.z * gy) * fullStep
                p.y += (p.z * gx - p.x * gz) * fullStep
                p.z += (p.x * gy - p.y * gx) * fullStep
                val nl = kotlin.math.sqrt(p.x * p.x + p.y * p.y + p.z * p.z).coerceAtLeast(1e-6f)
                p.x /= nl; p.y /= nl; p.z /= nl

                val curR = if (isScanned) {
                    p.baseR * (0.90f + 0.08f * sin(t * 2.2f + p.seed))
                } else {
                    p.baseR * (0.96f + 0.05f * sin(t * 0.65f + p.seed))
                }
                val px3 = p.x * curR
                val py3 = p.y * curR
                val pz3 = p.z * curR

                val y1 = py3 * cxA - pz3 * sxA
                val z1 = py3 * sxA + pz3 * cxA
                val x2 = px3 * cyA + z1 * syA
                z2 = -px3 * syA + z1 * cyA
                x3 = x2 * czA - y1 * szA
                y3 = x2 * szA + y1 * czA

                p.wx = x3; p.wy = y3; p.wz = z2
            } else {
                val breathScale = 1f + 0.025f * sin(confirmElapsed * 2.2f + p.seed)
                val bx = p.tx * breathScale
                val by = p.ty * breathScale
                val bz = p.tz * breathScale

                val ry1 = by * cpC - bz * spC
                val rz1 = by * spC + bz * cpC
                val rx2 = bx * cyC + rz1 * syC
                val rz2 = -bx * syC + rz1 * cyC

                p.wx += (rx2 - p.wx) * morphLerp
                p.wy += (ry1 - p.wy) * morphLerp
                p.wz += (rz2 - p.wz) * morphLerp

                x3 = p.wx; y3 = p.wy; z2 = p.wz
            }

            val persp = focal / (focal - z2)
            val sx = x3 * persp
            val sy = y3 * persp
            val rNorm = hypot(sx, sy)
            if (!isConfirmed && rNorm > 0.99f) continue

            val px = cx + sx * radius
            val py = cy + sy * radius

            var targetPol = 1.0f
            if (!isConfirmed) {
                if (isScanned) {
                    targetPol = 0.5f + 0.4f * sin(t * 2.0f + p.seed)
                } else if (renderState == CloudRenderState.LOADING) {
                    targetPol = 0.25f
                } else {
                    val relAng = atan2(sy, sx) - codePhi
                    val p0 = ParticleCloudEncoder.sampleFrameSmooth(bits0, rNorm, relAng)
                    targetPol = if (blend > 0f) {
                        p0 + (ParticleCloudEncoder.sampleFrameSmooth(bits1, rNorm, relAng) - p0) * blend
                    } else {
                        p0
                    }
                }
            }
            p.colorVal += (targetPol - p.colorVal) * colorLerp

            val depth = ((z2 + 1.2f) / 1.75f).coerceIn(0.42f, 1.25f)
            val breath = 0.92f + 0.08f * sin(t * 0.65f + p.seed)
            val alpha = (p.alphaBase * depth * breath).coerceIn(0f, 1f)
            val drawSize = (p.size * scale * persp * (0.62f + 0.48f * depth)).coerceAtLeast(1f)
            val dstDim = (drawSize * 2f).roundToInt().coerceAtLeast(2)

            val sIdx = (((p.colorVal + 1f) * 0.5f) * maxSpriteIdx).roundToInt().coerceIn(0, maxSpriteIdx)
            drawImage(
                image = sprites[sIdx],
                dstOffset = IntOffset((px - drawSize).roundToInt(), (py - drawSize).roundToInt()),
                dstSize = IntSize(dstDim, dstDim),
                alpha = alpha,
                blendMode = BlendMode.Plus
            )
        }

        // 边缘柔和暗角消融
        drawRect(
            brush = Brush.radialGradient(
                0.82f to Color.Transparent,
                1f to Color(0xF504060A),
                center = Offset(cx, cy),
                radius = side * 0.52f
            )
        )
    }
}
