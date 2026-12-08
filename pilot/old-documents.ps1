# J7 (docs/j7/report.md, pilot/README.md): writes pilot\golden\old\*.json, the documents json-mapper 1.2.0 gives for the
# application's feature "requests", on the application's own classes, rules and entity graph.
#
# The application is cloned into pilot\anjunar-stack (git-ignored), J7OldDocuments.scala is copied into the clone's
# test sources of features/inquiry/domain and run there with the application's own build. The application's repository
# is only read: nothing is written to it, its branches or its target directories.
#
#   pwsh -File pilot/old-documents.ps1
#   pwsh -File pilot/old-documents.ps1 -Commit <another commit of the application>
param(
    [string]$Application = "",
    [string]$Commit = "52314401"
)

$ErrorActionPreference = "Stop"

$pilot = $PSScriptRoot
if (-not $Application) {
    $Application = [IO.Path]::GetFullPath((Join-Path $pilot "..\..\anjunar\anjunar-stack"))
}
$clone = Join-Path $pilot "anjunar-stack"

if (-not (Test-Path $clone)) {
    # --no-hardlinks: the clone shares no object files with the application's repository.
    & git clone --no-hardlinks $Application $clone
    if ($LASTEXITCODE -ne 0) { throw "git clone of $Application failed." }
}
& git -C $clone checkout --quiet --detach $Commit
if ($LASTEXITCODE -ne 0) { throw "The clone has no commit $Commit; fetch it in $clone first." }

$tests = Join-Path $clone "features\inquiry\domain\src\test\scala\com\anjunar\stack\inquiry"
Copy-Item -LiteralPath (Join-Path $pilot "old\J7OldDocuments.scala") -Destination $tests -Force

$golden = Join-Path $pilot "golden\old"
Push-Location $clone
try {
    & sbt -batch "inquiry-domain/Test/runMain com.anjunar.stack.inquiry.J7OldDocuments $golden"
    if ($LASTEXITCODE -ne 0) { throw "J7OldDocuments failed." }
}
finally {
    Pop-Location
}
Write-Host "Written: $golden. The pilot compiles them in (build.sbt, migrationPilot); run sbt pilotCheck."
