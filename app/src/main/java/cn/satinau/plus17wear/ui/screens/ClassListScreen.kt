package cn.satinau.plus17wear.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import cn.satinau.plus17wear.data.ClassInfo

@Composable
fun ClassListScreen(
    classes: List<ClassInfo>,
    onSelectClass: (String) -> Unit,
    title: String = "选择班级"
) {
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()

    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = contentPadding
        ) {
            item(key = "header", contentType = "header") {
                ListHeader { Text(title) }
            }

            if (classes.isEmpty()) {
                item(key = "empty", contentType = "empty_hint") {
                    Text("暂未同步到班级，请先在电脑打开作业平台")
                }
            } else {
                items(
                    items = classes,
                    key = { it.classId },
                    contentType = { "class_row" }
                ) { cls ->
                    FilledTonalButton(
                        onClick = { onSelectClass(cls.classId) },
                        label = { Text(cls.className) },
                        secondaryLabel = { Text("${cls.students.size} 名学生") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, spec),
                        transformation = remember(this, spec) { SurfaceTransformation(spec) }
                    )
                }
            }
        }
    }
}
