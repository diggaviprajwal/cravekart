# Builds FoodDeliveryApp.war cleanly AND keeps build\classes synced for Eclipse IDE
$ErrorActionPreference = "Stop"

$ProjectRoot = $PSScriptRoot
$TomcatLib = "C:\Program Files\Apache Software Foundation\Tomcat 10.1\lib"
$StagingDir = Join-Path $ProjectRoot "dist\FoodDeliveryApp"
$ClassesDir = Join-Path $StagingDir "WEB-INF\classes"
$EclipseClassesDir = Join-Path $ProjectRoot "build\classes"
$WarPath = Join-Path $ProjectRoot "dist\FoodDeliveryApp.war"

if (Test-Path $StagingDir) { Remove-Item -Recurse -Force $StagingDir }
New-Item -ItemType Directory -Force -Path $ClassesDir | Out-Null
New-Item -ItemType Directory -Force -Path $EclipseClassesDir | Out-Null

# Copy webapp assets, JSPs, web.xml, and WEB-INF/lib/*.jar
Copy-Item -Recurse -Force (Join-Path $ProjectRoot "src\main\webapp\*") $StagingDir
$ResDir = Join-Path $ProjectRoot "src\main\resources"
if (Test-Path $ResDir) {
    Copy-Item -Recurse -Force (Join-Path $ResDir "*") $ClassesDir
    Copy-Item -Recurse -Force (Join-Path $ResDir "*") $EclipseClassesDir
}

$Classpath = "$TomcatLib\*;$StagingDir\WEB-INF\lib\*"
$JavaFiles = Get-ChildItem -Path (Join-Path $ProjectRoot "src\main\java") -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }

Write-Host "Compiling $($JavaFiles.Count) Java classes for Jakarta EE 10 (Tomcat 10.1)..."
javac -encoding UTF-8 -cp $Classpath -d $ClassesDir $JavaFiles
if ($LASTEXITCODE -ne 0) { throw "Java compilation failed!" }
Copy-Item -Recurse -Force (Join-Path $ClassesDir "*") $EclipseClassesDir

if (Test-Path $WarPath) { Remove-Item -Force $WarPath }
Push-Location $StagingDir
jar -cvf $WarPath . | Out-Null
Pop-Location

Write-Host "SUCCESS: Built $WarPath and updated build\classes"
Write-Host "Run .\run-server.ps1 to start CraveKart directly on http://localhost:8090/FoodDeliveryApp/restaurants"
