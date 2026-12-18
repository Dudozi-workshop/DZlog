@file:Suppress("COMPOSE_APPLIER_CALL_MISMATCH")

package com.dudoziworkshop.dzlog.ui.home

import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialLocation
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialTarget
import com.dudoziworkshop.dzlog.feature.help.ui.LocalTutorialReadOnly
import com.dudoziworkshop.dzlog.feature.help.ui.tutorialTarget
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dudoziworkshop.dzlog.domain.model.TableTemplateState
import com.dudoziworkshop.dzlog.domain.naming.capturePhysicalSavePaths
import com.dudoziworkshop.dzlog.ui.common.DDZButton
import com.dudoziworkshop.dzlog.ui.common.DDZButtonStyle
import com.dudoziworkshop.dzlog.ui.common.DDZIconButton
import com.dudoziworkshop.dzlog.ui.common.dzScreen
import com.dudoziworkshop.dzlog.ui.common.rememberThreeButtonNavEquivalentBottomPadding
import com.dudoziworkshop.dzlog.ui.project.automaticCaptureLabel
import com.dudoziworkshop.dzlog.ui.theme.DDZColor
import com.dudoziworkshop.dzlog.ui.theme.DDZTypography

private fun clampDp(value: Dp, min: Dp, max: Dp): Dp = when {
    value < min -> min
    value > max -> max
    else -> value
}

@Composable
fun HomeScreen(
    tableTemplateState: TableTemplateState,
    activeTemplateName: String = "",
    activeProjectName: String? = null,
    onOpenProjectPicker: () -> Unit = {},
    onManageTemplates: () -> Unit = {},
    onOpenSettings: () -> Unit,
    showTutorialInvitation: Boolean = false,
    onTutorialStart: () -> Unit = {},
    onTutorialLater: () -> Unit = {},
    onStartCamera: () -> Unit,
    onOpenTableEditor: () -> Unit,
    onOpenSaveSettings: () -> Unit = onOpenTableEditor,
    onOpenAlbum: () -> Unit,
    onOpenRecentCaptureGrid: (relativePath: String) -> Unit,
) {
    var showSaveInfo by remember { mutableStateOf(false) }
    val homeViewModel: HomeViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val uiState by homeViewModel.uiState.collectAsState()
    val settings = uiState.settings
    val nextCounterPreview = uiState.nextCounterPreview
    val latestImage = uiState.latestImage

    androidx.compose.runtime.DisposableEffect(homeViewModel) {
        homeViewModel.activate(tableTemplateState)
        onDispose { homeViewModel.deactivate() }
    }

    LaunchedEffect(tableTemplateState) {
        homeViewModel.updateTemplate(tableTemplateState)
    }

    val defaultCaptureName = stringResource(com.dudoziworkshop.dzlog.R.string.home_default_capture)
    val normalizedTemplateName = activeTemplateName.trim().ifBlank { defaultCaptureName }
    val nextCounterText = remember(nextCounterPreview, settings.counterPadding) {
        val raw = nextCounterPreview.toString()
        if (settings.counterPadding > 0) raw.padStart(settings.counterPadding, '0') else raw
    }

    BoxWithConstraints(modifier = Modifier.dzScreen()) {
        val bottomInset = rememberThreeButtonNavEquivalentBottomPadding()
        val availableScreenHeight = maxHeight
        val horizontalPad = clampDp(maxWidth * 0.055f, HomeUiSpec.HorizontalPaddingMin, HomeUiSpec.HorizontalPaddingMax)
        val sectionGap = clampDp(maxHeight * 0.020f, HomeUiSpec.SectionGapMin, HomeUiSpec.SectionGapMax)
        val heroTopGap = clampDp(maxHeight * 0.048f, HomeUiSpec.HeroTopGapMin, HomeUiSpec.HeroTopGapMax)

        HomeAmbientBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = horizontalPad,
                    end = horizontalPad,
                    bottom = HomeUiSpec.BottomContentPadding + bottomInset,
                ),
        ) {
            HomeThreeZoneLayout(
                minViewportHeight = (availableScreenHeight - HomeUiSpec.BottomContentPadding - bottomInset).coerceAtLeast(0.dp),
                minTopGap = HomeUiSpec.MinimumTopGap,
                minBottomGap = HomeUiSpec.MinimumBottomGap,
                targetActionCenterFraction = HomeUiSpec.CaptureCenterFraction,
                modifier = Modifier.fillMaxWidth(),
                top = {
                    Column {

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HomeUiSpec.HeaderHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "DZlog",
                            style = DDZTypography.HomeMainTitle.copy(letterSpacing = HomeUiSpec.BrandLetterSpacing),
                            color = DDZColor.PrimaryDark,
                            modifier = Modifier.weight(1f),
                        )
                        Box(Modifier.tutorialTarget("home.settings")) { DDZIconButton(
                            icon = Icons.Default.Settings,
                            contentDescription = stringResource(com.dudoziworkshop.dzlog.R.string.home_settings_content_description),
                            onClick = onOpenSettings,
                        ) }
                    }

                    Spacer(Modifier.height(heroTopGap))
                    // Project is a capture target, not the active table template.
                    // Make the two independent choices visually distinct.
                    androidx.compose.material3.Surface(
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = HomeUiSpec.PrimaryButtonHorizontalInset)
                            .clickable(onClick = onOpenProjectPicker),
                        shape = RoundedCornerShape(12.dp),
                        color = DDZColor.SurfaceSoft,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = DDZColor.SelectedDark,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "촬영 프로젝트",
                                    style = DDZTypography.Caption,
                                    color = DDZColor.TextSecondary,
                                )
                                Text(
                                    text = activeProjectName ?: automaticCaptureLabel(),
                                    style = DDZTypography.SettingLabel,
                                    color = DDZColor.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "변경",
                                style = DDZTypography.Secondary,
                                color = DDZColor.SelectedDark,
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "촬영 프로젝트 선택",
                                tint = DDZColor.SelectedDark,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tutorialTarget("home.main").clickable { onManageTemplates() }
                            .padding(horizontal = HomeUiSpec.CurrentCaptureInnerHorizontalPadding),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Text(
                            text = stringResource(com.dudoziworkshop.dzlog.R.string.home_current_capture),
                            style = DDZTypography.Caption.copy(fontWeight = FontWeight.Medium),
                            color = DDZColor.TextSecondary,
                        )
                        Spacer(Modifier.height(HomeUiSpec.CurrentCaptureVerticalGap))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = normalizedTemplateName,
                                style = DDZTypography.ScreenTitle.copy(
                                    fontSize = HomeUiSpec.TemplateNameSize,
                                    lineHeight = HomeUiSpec.TemplateNameLineHeight,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = DDZColor.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "템플릿 선택",
                                tint = DDZColor.TextSecondary,
                            )
                        }
                        Spacer(Modifier.height(HomeUiSpec.CurrentCaptureVerticalGap))
                        Text(
                            text = stringResource(com.dudoziworkshop.dzlog.R.string.home_next_capture, nextCounterText),
                            modifier = Modifier.tutorialTarget("home.counter"),
                            style = DDZTypography.Secondary,
                            color = DDZColor.TextSecondary,
                        )
                    }
                    }
                },
                action = {
                    DDZButton(
                        text = stringResource(com.dudoziworkshop.dzlog.R.string.home_start_capture),
                        onClick = onStartCamera,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = HomeUiSpec.PrimaryButtonHorizontalInset).tutorialTarget("home.start"),
                        style = DDZButtonStyle.Primary,
                        minHeight = HomeUiSpec.PrimaryButtonHeight,
                        shape = RoundedCornerShape(HomeUiSpec.PrimaryButtonRadius),
                        textStyleOverride = DDZTypography.ButtonText.copy(
                            fontSize = HomeUiSpec.PrimaryButtonTextSize,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                },
                bottom = {
                    Column {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = HomeUiSpec.PrimaryButtonHorizontalInset).tutorialTarget("home.recent"),
                    ) {
                        HomeRecentCaptureSection(
                            image = latestImage,
                            timeText = uiState.latestImageTimeText,
                            onOpenAlbum = onOpenAlbum,
                            onOpenRecentCaptureGrid = onOpenRecentCaptureGrid,
                        )
                    }

                    Spacer(Modifier.height(sectionGap))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = HomeUiSpec.PrimaryButtonHorizontalInset),
                        horizontalArrangement = Arrangement.spacedBy(HomeUiSpec.UtilityButtonGap),
                    ) {
                        HomeUtilityButton(
                            label = stringResource(com.dudoziworkshop.dzlog.R.string.home_table_settings),
                            icon = Icons.Default.GridView,
                            onClick = onOpenTableEditor,
                            modifier = Modifier.weight(1f).tutorialTarget("home.table"),
                        )
                        HomeUtilityButton(
                            label = stringResource(com.dudoziworkshop.dzlog.R.string.home_save_settings),
                            icon = Icons.Default.Folder,
                            onClick = {
                                homeViewModel.refreshSavePreview()
                                showSaveInfo = true
                            },
                            modifier = Modifier.weight(1f).tutorialTarget("home.saving"),
                        )
                    }
                    }
                },
            )
        }
    }
    if (showTutorialInvitation) {
        HomeTutorialInvitationDialog(onStart = onTutorialStart, onLater = onTutorialLater)
    }

    if (showSaveInfo) {
        HomeSaveInfoSheet(
            fileName = uiState.nextFilenamePreview,
            relativePaths = uiState.nextRelativePathPreview?.let {
                capturePhysicalSavePaths(it, settings.saveMode)
            }.orEmpty(),
            onOpenSaveSettings = {
                showSaveInfo = false
                onOpenSaveSettings()
            },
            onDismiss = { showSaveInfo = false },
        )
    }

}
