package cn.satinau.plus17wear.ui.screens

import android.app.RemoteInput
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import cn.satinau.plus17wear.data.ClassInfo
import cn.satinau.plus17wear.data.ClassModifyConfig
import androidx.wear.compose.material3.SurfaceTransformation

@Composable
fun StudentManageScreen(
    classInfo: ClassInfo,
    modifyConfig: ClassModifyConfig,
    onToggleDelete: (String) -> Unit,
    onAddStudent: (String) -> Unit,
    onResetClass: () -> Unit
) {
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()

    val addStudentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val text = RemoteInput.getResultsFromIntent(data)?.getCharSequence("student_name")?.toString()
        if (!text.isNullOrBlank()) {
            onAddStudent(text)
        }
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = {
                    val intent = Intent("android.support.wearable.input.action.REMOTE_INPUT").apply {
                        putExtra(
                            "android.support.wearable.input.extra.REMOTE_INPUTS",
                            arrayOf(RemoteInput.Builder("student_name").setLabel("输入新学生姓名").build())
                        )
                    }
                    runCatching { addStudentLauncher.launch(intent) }
                },
                buttonSize = EdgeButtonSize.Small
            ) {
                Text("添加学生")
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = contentPadding
        ) {
            item { ListHeader { Text(classInfo.className) } }

            items(classInfo.students, key = { "${it.studentNo}_${it.name}" }) { stu ->
                val isDeleted = modifyConfig.del.contains(stu.name)
                val displayName = modifyConfig.rename[stu.name] ?: stu.name
                SwitchButton(
                    checked = !isDeleted,
                    onCheckedChange = { onToggleDelete(stu.name) },
                    label = { Text("${stu.studentNo.toString().padStart(2, '0')} $displayName") },
                    secondaryLabel = {
                        Text(
                            when {
                                isDeleted -> "已隐藏（点按恢复）"
                                displayName != stu.name -> "原名：${stu.name}"
                                else -> "显示中"
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec)
                )
            }

            item {
                FilledTonalButton(
                    onClick = onResetClass,
                    label = { Text("重置本班为原名单") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = SurfaceTransformation(spec)
                )
            }
        }
    }
}
