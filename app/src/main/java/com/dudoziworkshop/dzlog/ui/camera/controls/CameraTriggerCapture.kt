package com.dudoziworkshop.dzlog.ui.camera.controls

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.camera.core.ImageCapture
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.dudoziworkshop.dzlog.data.datastore.AppSettings
import com.dudoziworkshop.dzlog.data.repository.CaptureAsyncCaptureService
import com.dudoziworkshop.dzlog.data.repository.DzlogRepositoryImpl
import com.dudoziworkshop.dzlog.feature.capture.policy.CapturePendingProjection
import com.dudoziworkshop.dzlog.feature.capture.policy.CaptureReviewPolicy
import com.dudoziworkshop.dzlog.domain.counter.CaptureScopedCounterStream
import com.dudoziworkshop.dzlog.domain.model.TableTemplateState
import com.dudoziworkshop.dzlog.domain.model.WatermarkConfig
import com.dudoziworkshop.dzlog.domain.model.WatermarkTableAnchor
import com.dudoziworkshop.dzlog.domain.preview.FinalCapturePreview
import com.dudoziworkshop.dzlog.feature.capture.policy.UndoCapturePolicy
import com.dudoziworkshop.dzlog.feature.table.policy.MonetizationRolloutPolicy
import com.dudoziworkshop.dzlog.feature.table.policy.TemplateCollectionAction
import com.dudoziworkshop.dzlog.ui.camera.CaptureFeedback
import com.dudoziworkshop.dzlog.ui.camera.effects.LatestImageController
import com.dudoziworkshop.dzlog.ui.camera.state.CameraUiState
import com.dudoziworkshop.dzlog.ui.camera.state.CameraViewModel

internal fun buildCameraTriggerCapture(
    context: Context,
    ui: CameraUiState,
    appSettings: AppSettings,
    verifiedTier: com.dudoziworkshop.dzlog.feature.table.policy.SaveRuleTier,
    boundImageCapture: ImageCapture?,
    undoPending: Boolean,
    finalCapturePreview: FinalCapturePreview?,
    scopedCounterStream: CaptureScopedCounterStream,
    tableTemplateState: TableTemplateState,
    templateId: String? = null,
    projectId: String? = null,
    fnDelim: String,
    repository: DzlogRepositoryImpl,
    asyncService: CaptureAsyncCaptureService? = null,
    pendingProjection: CapturePendingProjection? = null,
    cameraViewModel: CameraViewModel,
    captureFeedback: CaptureFeedback,
    sessionCaptureStack: SnapshotStateList<List<Uri>>,
    latestImageController: LatestImageController,
    onTemplateChange: (TableTemplateState) -> Unit,
    onCaptureCommitted: () -> Unit,
    onCaptureReserved: () -> Unit = {},
    followPhraseAfterCapture: Boolean = false,
    buildWatermarkConfig: (
        anchor: WatermarkTableAnchor,
        offsetXRatio: Int,
        offsetYRatio: Int,
        boundsOffsetX10000: Int,
        boundsOffsetY10000: Int,
        tableWidthRatio: Int,
        tableHeightRatio: Int,
        tableBgAlpha: Int,
        bgStyle: Int,
        valueScale: Int,
        textColorMode: Int,
        manualTextColor: Int,
        textAlign: Int,
        gridEnabled: Boolean,
        rotationCwDeg: Int
    ) -> WatermarkConfig,
): () -> Unit = trigger@{
    val requestedAt = android.os.SystemClock.elapsedRealtimeNanos()
    // 오작동 방지: 캡처 불가 상태에서는 입력 피드백/촬영 로직을 모두 실행하지 않는다.
    if (undoPending || boundImageCapture == null || ui.capture.capturedUri != null || ui.capture.isCapturing || ui.capture.captureGate.get() || ui.capture.pendingSaveError || ui.capture.isRecoveringPendingCaptures || ui.capture.pendingSaveCount >= 3 || ui.capture.pendingPreviewCaptureId != null) return@trigger
    // All-unlocked rollout always permits 5+5 slots. During a later paid release
    // a verified entitlement (not a local toggle) must be supplied by the billing owner.
    val access = MonetizationRolloutPolicy.evaluate(
        template = tableTemplateState,
        currentSavedTemplateCount = 0,
        action = TemplateCollectionAction.VIEW,
        verifiedTier = verifiedTier,
    )
    if (!access.canCaptureWithTemplate) {
        Toast.makeText(context,
            "저장 규칙이 현재 이용 한도를 초과합니다. 저장 설정을 확인해 주세요.",
            Toast.LENGTH_LONG).show()
        return@trigger
    }
    // counter 미동기화(null) 상태에서는 최종 preview가 없으므로 캡처를 시작하지 않는다.
    val capturePreview = finalCapturePreview ?: return@trigger
    // 촬영 직전 한 번 더 반영해 capture 시점 flash mode 불일치를 방지한다. (TORCH 상시점등 사용 금지)
    val selectedFlash = ui.prefs.flashMode.toImageCaptureFlashMode()
    if (boundImageCapture.flashMode != selectedFlash) boundImageCapture.flashMode = selectedFlash


    // 구조 정리: capture 후처리 콜백을 하나의 묶음으로 전달해 호출부 가독성을 유지한다.
    val callbacks = CaptureClickCallbacks(
        // 정책 유지: 저장 성공 직후 프리뷰 숫자를 즉시 다음 값으로 반영한다.
        onAdvancePreviewCounter = { nextCounter ->
            val resolved = nextCounter.coerceAtLeast(1)
            ui.counter.scopeNextCounter = resolved
        },
        onAddToSessionStack = { uris ->
            UndoCapturePolicy.pushCapture(sessionCaptureStack, uris)
            // 실제 촬영 저장 완료(세션 stack 반영 완료) 시점 이벤트다.
            // 버튼 클릭 시점이 아니라 완료 시점에만 발행해 본체 카운터 동기화가 즉시 반영되게 한다.
            onCaptureCommitted()
            cameraViewModel.onCaptureCommitted()
            latestImageController.reload()
        },
        onSetCapturedUri = { capturedUri -> ui.capture.capturedUri = capturedUri },
        onSetCapturing = { ui.capture.isCapturing = it },
        onProgressPersistenceFailed = {
            ui.counter.scopeNextCounter = null
            cameraViewModel.bumpResumeResyncTick()
        },
        // CameraX signals the real capture start. Keep sound and haptic on
        // the SAME callback; JPEG completion is not the exposure moment.
        onCaptureStarted = {
            captureFeedback.play(
                successVibrationEnabled = appSettings.hapticEnabled && appSettings.captureHapticEnabled,
                soundEnabled = appSettings.captureSoundEnabled,
                soundChoice = appSettings.captureSoundChoice,
                soundVolume = appSettings.captureSoundVolume,
                vibrationStrength = appSettings.captureVibrationStrength,
            )
        },
        onImageCaptured = { },
        onAsyncReservationCreated = { id, mode ->
            // The snapshot has already captured the manual count position.
            // Clear only the temporary overlay; pending projection owns the
            // actual next-frame phrase progress until persistence completes.
            onCaptureReserved()
            if (CaptureReviewPolicy.expectsSavedPreview(mode)) {
                ui.capture.pendingPreviewCaptureId = id
            }
        },
        onPendingStateChange = { count, nextCounter ->
            ui.capture.pendingSaveCount = count
            ui.capture.pendingProjectionVersion++
            ui.counter.scopeNextCounter = nextCounter
        },
        onAsyncFailure = { message ->
            ui.capture.pendingSaveError = true
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        },
    )

    handleCaptureClick(
        requestedAt = requestedAt,
        context = context,
        gate = ui.capture.captureGate,
        imageCapture = boundImageCapture,
        capturedUriPresent = (ui.capture.capturedUri != null),
        continuousPreviewMode = ui.prefs.continuousPreviewMode,
        finalCapturePreview = capturePreview,
        scopedCounterStream = scopedCounterStream,
        tableTemplateState = tableTemplateState,
        templateId = templateId,
        projectId = projectId,
        counterDigits = ui.prefs.counterDigits,
        fnDelim = fnDelim,
        captureAspect = ui.prefs.captureAspect,
        saveMode = appSettings.saveMode,
        photoQualityMode = appSettings.photoQualityMode,
        wmTableAnchor = ui.prefs.wmTableAnchor,
        wmOffsetXRatio = ui.prefs.wmOffsetXRatio,
        wmOffsetYRatio = ui.prefs.wmOffsetYRatio,
        wmBoundsOffsetX10000 = ui.prefs.wmBoundsOffsetX10000,
        wmBoundsOffsetY10000 = ui.prefs.wmBoundsOffsetY10000,
        wmTableWidthRatio = ui.prefs.wmTableWidthRatio,
        wmTableHeightRatio = ui.prefs.wmTableHeightRatio,
        wmBgAlpha = ui.prefs.wmBgAlpha,
        wmBgStyle = ui.prefs.wmBgStyle,
        wmValueScale = ui.prefs.wmValueScale,
        wmTextColorMode = ui.prefs.wmTextColorMode,
        wmManualTextColor = ui.prefs.wmManualTextColor,
        wmTextAlign = ui.prefs.wmTextAlign,
        wmGridEnabled = ui.prefs.wmGridEnabled,
        wmRotationCwDeg = ui.prefs.wmRotationCwDeg,
        usableTopRatio = ui.capture.usableTopRatio,
        usableBottomRatio = ui.capture.usableBottomRatio,
        repository = repository,
        asyncService = asyncService,
        pendingProjection = pendingProjection,
        followPhraseAfterCapture = followPhraseAfterCapture,
        buildWatermarkConfig = buildWatermarkConfig,
        onApplyTemplatePatch = { onTemplateChange(it) },
        // 정책 변경: 촬영 성공 직후에는 optimistic UI를 우선하고 즉시 강한 readback resync는 생략한다.
        // 최종 정합성 보정은 resume/undo/saveMode 변경 경로의 CameraCounterSyncEffect가 담당한다.
        onRequestCounterResync = { },
        callbacks = callbacks
    )
}

private fun com.dudoziworkshop.dzlog.ui.camera.state.CameraFlashMode.toImageCaptureFlashMode(): Int = when (this) {
    com.dudoziworkshop.dzlog.ui.camera.state.CameraFlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
    com.dudoziworkshop.dzlog.ui.camera.state.CameraFlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
    com.dudoziworkshop.dzlog.ui.camera.state.CameraFlashMode.ON -> ImageCapture.FLASH_MODE_ON
}

