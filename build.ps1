param(
    [string]$InstanceDir = '',
    [string]$MultiMcDir = '',
    [string]$JdkHome = '',
    [string]$SpeedRunApiJar = ''
)

$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrWhiteSpace($InstanceDir) -or [string]::IsNullOrWhiteSpace($MultiMcDir)) {
    throw 'Please pass -InstanceDir "C:\path\to\MultiMC\instances\YOUR_INSTANCE" and -MultiMcDir "C:\path\to\MultiMC".'
}
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$minecraftDir = Join-Path $InstanceDir '.minecraft'
$librariesDir = Join-Path $MultiMcDir 'libraries'

$mcJar = Join-Path $minecraftDir '.fabric\remappedJars\minecraft-1.16.1-0.18.1\client-intermediary.jar'
$loaderJar = Join-Path $librariesDir 'net\fabricmc\fabric-loader\0.18.1\fabric-loader-0.18.1.jar'
$mixinJar = Join-Path $librariesDir 'net\fabricmc\sponge-mixin\0.16.5+mixin.0.8.7\sponge-mixin-0.16.5+mixin.0.8.7.jar'
$lwjglJar = Join-Path $librariesDir 'org\lwjgl\lwjgl\3.2.2\lwjgl-3.2.2.jar'
$glfwJar = Join-Path $librariesDir 'org\lwjgl\lwjgl-glfw\3.2.2\lwjgl-glfw-3.2.2.jar'
$log4jJar = Join-Path $librariesDir 'org\apache\logging\log4j\log4j-api\2.16.0\log4j-api-2.16.0.jar'
$gsonJar = Join-Path $librariesDir 'com\google\code\gson\gson\2.8.0\gson-2.8.0.jar'
$guavaJar = Join-Path $librariesDir 'com\google\guava\guava\21.0\guava-21.0.jar'
$brigadierJar = Join-Path $librariesDir 'com\mojang\brigadier\1.0.17\brigadier-1.0.17.jar'

if ([string]::IsNullOrWhiteSpace($SpeedRunApiJar)) {
    $speedRunApiFile = Get-ChildItem -Path (Join-Path $minecraftDir 'mods') -Filter 'speedrunapi-*.jar' -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending | Select-Object -First 1
    if ($speedRunApiFile) {
        $SpeedRunApiJar = $speedRunApiFile.FullName
    }
}
if ([string]::IsNullOrWhiteSpace($SpeedRunApiJar)) {
    throw 'SpeedRunAPI is required for the optional config screen. Install speedrunapi-*.jar in the instance mods folder or pass -SpeedRunApiJar.'
}

$dependencies = @($mcJar, $loaderJar, $mixinJar, $lwjglJar, $glfwJar, $log4jJar, $gsonJar, $guavaJar, $brigadierJar, $SpeedRunApiJar)
foreach ($dependency in $dependencies) {
    if (-not (Test-Path -LiteralPath $dependency)) {
        throw "Required dependency was not found: $dependency"
    }
}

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
$jar = Join-Path $JdkHome 'bin\jar.exe'
$classesDir = Join-Path $projectRoot 'build\classes'
$distDir = Join-Path $projectRoot 'dist'
$outputJar = Join-Path $distDir 'NoResetStats-1.0.3+1.16.1.jar'

if (Test-Path -LiteralPath $classesDir) {
    Remove-Item -LiteralPath $classesDir -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $classesDir | Out-Null
New-Item -ItemType Directory -Force -Path $distDir | Out-Null

$classpath = $dependencies -join ';'
$sources = Get-ChildItem -Path (Join-Path $projectRoot 'src\main\java') -Recurse -Filter '*.java' |
    ForEach-Object { $_.FullName }

& $javac --release 8 -encoding UTF-8 -proc:none -Xlint:-options -cp $classpath -d $classesDir $sources
if ($LASTEXITCODE -ne 0) {
    throw "javac failed with exit code $LASTEXITCODE"
}

Copy-Item -Path (Join-Path $projectRoot 'src\main\resources\*') -Destination $classesDir -Recurse -Force
& $jar cf $outputJar -C $classesDir .
if ($LASTEXITCODE -ne 0) {
    throw "jar failed with exit code $LASTEXITCODE"
}

Write-Output "Built $outputJar"
