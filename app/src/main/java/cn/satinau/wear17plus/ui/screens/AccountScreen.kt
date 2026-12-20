package cn.satinau.wear17plus.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import cn.satinau.wear17plus.data.SatinAuUser
import cn.satinau.wear17plus.ui.util.QrCodeGenerator

@Composable
fun AccountScreen(
    user: SatinAuUser?,
    onLogout: () -> Unit
) {
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    val layoutDirection = LocalLayoutDirection.current
    var showHelpQr by remember { mutableStateOf(false) }

    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection),
                top = contentPadding.calculateTopPadding(),
                end = contentPadding.calculateEndPadding(layoutDirection),
                bottom = contentPadding.calculateBottomPadding() + 36.dp
            )
        ) {
            item(key = "header", contentType = "header") {
                ListHeader { Text("缎金账号") }
            }
            item(key = "user_info", contentType = "text") {
                Text("${user?.nickname ?: "未知用户"} (UID ${user?.id ?: "-"})")
            }
            if (!user?.email.isNullOrBlank()) {
                item(key = "user_email", contentType = "text") {
                    Text(
                        text = user?.email.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item(key = "help_support", contentType = "action_button") {
                FilledTonalButton(
                    onClick = { showHelpQr = true },
                    label = { Text("帮助与支持") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = remember(this, spec) { SurfaceTransformation(spec) }
                )
            }
            item(key = "logout", contentType = "action_button") {
                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    label = { Text("退出登录") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = remember(this, spec) { SurfaceTransformation(spec) }
                )
            }
        }
    }

    if (showHelpQr) {
        val helpUrl = "https://support.satinau.cn/17plus/wearos.html"
        val qrBitmap = remember {
            runCatching { QrCodeGenerator.generate(helpUrl, 280) }.getOrNull()
        }
        Dialog(
            onDismissRequest = { showHelpQr = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF04060A))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "帮助与支持",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .background(Color.White, RoundedCornerShape(10.dp))
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = qrBitmap,
                                contentDescription = "17PLUS 帮助与支持二维码",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Text(
                        text = "support.satinau.cn/17plus/wearos.html",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FilledTonalButton(
                        onClick = { showHelpQr = false },
                        label = { Text("关闭") }
                    )
                }
            }
        }
    }
}
