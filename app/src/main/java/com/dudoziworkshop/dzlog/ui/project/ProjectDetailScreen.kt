package com.dudoziworkshop.dzlog.ui.project

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.dudoziworkshop.dzlog.domain.project.CaptureProject
import com.dudoziworkshop.dzlog.domain.project.isDaily
import com.dudoziworkshop.dzlog.ui.common.DDZButton
import com.dudoziworkshop.dzlog.ui.common.DDZButtonStyle
import com.dudoziworkshop.dzlog.ui.theme.DDZColor
import com.dudoziworkshop.dzlog.ui.theme.DDZTypography

/** Browsing never changes the capture target. Only 'Continue' activates it. */
@Composable
internal fun ProjectDetailScreen(
    project: CaptureProject,
    summary: ProjectCaptureSummary,
    selected: Boolean,
    work: Boolean,
    onWorkChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onShowAll: (String?) -> Unit,
    onRename: (String) -> Unit,
    onComplete: () -> Unit,
    onReopen: () -> Unit,
    onDeleteMetadata: () -> Unit,
    onDeleteWithMedia: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showComplete by remember { mutableStateOf(false) }
    var showDeleteMetadata by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(DDZColor.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "프로젝트 목록")
            }
            Text(project.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = DDZTypography.ScreenTitle,
                color = DDZColor.TextPrimary, modifier = Modifier.weight(1f))
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "프로젝트 관리")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("이름 변경") }, onClick = {
                        menuOpen = false
                        showRename = true
                    })
                    if (project.isActive) DropdownMenuItem(
                        text = { Text("프로젝트 완료") },
                        onClick = { menuOpen = false; showComplete = true },
                    ) else DropdownMenuItem(
                        text = { Text("프로젝트 재개") },
                        onClick = { menuOpen = false; onReopen() },
                    )
                    DropdownMenuItem(
                        text = { Text("프로젝트만 삭제 · 사진 유지") },
                        onClick = { menuOpen = false; showDeleteMetadata = true },
                    )
                    DropdownMenuItem(
                        text = { Text("프로젝트 및 연결 사진 삭제", color = DDZColor.Destructive) },
                        onClick = { menuOpen = false; onDeleteWithMedia() },
                    )
                }
            }
        }
        Text("총 ${summary.captureCount}장 · ${summary.work.size}개 작업 · " +
            (if (project.isActive) "진행 중" else "완료") + (if (selected) " · 현재 선택" else ""),
            style = DDZTypography.Secondary, color = DDZColor.TextSecondary)
        androidx.compose.material3.TabRow(selectedTabIndex = if (work) 1 else 0) {
            listOf("사진", "작업 현황").forEachIndexed { index, title ->
                androidx.compose.material3.Tab(selected = work == (index == 1),
                    onClick = { onWorkChange(index == 1) },
                    selectedContentColor = DDZColor.PrimaryDark,
                    unselectedContentColor = DDZColor.TextSecondary,
                    text = { Text(title) })
            }
        }
        if (work) {
            ProjectWorkList(summary.work, onShowAll)
        } else {
            Text("최근 사진", style = DDZTypography.SectionTitle, color = DDZColor.TextPrimary)
            if (summary.recentPhotos.isEmpty()) {
                Text("아직 촬영한 사진이 없습니다.", style = DDZTypography.Secondary,
                    color = DDZColor.TextSecondary)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.recentPhotos.forEach { photo ->
                        AsyncImage(
                            model = photo.uri,
                            contentDescription = photo.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.weight(1f).aspectRatio(1f)
                                .background(DDZColor.SurfaceSoft, RoundedCornerShape(10.dp)),
                        )
                    }
                    repeat(3 - summary.recentPhotos.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (project.isActive && !project.isDaily) {
                DDZButton("이어서 촬영", onClick = onContinue,
                    modifier = Modifier.fillMaxWidth())
            } else if (!project.isActive) {
                DDZButton("프로젝트 재개", onClick = onReopen,
                    modifier = Modifier.fillMaxWidth())
            }
            DDZButton("전체 사진 보기", onClick = { onShowAll(null) },
                style = DDZButtonStyle.Secondary,
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp))
        }
    }
    if (showRename) ProjectNameDialog(
        title = "프로젝트 이름 변경",
        confirmLabel = "저장",
        initialName = project.title,
        onDismiss = { showRename = false },
        onConfirm = { newName -> showRename = false; onRename(newName) },
    )
    if (showComplete) AlertDialog(
        onDismissRequest = { showComplete = false },
        title = { Text("프로젝트를 완료할까요?") },
        text = { Text("사진과 기록은 유지되며, 현재 촬영 대상이었다면 날짜별 자동 촬영으로 돌아갑니다.") },
        confirmButton = {
            TextButton(onClick = { showComplete = false; onComplete() }) { Text("완료") }
        },
        dismissButton = {
            TextButton(onClick = { showComplete = false }) { Text("취소") }
        },
    )

    if (showDeleteMetadata) AlertDialog(
        onDismissRequest = { showDeleteMetadata = false },
        title = { Text("프로젝트만 삭제할까요?") },
        text = { Text("프로젝트 기록만 삭제합니다. 원본과 결과 사진은 기존 위치에 남으며 다른 프로젝트로 이동하지 않습니다.") },
        confirmButton = {
            TextButton(onClick = {
                showDeleteMetadata = false
                onDeleteMetadata()
            }) { Text("프로젝트만 삭제") }
        },
        dismissButton = {
            TextButton(onClick = { showDeleteMetadata = false }) { Text("취소") }
        },
    )

}
