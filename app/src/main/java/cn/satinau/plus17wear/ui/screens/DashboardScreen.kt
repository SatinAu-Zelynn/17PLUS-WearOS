package cn.satinau.plus17wear.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import cn.satinau.plus17wear.viewmodel.MainUiState

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onToggleEnable: (Boolean) -> Unit,
    onSwitchMode: (String) -> Unit,
    onOpenClasses: () -> Unit,
    onOpenAccount: () -> Unit,
    onSyncNow: () -> Unit
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val roster = uiState.rosterState

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = onSyncNow,
                enabled = !uiState.isSyncing,
                buttonSize = EdgeButtonSize.Small
            ) {
                Text(if (uiState.isSyncing) "同步中..." else "立即同步")
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = contentPadding
        ) {
            item(key = "header", contentType = "header") {
                ListHeader {
                    Text("17PLUS 控台")
                }
            }

            item(key = "toggle_enable", contentType = "switch") {
                SwitchButton(
                    checked = roster.enableCustom,
                    onCheckedChange = onToggleEnable,
                    label = { Text("启用名单修改") },
                    secondaryLabel = { Text(if (roster.enableCustom) "已生效" else "未开启") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                )
            }

            item(key = "switch_mode", contentType = "tonal_button") {
                val isModify = roster.mode == "modify"
                FilledTonalButton(
                    onClick = { onSwitchMode(if (isModify) "replace" else "modify") },
                    label = { Text("模式：${if (isModify) "增删改" else "完全替换"}") },
                    secondaryLabel = { Text("点按快速切换") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                )
            }

            item(key = "open_classes", contentType = "primary_button") {
                Button(
                    onClick = onOpenClasses,
                    label = { Text("班级名单管理") },
                    secondaryLabel = { Text("共 ${roster.originalClasses.size} 个班级") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                )
            }

            item(key = "open_account", contentType = "tonal_button") {
                FilledTonalButton(
                    onClick = onOpenAccount,
                    label = { Text(uiState.user?.nickname ?: "缎金账号") },
                    secondaryLabel = { Text(uiState.statusMessage ?: "查看账号与退出") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = remember(this, transformationSpec) { SurfaceTransformation(transformationSpec) }
                )
            }
        }
    }
}
