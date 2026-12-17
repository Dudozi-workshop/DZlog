package com.dudoziworkshop.dzlog.ui.project

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.dudoziworkshop.dzlog.domain.project.ProjectWork
import com.dudoziworkshop.dzlog.ui.theme.DDZColor
import com.dudoziworkshop.dzlog.ui.theme.DDZTypography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun ProjectWorkList(groups: List<ProjectWork>, onOpen: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("촬영순") }
    var menu by remember { mutableStateOf(false) }
    val rows = remember(groups, query, sort) {
        val matches = groups.filter { it.title.contains(query.trim(), ignoreCase = true) }
        when (sort) {
            "파일명순" -> matches.sortedBy { it.title }
            "수량순" -> matches.sortedByDescending { it.count }
            else -> matches.sortedBy { it.latest.time }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(query, { query = it }, Modifier.weight(1f), singleLine = true,
            placeholder = { Text("작업명 검색") },
            leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(14.dp))
        Box {
            TextButton(onClick = { menu = true }) { Text("$sort ▾", color = DDZColor.PrimaryDark) }
            DropdownMenu(menu, { menu = false }) {
                listOf("촬영순", "파일명순", "수량순").forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = { sort = option; menu = false })
                }
            }
        }
    }
    LazyColumn(Modifier.fillMaxSize()) {
        if (rows.isEmpty()) item {
            Text(if (groups.isEmpty()) "아직 촬영한 사진이 없습니다." else "검색 결과가 없습니다.")
        }
        items(rows, key = { it.title }) { group ->
            WorkRow(group) { onOpen(group.title) }
            HorizontalDivider(color = DDZColor.SurfaceSoft)
        }
    }
}

@Composable
private fun WorkRow(group: ProjectWork, open: () -> Unit) {
    val time = remember(group.latest.time) {
        SimpleDateFormat("HH:mm", Locale.KOREA).format(Date(group.latest.time))
    }
    Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AsyncImage(model = group.latest.uri, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(68.dp, 60.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f)) {
            Text(group.title, style = DDZTypography.SectionTitle, maxLines = 2,
                overflow = TextOverflow.Ellipsis, color = DDZColor.TextPrimary)
            if (group.ranges.isNotEmpty()) Text(group.ranges, style = DDZTypography.Secondary)
            if (group.gaps.isNotEmpty()) Text("빈 번호 · ${group.gaps}",
                color = DDZColor.Destructive, style = DDZTypography.Caption)
            Text("최근 촬영 $time", color = DDZColor.TextSecondary, style = DDZTypography.Caption)
        }
        Text("${group.count}장", color = DDZColor.PrimaryDark,
            modifier = Modifier.background(DDZColor.SurfaceSoft, RoundedCornerShape(20.dp))
                .padding(horizontal = 9.dp, vertical = 4.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = DDZColor.TextSecondary)
    }
}
