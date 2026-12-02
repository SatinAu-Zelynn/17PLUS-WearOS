package cn.satinau.wear17plus.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import cn.satinau.wear17plus.data.ClassInfo
import cn.satinau.wear17plus.data.ClassModifyConfig
import cn.satinau.wear17plus.data.NextRollCallTarget
import cn.satinau.wear17plus.data.Plus17State

private data class EffectiveStudentItem(
    val displayNo: Int,
    val name: String
)

@Composable
fun RollCallTargetScreen(
    classInfo: ClassInfo?,
    rosterState: Plus17State,
    onSelectTarget: (classId: String, name: String) -> Unit,
    onClearTarget: () -> Unit
) {
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    val activeClassId = classInfo?.classId.orEmpty()
    val currentTarget: NextRollCallTarget? = rosterState.nextRollCall

    val effectiveStudents = remember(classInfo, rosterState) {
        if (rosterState.enableCustom && rosterState.mode == "replace" && rosterState.customList.isNotEmpty()) {
            rosterState.customList.mapIndexed { idx, name ->
                EffectiveStudentItem(displayNo = idx + 1, name = name)
            }
        } else if (classInfo != null) {
            val sortedOriginal = classInfo.students.sortedBy { it.studentNo }
            if (!rosterState.enableCustom) {
                sortedOriginal.mapIndexed { idx, stu ->
                    EffectiveStudentItem(
                        displayNo = if (stu.studentNo > 0) stu.studentNo else idx + 1,
                        name = stu.name
                    )
                }
            } else {
                val cfg = rosterState.modifyConfig[classInfo.classId] ?: ClassModifyConfig()
                val delSet = cfg.del.toHashSet()
                val maxOrigNo = sortedOriginal.maxOfOrNull { it.studentNo } ?: sortedOriginal.size
                val list = mutableListOf<EffectiveStudentItem>()
                sortedOriginal.forEachIndexed { idx, stu ->
                    if (stu.name !in delSet) {
                        val finalName = cfg.rename[stu.name] ?: stu.name
                        list.add(
                            EffectiveStudentItem(
                                displayNo = if (stu.studentNo > 0) stu.studentNo else idx + 1,
                                name = finalName
                            )
                        )
                    }
                }
                cfg.add.forEachIndexed { idx, addedName ->
                    if (addedName.isNotBlank()) {
                        list.add(
                            EffectiveStudentItem(
                                displayNo = maxOrigNo + 1 + idx,
                                name = addedName
                            )
                        )
                    }
                }
                list
            }
        } else {
            emptyList()
        }
    }

    val hasTarget = currentTarget != null && currentTarget.name.isNotBlank()

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = onClearTarget,
                enabled = hasTarget,
                buttonSize = EdgeButtonSize.Small
            ) {
                Text(if (hasTarget) "取消指定" else "当前随机")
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
                    Text(classInfo?.className?.ifBlank { "指定下次点名" } ?: "指定下次点名")
                }
            }

            if (effectiveStudents.isEmpty()) {
                item(key = "empty", contentType = "empty_hint") {
                    Text("当前班级暂无可选学生")
                }
            } else {
                itemsIndexed(
                    items = effectiveStudents,
                    key = { idx, item -> "${idx}_${item.displayNo}_${item.name}" },
                    contentType = { _, _ -> "rollcall_student" }
                ) { _, stu ->
                    val isSelected = currentTarget != null &&
                        currentTarget.name == stu.name &&
                        (currentTarget.classId.isEmpty() || activeClassId.isEmpty() || currentTarget.classId == activeClassId)
                    val labelText = "${stu.displayNo.toString().padStart(2, '0')} ${stu.name}"

                    if (isSelected) {
                        Button(
                            onClick = onClearTarget,
                            label = { Text(labelText) },
                            secondaryLabel = { Text("已锁定 · 点按取消") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, spec),
                            transformation = remember(this, spec) { SurfaceTransformation(spec) }
                        )
                    } else {
                        FilledTonalButton(
                            onClick = { onSelectTarget(activeClassId, stu.name) },
                            label = { Text(labelText) },
                            secondaryLabel = { Text("点按锁定下次点名") },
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
}
