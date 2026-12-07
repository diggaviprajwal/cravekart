# Builds and launches CraveKart in a standalone Apache Tomcat 10.1 instance on port 8090
$ErrorActionPreference = "Stop"

$ProjectRoot = $PSScriptRoot
$TomcatHome = "C:\Program Files\Apache Software Foundation\Tomcat 10.1"
$RuntimeBase = Join-Path $ProjectRoot "build\tomcat-live"

& (Join-Path $ProjectRoot "build-war.ps1")

New-Item -ItemType Directory -Force -Path "$RuntimeBase\conf","$RuntimeBase\logs","$RuntimeBase\temp","$RuntimeBase\webapps","$RuntimeBase\work" | Out-Null
if (-not (Test-Path "$RuntimeBase\conf\server.xml")) {
    Copy-Item "$TomcatHome\conf\*" "$RuntimeBase\conf\" -Recurse -Force
    $sXml = (Get-Content "$RuntimeBase\conf\server.xml" -Raw).Replace('port="8005"', 'port="8095"').Replace('port="8080"', 'port="8090"').Replace('redirectPort="8443"', 'redirectPort="8453"')
    Set-Content -Path "$RuntimeBase\conf\server.xml" -Value $sXml -Encoding UTF8
}

$WarSrc = Join-Path $ProjectRoot "dist\FoodDeliveryApp.war"
$DeployedDir = "$RuntimeBase\webapps\FoodDeliveryApp"
if (Test-Path $DeployedDir) { Remove-Item -Recurse -Force $DeployedDir -ErrorAction SilentlyContinue }
Copy-Item -Force $WarSrc "$RuntimeBase\webapps\FoodDeliveryApp.war"

Start-Process -FilePath "java.exe" -ArgumentList @(
    "`"-Dcatalina.home=$TomcatHome`"",
    "`"-Dcatalina.base=$RuntimeBase`"",
    "`"-Djava.io.tmpdir=$RuntimeBase\temp`"",
    "`"-Dfile.encoding=UTF-8`"",
    "-cp", "`"$TomcatHome\bin\bootstrap.jar;$TomcatHome\bin\tomcat-juli.jar`"",
    "org.apache.catalina.startup.Bootstrap", "start"
) -WindowStyle Normal

Write-Host "Waiting for Tomcat on http://localhost:8090/FoodDeliveryApp/restaurants ..."
for ($i = 0; $i -lt 25; $i++) {
    Start-Sleep -Seconds 1
    try {
        $r = Invoke-WebRequest "http://localhost:8090/FoodDeliveryApp/restaurants" -UseBasicParsing -TimeoutSec 2
        if ($r.StatusCode -eq 200) {
            Write-Host "CraveKart LIVE at http://localhost:8090/FoodDeliveryApp/restaurants"
            Start-Process "http://localhost:8090/FoodDeliveryApp/restaurants"
            exit 0
        }
    } catch {}
}
Write-Warning "Server is still warming up; open http://localhost:8090/FoodDeliveryApp/restaurants in a few seconds."
