# PowerShell script to copy CUDA 13 DLLs and provide CUDA 12 aliases
# ------------------------------------------------------------
# 1. Determine CUDA installation path
#    • Use the CUDA_PATH environment variable if set
#    • Otherwise fall back to the default location under "Program Files\NVIDIA GPU Computing Toolkit\CUDA"
# ------------------------------------------------------------
$cudaPath = $env:CUDA_PATH
if ([string]::IsNullOrWhiteSpace($cudaPath)) {
    $defaultRoot = "C:\Program Files\NVIDIA GPU Computing Toolkit\CUDA"
    if (Test-Path $defaultRoot) {
        # Find the highest-version sub‑folder (e.g., v13.0, v13.1, etc.)
        $versions = Get-ChildItem -Path $defaultRoot -Directory | Where-Object { $_.Name -match '^v\d+' } | Sort-Object Name -Descending
        if ($versions.Count -gt 0) {
            $cudaPath = $versions[0].FullName
        } else {
            Write-Error "No CUDA version folder found under $defaultRoot"
            exit 1
        }
    } else {
        Write-Error "CUDA not found. Set CUDA_PATH environment variable or install CUDA Toolkit."
        exit 1
    }
}

# ------------------------------------------------------------
# 2. Define source and target DLL names
# ------------------------------------------------------------
$binDir = Join-Path $cudaPath "bin"
$sourceDlls = @(
    @{ src = "cublas64_13.dll"; alias = "cublas64_12.dll" },
    @{ src = "cublasLt64_13.dll"; alias = "cublasLt64_12.dll" }
)

foreach ($entry in $sourceDlls) {
    $srcPath = Join-Path $binDir $entry.src
    $dstPath = Join-Path $binDir $entry.alias
    if (Test-Path $srcPath) {
        # Copy only if the alias does not already exist or is older
        $copyNeeded = $true
        if (Test-Path $dstPath) {
            $srcTime = (Get-Item $srcPath).LastWriteTimeUtc
            $dstTime = (Get-Item $dstPath).LastWriteTimeUtc
            if ($dstTime -ge $srcTime) {
                Write-Host "Alias $($entry.alias) already up‑to‑date. Skipping copy."
                $copyNeeded = $false
            }
        }
        if ($copyNeeded) {
            Write-Host "Copying $($entry.src) → $($entry.alias)"
            Copy-Item -Path $srcPath -Destination $dstPath -Force
        }
    } else {
        Write-Warning "Source DLL $($entry.src) not found in $binDir. Please verify CUDA version."
    }
}

Write-Host "Done. Ensure the CUDA "bin" directory is on your PATH (it usually is after installing the Toolkit)."
