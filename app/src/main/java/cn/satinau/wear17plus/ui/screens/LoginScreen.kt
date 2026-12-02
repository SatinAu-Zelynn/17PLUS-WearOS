package cn.satinau.wear17plus.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.CurvedDirection
import androidx.wear.compose.foundation.CurvedLayout
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.curvedText
import cn.satinau.wear17plus.ui.particle.CloudRenderState
import cn.satinau.wear17plus.ui.particle.ParticleCloudCanvas

@Composable
fun LoginScreen(
    sidHex: String?,
    proofHex: String?,
    cloudState: CloudRenderState,
    prompt: String,
    onRetry: () -> Unit
) {
    // 扫码期间保持屏幕常亮 + 最高亮度，离开登录页自动恢复原亮度
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val prevBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window?.let { w ->
            w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val lp = w.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            w.attributes = lp
        }
        onDispose {
            window?.let { w ->
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = w.attributes
                lp.screenBrightness = prevBrightness
                w.attributes = lp
            }
        }
    }

    val textColor = if (cloudState == CloudRenderState.CONFIRMED) {
        MaterialTheme.colorScheme.secondary
    } else {
        Color(0xE6FFFFFF)
    }

    ScreenScaffold {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF04060A))
                .clickable(enabled = cloudState == CloudRenderState.LOADING) { onRetry() },
            contentAlignment = Alignment.Center
        ) {
            ParticleCloudCanvas(
                sidHex = sidHex,
                proofHex = proofHex,
                renderState = cloudState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            )

            // 沿圆形屏幕下边框弧形环绕显示提示文字
            CurvedLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp),
                anchor = 90f,
                angularDirection = CurvedDirection.Angular.CounterClockwise
            ) {
                curvedText(
                    text = prompt,
                    color = textColor,
                    fontSize = 10.sp,
                    maxSweepAngle = 220f
                )
            }
        }
    }
}
