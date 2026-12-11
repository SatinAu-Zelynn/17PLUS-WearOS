package cn.satinau.wear17plus.ui.screens

import android.app.RemoteInput
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.wear.input.RemoteInputIntentHelper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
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
import cn.satinau.wear17plus.compat.WearRemoteInputCompatActivity
import cn.satinau.wear17plus.data.ClassInfo
import cn.satinau.wear17plus.data.ClassModifyConfig

@Composable
fun StudentManageScreen(
    classInfo: ClassInfo,
    modifyConfig: ClassModifyConfig,
    onToggleDelete: (String) -> Unit,
    onAddStudent: (String) -> Unit,
    onResetClass: () -> Unit
) {
    val context = LocalContext.current
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    val deletedSet = remember(modifyConfig.del) { modifyConfig.del.toHashSet() }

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
                    val intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
                    RemoteInputIntentHelper.putRemoteInputsExtra(
                        intent,
                        listOf(RemoteInput.Builder("student_name").setLabel("输入新学生姓名").build())
                    )
                    runCatching { addStudentLauncher.launch(WearRemoteInputCompatActivity.resolveOrFallback(context, intent)) }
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
            item(key = "header", contentType = "header") {
                ListHeader { Text(classInfo.className) }
            }

            items(
                items = classInfo.students,
                key = { "${it.studentNo}_${it.name}" },
                contentType = { "student_row" }
            ) { stu ->
                val isDeleted = stu.name in deletedSet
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
                    transformation = remember(this, spec) { SurfaceTransformation(spec) }
                )
            }

            item(key = "reset_class", contentType = "reset_button") {
                FilledTonalButton(
                    onClick = onResetClass,
                    label = { Text("重置本班为原名单") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec),
                    transformation = remember(this, spec) { SurfaceTransformation(spec) }
                )
            }
        }
    }
}
