#!/usr/bin/env bash
set -euo pipefail
repo_root="$(cd "$(dirname "$0")/../.." && pwd)"
test_scope="${DZLOG_UI_TEST_SCOPE:-full}"
case "$test_scope" in
  project-relaunch) selection=(-only-testing:DZlogUiPocUITests/PreviewInteractionTests/testProductionProjectCreateSelectAndRelaunch) ;;
  settings) selection=(-only-testing:DZlogUiPocUITests/PreviewInteractionTests/testSettingsQualityAccessibilityAndPersistence) ;;
  quick-values) selection=(
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickTextFavoriteSurvivesCancellationAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickInputKeepsKeyboardAcrossManualCellsAndCancelsPhraseSelection
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testPhraseCsvFilesPickersCanCancelWithoutReplacingTheSet
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickGridWrapAndDraftAcrossCells
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickAutomaticDraftWrapCancelAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickValuesCancelApplySaveAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickValuesEligibilityNumbersAndStaleWorkspace
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickValueTemplateSwitchPersistsDraftAndSelection
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testCameraSettingsPersistThroughNativeModalReturn
  ) ;;
  media) selection=(
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testPhotoPermissionDeniedThenGrantedInSettingsRestoresGallery
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testPermissionsSettingsExposeCurrentStateAndSystemSettingsRoute
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testCaptureHapticSettingPersistsFromGlobalSettings
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickTextFavoriteSurvivesCancellationAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickInputKeepsKeyboardAcrossManualCellsAndCancelsPhraseSelection
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testPhraseCsvFilesPickersCanCancelWithoutReplacingTheSet
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickGridWrapAndDraftAcrossCells
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickAutomaticDraftWrapCancelAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickValuesCancelApplySaveAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickValuesEligibilityNumbersAndStaleWorkspace
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickValueTemplateSwitchPersistsDraftAndSelection
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testNativeLiveTableMoveResizePersistsAndSaves
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testNativeLiveTableRotationLockAndGeometryBounds
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testNativeFocusFeedbackFailureTimeoutAndRecovery
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testNativeFocusControlsAtPreviewEdges
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testNativeFocusControlsCollapseAfterInteraction
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testNativeFocusExposureLockRefocusesOnOneTapAndRetainsBias
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testNativePreviewPinchZoomCommitsCompactScale
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testExifRasterIsUprightAndOriginalRemainsUnchanged
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testCameraControlsStayDisabledWithoutCameraPermission
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testCameraSettingsPersistThroughNativeModalReturn
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testGalleryFolderGridViewerAndOriginalResultSwitch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testFolderRenamePreviewsPathRejectsCollisionAndPreservesCancellation
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testFolderRowMenuKeepsParentForRenameMoveAndDelete
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testFolderMoveChoosesDestinationBeforeCommittingSubtree
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testGalleryMoveKeepsViewerOrderUntilReopened
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testGalleryFavoriteAndEmptyFolderManagementPersist
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testMergedConfiguredSaveModesAndGalleryAfterRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testMergedConfiguredRecoveryAfterWorkspaceFailure
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testMergedRasterPixelsAndMalformedSpans
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testConfiguredSaveModesAndGalleryAfterRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testConfiguredPhotoKitSaveRecoversAfterWorkspaceWriteFailure
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testMediaFixturePhotoKitSaveAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testQuickResultsViewerOriginalLockAndReturnTargets
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testCameraPermissionDeniedBlocksCapture
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testHomeCameraPermissionDeniedEntryAndReturn
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testProductionProjectCreateSelectAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testCaptureWorkspaceCommitAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testBothModeCompositedJpegPhotoKitSaveAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testBothModeMissingRenderedJpegIsRejected
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testCaptureRasterCompositorProducesJpegAndRejectsMismatchedOverlay
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testCaptureResolvedTableOverlayProducesJpeg
  ) ;;
  editor) selection=(-only-testing:DZlogUiPocUITests/PreviewInteractionTests/testEditorContentStructureStyleSaveAndRelaunch) ;;
  navigation) selection=(
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testEditorContentStructureStyleSaveAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testHomeCatalogSettingsAndRelaunch
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testProductionOnboardingSelectsStarterAndPersistsWorkspace
    -only-testing:DZlogUiPocUITests/PreviewInteractionTests/testProductionProjectCreateSelectAndRelaunch
  ) ;;
  full) selection=() ;;
  *) echo "Unsupported UI scope: $test_scope" >&2; exit 2 ;;
esac
evidence_dir="$repo_root/build/ios-poc/evidence"
mkdir -p "$evidence_dir"
printf '%s\n' "$test_scope" > "$evidence_dir/test-scope.txt"
device_id="$(xcrun simctl list devices available -j | python3 -c 'import json,sys; d=json.load(sys.stdin); print(next(x["udid"] for xs in d["devices"].values() for x in xs if x.get("isAvailable") and x["name"].startswith("iPhone")))')"
trap 'xcrun simctl shutdown "$device_id" || true' EXIT
xcrun simctl boot "$device_id" || true
xcrun simctl bootstatus "$device_id" -b
xcrun simctl status_bar "$device_id" override --time '9:41' --batteryState charged --batteryLevel 100
xcode_args=(
  -project "$repo_root/iosApp/DZlogUiPoc.xcodeproj" -scheme DZlogUiPoc
  -destination "platform=iOS Simulator,id=$device_id"
  -derivedDataPath "$repo_root/build/ios-poc/DerivedData"
  -parallel-testing-enabled NO CODE_SIGNING_ALLOWED=NO
)
# Build once, then verify the platform bundle before launching the UI tests.
xcodebuild build-for-testing "${xcode_args[@]}" | tee "$evidence_dir/host-build.log"
bundled_png="$repo_root/build/ios-poc/DerivedData/Build/Products/Debug-iphonesimulator/DZlogUiPoc.app/home_leaf_shadow_c.png"
cmp "$repo_root/iosApp/PoCApp/home_leaf_shadow_c.png" "$bundled_png"
shasum -a 256 "$bundled_png" | tee "$evidence_dir/home-leaf-bundle-sha256.txt"
# Bound native XCTest execution and preserve a partial transcript on simulator stalls.
case "$test_scope" in
  project-relaunch) limit_seconds=600 ;;
  settings) limit_seconds=480 ;;
  quick-values) limit_seconds=600 ;;
  # The 38-case media run includes the quick-results PhotoKit navigation regression.
  # Allow a finite five-minute margin for native sheets and Photos permission.
  media) limit_seconds=2100 ;;
  editor) limit_seconds=720 ;;
  navigation) limit_seconds=900 ;;
  # The 55-case suite includes the quick-results PhotoKit navigation regression.
  # Leave enough time for slower simulator runs without reducing test coverage.
  full) limit_seconds=5700 ;;
esac
python3 "$repo_root/scripts/ios/run-capped-command.py" "$limit_seconds" \
  "$evidence_dir/interaction-build.log" \
  xcodebuild test-without-building "${xcode_args[@]}" ${selection[@]+"${selection[@]}"} \
    -resultBundlePath "$evidence_dir/interaction.xcresult"

