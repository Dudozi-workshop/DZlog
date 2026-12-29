# Local Android QA. Run on Windows from the repository root or by absolute path.
[CmdletBinding()]
param(
    [ValidateSet('Core', 'Camera', 'All')]
    [string]$Suite = 'Core',
    [switch]$Rerun
)

$ErrorActionPreference = 'Stop'
$core = @(
    'com.dudoziworkshop.dzlog.domain.capturepolicy.CaptureNamingPolicyFilenameScopePrefixTest'
    'com.dudoziworkshop.dzlog.feature.capture.policy.CameraSelectionChangePolicyTest'
    'com.dudoziworkshop.dzlog.feature.capture.policy.CapturePhraseUndoHistoryTest'
    'com.dudoziworkshop.dzlog.feature.capture.policy.CaptureUndoPathWarningPolicyTest'
    'com.dudoziworkshop.dzlog.feature.table.policy.QuickCellTypeTest'
)
$integration = @(
    'com.dudoziworkshop.dzlog.data.repository.CaptureQueueCoordinatorTest'
    'com.dudoziworkshop.dzlog.feature.capture.policy.UndoCapturePolicyTest'
    'com.dudoziworkshop.dzlog.feature.help.ui.TutorialQuickWindowTest'
    'com.dudoziworkshop.dzlog.ui.camera.controls.FloatingAssistShutterTest'
    'com.dudoziworkshop.dzlog.ui.camera.effects.CameraVolumeKeyEffectTest'
)
$selected = @()
if ($Suite -ne 'All') { $selected += $core }
if ($Suite -eq 'Camera') { $selected += $integration }

$gradleArgs = @(':app:testDebugUnitTest')
if ($Rerun) { $gradleArgs += '--rerun' }
foreach ($className in $selected) {
    $gradleArgs += @('--tests', $className)
}
$gradleArgs += @('-PdzlogStandaloneQa=true', '-PdzlogQaInstanceTag=guard29', '--console=plain')

Push-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
try {
    $timer = [System.Diagnostics.Stopwatch]::StartNew()
    & .\gradlew.bat @gradleArgs
    $result = $LASTEXITCODE
    $timer.Stop()
    Write-Host ("DZlog {0} | Gradle exit {1} | {2:N1}s" -f $Suite, $result, $timer.Elapsed.TotalSeconds)
    if ($result -ne 0) { throw "Gradle failed (exit $result)." }
} finally {
    Pop-Location
}
