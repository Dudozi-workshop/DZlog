package com.dudoziworkshop.dzlog.ui.log

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.dudoziworkshop.dzlog.feature.log.policy.GalleryPhotoRenameGroup
import com.dudoziworkshop.dzlog.feature.log.policy.SlotDifference
import com.dudoziworkshop.dzlog.domain.naming.splitFileName
import com.dudoziworkshop.dzlog.ui.theme.LocalDDZSpacing

@Composable
internal fun RenameSelectionRow(label: String, ids: Set<Long>, selected: Set<Long>, onChange: (Set<Long>) -> Unit) {
    val count = ids.count { it in selected }
    val state = when (count) {
        0 -> ToggleableState.Off
        ids.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    Row(Modifier.fillMaxWidth().triStateToggleable(state, enabled = ids.isNotEmpty(), role = Role.Checkbox) {
        onChange(if (count == ids.size) selected - ids else selected + ids)
    }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LocalDDZSpacing.current.controlGap)) {
        TriStateCheckbox(state, onClick = null)
        Text(label, Modifier.weight(1f))
        if (ids.size > 1) Text("$count / ${ids.size}장", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun RenameFileSelection(groups: List<GalleryPhotoRenameGroup>, selected: Set<Long>, onChange: (Set<Long>) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    val visible = remember(groups, query, sort) {
        val matches = groups.filter { it.oldName.contains(query.trim(), ignoreCase = true) }
        when (sort) {
            1 -> matches.sortedBy { it.oldName }
            2 -> matches.sortedByDescending { it.oldName }
            else -> matches
        }
    }
    LazyColumn {
        item {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("파일명 검색") })
            TextButton(onClick = { sort = (sort + 1) % 3 }) {
                Text(listOf("선택 순서", "이름 오름차순", "이름 내림차순")[sort] + " ↕")
            }
            RenameSelectionRow(if (query.isBlank()) "전체 선택" else "검색 결과 전체 선택",
                visible.mapTo(mutableSetOf()) { it.id }, selected, onChange)
            HorizontalDivider()
        }
        if (visible.isEmpty()) item { Text("검색 결과가 없습니다.") }
        items(visible, key = { it.id }) { group ->
            RenameSelectionRow(splitFileName(group.oldName).first, setOf(group.id), selected, onChange)
        }
    }
}

@Composable
internal fun RenameDifferenceSelection(
    differences: List<SlotDifference>,
    groups: List<GalleryPhotoRenameGroup>,
    selected: Set<Long>,
    onChange: (Set<Long>) -> Unit,
) {
    // A photo can have multiple exceptional slots. Each photo belongs to a single group
    // whose label describes every change the user is accepting for it.
    val byChange = differences.groupBy { it.photoId }.entries.groupBy(
        keySelector = { (_, rows) -> rows.joinToString(" · ") {
            if (it.target == null) "‘${it.actual}’ 빼기" else "${it.actual} → ${it.target}"
        } }, valueTransform = { it.key })
    val names = remember(groups) { groups.associate { it.id to splitFileName(it.oldName).first } }
    var expanded by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    LazyColumn {
        item {
            RenameSelectionRow("전체 선택", differences.mapTo(mutableSetOf()) { it.photoId }, selected, onChange)
            HorizontalDivider()
        }
        byChange.forEach { (label, ids) ->
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { RenameSelectionRow(label, ids.toSet(), selected, onChange) }
                    TextButton(onClick = {
                        expanded = ArrayList(if (label in expanded) expanded - label else expanded + label)
                    }) { Text(if (label in expanded) "접기" else "사진 보기") }
                }
            }
            if (label in expanded) items(ids, key = { it }) { id ->
                Box(Modifier.padding(start = LocalDDZSpacing.current.sectionGap)) {
                    RenameSelectionRow(names.getValue(id), setOf(id), selected, onChange)
                }
            }
        }
    }
}
