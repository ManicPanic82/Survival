$ErrorActionPreference = "Stop"

$GradleVersion = "8.13"
$InstallRoot = Join-Path $env:LOCALAPPDATA "SurvivalAI"
$DistributionName = "gradle-$GradleVersion"
$DistributionZip = Join-Path $env:TEMP "$DistributionName-bin.zip"
$DistributionUrl = "https://services.gradle.org/distributions/$DistributionName-bin.zip"
$ChecksumUrl = "$DistributionUrl.sha256"
$InstallDirectory = Join-Path $InstallRoot $DistributionName
$GradleExecutable = Join-Path $InstallDirectory "bin\gradle.bat"

if (-not (Test-Path $GradleExecutable)) {
    New-Item -ItemType Directory -Path $InstallRoot -Force | Out-Null

    Write-Host "Downloading Gradle $GradleVersion..."
    Invoke-WebRequest -Uri $DistributionUrl -OutFile $DistributionZip

    Write-Host "Retrieving the official Gradle SHA-256 checksum..."
    $checksumFile = "$DistributionZip.sha256"
    Invoke-WebRequest -Uri $ChecksumUrl -OutFile $checksumFile
    $expectedHash = (Get-Content -Path $checksumFile -Raw).Trim().Split(' ')[0].ToUpperInvariant()
    $actualHash = (Get-FileHash -Path $DistributionZip -Algorithm SHA256).Hash

    if ($actualHash -ne $expectedHash) {
        throw "Gradle archive checksum mismatch. The archive will not be extracted."
    }

    Expand-Archive -Path $DistributionZip -DestinationPath $InstallRoot -Force
}

Push-Location $PSScriptRoot\..
try {
    Write-Host "Generating the Gradle wrapper in $((Get-Location).Path)..."
    & $GradleExecutable wrapper --gradle-version $GradleVersion --distribution-type bin
    if ($LASTEXITCODE -ne 0) {
        throw "Gradle wrapper generation failed with exit code $LASTEXITCODE."
    }

    Write-Host "Checking the generated wrapper..."
    & .\gradlew.bat --version
    if ($LASTEXITCODE -ne 0) {
        throw "The generated Gradle wrapper did not run successfully."
    }
}
finally {
    Pop-Location
}
