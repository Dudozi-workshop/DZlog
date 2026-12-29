package com.dudoziworkshop.dzlog.ui.navigation

import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.key
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dudoziworkshop.dzlog.data.datastore.AppSettings
import com.dudoziworkshop.dzlog.data.datastore.AppSettingsStore
import com.dudoziworkshop.dzlog.data.mediastore.DzlogMediaStoreReader
import com.dudoziworkshop.dzlog.data.project.CaptureProjectStore
import com.dudoziworkshop.dzlog.domain.project.ProjectTemplateSelectionPolicy
import com.dudoziworkshop.dzlog.ui.project.ProjectCaptureReadViewModel
import com.dudoziworkshop.dzlog.ui.project.ProjectCaptureSummary
import com.dudoziworkshop.dzlog.ui.project.ProjectManagementViewModel
import com.dudoziworkshop.dzlog.ui.project.ProjectPickerSheet
import com.dudoziworkshop.dzlog.ui.project.ProjectListScreen
import com.dudoziworkshop.dzlog.ui.project.ProjectDetailScreen
import com.dudoziworkshop.dzlog.ui.project.ProjectMediaDeleteDialog
import com.dudoziworkshop.dzlog.feature.table.policy.MonetizationRolloutPolicy
import com.dudoziworkshop.dzlog.feature.table.policy.MonetizationRolloutConfig
import com.dudoziworkshop.dzlog.feature.table.policy.TemplateCollectionAction
import com.dudoziworkshop.dzlog.feature.table.policy.BillingEntitlementRuntime
import com.dudoziworkshop.dzlog.data.preferences.KEY_TUTORIAL_OFFER_PENDING
import kotlinx.coroutines.flow.map
import com.dudoziworkshop.dzlog.data.preferences.KEY_FIRST_CAPTURE_SUCCEEDED
import com.dudoziworkshop.dzlog.data.preferences.KEY_ONBOARDING_SETUP_COMPLETED
import com.dudoziworkshop.dzlog.data.preferences.KEY_ORIENTATION_MODE
import com.dudoziworkshop.dzlog.data.preferences.KEY_TABLE_TEMPLATE_JSON
import com.dudoziworkshop.dzlog.data.preferences.OrientationMode
import com.dudoziworkshop.dzlog.data.preferences.dataStore
import com.dudoziworkshop.dzlog.data.template.SavedTableTemplate
import com.dudoziworkshop.dzlog.data.template.createSavedTableTemplate
import com.dudoziworkshop.dzlog.data.template.defaultTableTemplateState
import com.dudoziworkshop.dzlog.data.template.duplicateTemplateName
import com.dudoziworkshop.dzlog.data.template.newBlankTableTemplateState
import com.dudoziworkshop.dzlog.data.template.nextNewTemplateName
import com.dudoziworkshop.dzlog.domain.model.SaveMode
import com.dudoziworkshop.dzlog.domain.model.TableTemplateState
import com.dudoziworkshop.dzlog.data.repository.CaptureAsyncRuntime
import com.dudoziworkshop.dzlog.feature.capture.policy.CaptureTemplateCommitPolicy
import com.dudoziworkshop.dzlog.feature.settings.ui.CreditsScreen
import com.dudoziworkshop.dzlog.feature.settings.ui.SettingsScreen
import com.dudoziworkshop.dzlog.feature.table.model.TableStyleState
import com.dudoziworkshop.dzlog.feature.table.state.TableTemplateCatalogViewModel
import com.dudoziworkshop.dzlog.feature.table.editor.coordinator.SaveSessionCoordinator
import com.dudoziworkshop.dzlog.feature.table.policy.TableTemplateCatalogCoordinator
import com.dudoziworkshop.dzlog.feature.table.policy.activeSavedTableStyle
import com.dudoziworkshop.dzlog.feature.table.policy.quickEditableCells
import com.dudoziworkshop.dzlog.feature.table.policy.QuickEditSelectionMemory
import com.dudoziworkshop.dzlog.ui.onboarding.FirstCaptureGuide
import com.dudoziworkshop.dzlog.ui.onboarding.FirstCaptureGuidePhase
import com.dudoziworkshop.dzlog.ui.onboarding.FirstCaptureSavedResult
import com.dudoziworkshop.dzlog.feature.table.policy.replaceActiveSavedTableTemplate
import com.dudoziworkshop.dzlog.feature.table.policy.saveTableTemplate
import com.dudoziworkshop.dzlog.feature.capture.policy.CapturePhraseUndoHistory
import com.dudoziworkshop.dzlog.ui.camera.CameraScreen
import com.dudoziworkshop.dzlog.ui.home.HomeScreen
import com.dudoziworkshop.dzlog.ui.log.GalleryTab
import com.dudoziworkshop.dzlog.ui.log.LogFolderScreen
import com.dudoziworkshop.dzlog.feature.log.policy.GalleryFolderIndexPolicy
import com.dudoziworkshop.dzlog.ui.log.LogGridScreen
import com.dudoziworkshop.dzlog.ui.log.LogViewerScreen
import com.dudoziworkshop.dzlog.ui.log.folderTitleFromRelativePath
import com.dudoziworkshop.dzlog.ui.log.isOriginalRelativePath
import com.dudoziworkshop.dzlog.ui.table.mock.TableEditorV2Screen
import com.dudoziworkshop.dzlog.ui.table.template.TableTemplateListScreen
import com.dudoziworkshop.dzlog.domain.quickresults.QuickResultPhoto
import com.dudoziworkshop.dzlog.domain.quickresults.QuickResultCapture
import com.dudoziworkshop.dzlog.domain.quickresults.QuickResultsSessionPolicy
import com.dudoziworkshop.dzlog.ui.log.QuickResultsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private const val BACK_PRESS_EXIT_INTERVAL_MS = 1_500L

enum class AppScreen {
    HOME,
    CAMERA,
    TABLE_TEMPLATES,
    TABLE_EDITOR,
    SETTINGS,
    CREDITS,
    ALBUM_FOLDER,
    ALBUM_GRID,
    ALBUM_VIEWER,
    QUICK_RESULTS,
    PROJECT_LIST,
    PROJECT_DETAIL
}

enum class GridEntrySource {
    NORMAL,
    HOME_RECENT,
    CAMERA_RECENT,
}

enum class ViewerEntrySource {
    GRID,
    CAMERA_RECENT,
    FOLDER,
    QUICK_RESULTS,
}

enum class OriginalParent {
    WATER,
    LIST
}

data class AlbumLocation(
    val relativePath: String,
    val originalLinkPath: String?
)

data class OriginalNavContext(
    val parent: OriginalParent,
    val returnLocation: AlbumLocation?
)

@Composable
fun AppRoot(startOnCamera: Boolean = false) {
    var screen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    var galleryRootTab by rememberSaveable { mutableStateOf(GalleryTab.ALL) }
    val quickResultsSaveableHolder = rememberSaveableStateHolder()
    var previousScreen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    var templateListEntryScreen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    var projectSelectionFromCamera by rememberSaveable { mutableStateOf(false) }
    var templateSelectionFromCamera by rememberSaveable { mutableStateOf(false) }
    var albumEntryScreen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    var returnToQuickResultsFromAlbum by rememberSaveable { mutableStateOf(false) }
    var gridEntrySource by rememberSaveable { mutableStateOf(GridEntrySource.NORMAL) }
    var viewerEntrySource by rememberSaveable { mutableStateOf(ViewerEntrySource.GRID) }

// 앨범(폴더/그리드/뷰어) 상태
    var albumLocation by remember { mutableStateOf<AlbumLocation?>(null) }
    var originalNavContext by remember { mutableStateOf<OriginalNavContext?>(null) }
    var albumGridEntryScreen by rememberSaveable { mutableStateOf(AppScreen.ALBUM_FOLDER) }
    var albumFolderPath by rememberSaveable { mutableStateOf(GalleryFolderIndexPolicy.ROOT) }
    // This virtual gallery entry is a view state; preserve it across Activity recreation.
    var showRootDefaultPhotos by rememberSaveable { mutableStateOf(false) }
    var returnToDefaultAfterRootOriginal by rememberSaveable { mutableStateOf(false) }
    var originalParentHasResults by rememberSaveable { mutableStateOf(false) }
    var gridItems by remember { mutableStateOf<List<com.dudoziworkshop.dzlog.domain.model.MediaImageItem>>(emptyList()) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var viewerStartIndex by rememberSaveable { mutableIntStateOf(0) }
    val quickEditSelectionMemory = remember { QuickEditSelectionMemory() }
    val cameraSessionCaptureStack = remember { mutableStateListOf<List<Uri>>() }
    val cameraPhraseUndoHistory = remember { CapturePhraseUndoHistory() }
    // A verified gallery move/delete retires the whole capture, including its paired original.
    // Keep the session list for results. This is not camera Undo and must not roll back progress.
    fun onGalleryMediaChanged(ids: Set<Long>) {
        if (ids.isEmpty()) return
        val affected = cameraSessionCaptureStack.asSequence().flatten()
            .filter { it.lastPathSegment?.toLongOrNull()?.let(ids::contains) == true }
            .map(Uri::toString)
            .toList()
        cameraPhraseUndoHistory.invalidateUndoForExistingCaptures(affected)
    }
    var quickResultsPhotos by remember { mutableStateOf<List<com.dudoziworkshop.dzlog.domain.model.MediaImageItem>>(emptyList()) }
    var quickResultsCaptures by remember { mutableStateOf<List<QuickResultCapture>>(emptyList()) }

    // 기존 상태

    var orientationMode by remember { mutableStateOf(OrientationMode.PORTRAIT_LOCK) }
    val tableTemplateViewModel: TableTemplateCatalogViewModel = viewModel()
    val tableTemplateState = tableTemplateViewModel.tableTemplateState

    val context = LocalContext.current
    val captureProjectStore = remember(context) { CaptureProjectStore(context) }
    // A nullable initial value prevents treating an uninitialized persisted
    // project selection as ordinary shooting, especially on camera-first launch.
    val captureProjectRegistry by remember(captureProjectStore) {
        captureProjectStore.changes
    }.collectAsState(initial = null)
    val projectManagement: ProjectManagementViewModel = viewModel()
    val projectCaptureRead: ProjectCaptureReadViewModel = viewModel()
    var showProjectPicker by remember { mutableStateOf(false) }
    var openProjectListWithCreate by remember { mutableStateOf(false) }
    var showProjectWork by rememberSaveable { mutableStateOf(false) }
    var projectDetailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var projectPendingMediaDeletionId by rememberSaveable { mutableStateOf<String?>(null) }
    var workFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var viewedProjectResultsId by rememberSaveable { mutableStateOf<String?>(null) }
    var projectSummaries by remember {
        mutableStateOf<Map<String, ProjectCaptureSummary>>(emptyMap())
    }
    val pendingTutorialInvite by remember(context) {
        context.dataStore.data.map { it[KEY_TUTORIAL_OFFER_PENDING] == true }
    }.collectAsState(initial = false)
    val view = LocalView.current
    val activity = context as? android.app.Activity
    val tableCatalogCoordinator = remember(context) {
        TableTemplateCatalogCoordinator(context)
    }

    val appSettings by AppSettingsStore.flow(context).collectAsState(
        initial = AppSettings.Default,
    )
    val verifiedProTier by BillingEntitlementRuntime.tier.collectAsState()

    var lastBackPressedMs by remember { mutableLongStateOf(0L) }
    var hasRestoredTemplate by remember { mutableStateOf(false) }
    var pendingNewTemplateId by remember { mutableStateOf<String?>(null) }
    var pendingNewTemplatePreviousActiveId by remember { mutableStateOf<String?>(null) }
    var openSaveSettingsInitially by remember { mutableStateOf(false) }
    // An editor-only choice; camera activation is committed by saveV2EditSession.
    var editorReplacementId by remember { mutableStateOf<String?>(null) }
    val appScope = rememberCoroutineScope()
    var firstCaptureWriteScheduled by remember { mutableStateOf(false) }
    // ON-04 appears only when the new user explicitly chooses to open the camera.
    var firstGuidePhase by rememberSaveable(startOnCamera) {
        mutableStateOf(if (startOnCamera) FirstCaptureGuidePhase.QUICK_EDIT
            else FirstCaptureGuidePhase.DISMISSED)
    }
    var firstGuideDisplayName by rememberSaveable { mutableStateOf<String?>(null) }
    var firstGuideRelativePath by rememberSaveable { mutableStateOf<String?>(null) }
    val firstGuideResult = if (firstGuideDisplayName != null && firstGuideRelativePath != null) {
        FirstCaptureSavedResult(
            displayName = requireNotNull(firstGuideDisplayName),
            relativePath = requireNotNull(firstGuideRelativePath),
        )
    } else null
    var showHelpFromGuide by rememberSaveable { mutableStateOf(false) }
    fun respondToTutorialInvite(openHelp: Boolean) {
        appScope.launch {
            try {
                context.dataStore.edit { it[KEY_TUTORIAL_OFFER_PENDING] = false }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Preserve the pending invitation if persistence fails.
                return@launch
            }
            if (openHelp) {
                showHelpFromGuide = true
                screen = AppScreen.SETTINGS
            }
        }
    }


    // This only writes on the first committed photo, not on every consecutive capture.
    // A failed background flag write can be retried after the next successful photo.
    fun recordFirstOnboardingCapture() {
        if (firstCaptureWriteScheduled) return
        firstCaptureWriteScheduled = true
        appScope.launch {
            try {
                context.dataStore.edit { preferences ->
                    if (preferences[KEY_ONBOARDING_SETUP_COMPLETED] == true &&
                        preferences[KEY_FIRST_CAPTURE_SUCCEEDED] != true
                    ) {
                        preferences[KEY_FIRST_CAPTURE_SUCCEEDED] = true
                    }
                }
            } catch (cancelled: CancellationException) {
                firstCaptureWriteScheduled = false
                throw cancelled
            } catch (_: Exception) {
                firstCaptureWriteScheduled = false
            }
        }
    }

    DisposableEffect(screen, view) {
        val window = activity?.window ?: return@DisposableEffect onDispose { }
        val insetsController = WindowInsetsControllerCompat(window, view)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        val darkSurfaceScreen = screen == AppScreen.ALBUM_VIEWER
        insetsController.isAppearanceLightStatusBars = !darkSurfaceScreen
        insetsController.isAppearanceLightNavigationBars = !darkSurfaceScreen
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        onDispose { }
    }

    LaunchedEffect(Unit) {
        orientationMode = try {
            val prefs = context.dataStore.data.first()
            OrientationMode.from(prefs[KEY_ORIENTATION_MODE] ?: OrientationMode.PORTRAIT_LOCK.v)
        } catch (_: Exception) {
            OrientationMode.PORTRAIT_LOCK
        }
    }

    LaunchedEffect(Unit) {
        runCatching {
            val catalog = tableCatalogCoordinator.load()
            tableTemplateViewModel.restoreCatalog(
                items = catalog.items,
                activeId = catalog.activeTemplateId,
            )
        }.onFailure {
            tableTemplateViewModel.restoreCatalog(
                items = emptyList(),
                activeId = null,
            )
            Toast.makeText(
                context,
                "저장된 템플릿을 불러오지 못했습니다.",
                Toast.LENGTH_LONG,
            ).show()
        }
        hasRestoredTemplate = true
    }

    LaunchedEffect(hasRestoredTemplate, startOnCamera) {
        if (startOnCamera && hasRestoredTemplate) {
            screen = AppScreen.CAMERA
            // ON-04 now renders a nonblocking camera guide instead of a one-off Toast.
        }
    }

    fun persistCurrentCatalog() {
        if (!hasRestoredTemplate) return
        appScope.launch {
            tableCatalogCoordinator.persist(
                items = tableTemplateViewModel.templates,
                activeTemplateId = tableTemplateViewModel.activeTemplateId,
            )
        }
    }

    fun updateTemplateState(updated: TableTemplateState) {
        tableTemplateViewModel.updateStateOnly(updated)
        if (pendingNewTemplateId == tableTemplateViewModel.activeTemplateId) {
            pendingNewTemplateId = null
            pendingNewTemplatePreviousActiveId = null
        }
        if (!hasRestoredTemplate) return
        val savedActiveId = tableTemplateViewModel.activeTemplateId
        val revisionAtWriteStart = tableTemplateViewModel.stateRevision
        appScope.launch {
            val next = tableCatalogCoordinator.updateActiveTemplate(
                items = tableTemplateViewModel.templates,
                activeTemplateId = savedActiveId,
                templateState = updated,
            )
            tableTemplateViewModel.applyPersistedCatalog(next, savedActiveId, updated, revisionAtWriteStart)
        }
    }

    /** Persist capture progress before the durable capture receipt is acknowledged. */
    suspend fun persistCapturedTemplate(
        expectedTemplateId: String?,
        updated: TableTemplateState,
    ): Boolean {
        if (!hasRestoredTemplate) return false
        val savedActiveId = tableTemplateViewModel.activeTemplateId ?: return false
        // A capture receipt may arrive after a quick-template selection changes.
        // Never advance the newly selected template using the previous shot.
        if (!CaptureTemplateCommitPolicy.canPersist(expectedTemplateId, savedActiveId)) return false
        val revisionAtWriteStart = tableTemplateViewModel.stateRevision
        return try {
            val next = tableCatalogCoordinator.updateActiveTemplate(
                items = tableTemplateViewModel.templates,
                activeTemplateId = savedActiveId,
                templateState = updated,
            )
            // Publish only after the catalog write has succeeded.
            tableTemplateViewModel.applyPersistedCatalog(next, savedActiveId, updated, revisionAtWriteStart)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    // Persist the old quick-edit draft before changing the active template. The dialog
    // is keyed by active ID, so its input/cursor/frozen table geometry start fresh.
    suspend fun switchQuickTemplate(templateId: String, current: TableTemplateState): Boolean {
        val previousId = tableTemplateViewModel.activeTemplateId ?: return false
        if (!hasRestoredTemplate || tableTemplateViewModel.templates.none { it.id == templateId }) return false
        if (previousId == templateId) return true
        if (screen == AppScreen.CAMERA && !projectManagement.canChangeCaptureTarget()) {
            return false
        }
        return try {
            val next = replaceActiveSavedTableTemplate(
                items = tableTemplateViewModel.templates, activeTemplateId = previousId, templateState = current)
            tableCatalogCoordinator.activate(items = next, activeTemplateId = templateId)
            tableTemplateViewModel.setCatalog(next, templateId)
            projectManagement.rememberTemplate(templateId)
            // Keep each shot paired with its original template, even across a round trip.
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) { false }
    }

    suspend fun saveV2EditSession(
        updatedTemplate: TableTemplateState,
        updatedStyle: TableStyleState,
        includePathInCounterScope: Boolean,
        includeFilenameInCounterScope: Boolean,
        saveMode: SaveMode,
        counterPadding: Int,
        nextCounter: Int?,
        usesAutoNext: Boolean,
    ): Boolean {
        if (!hasRestoredTemplate) return false

        val previousActiveId = tableTemplateViewModel.activeTemplateId
        val activeId = editorReplacementId ?: previousActiveId
        if (activeId == null || tableTemplateViewModel.templates.none { it.id == activeId }) return false
        // Preserve the pending capture's original immutable template snapshot.
        if (!CaptureAsyncRuntime.canSaveEditedTemplate(activeId)) return false

        return runCatching {
            val updatedItems = SaveSessionCoordinator.persist(
                context = context,
                catalog = tableCatalogCoordinator,
                items = tableTemplateViewModel.templates,
                activeId = activeId,
                template = updatedTemplate,
                style = updatedStyle,
                includePath = includePathInCounterScope,
                includeFilename = includeFilenameInCounterScope,
                saveMode = saveMode,
                padding = counterPadding,
                next = nextCounter,
                usesAutoNext = usesAutoNext,
                rollbackActiveId = previousActiveId,
            )

            tableTemplateViewModel.setCatalog(updatedItems, activeId)
            CaptureAsyncRuntime.onExternalTemplateSaved(activeId)
            if (pendingNewTemplateId == activeId) {
                pendingNewTemplateId = null
                pendingNewTemplatePreviousActiveId = null
            }
            true
        }.getOrDefault(false)
    }

    /** Selecting a template applies it immediately, without opening the editor. */
    fun selectSavedTemplate(templateId: String) {
        val target = tableTemplateViewModel.templates.firstOrNull { it.id == templateId } ?: return
        appScope.launch {
            tableCatalogCoordinator.activate(
                items = tableTemplateViewModel.templates,
                activeTemplateId = target.id,
            )
            tableTemplateViewModel.activate(target.id)
            screen = templateListEntryScreen
        }
    }

    fun openSavedTemplate(templateId: String) {
        if (tableTemplateViewModel.templates.none { it.id == templateId }) return
        // Opening the editor from the overflow menu must not activate this
        // template until the user explicitly saves the edit session.
        editorReplacementId = templateId
        openSaveSettingsInitially = false
        previousScreen = AppScreen.TABLE_TEMPLATES
        screen = AppScreen.TABLE_EDITOR
    }

    fun canAddSavedTemplate(action: TemplateCollectionAction): Boolean {
        val decision = MonetizationRolloutPolicy.evaluate(
            template = tableTemplateState,
            currentSavedTemplateCount = tableTemplateViewModel.templates.size,
            action = action,
            verifiedTier = verifiedProTier,
            freeSavedTemplateLimit = MonetizationRolloutConfig.freeSavedTemplateLimit,
            proSavedTemplateLimit = MonetizationRolloutConfig.proSavedTemplateLimit,
        )
        if (!decision.canAddSavedTemplates) {
            Toast.makeText(context,
                "보관 가능한 양식 개수를 초과했습니다. 다른 양식을 정리하거나 Pro를 확인해 주세요.",
                Toast.LENGTH_LONG).show()
        }
        return decision.canAddSavedTemplates
    }

    fun createNewTemplate() {
        if (!canAddSavedTemplate(TemplateCollectionAction.CREATE)) return
        appScope.launch {
            val previousActiveId = tableTemplateViewModel.activeTemplateId
            val item = createSavedTableTemplate(
                name = nextNewTemplateName(tableTemplateViewModel.templates),
                templateState = newBlankTableTemplateState(),
                styleState = activeSavedTableStyle(
                    tableTemplateViewModel.templates,
                    tableTemplateViewModel.activeTemplateId,
                ),
            )
            val next = listOf(item) + tableTemplateViewModel.templates
            pendingNewTemplateId = item.id
            pendingNewTemplatePreviousActiveId = previousActiveId
            tableTemplateViewModel.setCatalog(next, item.id)
            openSaveSettingsInitially = false
            previousScreen = AppScreen.TABLE_TEMPLATES
            screen = AppScreen.TABLE_EDITOR
        }
    }

    fun openActiveHomeTableEditor() {
        val hasActiveTemplate = tableTemplateViewModel.activeTemplateId != null &&
            tableTemplateViewModel.templates.any { it.id == tableTemplateViewModel.activeTemplateId }

        if (!hasActiveTemplate) {
            templateListEntryScreen = screen
            screen = AppScreen.TABLE_TEMPLATES
            return
        }

        openSaveSettingsInitially = false
        previousScreen = screen
        screen = AppScreen.TABLE_EDITOR
    }

    fun openActiveSaveSettings() {
        val hasActiveTemplate = tableTemplateViewModel.activeTemplateId != null &&
            tableTemplateViewModel.templates.any { it.id == tableTemplateViewModel.activeTemplateId }

        if (!hasActiveTemplate) {
            templateListEntryScreen = screen
            previousScreen = screen
            screen = AppScreen.TABLE_TEMPLATES
            return
        }

        openSaveSettingsInitially = true
        previousScreen = screen
        screen = AppScreen.TABLE_EDITOR
    }

    fun discardPendingNewTemplate() {
        val pendingId = pendingNewTemplateId ?: return
        val next = tableTemplateViewModel.templates.filterNot { it.id == pendingId }
        val restoredActiveId = pendingNewTemplatePreviousActiveId
            ?.takeIf { previousId -> next.any { it.id == previousId } }
            ?: next.firstOrNull()?.id
        tableTemplateViewModel.setCatalog(next, restoredActiveId)
        pendingNewTemplateId = null
        pendingNewTemplatePreviousActiveId = null
    }

    fun renameTemplate(templateId: String, newName: String) {
        val normalized = newName.trim()
        if (normalized.isBlank()) return
        val next = tableTemplateViewModel.templates.map { item ->
            if (item.id == templateId) {
                item.copy(name = normalized, modifiedAt = System.currentTimeMillis())
            } else {
                item
            }
        }
        tableTemplateViewModel.setCatalog(next, tableTemplateViewModel.activeTemplateId)
        persistCurrentCatalog()
    }

    fun duplicateTemplate(templateId: String) {
        if (!canAddSavedTemplate(TemplateCollectionAction.DUPLICATE)) return
        val source = tableTemplateViewModel.templates.firstOrNull { it.id == templateId } ?: return
        val copy = createSavedTableTemplate(
            name = duplicateTemplateName(source.name, tableTemplateViewModel.templates),
            templateState = source.templateState,
            styleState = source.styleState,
        )
        val next = listOf(copy) + tableTemplateViewModel.templates
        tableTemplateViewModel.setCatalog(next, tableTemplateViewModel.activeTemplateId)
        persistCurrentCatalog()
    }

    fun deleteTemplate(templateId: String) {
        val next = tableTemplateViewModel.templates.filterNot { it.id == templateId }
        val nextActiveId = when {
            tableTemplateViewModel.activeTemplateId != templateId ->
                tableTemplateViewModel.activeTemplateId
            next.isNotEmpty() -> next.first().id
            else -> null
        }
        tableTemplateViewModel.setCatalog(next, nextActiveId)
        persistCurrentCatalog()
    }


    LaunchedEffect(orientationMode) {
        activity?.requestedOrientation = when (orientationMode) {
            OrientationMode.PORTRAIT_LOCK ->
                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

            OrientationMode.AUTO_ROTATE ->
                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun isAlbumScreen(target: AppScreen): Boolean =
        target == AppScreen.ALBUM_FOLDER ||
            target == AppScreen.ALBUM_GRID ||
            target == AppScreen.ALBUM_VIEWER ||
            target == AppScreen.QUICK_RESULTS

    fun navigateTo(target: AppScreen) {
        if (screen == AppScreen.CAMERA && target != AppScreen.CAMERA && !isAlbumScreen(target)) {
            cameraSessionCaptureStack.clear()
            cameraPhraseUndoHistory.clear()
        }
        if (target == AppScreen.TABLE_TEMPLATES) {
            templateListEntryScreen = screen
        }
        previousScreen = screen
        screen = target
    }

    fun resetGridUiState(clearGridItems: Boolean = true) {
        if (clearGridItems) {
            gridItems = emptyList()
        }
        isSelectionMode = false
        selectedIds = emptySet()
    }

    fun clearOriginalContext() {
        originalNavContext = null
    }

    fun resolveAlbumFallbackScreen(): AppScreen {
        return when {
            viewerEntrySource == ViewerEntrySource.CAMERA_RECENT -> AppScreen.CAMERA
            gridEntrySource == GridEntrySource.HOME_RECENT -> AppScreen.HOME
            gridEntrySource == GridEntrySource.CAMERA_RECENT -> AppScreen.CAMERA
            else -> albumGridEntryScreen
        }
    }

    fun resolveViewerBackTarget(): AppScreen {
        return when (viewerEntrySource) {
            ViewerEntrySource.CAMERA_RECENT -> AppScreen.CAMERA
            ViewerEntrySource.FOLDER -> AppScreen.ALBUM_FOLDER
            ViewerEntrySource.GRID -> AppScreen.ALBUM_GRID
            ViewerEntrySource.QUICK_RESULTS -> AppScreen.QUICK_RESULTS
        }
    }

    fun requireValidAlbumLocationOrFallback(): AlbumLocation? {
        val location = albumLocation
        if (location == null || location.relativePath.isBlank()) {
            // 앨범 그리드/뷰어 상위 복귀는 albumGridEntryScreen을 SSOT로 사용한다.
            screen = resolveAlbumFallbackScreen()
            return null
        }
        return location
    }

    fun openWaterGrid(location: AlbumLocation, clearGridItems: Boolean = true) {
        albumLocation = location
        clearOriginalContext()
        resetGridUiState(clearGridItems = clearGridItems)
    }

    // 원본 진입은 이 함수로만 처리해 "진입 문맥(부모)"을 단일 경로로 보존한다.
    // 경로 추측이 아닌 문맥 저장으로 back 복귀를 안정화한다.
    fun openOriginalGridFrom(
        parent: OriginalParent,
        originalPath: String,
        returnLocationIfWater: AlbumLocation?
    ) {
        if (albumLocation == null) return
        albumLocation = AlbumLocation(
            relativePath = originalPath.trim(),
            originalLinkPath = null
        )
        originalNavContext = when (parent) {
            OriginalParent.WATER -> {
                // WATER 진입인데 복귀 위치가 없으면 안전하게 LIST 복귀로 강등한다.
                if (returnLocationIfWater != null) {
                    OriginalNavContext(parent = OriginalParent.WATER, returnLocation = returnLocationIfWater)
                } else {
                    OriginalNavContext(parent = OriginalParent.LIST, returnLocation = null)
                }
            }
            OriginalParent.LIST -> OriginalNavContext(parent = OriginalParent.LIST, returnLocation = null)
        }
        resetGridUiState()
    }

    fun openAlbumRoot() {
        // Keep the original Quick Results parent (project detail or camera).
        // Opening the physical album must not turn a project visit into a
        // camera visit when the user returns from the gallery.
        returnToQuickResultsFromAlbum = screen == AppScreen.QUICK_RESULTS
        albumLocation = null
        clearOriginalContext()
        albumFolderPath = GalleryFolderIndexPolicy.ROOT
        showRootDefaultPhotos = false
        albumGridEntryScreen = AppScreen.ALBUM_FOLDER
        resetGridUiState()
        if (!returnToQuickResultsFromAlbum) albumEntryScreen = screen
        gridEntrySource = GridEntrySource.NORMAL
        viewerEntrySource = ViewerEntrySource.GRID
        navigateTo(AppScreen.ALBUM_FOLDER)
    }

    fun rootAlbumBackTarget(): AppScreen =
        if (returnToQuickResultsFromAlbum) AppScreen.QUICK_RESULTS
        else if (albumEntryScreen == AppScreen.CAMERA) AppScreen.CAMERA
        else AppScreen.HOME

    fun openQuickResults() {
        workFilter = null
        val registry = captureProjectRegistry
        val day = com.dudoziworkshop.dzlog.domain.project.shutterDay(System.currentTimeMillis())
        viewedProjectResultsId = registry?.activeId ?: registry?.projects?.firstOrNull {
            it.isActive && it.id.startsWith("daily:$day:")
        }?.id
        quickResultsCaptures = emptyList()
        albumEntryScreen = AppScreen.CAMERA
        navigateTo(AppScreen.QUICK_RESULTS)
    }

    fun exitQuickResults() {
        returnToQuickResultsFromAlbum = false
        screen = when (albumEntryScreen) {
            AppScreen.PROJECT_DETAIL -> AppScreen.PROJECT_DETAIL
            AppScreen.ALBUM_FOLDER -> AppScreen.ALBUM_FOLDER
            else -> AppScreen.CAMERA
        }
        workFilter = null
        viewedProjectResultsId = null
    }

    fun openProjectList(create: Boolean = false) {
        projectSelectionFromCamera = false
        showProjectPicker = false
        openProjectListWithCreate = create
        navigateTo(AppScreen.PROJECT_LIST)
    }

    /**
     * Preserve shared template objects. Only the remembered template ID changes
     * across general/project contexts, and the old camera Undo is bounded.
     */
    suspend fun selectCaptureProject(targetId: String?): Boolean {
        val registry = captureProjectRegistry ?: return false
        if (!projectManagement.canChangeCaptureTarget()) return false
        if (registry.activeId == targetId) return true
        val before = tableTemplateViewModel.activeTemplateId
        val choice = ProjectTemplateSelectionPolicy.choose(
            registry = registry,
            projectId = targetId,
            availableTemplateIds = tableTemplateViewModel.templates.map { it.id },
            currentTemplateId = before,
        )
        before?.let { captureProjectStore.rememberTemplate(it) }
        val selected = choice.templateId
        if (selected != null && selected != before) {
            tableCatalogCoordinator.activate(
                items = tableTemplateViewModel.templates,
                activeTemplateId = selected,
            )
            tableTemplateViewModel.activate(selected)
        }
        projectManagement.select(targetId)
        selected?.let { projectManagement.rememberTemplate(it) }
        cameraPhraseUndoHistory.clear()
        cameraSessionCaptureStack.clear()
        return true
    }

    LaunchedEffect(screen, captureProjectRegistry, projectDetailsId) {
        if (screen != AppScreen.PROJECT_LIST && screen != AppScreen.PROJECT_DETAIL) {
            return@LaunchedEffect
        }
        val registry = captureProjectRegistry ?: return@LaunchedEffect
        try {
            val detail = projectDetailsId.takeIf { screen == AppScreen.PROJECT_DETAIL }
            if (detail == null) projectSummaries = projectCaptureRead.readSummaries(registry)
            else projectCaptureRead.detailChanges(detail).collectLatest {
                kotlinx.coroutines.delay(120)
                projectSummaries = projectSummaries + projectCaptureRead.readSummaries(registry, detail)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.e("DZlogProject", "Project list read failed", error)
            projectSummaries = emptyMap()
        }
    }

    LaunchedEffect(screen, cameraSessionCaptureStack.size, viewedProjectResultsId, captureProjectRegistry) {
        if (screen != AppScreen.QUICK_RESULTS) return@LaunchedEffect
        val registry = captureProjectRegistry ?: return@LaunchedEffect
        val viewedId = viewedProjectResultsId
        if (viewedId != null) {
            try {
                val result = projectCaptureRead.readProject(registry, viewedId)
                quickResultsPhotos = result.photos
                quickResultsCaptures = result.filtered(workFilter)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.e("DZlogProject", "Project results read failed", error)
                quickResultsPhotos = emptyList()
                quickResultsCaptures = emptyList()
            }
            return@LaunchedEffect
        }
        val savedGroups = cameraSessionCaptureStack.map { group -> group.map { it.toString() } }
        if (savedGroups.isEmpty()) {
            quickResultsPhotos = emptyList()
            quickResultsCaptures = emptyList()
            return@LaunchedEffect
        }
        val photos = withContext(Dispatchers.IO) {
            DzlogMediaStoreReader(context.contentResolver).loadImagesUnderPrefix("Pictures/DZlog/")
        }
        quickResultsPhotos = photos
        quickResultsCaptures = QuickResultsSessionPolicy.captures(savedGroups, photos.map {
            QuickResultPhoto(it.uri.toString(), it.displayName, it.relativePath)
        })
    }

    fun openRecentCaptureGrid(relativePath: String) {
        val location = AlbumLocation(
            relativePath = relativePath.trim(),
            originalLinkPath = null
        )

        if (screen == AppScreen.CAMERA) {
            openQuickResults()
            return
        }


        openWaterGrid(location)
        if (isOriginalRelativePath(location.relativePath)) {
            // 원본만 존재 → 부모는 리스트 → back은 상위 리스트로.
            openOriginalGridFrom(
                parent = OriginalParent.LIST,
                originalPath = location.relativePath,
                returnLocationIfWater = null
            )
        }
        albumGridEntryScreen = AppScreen.ALBUM_FOLDER
        albumEntryScreen = screen
        // 정책: Home recent에서 진입한 Grid만 별도 출처로 기록해 back target을 Home으로 고정한다.
        gridEntrySource = if (screen == AppScreen.HOME) GridEntrySource.HOME_RECENT else GridEntrySource.NORMAL
        viewerEntrySource = ViewerEntrySource.GRID
        navigateTo(AppScreen.ALBUM_GRID)
    }


    fun buildGridHeaderTitle(location: AlbumLocation): String =
        folderTitleFromRelativePath(location.relativePath)

    fun handleAlbumGridBack() {
        if (isSelectionMode) {
            isSelectionMode = false
            selectedIds = emptySet()
            return
        }

        val location = albumLocation
        if (location == null) {
            screen = resolveAlbumFallbackScreen()
            return
        }

        if (isOriginalRelativePath(location.relativePath)) {
            val context = originalNavContext
            if (context?.parent == OriginalParent.WATER && context.returnLocation != null) {
                albumLocation = context.returnLocation
                clearOriginalContext()
                resetGridUiState()
            } else {
                clearOriginalContext()
                screen = resolveAlbumFallbackScreen()
            }
            return
        }

        screen = when (gridEntrySource) {
            GridEntrySource.HOME_RECENT -> AppScreen.HOME
            GridEntrySource.CAMERA_RECENT -> AppScreen.CAMERA
            GridEntrySource.NORMAL -> albumGridEntryScreen
        }
    }

    val keepCameraAliveBehindAlbum = albumEntryScreen == AppScreen.CAMERA && isAlbumScreen(screen)

    BackHandler(
        enabled = screen != AppScreen.TABLE_EDITOR,
    ) {
        // 기본 내비게이션(화면 기준)
        when (screen) {
            AppScreen.HOME -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressedMs < BACK_PRESS_EXIT_INTERVAL_MS) {
                    activity?.finish()
                } else {
                    lastBackPressedMs = now
                    if (appSettings.toastEnabled) {
                        Toast.makeText(context, "한 번 더 누르면 종료", Toast.LENGTH_SHORT).show()
                    }
                }
            }

            AppScreen.PROJECT_LIST -> {
                if (projectSelectionFromCamera) {
                    projectSelectionFromCamera = false
                    screen = AppScreen.CAMERA
                } else screen = AppScreen.HOME
            }
            AppScreen.PROJECT_DETAIL -> screen = AppScreen.PROJECT_LIST
            AppScreen.SETTINGS -> screen = AppScreen.HOME
            AppScreen.CREDITS -> screen = AppScreen.SETTINGS
            AppScreen.TABLE_TEMPLATES -> {
                if (templateSelectionFromCamera) templateSelectionFromCamera = false
                screen = templateListEntryScreen
            }
            AppScreen.TABLE_EDITOR -> screen = previousScreen
            AppScreen.CAMERA -> navigateTo(AppScreen.HOME)
            AppScreen.QUICK_RESULTS -> exitQuickResults()

            AppScreen.ALBUM_GRID -> {
                handleAlbumGridBack()
            }
            AppScreen.ALBUM_VIEWER -> screen = resolveViewerBackTarget()
            AppScreen.ALBUM_FOLDER -> {
                if (com.dudoziworkshop.dzlog.feature.log.policy.GalleryPhotoMovePolicy.isOriginalPath(albumFolderPath)) {
                    val originalPath = albumFolderPath
                    albumFolderPath = com.dudoziworkshop.dzlog.feature.log.policy.GalleryOriginalNavigationPolicy.returnFolderPath(
                        originalPath, originalParentHasResults
                    )
                    showRootDefaultPhotos = com.dudoziworkshop.dzlog.feature.log.policy.GalleryOriginalNavigationPolicy.returnToDefaultStorage(
                        originalPath, originalParentHasResults
                    )
                    returnToDefaultAfterRootOriginal = false
                    originalParentHasResults = false
                } else {
                    val parent = GalleryFolderIndexPolicy.parentOf(albumFolderPath)
                    if (parent != null) albumFolderPath = parent
                    else screen = rootAlbumBackTarget()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        if (keepCameraAliveBehindAlbum) {
            val captureTemplateId = tableTemplateViewModel.activeTemplateId
            Box(modifier = Modifier.alpha(0f)) {
                if (captureProjectRegistry != null) CameraScreen(
                    observeCapturesOnly = true,
                    tableTemplateState = tableTemplateState,
                    onTemplateChange = ::updateTemplateState,
                    onPersistCapturedTemplate = { updated ->
                        persistCapturedTemplate(captureTemplateId, updated)
                    },
                    quickTemplateName = tableTemplateViewModel.templates.firstOrNull { it.id == tableTemplateViewModel.activeTemplateId }?.name.orEmpty(),
                    quickTemplates = tableTemplateViewModel.templates,
                    quickTemplateId = tableTemplateViewModel.activeTemplateId,
                    projectId = captureProjectRegistry?.activeId,
                    projects = captureProjectRegistry?.projects.orEmpty(),
                    quickEditSelectionMemory = quickEditSelectionMemory,
                    onQuickTemplateSelect = ::switchQuickTemplate,
                    onOpenProjectSelection = {
                        projectSelectionFromCamera = true
                        openProjectListWithCreate = false
                        // Keep camera session state until the target actually changes.
                        screen = AppScreen.PROJECT_LIST
                    },
                    onOpenTemplateSelection = {
                        templateSelectionFromCamera = true
                        templateListEntryScreen = AppScreen.CAMERA
                        // Do not use navigateTo(): just inspecting templates must not clear Undo.
                        screen = AppScreen.TABLE_TEMPLATES
                    },
                    onOpenTableEditor = ::openActiveHomeTableEditor,
                    onOpenSaveSettings = ::openActiveSaveSettings,
                    onOpenAlbum = ::openAlbumRoot,
                    onOpenRecentCaptureGrid = ::openRecentCaptureGrid,
                    sessionCaptureStack = cameraSessionCaptureStack,
                    phraseUndoHistory = cameraPhraseUndoHistory,
                    verifiedTier = verifiedProTier,
                    onCaptureCommitted = {
                        captureTemplateId?.let { id ->
                            val timestamp = System.currentTimeMillis()
                            tableTemplateViewModel.markUsed(id, timestamp)
                            appScope.launch { tableCatalogCoordinator.markUsed(id, timestamp) }
                            recordFirstOnboardingCapture()
                        }
                    },
                )
            }
        }

        when (screen) {
            AppScreen.PROJECT_LIST -> ProjectListScreen(
                projects = captureProjectRegistry?.projects.orEmpty(),
                summaries = projectSummaries,
                activeId = captureProjectRegistry?.activeId,
                createInitially = openProjectListWithCreate,
                selectionMode = projectSelectionFromCamera,
                onSelectProject = { target ->
                    appScope.launch {
                        try {
                            if (selectCaptureProject(target)) {
                                projectSelectionFromCamera = false
                                screen = AppScreen.CAMERA
                            } else {
                                Toast.makeText(context, "사진 저장 완료 후 프로젝트를 선택해 주세요.", Toast.LENGTH_SHORT).show()
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            Toast.makeText(context, error.message ?: "프로젝트 선택 실패", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onBack = {
                    if (projectSelectionFromCamera) {
                        projectSelectionFromCamera = false
                        screen = AppScreen.CAMERA
                    } else navigateTo(AppScreen.HOME)
                },
                onCreate = { name ->
                    appScope.launch {
                        try {
                            val projectId = projectManagement.create(
                                name, tableTemplateViewModel.activeTemplateId,
                            )
                            openProjectListWithCreate = false
                            if (projectSelectionFromCamera && selectCaptureProject(projectId)) {
                                projectSelectionFromCamera = false
                                screen = AppScreen.CAMERA
                            } else {
                                // Keep the normal create/manage workflow as a fallback.
                                projectSelectionFromCamera = false
                                showProjectWork = false
                                projectDetailsId = projectId
                                navigateTo(AppScreen.PROJECT_DETAIL)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            Toast.makeText(context,
                                error.message ?: "프로젝트 생성 실패", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onOpenProject = { id ->
                    showProjectWork = false
                    projectDetailsId = id
                    navigateTo(AppScreen.PROJECT_DETAIL)
                },
            )
            AppScreen.PROJECT_DETAIL -> {
                val project = projectDetailsId?.let { captureProjectRegistry?.find(it) }
                if (project == null) {
                    LaunchedEffect(Unit) { screen = AppScreen.PROJECT_LIST }
                } else ProjectDetailScreen(
                    project = project,
                    work = showProjectWork,
                    onWorkChange = { showProjectWork = it },
                    summary = projectSummaries[project.id] ?: ProjectCaptureSummary(),
                    selected = captureProjectRegistry?.activeId == project.id,
                    onBack = { screen = AppScreen.PROJECT_LIST },
                    onContinue = {
                        appScope.launch {
                            try {
                                if (selectCaptureProject(project.id)) navigateTo(AppScreen.CAMERA)
                                else Toast.makeText(context,
                                    "사진 저장 완료 후 프로젝트를 선택해 주세요.",
                                    Toast.LENGTH_SHORT).show()
                            } catch (error: Exception) {
                                Toast.makeText(context,
                                    error.message ?: "프로젝트 선택 실패",
                                    Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onShowAll = { group ->
                        workFilter = group
                        quickResultsCaptures = emptyList()
                        viewedProjectResultsId = project.id
                        albumEntryScreen = AppScreen.PROJECT_DETAIL
                        navigateTo(AppScreen.QUICK_RESULTS)
                    },
                    onRename = { name ->
                        appScope.launch {
                            try { projectManagement.rename(project.id, name) }
                            catch (error: Exception) {
                                Toast.makeText(context,
                                    error.message ?: "이름 변경 실패",
                                    Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onComplete = {
                        appScope.launch {
                            try { projectManagement.complete(project.id) }
                            catch (error: Exception) {
                                Toast.makeText(context,
                                    error.message ?: "완료 처리 실패",
                                    Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onReopen = {
                        appScope.launch {
                            try { projectManagement.reopen(project.id) }
                            catch (error: Exception) {
                                Toast.makeText(context,
                                    error.message ?: "재개 처리 실패",
                                    Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onDeleteMetadata = {
                        appScope.launch {
                            try {
                                projectManagement.deleteMetadataOnly(project.id)
                                if (captureProjectRegistry?.activeId == project.id) {
                                    cameraPhraseUndoHistory.clear()
                                    cameraSessionCaptureStack.clear()
                                }
                                projectDetailsId = null
                                screen = AppScreen.PROJECT_LIST
                            } catch (error: Exception) {
                                Toast.makeText(context,
                                    error.message ?: "프로젝트 삭제 실패",
                                    Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onDeleteWithMedia = {
                        projectPendingMediaDeletionId = project.id
                    },
                )
            }
            AppScreen.HOME -> HomeScreen(
                tableTemplateState = tableTemplateState,
                activeTemplateName = tableTemplateViewModel.templates
                    .firstOrNull { it.id == tableTemplateViewModel.activeTemplateId }
                    ?.name
                    .orEmpty(),
                onManageTemplates = {
                    templateListEntryScreen = AppScreen.HOME
                    navigateTo(AppScreen.TABLE_TEMPLATES)
                },
                onOpenSettings = { navigateTo(AppScreen.SETTINGS) },
                showTutorialInvitation = pendingTutorialInvite,
                onTutorialStart = { respondToTutorialInvite(true) },
                onTutorialLater = { respondToTutorialInvite(false) },
                onStartCamera = { navigateTo(AppScreen.CAMERA) },
                onOpenTableEditor = ::openActiveHomeTableEditor,
                onOpenSaveSettings = ::openActiveSaveSettings,
                onOpenAlbum = ::openAlbumRoot,
                onOpenRecentCaptureGrid = ::openRecentCaptureGrid,
                activeProjectName = captureProjectRegistry?.active?.title,
                onOpenProjectPicker = { showProjectPicker = true },
            )

            AppScreen.CAMERA -> {
                // Captured by this trigger's closure, never read a later active selection at completion.
                val captureTemplateId = tableTemplateViewModel.activeTemplateId
                if (captureProjectRegistry != null) CameraScreen(
                    tableTemplateState = tableTemplateState,
                    onTemplateChange = ::updateTemplateState,
                    onPersistCapturedTemplate = { updated ->
                        persistCapturedTemplate(captureTemplateId, updated)
                    },
                    quickTemplateName = tableTemplateViewModel.templates.firstOrNull { it.id == tableTemplateViewModel.activeTemplateId }?.name.orEmpty(),
                    quickTemplates = tableTemplateViewModel.templates,
                    quickTemplateId = tableTemplateViewModel.activeTemplateId,
                    projectId = captureProjectRegistry?.activeId,
                    projects = captureProjectRegistry?.projects.orEmpty(),
                    quickEditSelectionMemory = quickEditSelectionMemory,
                    onQuickTemplateSelect = ::switchQuickTemplate,
                    onOpenProjectSelection = {
                        projectSelectionFromCamera = true
                        openProjectListWithCreate = false
                        // Keep camera session state until the target actually changes.
                        screen = AppScreen.PROJECT_LIST
                    },
                    onOpenTemplateSelection = {
                        templateSelectionFromCamera = true
                        templateListEntryScreen = AppScreen.CAMERA
                        // Do not use navigateTo(): just inspecting templates must not clear Undo.
                        screen = AppScreen.TABLE_TEMPLATES
                    },
                    onOpenTableEditor = ::openActiveHomeTableEditor,
                    onOpenSaveSettings = ::openActiveSaveSettings,
                    onOpenAlbum = ::openAlbumRoot,
                    onOpenRecentCaptureGrid = ::openRecentCaptureGrid,
                    sessionCaptureStack = cameraSessionCaptureStack,
                    phraseUndoHistory = cameraPhraseUndoHistory,
                    verifiedTier = verifiedProTier,
                    onCaptureCommitted = {
                        captureTemplateId?.let { id ->
                            val timestamp = System.currentTimeMillis()
                            tableTemplateViewModel.markUsed(id, timestamp)
                            appScope.launch { tableCatalogCoordinator.markUsed(id, timestamp) }
                            recordFirstOnboardingCapture()
                        }
                    },
                    onFirstQuickEditOpened = {
                        if (startOnCamera && firstGuidePhase == FirstCaptureGuidePhase.QUICK_EDIT) {
                            firstGuidePhase = FirstCaptureGuidePhase.SHUTTER
                        }
                    },
                    onFirstCaptureReceipt = { displayName, path ->
                        if (startOnCamera && firstGuidePhase != FirstCaptureGuidePhase.DISMISSED &&
                            firstGuideResult == null
                        ) {
                            firstGuideDisplayName = displayName
                            firstGuideRelativePath = path
                            firstGuidePhase = FirstCaptureGuidePhase.SAVED
                        }
                    },
                )
            }

            AppScreen.TABLE_TEMPLATES -> {
                TableTemplateListScreen(
                    templates = tableTemplateViewModel.templates,
                    activeTemplateId = tableTemplateViewModel.activeTemplateId,
                    onBack = {
                        if (templateSelectionFromCamera) templateSelectionFromCamera = false
                        screen = templateListEntryScreen
                    },
                    onOpenTemplate = ::openSavedTemplate,
                    onSelectTemplate = { target ->
                        if (templateSelectionFromCamera) {
                            appScope.launch {
                                try {
                                    if (projectManagement.canChangeCaptureTarget() &&
                                        switchQuickTemplate(target, tableTemplateState)) {
                                        templateSelectionFromCamera = false
                                        screen = AppScreen.CAMERA
                                    } else {
                                        Toast.makeText(context,
                                            "사진 저장 완료 후 템플릿을 변경해 주세요.", Toast.LENGTH_SHORT).show()
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (error: Exception) {
                                    Toast.makeText(context,
                                        error.message ?: "템플릿 변경 실패", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else selectSavedTemplate(target)
                    },
                    onCreateTemplate = ::createNewTemplate,
                    onRenameTemplate = ::renameTemplate,
                    onDuplicateTemplate = ::duplicateTemplate,
                    onDeleteTemplate = ::deleteTemplate,
                )
            }

            AppScreen.TABLE_EDITOR -> {
                val editingId = editorReplacementId ?: tableTemplateViewModel.activeTemplateId
                val editingTemplate = tableTemplateViewModel.templates.firstOrNull { it.id == editingId }
                key(editingId) {
                    TableEditorV2Screen(
                        templateState = if (editorReplacementId == null) tableTemplateState
                        else editingTemplate?.templateState ?: tableTemplateState,
                        includePathInCounterScope = appSettings.includePathInCounterScope,
                        includeFilenameInCounterScope = appSettings.includeFilenameInCounterScope,
                        saveMode = appSettings.saveMode,
                        counterPadding = appSettings.counterPadding,
                        styleState = activeSavedTableStyle(
                            tableTemplateViewModel.templates,
                            editingId,
                        ),
                        isUnsavedNewTemplate = pendingNewTemplateId != null && pendingNewTemplateId == editingId,
                        openSaveSettingsInitially = openSaveSettingsInitially,
                        onSave = ::saveV2EditSession,
                        onDiscardUnsavedNewTemplate = ::discardPendingNewTemplate,
                        templateId = editingId,
                        templateName = editingTemplate?.name ?: "새 템플릿",
                        templates = tableTemplateViewModel.templates,
                        hasPendingTemplateSelection = editingId != tableTemplateViewModel.activeTemplateId,
                        onSwitchTemplate = { targetId ->
                            if (tableTemplateViewModel.templates.any { it.id == targetId }) {
                                editorReplacementId = targetId
                            }
                        },
                        onBack = {
                            editorReplacementId = null
                            openSaveSettingsInitially = false
                            screen = previousScreen
                        },
                    )
                }
            }

            AppScreen.SETTINGS -> SettingsScreen(
                tutorialTemplate = tableTemplateState,
                tutorialStyle = activeSavedTableStyle(tableTemplateViewModel.templates, tableTemplateViewModel.activeTemplateId),
                tutorialTemplateName = tableTemplateViewModel.templates.firstOrNull { it.id == tableTemplateViewModel.activeTemplateId }?.name.orEmpty(),
                startWithHelp = showHelpFromGuide,
                onBack = {
                    showHelpFromGuide = false
                    screen = AppScreen.HOME
                },
                onOpenCredits = { navigateTo(AppScreen.CREDITS) },
                onImported = { result ->
                    // DataStore is committed before this callback; keep the live VM in sync.
                    tableTemplateViewModel.setCatalog(result.templates, result.activeTemplateId)
                }
            )
            AppScreen.CREDITS -> CreditsScreen(
                onBack = { screen = AppScreen.SETTINGS }
            )
            AppScreen.ALBUM_FOLDER -> {
                LogFolderScreen(
                    onSessionMediaChanged = ::onGalleryMediaChanged,
                    onSessionFolderChanged = cameraPhraseUndoHistory::invalidateMovedFolder,
                    relativePath = albumFolderPath,
                    selectedRootTab = if (albumFolderPath == GalleryFolderIndexPolicy.ROOT) galleryRootTab else null,
                    onRootTabChange = { galleryRootTab = it },
                    projectAlbums = captureProjectRegistry?.projects.orEmpty(),
                    onOpenProjectAlbum = { projectId ->
                        if (albumFolderPath == GalleryFolderIndexPolicy.ROOT &&
                            captureProjectRegistry?.find(projectId) != null
                        ) {
                            workFilter = null
                            viewedProjectResultsId = projectId
                            albumEntryScreen = AppScreen.ALBUM_FOLDER
                            returnToQuickResultsFromAlbum = false
                            navigateTo(AppScreen.QUICK_RESULTS)
                        }
                    },
                    gridColumns = appSettings.galleryGridColumns,
                    showCounterBadges = appSettings.showGalleryCounterBadges,
                    onGridColumnsChange = { columns ->
                        appScope.launch { AppSettingsStore.setGalleryGridColumns(context, columns) }
                    },
                    showDefaultPhotos = showRootDefaultPhotos,
                    onShowDefaultPhotosChange = { showRootDefaultPhotos = it },
                    capturePathDrafts = (tableTemplateViewModel.templates.map { it.templateState.pathSlotDrafts } + listOf(tableTemplateState.pathSlotDrafts)).distinct(),
                    onBack = {
                        if (com.dudoziworkshop.dzlog.feature.log.policy.GalleryPhotoMovePolicy.isOriginalPath(albumFolderPath)) {
                            val originalPath = albumFolderPath
                            albumFolderPath = com.dudoziworkshop.dzlog.feature.log.policy.GalleryOriginalNavigationPolicy.returnFolderPath(
                                originalPath, originalParentHasResults
                            )
                            showRootDefaultPhotos = com.dudoziworkshop.dzlog.feature.log.policy.GalleryOriginalNavigationPolicy.returnToDefaultStorage(
                                originalPath, originalParentHasResults
                            )
                            returnToDefaultAfterRootOriginal = false
                            originalParentHasResults = false
                        } else {
                            val parent = GalleryFolderIndexPolicy.parentOf(albumFolderPath)
                            if (parent != null) albumFolderPath = parent
                            else screen = rootAlbumBackTarget()
                        }
                    },
                    onOpenFolder = { folder ->
                        returnToDefaultAfterRootOriginal = false
                        originalParentHasResults = false
                        showRootDefaultPhotos = false
                        albumFolderPath = folder
                    },
                    onOpenPhoto = { photos, index ->
                        val relativePath = photos.getOrNull(index)?.relativePath ?: albumFolderPath
                        albumLocation = AlbumLocation(
                            relativePath = relativePath,
                            originalLinkPath = if (isOriginalRelativePath(relativePath)) null else relativePath + "original/",
                        )
                        gridItems = photos
                        viewerStartIndex = index
                        viewerEntrySource = ViewerEntrySource.FOLDER
                        gridEntrySource = GridEntrySource.NORMAL
                        albumGridEntryScreen = AppScreen.ALBUM_FOLDER
                        screen = AppScreen.ALBUM_VIEWER
                    },
                    onOpenOriginal = { originalPath, hasResults ->
                        originalParentHasResults = hasResults
                        returnToDefaultAfterRootOriginal = showRootDefaultPhotos && albumFolderPath == GalleryFolderIndexPolicy.ROOT
                        showRootDefaultPhotos = false
                        clearOriginalContext()
                        resetGridUiState()
                        albumFolderPath = originalPath
                    },
                )
            }

            AppScreen.QUICK_RESULTS -> {
                quickResultsSaveableHolder.SaveableStateProvider("quick-results") {
                QuickResultsScreen(
                    captures = quickResultsCaptures,
                    viewScopeKey = viewedProjectResultsId?.let { "project:$it:$workFilter" } ?: "camera-session",
                    isProjectResults = viewedProjectResultsId != null,
                    returnToProjectDetail = albumEntryScreen == AppScreen.PROJECT_DETAIL,
                    returnToGallery = albumEntryScreen == AppScreen.ALBUM_FOLDER,
                    gridColumns = appSettings.quickResultsGridColumns,
                    showCounterBadges = appSettings.showGalleryCounterBadges,
                    onGridColumnsChange = { count ->
                        appScope.launch { AppSettingsStore.setQuickResultsGridColumns(context, count) }
                    },
                    onOpenCapture = { filtered, requestedIndex ->
                        val photosByUri = quickResultsPhotos.associateBy { it.uri.toString() }
                        val visiblePhotos = filtered.mapNotNull { photosByUri[it.displayedPhoto.uri] }
                        val targetUri = filtered.getOrNull(requestedIndex)?.displayedPhoto?.uri
                        val index = visiblePhotos.indexOfFirst { it.uri.toString() == targetUri }
                        if (index >= 0) {
                            gridItems = visiblePhotos
                            viewerStartIndex = index
                            albumLocation = AlbumLocation(visiblePhotos[index].relativePath, null)
                            viewerEntrySource = ViewerEntrySource.QUICK_RESULTS
                            screen = AppScreen.ALBUM_VIEWER
                        }
                    },
                    onOpenAlbum = ::openAlbumRoot,
                    onReturnToCamera = ::exitQuickResults,
                )
                }
            }
        // 📸 앨범 내 사진 목록 화면
            AppScreen.ALBUM_GRID -> {
            val location = requireValidAlbumLocationOrFallback()
            if (location != null) {
                LogGridScreen(
                    headerTitle = buildGridHeaderTitle(location),
                    isOriginalGrid = isOriginalRelativePath(location.relativePath),
                    relativePath = location.relativePath,
                    items = gridItems,
                    isSelectionMode = isSelectionMode,
                    selectedIds = selectedIds,
                    gridColumns = appSettings.galleryGridColumns,
                    showCounterBadges = appSettings.showGalleryCounterBadges,
                    onGridColumnsChange = { columns ->
                        appScope.launch { AppSettingsStore.setGalleryGridColumns(context, columns) }
                    },
                    onItemsLoaded = { loaded ->
                        gridItems = loaded
                        selectedIds = selectedIds.intersect(loaded.mapTo(mutableSetOf()) { it.id })
                        if (selectedIds.isEmpty()) isSelectionMode = false
                    },
                    onDeleted = { verifiedIds ->
                        onGalleryMediaChanged(verifiedIds)
                        selectedIds = selectedIds - verifiedIds
                        if (selectedIds.isEmpty()) isSelectionMode = false
                    },
                    onOpenViewer = { photos, idx ->
                        gridItems = photos
                        viewerStartIndex = idx
                        viewerEntrySource = ViewerEntrySource.GRID
                        screen = AppScreen.ALBUM_VIEWER
                    },
                    originalRelativePath = location.originalLinkPath,
                    onOpenOriginalFolder = { _ ->
                        val current = albumLocation
                        val originalPath = current?.originalLinkPath
                        if (current != null && !originalPath.isNullOrBlank()) {
                            // 원본사진을 워터 하위로 들어왔으므로 back은 워터로 복귀해야 한다.
                            openOriginalGridFrom(
                                parent = OriginalParent.WATER,
                                originalPath = originalPath,
                                returnLocationIfWater = current
                            )
                        }
                    },
                    onToggleSelection = { id ->
                        selectedIds =
                            if (selectedIds.contains(id)) selectedIds - id else selectedIds + id
                        if (selectedIds.isEmpty()) isSelectionMode = false
                    },
                    onEnterSelectionWith = { id ->
                        isSelectionMode = true
                        selectedIds = selectedIds + id
                    },
                    onExitSelection = {
                        isSelectionMode = false
                        selectedIds = emptySet()
                    },
                    onSelectAll = { visibleIds ->
                        selectedIds = visibleIds
                        isSelectionMode = visibleIds.isNotEmpty()
                    },
                    onBack = { handleAlbumGridBack() }
                )
            }
        }

// 📷 앨범 내 개별 사진 뷰어 화면
            AppScreen.ALBUM_VIEWER -> {
            val location = requireValidAlbumLocationOrFallback()
            if (location != null) {
                LogViewerScreen(
                    relativePath = location.relativePath,
                    items = gridItems,
                    startIndex = viewerStartIndex,
                        photoEditor = { photo, done ->
                            val templates = tableTemplateViewModel.templates
                            val activeId = tableTemplateViewModel.activeTemplateId
                            val initial = remember(photo.uri) {
                                templates.firstOrNull { it.id == activeId }?.copy(templateState = tableTemplateState)
                                    ?: createSavedTableTemplate(
                                        name = "현재 표",
                                        templateState = tableTemplateState,
                                        styleState = activeSavedTableStyle(templates, activeId),
                                    )
                            }
                            com.dudoziworkshop.dzlog.ui.log.GalleryPhotoTableEditor(
                                photo, initial, templates, appSettings, verifiedProTier, done,
                            )
                        },
                    onBack = {
                        screen = resolveViewerBackTarget()
                    },
                    isQuickResultsViewer = viewerEntrySource == ViewerEntrySource.QUICK_RESULTS,
                    quickResultOriginalByResultUri =
                        if (viewerEntrySource == ViewerEntrySource.QUICK_RESULTS) {
                            val photosByUri = quickResultsPhotos.associateBy { it.uri.toString() }
                            quickResultsCaptures.mapNotNull { capture ->
                                val resultUri = capture.result?.uri
                                val originalUri = capture.original?.uri
                                if (resultUri == null || originalUri == null) null
                                else photosByUri[originalUri]?.let { resultUri to it }
                            }.toMap()
                        } else emptyMap(),
                    quickResultOriginalOnlyUris =
                        if (viewerEntrySource == ViewerEntrySource.QUICK_RESULTS) {
                            quickResultsCaptures.mapNotNull { capture ->
                                if (capture.result == null) capture.original?.uri else null
                            }.toSet()
                        } else emptySet(),
                    quickResultDeleteItemsByDisplayedUri =
                        if (viewerEntrySource == ViewerEntrySource.QUICK_RESULTS) {
                            val byUri = quickResultsPhotos.associateBy { it.uri.toString() }
                            quickResultsCaptures.mapNotNull { capture ->
                                runCatching {
                                    val targetUris = com.dudoziworkshop.dzlog.domain.quickresults
                                        .QuickResultsCaptureDeletePolicy.mediaUrisForCapture(
                                            capture.displayedPhoto.uri, quickResultsCaptures,
                                        )
                                    capture.displayedPhoto.uri to targetUris.map { raw ->
                                        requireNotNull(byUri[raw]) {
                                            "촬영 원본/결과 파일이 변경되었습니다."
                                        }
                                    }
                                }.getOrNull()
                            }.toMap()
                        } else emptyMap(),
                    onItemsReloaded = { updatedItems ->
                        gridItems = updatedItems
                    },
                    onSessionMediaChanged = { changedIds, wereDeleted ->
                        onGalleryMediaChanged(changedIds)
                        if (viewerEntrySource == ViewerEntrySource.QUICK_RESULTS) {
                            val affectedUris = quickResultsPhotos
                                .filter { it.id in changedIds }
                                .map { it.uri.toString() }
                            val viewedId = viewedProjectResultsId
                            appScope.launch {
                                try {
                                    if (wereDeleted && affectedUris.isNotEmpty()) {
                                        // Gallery has already verified the exact missing IDs.
                                        projectCaptureRead.afterVerifiedMediaDeletion(
                                            affectedUris.toSet(),
                                        )
                                    }
                                    val refreshed = if (viewedId != null) {
                                        val registry = captureProjectRegistry
                                            ?: error("프로젝트 목록을 확인할 수 없습니다.")
                                        val snapshot = projectCaptureRead.readProject(registry, viewedId)
                                        snapshot.photos to snapshot.filtered(workFilter)
                                    } else {
                                        val photos = withContext(Dispatchers.IO) {
                                            DzlogMediaStoreReader(context.contentResolver)
                                                .loadImagesUnderPrefix("Pictures/DZlog/")
                                        }
                                        val groups = cameraSessionCaptureStack.map { group ->
                                            group.map(Uri::toString)
                                        }
                                        val captures = QuickResultsSessionPolicy.captures(
                                            groups,
                                            photos.map { photo ->
                                                QuickResultPhoto(
                                                    photo.uri.toString(), photo.displayName,
                                                    photo.relativePath,
                                                )
                                            },
                                        )
                                        photos to captures
                                    }
                                    val (refreshedPhotos, refreshedCaptures) = refreshed
                                    if (screen == AppScreen.ALBUM_VIEWER &&
                                        viewerEntrySource == ViewerEntrySource.QUICK_RESULTS &&
                                        viewedProjectResultsId == viewedId
                                    ) {
                                        val byUri = refreshedPhotos.associateBy { it.uri.toString() }
                                        val selectedUris = QuickResultsSessionPolicy.refreshedViewerUris(
                                            openedDisplayUris = gridItems.map { it.uri.toString() },
                                            before = quickResultsCaptures,
                                            after = refreshedCaptures,
                                        )
                                        gridItems = selectedUris.mapNotNull(byUri::get)
                                    }
                                    quickResultsPhotos = refreshedPhotos
                                    quickResultsCaptures = refreshedCaptures
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (error: Exception) {
                                    android.util.Log.e(
                                        "DZlogQuickResults",
                                        "Failed to reconcile changed media", error,
                                    )
                                    Toast.makeText(
                                        context,
                                        "사진 기록 갱신에 실패했습니다. 다시 들어와 확인해 주세요.",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            }
                        }
                    },
                    onRequestCloseViewer = {
                        isSelectionMode = false
                        selectedIds = emptySet()
                        screen = resolveViewerBackTarget()
                    }
                )
            }
            }
        }
        projectPendingMediaDeletionId?.let { targetId ->
            ProjectMediaDeleteDialog(
                projectId = targetId,
                onPrepare = projectManagement::prepareMediaDeletion,
                onFinish = projectManagement::finalizeMediaDeletion,
                onDeleted = {
                    projectPendingMediaDeletionId = null
                    if (captureProjectRegistry?.activeId == targetId) {
                        cameraPhraseUndoHistory.clear()
                        cameraSessionCaptureStack.clear()
                    }
                    projectDetailsId = null
                    screen = AppScreen.PROJECT_LIST
                },
                onDismiss = { projectPendingMediaDeletionId = null },
            )
        }
        if (showProjectPicker) ProjectPickerSheet(
            projects = captureProjectRegistry?.projects.orEmpty(),
            activeId = captureProjectRegistry?.activeId,
            onSelect = { target ->
                appScope.launch {
                    try {
                        if (selectCaptureProject(target)) {
                            showProjectPicker = false
                        } else {
                            Toast.makeText(context,
                                "사진 저장 완료 후 변경해 주세요.",
                                Toast.LENGTH_SHORT).show()
                        }
                    } catch (error: Exception) {
                        Toast.makeText(context,
                            error.message ?: "프로젝트 선택 실패",
                            Toast.LENGTH_LONG).show()
                    }
                }
            },
            onCreate = { openProjectList(true) },
            onManage = { openProjectList(false) },
            onDismiss = { showProjectPicker = false },
        )
        if (startOnCamera && screen == AppScreen.CAMERA &&
            firstGuidePhase != FirstCaptureGuidePhase.DISMISSED
        ) {
            FirstCaptureGuide(
                phase = if (firstGuidePhase == FirstCaptureGuidePhase.QUICK_EDIT &&
                    quickEditableCells(tableTemplateState).isEmpty()
                ) FirstCaptureGuidePhase.SHUTTER else firstGuidePhase,
                result = firstGuideResult,
                onSkip = { firstGuidePhase = FirstCaptureGuidePhase.DISMISSED },
                onContinue = {
                    firstGuidePhase = if (firstGuidePhase == FirstCaptureGuidePhase.QUICK_EDIT)
                        FirstCaptureGuidePhase.SHUTTER else FirstCaptureGuidePhase.DISMISSED
                },
                onOpenGallery = {
                    firstGuidePhase = FirstCaptureGuidePhase.DISMISSED
                    openAlbumRoot()
                },
                onOpenHelp = {
                    firstGuidePhase = FirstCaptureGuidePhase.DISMISSED
                    showHelpFromGuide = true
                    navigateTo(AppScreen.SETTINGS)
                },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 80.dp).zIndex(90f),
            )
        }
    }
}

