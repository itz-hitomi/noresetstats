param(
    [string]$SavesDir = 'D:\mmc-develop-win32\MultiMC\instances\nore\.minecraft\saves',
    [string]$JdkHome = ''
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path

if ($JdkHome -eq '') {
    foreach ($candidate in @($env:JAVA_HOME, 'C:\Program Files\Java\jdk-21', 'C:\Program Files\Java\jdk-17',
            'C:\Program Files\Java\jdk-25')) {
        if ($candidate -and (Test-Path -LiteralPath (Join-Path $candidate 'bin\javac.exe'))) {
            $JdkHome = $candidate
            break
        }
    }
}
if ($JdkHome -eq '') {
    throw 'No JDK found. Pass -JdkHome C:\path\to\jdk.'
}

$javac = Join-Path $JdkHome 'bin\javac.exe'
$java = Join-Path $JdkHome 'bin\java.exe'
$testClasses = Join-Path $projectRoot 'build\test-classes'
if (Test-Path -LiteralPath $testClasses) {
    Remove-Item -LiteralPath $testClasses -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $testClasses | Out-Null

$sources = @()
$sources += Get-ChildItem -Path (Join-Path $projectRoot 'src\main\java\com\speedrunstats\core') -Filter '*.java' |
    ForEach-Object { $_.FullName }
$sources += Get-ChildItem -Path (Join-Path $projectRoot 'src\test\java') -Recurse -Filter '*.java' |
    ForEach-Object { $_.FullName }

& $javac -encoding UTF-8 -d $testClasses $sources
if ($LASTEXITCODE -ne 0) {
    throw "javac failed with exit code $LASTEXITCODE"
}
& $java "-Dfile.encoding=UTF-8" -cp $testClasses com.speedrunstats.core.StatsSelfTest $SavesDir
if ($LASTEXITCODE -ne 0) {
    throw "Self test failed with exit code $LASTEXITCODE"
}
