package cn.satinau.wear17plus.ui.particle

import android.graphics.Bitmap
import android.graphics.BlendMode as AndroidBlendMode
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class CloudRenderState { LOADING, PENDING, SCANNED, CONFIRMED }

/** 4096 项线性插值正弦查表（16KB 驻留 L1 缓存，最大误差 < 1e-6） */
private object FastTrig {
    private const val SIZE = 4096
    private const val MASK = SIZE - 1
    private const val QUARTER = SIZE ushr 2
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val SCALE = SIZE / TWO_PI

    val SIN_TABLE = FloatArray(SIZE) { i ->
        sin((i.toDouble() / SIZE) * PI * 2.0).toFloat()
    }

    inline fun sinCos(rad: Float, out: (s: Float, c: Float) -> Unit) {
        val f = rad * SCALE
        var i = f.toInt()
        if (f < i) i -= 1
        val frac = f - i
        val sIdx0 = i and MASK
        val sIdx1 = (i + 1) and MASK
        val s0 = SIN_TABLE[sIdx0]
        val sVal = s0 + (SIN_TABLE[sIdx1] - s0) * frac

        val cIdx0 = (i + QUARTER) and MASK
        val cIdx1 = (i + QUARTER + 1) and MASK
        val c0 = SIN_TABLE[cIdx0]
        val cVal = c0 + (SIN_TABLE[cIdx1] - c0) * frac
        out(sVal, cVal)
    }
}

/** 单例缓存 17 级粒子精灵图集：1 张 340×20 Bitmap 替代 17 张独立 Bitmap，消除纹理切换 */
private object ParticleAtlasCache {
    const val LEVELS = 17
    private const val SPRITE_SIZE = 18
    private const val CELL_STRIDE = 20

    val srcRects: Array<Rect> = Array(LEVELS) { i ->
        val left = i * CELL_STRIDE + 1
        Rect(left, 1, left + SPRITE_SIZE, 1 + SPRITE_SIZE)
    }

    val atlas: Bitmap by lazy {
        val half = SPRITE_SIZE / 2f
        val bmp = Bitmap.createBitmap(LEVELS * CELL_STRIDE, CELL_STRIDE, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until LEVELS) {
            val t = i.toFloat() / (LEVELS - 1)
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
            val left = (i * CELL_STRIDE + 1).toFloat()
            val top = 1f
            paint.shader = RadialGradient(
                left + half, top + half, half,
                intArrayOf(
                    AndroidColor.argb(255, r, g, b),
                    AndroidColor.argb(217, r, g, b),
                    AndroidColor.argb(77, r, g, b),
                    AndroidColor.argb(0, r, g, b)
                ),
                floatArrayOf(0f, 0.38f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(left, top, left + SPRITE_SIZE, top + SPRITE_SIZE, paint)
        }
        bmp
    }
}

/** SoA 扁平粒子云引擎：连续内存布局 + 每帧零临时对象分配 */
private class ParticleCloudEngine(val count: Int = 2200) {
    val px = FloatArray(count)
    val py = FloatArray(count)
    val pz = FloatArray(count)
    val wx = FloatArray(count)
    val wy = FloatArray(count)
    val wz = FloatArray(count)
    val tx = FloatArray(count)
    val ty = FloatArray(count)
    val tz = FloatArray(count)
    val baseR = FloatArray(count)
    val seedSin = FloatArray(count)
    val seedCos = FloatArray(count)
    val size = FloatArray(count)
    val alphaBase = FloatArray(count)
    val colorVal = FloatArray(count)

    val startNanos = System.nanoTime()
    var lastFrameNanos = startNanos
    var confirmStartMs = 0L

    val dstRect = RectF()
    val spritePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        blendMode = AndroidBlendMode.PLUS
    }

    init {
        val rng = Random(System.nanoTime())
        val twoPi = (PI * 2.0).toFloat()
        val checkCount = (count * 0.76f).toInt()
        val leftCount = (checkCount * 0.36f).toInt()
        val coreLimit = (count * 0.78f).toInt()
        val ax0 = -0.38f; val ay0 = 0.03f
        val bx0 = -0.10f; val by0 = 0.31f
        val cx0 = 0.42f; val cy0 = -0.29f

        for (i in 0 until count) {
            val theta = rng.nextFloat() * twoPi
            val phi = acos((2.0 * rng.nextFloat() - 1.0).coerceIn(-1.0, 1.0)).toFloat()
            val br = 0.16f + rng.nextFloat().pow(0.56f) * 0.80f
            val sinPhi = sin(phi)
            val x = sinPhi * cos(theta)
            val y = cos(phi)
            val z = sinPhi * sin(theta)

            px[i] = x; py[i] = y; pz[i] = z
            wx[i] = x * br; wy[i] = y * br; wz[i] = z * br
            baseR[i] = br

            if (i < checkCount) {
                val isLeft = i < leftCount
                val segT = if (isLeft) i.toFloat() / leftCount else (i - leftCount).toFloat() / (checkCount - leftCount)
                val p0x = if (isLeft) ax0 else bx0
                val p0y = if (isLeft) ay0 else by0
                val p1x = if (isLeft) bx0 else cx0
                val p1y = if (isLeft) by0 else cy0
                val cxPt = p0x + (p1x - p0x) * segT
                val cyPt = p0y + (p1y - p0y) * segT

                val tubeAng = rng.nextFloat() * twoPi
                val tubePhi = acos((2.0 * rng.nextFloat() - 1.0).coerceIn(-1.0, 1.0)).toFloat()
                val tubeR = rng.nextFloat().pow(0.6f) * 0.078f
                val sinTube = sin(tubePhi)
                tx[i] = cxPt + tubeR * sinTube * cos(tubeAng)
                ty[i] = cyPt + tubeR * cos(tubePhi)
                tz[i] = tubeR * sinTube * sin(tubeAng)
            } else {
                val ringAng = ((i - checkCount).toFloat() / (count - checkCount)) * twoPi
                val ringR = 0.78f + (rng.nextFloat() - 0.5f) * 0.055f
                tx[i] = cos(ringAng) * ringR
                ty[i] = sin(ringAng) * ringR
                tz[i] = (rng.nextFloat() - 0.5f) * 0.09f
            }

            val seed = rng.nextFloat() * twoPi
            seedSin[i] = sin(seed)
            seedCos[i] = cos(seed)
            val isCore = i < coreLimit
            size[i] = if (isCore) 1.8f + rng.nextFloat() * 1.3f else 2.9f + rng.nextFloat() * 1.4f
            alphaBase[i] = if (isCore) 0.58f + rng.nextFloat() * 0.32f else 0.74f + rng.nextFloat() * 0.26f
        }
    }

    fun resetLastFrameNanos() {
        lastFrameNanos = System.nanoTime()
    }
}

@Composable
fun ParticleCloudCanvas(
    sidHex: String?,
    proofHex: String?,
    renderState: CloudRenderState,
    modifier: Modifier = Modifier
) {
    // 后台线程预热粒子数组与精灵图集，避免冷启动首帧阻塞主线程
    var readyAssets by remember { mutableStateOf<Pair<ParticleCloudEngine, Bitmap>?>(null) }
    LaunchedEffect(Unit) {
        if (readyAssets == null) {
            readyAssets = withContext(Dispatchers.Default) {
                ParticleCloudEngine(2200) to ParticleAtlasCache.atlas
            }
        }
    }

    val polarityFrames = remember(sidHex, proofHex) {
        val raw = if (!sidHex.isNullOrBlank() && !proofHex.isNullOrBlank()) {
            runCatching { ParticleCloudEncoder.encodeSessionFrames(sidHex, proofHex) }
                .getOrElse { Array(4) { ByteArray(30) } }
        } else {
            Array(4) { ByteArray(30) }
        }
        ParticleCloudEncoder.toPolarityFrames(raw)
    }

    var frameTickNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(renderState, readyAssets) {
        val engine = readyAssets?.first ?: return@LaunchedEffect
        if (renderState == CloudRenderState.CONFIRMED && engine.confirmStartMs == 0L) {
            engine.confirmStartMs = System.currentTimeMillis()
        } else if (renderState != CloudRenderState.CONFIRMED) {
            engine.confirmStartMs = 0L
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, readyAssets) {
        val engine = readyAssets?.first ?: return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            engine.resetLastFrameNanos()
            while (true) {
                withFrameNanos { now ->
                    frameTickNanos = now
                }
            }
        }
    }

    Spacer(
        modifier = modifier.drawWithCache {
            val side = size.minDimension
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val radius = side * 0.485f
            val scale = side / 432f
            val bgColor = Color(0xFF04060A)

            val fogRadius = radius * 0.96f
            val centerFogBrush = Brush.radialGradient(
                0f to Color(0x3830D4BC),
                0.55f to Color(0x246856D8),
                1f to Color.Transparent,
                center = Offset(cx, cy),
                radius = fogRadius
            )
            val vignetteBrush = Brush.radialGradient(
                0.82f to Color.Transparent,
                1f to Color(0xF504060A),
                center = Offset(cx, cy),
                radius = side * 0.52f
            )
            val srcRects = ParticleAtlasCache.srcRects

            onDrawBehind {
                drawRect(bgColor)
                val pair = readyAssets ?: return@onDrawBehind
                val engine = pair.first
                val atlas = pair.second

                val nowNanos = frameTickNanos.takeIf { it > 0L } ?: System.nanoTime()
                val dt = ((nowNanos - engine.lastFrameNanos) * 1e-9f).coerceIn(0.001f, 0.05f)
                engine.lastFrameNanos = nowNanos
                val t = (nowNanos - engine.startNanos) * 1e-9f
                val nowMs = System.currentTimeMillis()

                drawCircle(
                    brush = centerFogBrush,
                    radius = fogRadius,
                    center = Offset(cx, cy),
                    blendMode = BlendMode.Plus
                )

                val isScanned = renderState == CloudRenderState.SCANNED
                val isConfirmed = renderState == CloudRenderState.CONFIRMED
                val isLoading = renderState == CloudRenderState.LOADING
                val speedMul = when {
                    isScanned -> 1.55f
                    isConfirmed -> 1.6f
                    else -> 1.0f
                }

                val frameMsF = ParticleCloudEncoder.FRAME_MS.toFloat()
                val cyclePos = (nowMs % (ParticleCloudEncoder.FRAME_MS * 4L)).toFloat() / frameMsF
                val fIdx0 = cyclePos.toInt() and 3
                val fIdx1 = (fIdx0 + 1) and 3
                val inFrameMs = (cyclePos - fIdx0) * frameMsF
                val blend = if (inFrameMs <= ParticleCloudEncoder.STEADY_MS) {
                    0f
                } else {
                    ParticleCloudEncoder.smoothstep(
                        (inFrameMs - ParticleCloudEncoder.STEADY_MS) /
                                (ParticleCloudEncoder.FRAME_MS - ParticleCloudEncoder.STEADY_MS).toFloat()
                    )
                }
                val bits0 = polarityFrames[fIdx0]
                val bits1 = polarityFrames[fIdx1]

                // 循环外预计算 3×3 旋转矩阵 R = Rz(az) * Ry(ay) * Rx(ax)
                val ax = t * 0.22f * speedMul
                val ay = t * 0.31f * speedMul
                val az = sin(t * 0.16f) * 0.38f
                val cxA = cos(ax); val sxA = sin(ax)
                val cyA = cos(ay); val syA = sin(ay)
                val czA = cos(az); val szA = sin(az)
                val m00 = cyA * czA
                val m01 = sxA * syA * czA - cxA * szA
                val m02 = cxA * syA * czA + sxA * szA
                val m10 = cyA * szA
                val m11 = sxA * syA * szA + cxA * czA
                val m12 = cxA * syA * szA - sxA * czA
                val m20 = -syA
                val m21 = sxA * cyA
                val m22 = cxA * cyA

                // 循环外预计算确认态 3×3 旋转矩阵 Ry(yaw) * Rx(pitch)
                val confirmElapsed = if (isConfirmed && engine.confirmStartMs > 0L) {
                    (nowMs - engine.confirmStartMs) * 0.001f
                } else 0f
                val yaw = sin(confirmElapsed * 1.7f) * 0.28f
                val pitch = cos(confirmElapsed * 1.2f) * 0.14f
                val cyC = cos(yaw); val syC = sin(yaw)
                val cpC = cos(pitch); val spC = sin(pitch)
                val c00 = cyC; val c01 = spC * syC; val c02 = cpC * syC
                val c11 = cpC; val c12 = -spC
                val c20 = -syC; val c21 = spC * cyC; val c22 = cpC * cyC

                // 循环外预计算时间相位三角值（和角公式降维）
                val st1 = sin(0.32f * t); val ct1 = cos(0.32f * t)
                val st2 = sin(-0.26f * t); val ct2 = cos(-0.26f * t)
                val st3 = sin(0.29f * t); val ct3 = cos(0.29f * t)
                val st4 = sin(0.23f * t); val ct4 = cos(0.23f * t)
                val st5 = sin(-0.27f * t); val ct5 = cos(-0.27f * t)
                val st6 = sin(0.20f * t); val ct6 = cos(0.20f * t)

                val s065 = sin(t * 0.65f); val c065 = cos(t * 0.65f)
                val sinT22 = sin(t * 2.2f); val cosT22 = cos(t * 2.2f)
                val sinT20 = sin(t * 2.0f); val cosT20 = cos(t * 2.0f)
                val sConf22 = sin(confirmElapsed * 2.2f); val cConf22 = cos(confirmElapsed * 2.2f)

                val codePhi = sin(t * 0.14f) * 0.45f
                val focal = 2.7f
                val colorLerp = (dt * 11f).coerceAtMost(1f)
                val maxSpriteIdx = ParticleAtlasCache.LEVELS - 1
                val morphLerp = 1f - exp(-dt * 5.8f)

                val kFreq = 2.4f
                val curlStep = 0.18f * speedMul * dt * kFreq
                val invDepthSpan = 1f / 1.75f

                val pxArr = engine.px; val pyArr = engine.py; val pzArr = engine.pz
                val wxArr = engine.wx; val wyArr = engine.wy; val wzArr = engine.wz
                val txArr = engine.tx; val tyArr = engine.ty; val tzArr = engine.tz
                val baseRArr = engine.baseR
                val seedSinArr = engine.seedSin; val seedCosArr = engine.seedCos
                val sizeArr = engine.size; val alphaBaseArr = engine.alphaBase
                val colorValArr = engine.colorVal
                val dstRect = engine.dstRect
                val spritePaint = engine.spritePaint
                val nativeCanvas = drawContext.canvas.nativeCanvas
                val count = engine.count

                var skx = 0f; var ckx = 0f
                var sky = 0f; var cky = 0f
                var skz = 0f; var ckz = 0f

                for (i in 0 until count) {
                    val ss = seedSinArr[i]
                    val sc = seedCosArr[i]
                    val sinBreath065 = s065 * sc + c065 * ss
                    val x3: Float
                    val y3: Float
                    val z2: Float

                    if (!isConfirmed) {
                        var x = pxArr[i]
                        var y = pyArr[i]
                        var z = pzArr[i]

                        FastTrig.sinCos(kFreq * x) { s, c -> skx = s; ckx = c }
                        FastTrig.sinCos(kFreq * y) { s, c -> sky = s; cky = c }
                        FastTrig.sinCos(kFreq * z) { s, c -> skz = s; ckz = c }

                        val sa1 = skx * ct1 + ckx * st1
                        val ca1 = ckx * ct1 - skx * st1
                        val sb1 = sky * ct2 + cky * st2
                        val cb1 = cky * ct2 - sky * st2
                        val sa2 = sky * ct3 + cky * st3
                        val ca2 = cky * ct3 - sky * st3
                        val sb2 = skz * ct4 + ckz * st4
                        val cb2 = ckz * ct4 - skz * st4
                        val sa3 = skz * ct5 + ckz * st5
                        val ca3 = ckz * ct5 - skz * st5
                        val sb3 = skx * ct6 + ckx * st6
                        val cb3 = ckx * ct6 - skx * st6

                        val gx = ca1 * cb1 - sa3 * sb3
                        val gy = -sa1 * sb1 + ca2 * cb2
                        val gz = -sa2 * sb2 + ca3 * cb3

                        x += (y * gz - z * gy) * curlStep
                        y += (z * gx - x * gz) * curlStep
                        z += (x * gy - y * gx) * curlStep
                        val invNl = 1f / sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f)
                        x *= invNl; y *= invNl; z *= invNl
                        pxArr[i] = x; pyArr[i] = y; pzArr[i] = z

                        val curR = if (isScanned) {
                            baseRArr[i] * (0.90f + 0.08f * (sinT22 * sc + cosT22 * ss))
                        } else {
                            baseRArr[i] * (0.96f + 0.05f * sinBreath065)
                        }

                        x3 = (m00 * x + m01 * y + m02 * z) * curR
                        y3 = (m10 * x + m11 * y + m12 * z) * curR
                        z2 = (m20 * x + m21 * y + m22 * z) * curR
                        wxArr[i] = x3; wyArr[i] = y3; wzArr[i] = z2
                    } else {
                        val breathScale = 1f + 0.025f * (sConf22 * sc + cConf22 * ss)
                        val txi = txArr[i]; val tyi = tyArr[i]; val tzi = tzArr[i]
                        val rx2 = (c00 * txi + c01 * tyi + c02 * tzi) * breathScale
                        val ry1 = (c11 * tyi + c12 * tzi) * breathScale
                        val rz2 = (c20 * txi + c21 * tyi + c22 * tzi) * breathScale

                        val nwx = wxArr[i] + (rx2 - wxArr[i]) * morphLerp
                        val nwy = wyArr[i] + (ry1 - wyArr[i]) * morphLerp
                        val nwz = wzArr[i] + (rz2 - wzArr[i]) * morphLerp
                        wxArr[i] = nwx; wyArr[i] = nwy; wzArr[i] = nwz
                        x3 = nwx; y3 = nwy; z2 = nwz
                    }

                    val persp = focal / (focal - z2)
                    val sx = x3 * persp
                    val sy = y3 * persp
                    val rNormSq = sx * sx + sy * sy
                    if (!isConfirmed && rNormSq > 0.9801f) continue

                    val pxScreen = cx + sx * radius
                    val pyScreen = cy + sy * radius

                    var targetPol = 1.0f
                    if (!isConfirmed) {
                        targetPol = when {
                            isScanned -> 0.5f + 0.4f * (sinT20 * sc + cosT20 * ss)
                            isLoading -> 0.25f
                            else -> {
                                val rNorm = sqrt(rNormSq)
                                val relAng = atan2(sy, sx) - codePhi
                                ParticleCloudEncoder.sampleBlendedFrame(bits0, bits1, blend, rNorm, relAng)
                            }
                        }
                    }
                    val cv = colorValArr[i] + (targetPol - colorValArr[i]) * colorLerp
                    colorValArr[i] = cv

                    val depth = ((z2 + 1.2f) * invDepthSpan).coerceIn(0.42f, 1.25f)
                    val breath = 0.92f + 0.08f * sinBreath065
                    val alpha = (alphaBaseArr[i] * depth * breath).coerceIn(0f, 1f)
                    val drawSize = (sizeArr[i] * scale * persp * (0.62f + 0.48f * depth)).coerceAtLeast(1f)
                    val dstDim = (drawSize * 2f).roundToInt().coerceAtLeast(2)

                    val sIdx = (((cv + 1f) * 0.5f) * maxSpriteIdx).roundToInt().coerceIn(0, maxSpriteIdx)
                    val left = (pxScreen - drawSize).roundToInt().toFloat()
                    val top = (pyScreen - drawSize).roundToInt().toFloat()
                    dstRect.set(left, top, left + dstDim, top + dstDim)
                    spritePaint.alpha = (alpha * 255f + 0.5f).toInt()
                    nativeCanvas.drawBitmap(atlas, srcRects[sIdx], dstRect, spritePaint)
                }

                drawRect(brush = vignetteBrush)
            }
        }
    )
}