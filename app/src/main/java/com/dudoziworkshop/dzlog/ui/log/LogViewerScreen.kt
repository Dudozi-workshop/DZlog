@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.dudoziworkshop.dzlog.ui.log

import com.dudoziworkshop.dzlog.data.mediastore.loadGalleryOriginals
import com.dudoziworkshop.dzlog.ui.common.DDZButtonStyle
import com.dudoziworkshop.dzlog.ui.common.DDZDialogAction
import com.dudoziworkshop.dzlog.feature.help.ui.tutorialTarget
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialLocation
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialReadOnly
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import com.dudoziworkshop.dzlog.ui.common.DDZAlertDialog as AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dudoziworkshop.dzlog.data.favorites.FavoritesProvider
import com.dudoziworkshop.dzlog.data.mediastore.DzlogMediaStoreReader
import com.dudoziworkshop.dzlog.data.project.CaptureMediaPresenceReader
import com.dudoziworkshop.dzlog.domain.model.MediaImageItem
import com.dudoziworkshop.dzlog.feature.log.policy.GalleryViewerDeletePolicy
import com.dudoziworkshop.dzlog.data.mediastore.GallerySnapshotMemory
import com.dudoziworkshop.dzlog.ui.theme.DDZLayout
import com.dudoziworkshop.dzlog.feature.log.policy.GalleryFolderIndexPolicy
import com.dudoziworkshop.dzlog.feature.log.policy.GalleryPhotoMovePolicy
import com.dudoziworkshop.dzlog.feature.log.policy.FilmstripItemBounds
import com.dudoziworkshop.dzlog.feature.log.policy.nearestFilmstripIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale

@Composable
fun LogViewerScreen(
    relativePath: String,
    items: List<MediaImageItem>,
    startIndex: Int,
    onBack: () -> Unit,
    onItemsReloaded: (List<MediaImageItem>) -> Unit,
    onRequestCloseViewer: () -> Unit,
    quickResultOriginalByResultUri: Map<String, MediaImageItem> = emptyMap(),
    quickResultOriginalOnlyUris: Set<String> = emptySet(),
    isQuickResultsViewer: Boolean = false,
    quickResultDeleteItemsByDisplayedUri: Map<String, List<MediaImageItem>> = emptyMap(),
    onSessionMediaChanged: (Set<Long>, Boolean) -> Unit = { _, _ -> },
    photoEditor: (@Composable (MediaImageItem, (MediaImageItem?) -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    val tourLocation = LocalTutorialLocation.current
    val guidePage = if (LocalTutorialReadOnly.current && tourLocation?.areaId == "gallery" && tourLocation.sessionId == "viewer") tourLocation.pageId else null
    val resolver = context.contentResolver
    val reader = remember(resolver) { DzlogMediaStoreReader(resolver) }
    val favoritesRepository = remember(context) { FavoritesProvider.repo(context) }
    val favoriteIds by favoritesRepository.favoriteIdsFlow.collectAsState(initial = emptySet())
    val scope = rememberCoroutineScope()
    val filmstripListState = rememberLazyListState()
    val filmstripDragged by filmstripListState.interactionSource.collectIsDraggedAsState()
    var filmstripDriven by remember { mutableStateOf(false) }

    var originalPreview by remember { mutableStateOf<MediaImageItem?>(null) }
    var originalLoading by remember { mutableStateOf(false) }
    var originalError by remember { mutableStateOf<String?>(null) }
    var moveItem by remember { mutableStateOf<MediaImageItem?>(null) }
    var deleteItem by remember { mutableStateOf<MediaImageItem?>(null) }
    var pendingViewerIndex by remember { mutableStateOf<Int?>(null) }
    var emptyAfterOperation by remember { mutableStateOf(false) }
    var editingPhoto by remember { mutableStateOf<MediaImageItem?>(null) }
    val operationLocked = deleteItem != null || moveItem != null || originalLoading
    BackHandler(enabled = originalPreview != null && !operationLocked) { originalPreview = null }
    BackHandler(enabled = operationLocked) { /* The active operation owns dismissal. */ }

    val safeStart = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeStart, pageCount = { items.size })

    var uiVisible by remember { mutableStateOf(true) }
    var filmstripExpanded by remember { mutableStateOf(false) }
    var infoSheetItem by remember { mutableStateOf<MediaImageItem?>(null) }
    var zoomedImageIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    LaunchedEffect(items) {
        zoomedImageIds = zoomedImageIds.intersect(items.mapTo(mutableSetOf()) { it.id })
        if (items.isNotEmpty()) {
            val target = (pendingViewerIndex ?: pagerState.currentPage).coerceIn(items.indices)
            pagerState.scrollToPage(target)
        }
        pendingViewerIndex = null
    }

    val resultItem = items.getOrNull(pagerState.currentPage)
    val currentItem = originalPreview ?: resultItem
    LaunchedEffect(resultItem?.id) { originalPreview = null }
    // Guide presentation follows its page, never simulates a real gallery operation.
    LaunchedEffect(guidePage, resultItem?.id) {
        if (guidePage != null) {
            uiVisible = true
            filmstripExpanded = guidePage == "viewer/filmstrip"
            infoSheetItem = null
            originalPreview = if (guidePage == "viewer/original") {
                resultItem?.let { quickResultOriginalByResultUri[it.uri.toString()] }
            } else null
        }
    }

    fun showOriginal() {
        if (operationLocked) return
        if (originalPreview != null) {
            originalPreview = null
            return
        }
        val requested = resultItem ?: return
        if (guidePage != null) {
            originalPreview = quickResultOriginalByResultUri[requested.uri.toString()]
            return
        }
        originalLoading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (isQuickResultsViewer) {
                    // Quick Results owns an exact shutter-linked pair, not a folder.
                    // A moved original may remain in MediaStore outside Pictures/DZlog.
                    val pair = requireNotNull(
                        quickResultOriginalByResultUri[requested.uri.toString()],
                    ) { "이 촬영 건에는 연결된 원본사진이 없습니다." }
                    require(pair.uri != requested.uri && pair.id != requested.id) {
                        "원본·결과 사진 정보가 올바르지 않습니다."
                    }
                    val present = CaptureMediaPresenceReader(resolver).inspect(
                        referencedUris = setOf(requested.uri.toString(), pair.uri.toString()),
                        knownDzlogPhotos = emptyList(),
                    ).found
                    requireNotNull(present.singleOrNull {
                        it.id == requested.id && it.uri == requested.uri
                    }) { "결과사진을 확인할 수 없습니다. 빠른 결과에서 다시 확인해 주세요." }
                    requireNotNull(present.singleOrNull {
                        it.id == pair.id && it.uri == pair.uri
                    }) { "원본사진을 확인할 수 없습니다. 빠른 결과에서 다시 확인해 주세요." }
                } else {
                    val snapshot = reader.loadImagesUnderPrefix(GalleryFolderIndexPolicy.ROOT)
                    require(snapshot.singleOrNull { it.id == requested.id } == requested) {
                        "사진 정보가 변경됐습니다. 갤러리에서 다시 확인해 주세요."
                    }
                    val explicitPair = quickResultOriginalByResultUri[requested.uri.toString()]
                    if (explicitPair != null) {
                        requireNotNull(snapshot.singleOrNull { it.id == explicitPair.id && it == explicitPair }) {
                            "촬영 세션의 원본사진이 이동되거나 삭제되었습니다."
                        }
                    } else {
                        requireNotNull(loadGalleryOriginals(context, listOf(requested), snapshot).singleOrNull()) {
                            "정확히 연결된 원본사진을 찾지 못했습니다."
                        }
                    }
                }
                }
            }
            originalLoading = false
            result.onSuccess {
                if (items.getOrNull(pagerState.currentPage)?.id == requested.id) originalPreview = it
                else originalError = "현재 사진이 바뀌었습니다. 다시 원본 보기를 선택해 주세요."
            }
                .onFailure { originalError = it.message ?: "원본사진을 확인하지 못했습니다." }
        }
    }

    LaunchedEffect(filmstripDragged) {
        if (filmstripDragged && filmstripExpanded && uiVisible && !operationLocked && originalPreview == null) {
            filmstripDriven = true
        }
    }

    // User-driven strip scroll changes the main photo, including the final fling.
    // Programmatic centering must not feed back into the pager.
    LaunchedEffect(filmstripExpanded, uiVisible, items, operationLocked, originalPreview) {
        if (!filmstripExpanded || !uiVisible || operationLocked || originalPreview != null) {
            filmstripDriven = false
            return@LaunchedEffect
        }
        snapshotFlow {
            val layout = filmstripListState.layoutInfo
            Triple(filmstripDriven, filmstripListState.isScrollInProgress,
                nearestFilmstripIndex(layout.viewportStartOffset, layout.viewportEndOffset,
                    layout.visibleItemsInfo.map { FilmstripItemBounds(it.index, it.offset, it.size) }))
        }.collect { (driven, moving, index) ->
            if (driven && index != null && index in items.indices) {
                if (pagerState.currentPage != index) pagerState.scrollToPage(index)
                if (!moving) filmstripDriven = false
            }
        }
    }

    LaunchedEffect(filmstripExpanded, uiVisible, pagerState.settledPage, items.size, filmstripDriven) {
        if (filmstripExpanded && uiVisible && !filmstripDriven && pagerState.settledPage in items.indices) {
            filmstripListState.animateScrollToItem(pagerState.settledPage)
        }
    }

    val source = editingPhoto
    if (source != null && photoEditor != null) {
        photoEditor(source) { saved ->
            editingPhoto = null
            // A copy is independent of the capture stack and its undo history.
            if (saved != null && !isQuickResultsViewer &&
                saved.relativePath.trimEnd('/') == relativePath.trimEnd('/')) {
                pendingViewerIndex = pagerState.currentPage + 1
                onItemsReloaded(listOf(saved) + items)
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (items.isNotEmpty()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize().tutorialTarget("gallery.viewer-photo"),
                key = { page -> items[page].id },
                // 정책: 확대 상태에서는 부모 pager 스크롤을 명시적으로 잠근다.
                userScrollEnabled = resultItem?.id !in zoomedImageIds && !operationLocked && originalPreview == null
            ) { page ->
                val item = items[page]
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    DzFullImage(
                        uriString = item.uri.toString(),
                        canGoPrevious = page > 0 && !operationLocked,
                        canGoNext = page < items.lastIndex && !operationLocked,
                        onGoPrevious = {
                            if (page > 0 && !operationLocked) {
                                scope.launch {
                                    pagerState.animateScrollToPage(page - 1)
                                }
                            }
                        },
                        onGoNext = {
                            if (page < items.lastIndex && !operationLocked) {
                                scope.launch {
                                    pagerState.animateScrollToPage(page + 1)
                                }
                            }
                        },
                        onZoomedStateChange = { zoomed ->
                            // Track by photo identity; a list/index change must not unlock a surviving zoomed image.
                            zoomedImageIds = if (zoomed) zoomedImageIds + item.id else zoomedImageIds - item.id
                        },
                        onSingleTap = { uiVisible = !uiVisible },
                        swipeUpEnabled = !operationLocked && infoSheetItem == null,
                        onSwipeUp = { items.getOrNull(pagerState.currentPage)?.let { infoSheetItem = it } },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        originalPreview?.let { original ->
            Box(Modifier.fillMaxSize().background(Color.Black).tutorialTarget("gallery.viewer-photo")) {
                DzFullImage(
                    uriString = original.uri.toString(),
                    canGoPrevious = false,
                    canGoNext = false,
                    onGoPrevious = {},
                    onGoNext = {},
                    onZoomedStateChange = {},
                    onSingleTap = { uiVisible = !uiVisible },
                    swipeUpEnabled = !operationLocked && infoSheetItem == null,
                    onSwipeUp = { infoSheetItem = original },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        AnimatedVisibility(
            visible = uiVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            ViewerTopOverlay(
                current = currentItem,
                onBack = { if (!operationLocked) { if (originalPreview != null) originalPreview = null else onBack() } },
                enabled = !operationLocked,
                currentIndex = pagerState.currentPage,
                total = items.size,
                // A project original remains an original after a physical folder move.
                showingOriginal = originalPreview != null || currentItem?.let { photo ->
                    if (isQuickResultsViewer) photo.uri.toString() in quickResultOriginalOnlyUris
                    else GalleryPhotoMovePolicy.isOriginalPath(photo.relativePath)
                } == true,
                originalActionLabel = if (originalPreview != null) "결과사진으로 돌아가기" else "원본 보기",
                onOriginal = if (originalPreview != null || resultItem?.let { photo ->
                    if (isQuickResultsViewer) {
                        quickResultOriginalByResultUri.containsKey(photo.uri.toString())
                    } else {
                        !GalleryPhotoMovePolicy.isOriginalPath(photo.relativePath)
                    }
                } == true) ::showOriginal else null,
                onMove = {
                    if (guidePage == null && !operationLocked && currentItem != null) {
                        emptyAfterOperation = false
                        moveItem = currentItem
                    }
                },
                onInfo = {
                    if (guidePage == null && !operationLocked && currentItem != null) infoSheetItem = currentItem
                }
            )
        }

        // A real DropdownMenu opens a separate focusable Popup. Keeping it forcibly open
        // behind the guide's full-screen pointer shield can trap input and block "Next".
        // Reuse the exact menu entries inline in the viewer instead of creating that Popup.
        if (guidePage == "viewer/menu" && currentItem != null) {
            Surface(
                modifier = Modifier.align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(top = 54.dp, end = 12.dp)
                    .tutorialTarget("gallery.viewer-menu"),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
            ) {
                Column {
                    ViewerMoreMenuItems(
                        enabled = false,
                        originalActionLabel = "원본 보기",
                        onOriginal = {},
                        onMove = {},
                        onInfo = {},
                        onSelected = {},
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = uiVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth().tutorialTarget("gallery.viewer-actions")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xAA000000))
                        )
                    )
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                        )
                    )
                    .padding(bottom = 8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ViewerBottomPill(
                        enabled = !operationLocked && currentItem != null,
                        onFavorite = {
                            if (guidePage != null || operationLocked) return@ViewerBottomPill
                            val item = currentItem ?: return@ViewerBottomPill
                            scope.launch {
                                favoritesRepository.toggleFavorite(item)
                            }
                        },
                        isFavorite = currentItem?.id?.let(favoriteIds::contains) == true,
                                onTable = if (photoEditor == null || guidePage != null) null else ({
                                    if (!operationLocked) editingPhoto = currentItem
                                }),
                        onShare = {
                            if (guidePage != null || operationLocked) return@ViewerBottomPill
                            val item = currentItem ?: return@ViewerBottomPill
                            shareImages(context, listOf(item))
                        },
                        onInfo = {
                            if (guidePage == null && !operationLocked && currentItem != null) infoSheetItem = currentItem
                        },
                        onDelete = {
                            if (guidePage == null && !operationLocked && currentItem != null) {
                                emptyAfterOperation = false
                                // Delete the exact shutter, even when the user is
                                // temporarily previewing its original image.
                                deleteItem = if (isQuickResultsViewer) resultItem else currentItem
                            }
                        }
                    )

                    TextButton(
                        modifier = Modifier.tutorialTarget("gallery.viewer-filmstrip"),
                        onClick = { if (guidePage == null) filmstripExpanded = !filmstripExpanded },
                        enabled = !operationLocked && originalPreview == null && items.isNotEmpty(),
                    ) {
                        Icon(
                            imageVector = if (filmstripExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                            contentDescription = null,
                            tint = Color.White,
                        )
                        Text(
                            text = if (filmstripExpanded) "사진 목록 접기" else "사진 목록 펼치기",
                            color = Color.White,
                        )
                    }
                    if (filmstripExpanded && originalPreview == null) {
                        ThumbnailFilmstrip(
                            items = items,
                            currentPage = pagerState.currentPage,
                            favoriteIds = favoriteIds,
                            listState = filmstripListState,
                            enabled = !operationLocked,
                            onThumbnailClick = { index ->
                                if (!operationLocked && originalPreview == null && index in items.indices) scope.launch {
                                    filmstripDriven = false
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                        )
                    }
                }
            }
        }
        if (guidePage == "viewer/info" && resultItem != null) {
            // The real viewer presents information as a bottom sheet. Keep its
            // content and bottom-anchored shape without opening an input-owning ModalBottomSheet.
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .tutorialTarget("gallery.viewer-info"),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                shadowElevation = 8.dp,
            ) {
                Column(Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                ).padding(bottom = 20.dp)) {
                    InfoSheetContent(item = resultItem)
                }
            }
        }
    }

    if (guidePage == "viewer/delete-confirm" && resultItem != null) {
        GalleryPhotoDeleteConfirmation(
            selected = listOf(resultItem),
            allPhotos = items + quickResultOriginalByResultUri.values,
            busy = false, onCancel = {}, onConfirm = {},
        )
    }

    deleteItem?.let { requested ->
        // In Quick Results a capture is one shutter, not one MediaStore file.
        // The caller must provide the verified result/original pair, never a
        // filename/folder-derived companion. Gallery mode stays per-file.
        // Freeze the exact shutter's media targets for the entire Android
        // permission/retry flow. A partial verified deletion may refresh the
        // parent map while this dialog is still retrying its remaining files.
        val frozenSelection = remember(requested, isQuickResultsViewer) {
            if (isQuickResultsViewer) {
                quickResultDeleteItemsByDisplayedUri[requested.uri.toString()]
            } else null
        }
        if (isQuickResultsViewer && frozenSelection == null) {
            AlertDialog(
                onDismissRequest = { deleteItem = null },
                title = { Text("촬영 기록 확인 필요") },
                text = { Text("연결된 원본·결과 정보를 찾지 못했습니다. 빠른 결과를 새로 확인해 주세요.") },
                confirmButton = {
                    DDZDialogAction(style = DDZButtonStyle.Primary, onClick = { deleteItem = null }) {
                        Text("확인")
                    }
                },
            )
        } else {
            val onVerifiedDeletion: (Set<Long>) -> Unit = { deletedIds ->
                if (originalPreview?.id in deletedIds) originalPreview = null
                GallerySnapshotMemory.cache.invalidate()
                onSessionMediaChanged(deletedIds, true)
                if (items.any { it.id in deletedIds }) {
                    val update = GalleryViewerDeletePolicy.reconcile(
                        items.map { it.id }, pagerState.currentPage, deletedIds,
                    )
                    pendingViewerIndex = update.currentIndex
                    emptyAfterOperation = update.ids.isEmpty()
                    onItemsReloaded(items.filter { it.id !in deletedIds })
                }
            }
            val onDeleteClose = {
                deleteItem = null
                if (emptyAfterOperation) onRequestCloseViewer()
            }
            if (isQuickResultsViewer) {
                GallerySelectedPhotoDeleteDialog(
                    selected = requireNotNull(frozenSelection),
                    reader = reader,
                    allowIncludeOriginals = false,
                    onVerified = onVerifiedDeletion,
                    onClose = onDeleteClose,
                )
            } else {
                GalleryViewerDeleteDialog(
                    item = requested,
                    reader = reader,
                    onVerified = onVerifiedDeletion,
                    onClose = onDeleteClose,
                )
            }
        }
    }

    moveItem?.let { requested ->
        GalleryViewerMoveDialog(
            item = requested,
            reader = reader,
            onVerified = { movedIds ->
                onSessionMediaChanged(movedIds, false)
                if (originalPreview?.id in movedIds || resultItem?.id in movedIds) originalPreview = null
                // A moved project/session photo still belongs to its shutter.
                // Only the physical gallery viewer removes moved-out entries.
                if (!isQuickResultsViewer && items.any { it.id in movedIds }) {
                    val update = GalleryViewerDeletePolicy.reconcile(items.map { it.id }, pagerState.currentPage, movedIds)
                    pendingViewerIndex = update.currentIndex
                    emptyAfterOperation = update.ids.isEmpty()
                    onItemsReloaded(items.filter { it.id !in movedIds })
                }
            },
            onClose = {
                moveItem = null
                if (emptyAfterOperation) onRequestCloseViewer()
            },
        )
    }

    if (originalLoading || originalError != null) {
        AlertDialog(
            onDismissRequest = { if (!originalLoading) originalError = null },
            title = { Text(if (originalLoading) "원본 확인 중" else "원본 보기") },
            text = { Text(originalError ?: "연결된 원본사진을 확인하고 있습니다.") },
            confirmButton = {
                if (!originalLoading) DDZDialogAction(style = DDZButtonStyle.Primary, onClick = { originalError = null }) { Text("확인") }
            },
        )
    }

    val sheetItem = infoSheetItem
    if (sheetItem != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { infoSheetItem = null },
            sheetState = sheetState,
        ) {
            InfoSheetContent(item = sheetItem)
        }
    }
}

@Composable
private fun ViewerTopOverlay(
    current: MediaImageItem?,
    enabled: Boolean,
    onBack: () -> Unit,
    currentIndex: Int,
    total: Int,
    showingOriginal: Boolean,
    originalActionLabel: String,
    onOriginal: (() -> Unit)?,
    onMove: () -> Unit,
    onInfo: () -> Unit,
) {
    var menuExpanded by remember(current?.id, enabled) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth().tutorialTarget("gallery.viewer-top")
            .background(Brush.verticalGradient(listOf(Color(0xAA000000), Color.Transparent)))
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, enabled = enabled) {
            Icon(Icons.Default.ArrowBack, contentDescription = "뒤로가기", tint = Color.White)
        }
        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = current?.displayName.orEmpty(),
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${if (showingOriginal) "원본 · " else ""}${if (current == null) 0 else currentIndex + 1} / $total",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }, enabled = enabled && current != null) {
                Icon(Icons.Default.MoreVert, contentDescription = "사진 메뉴", tint = Color.White)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                ViewerMoreMenuItems(
                    enabled = enabled && current != null,
                    originalActionLabel = originalActionLabel,
                    onOriginal = onOriginal,
                    onMove = onMove,
                    onInfo = onInfo,
                    onSelected = { menuExpanded = false },
                )
            }
        }
    }
}

/** Single menu definition used by the real popup and the inline passive guide. */
@Composable
private fun ViewerMoreMenuItems(
    enabled: Boolean,
    originalActionLabel: String,
    onOriginal: (() -> Unit)?,
    onMove: () -> Unit,
    onInfo: () -> Unit,
    onSelected: () -> Unit,
) {
    if (onOriginal != null) DropdownMenuItem(
        text = { Text(originalActionLabel) },
        onClick = { onSelected(); if (enabled) onOriginal() },
    )
    DropdownMenuItem(
        text = { Text("다른 폴더로 이동") },
        onClick = { onSelected(); if (enabled) onMove() },
    )
    DropdownMenuItem(
        text = { Text("사진 정보") },
        onClick = { onSelected(); if (enabled) onInfo() },
    )
}

@Composable
private fun ViewerBottomPill(
    enabled: Boolean,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    onTable: (() -> Unit)?,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            // 정책 변경: 전체 하단 바 대신 버튼 그룹만 pill 배경으로 강조한다.
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.5f))
            .padding(horizontal = if (onTable == null) 18.dp else 10.dp, vertical = DDZLayout.Spacing.XS),
        horizontalArrangement = Arrangement.spacedBy(if (onTable == null) 14.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onFavorite, enabled = enabled, modifier = Modifier.tutorialTarget("gallery.viewer-favorite")) {
            Icon(
                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isFavorite) "즐겨찾기 해제" else "즐겨찾기 추가",
                tint = if (isFavorite) Color(0xFFFF5C7A) else Color.White
            )
        }
        if (onTable != null) {
            IconButton(onClick = onTable, enabled = enabled) {
                Icon(Icons.Default.TableChart, contentDescription = "표 합성", tint = Color.White)
            }
        }
        IconButton(onClick = onShare, enabled = enabled, modifier = Modifier.tutorialTarget("gallery.viewer-share")) {
            Icon(Icons.Default.Share, contentDescription = "공유", tint = Color.White)
        }
        IconButton(onClick = onInfo, enabled = enabled) {
            Icon(Icons.Default.Info, contentDescription = "사진 정보", tint = Color.White)
        }
        IconButton(onClick = onDelete, enabled = enabled, modifier = Modifier.tutorialTarget("gallery.viewer-delete")) {
            Icon(Icons.Default.Delete, contentDescription = "사진 삭제", tint = Color.White)
        }
    }
}

@Composable
private fun ThumbnailFilmstrip(
    items: List<MediaImageItem>,
    currentPage: Int,
    favoriteIds: Set<Long>,
    listState: LazyListState,
    enabled: Boolean,
    onThumbnailClick: (Int) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val thumbSize = 60.dp
        val sidePadding = ((this@BoxWithConstraints.maxWidth - thumbSize) / 2).coerceAtLeast(0.dp)

        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
            userScrollEnabled = enabled,
            contentPadding = PaddingValues(horizontal = sidePadding),
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                val selected = index == currentPage
                val isFavorite = favoriteIds.contains(item.id)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .size(thumbSize)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) Color.White else Color.Gray,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable(enabled = enabled) { onThumbnailClick(index) },
                    color = Color.Black
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        DzThumbnail(uriString = item.uri.toString())

                        if (isFavorite) {
                            Box(
                                modifier = Modifier
                                    .padding(4.dp)
                                    .align(Alignment.TopEnd)
                                    .background(Color(0xCC000000), shape = CircleShape)
                                    .padding(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = Color(0xFFFF5C7A),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoSheetContent(item: MediaImageItem) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "사진 정보",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        HorizontalDivider()
        InfoRow(label = "저장경로", value = item.relativePath)
        InfoRow(label = "파일명", value = item.displayName)
        InfoRow(label = "촬영일시", value = formatDateTime(item.dateAddedSeconds))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = Color.Gray)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun shareImages(context: android.content.Context, items: List<MediaImageItem>) {
    if (items.isEmpty()) return
    val uris = ArrayList(items.map { it.uri })
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    context.startActivity(Intent.createChooser(intent, "공유"))
}

private fun formatDateTime(dateAddedSeconds: Long): String {
    val locale = Locale.getDefault()
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val zonedDateTime = Instant.ofEpochSecond(dateAddedSeconds).atZone(ZoneId.systemDefault())
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
            .withLocale(locale)
            .format(zonedDateTime)
    } else {
        java.text.DateFormat.getDateTimeInstance(
            java.text.DateFormat.MEDIUM,
            java.text.DateFormat.MEDIUM,
            locale
        ).format(Date(dateAddedSeconds * 1000))
    }
}
