# Compiles the mod into jars/FleetReputation.jar and runs the tests. Needs a JDK, version 17 or newer.
param([string]$Game = "$env:USERPROFILE\Desktop\Fractal Softworks\Starsector985rc9", [string]$LunaLib = "$Game\mods\LunaLib")
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$core = Join-Path $Game 'starsector-core'
$cp = (Get-ChildItem $core -Filter *.jar | ForEach-Object FullName) -join ';'
$luna = Join-Path $LunaLib 'jars\LunaLib.jar'
if (-not (Test-Path $luna)) { throw "LunaLib not found at $LunaLib. Pass its folder with -LunaLib." }
$cp += ";$luna"
$out = Join-Path $PSScriptRoot 'build'
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
New-Item -ItemType Directory "$out\main", "$out\test" | Out-Null

javac --release 17 -encoding UTF-8 -cp $cp -d "$out\main" (Get-ChildItem src -Recurse -Filter *.java | ForEach-Object FullName)
if ($LASTEXITCODE) { throw 'Compiling the mod failed.' }
javac --release 17 -encoding UTF-8 -cp "$out\main;$cp" -d "$out\test" (Get-ChildItem test -Recurse -Filter *.java | ForEach-Object FullName)
if ($LASTEXITCODE) { throw 'Compiling the tests failed.' }
java -cp "$out\test;$out\main;$cp" mllhild.fleetreputation.ReputationTest
if ($LASTEXITCODE) { throw 'Tests failed.' }

# The JDK's jar tool is often not on PATH, so find it through java itself.
$javaHome = (cmd /c 'java -XshowSettings:properties -version 2>&1' | Select-String 'java.home = (.+)').Matches[0].Groups[1].Value.Trim()
New-Item -ItemType Directory jars -Force | Out-Null
& "$javaHome\bin\jar.exe" --create --file jars\FleetReputation.jar -C "$out\main" .
if ($LASTEXITCODE) { throw 'Creating the jar failed.' }
'Built jars\FleetReputation.jar'
