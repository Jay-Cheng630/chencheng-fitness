param(
    [Parameter(Position = 0)][string]$Arg1 = "",
    [Parameter(Position = 1)][string]$Arg2 = ""
)

$ErrorActionPreference = "Stop"

try {
    [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
    $OutputEncoding = [System.Text.Encoding]::UTF8
} catch {
}

Set-Location -LiteralPath $PSScriptRoot
try { $Host.UI.RawUI.WindowTitle = "陈程健身" } catch { }

$jarName = "chencheng-fitness-0.1.0.jar"
$portText = "8080"
$isDemo = $false

if ($Arg1 -ieq "demo") {
    $isDemo = $true
    if ($Arg2 -ne "") {
        $portText = $Arg2
    }
} elseif ($Arg1 -ne "") {
    $portText = $Arg1
}

$port = 0
if (-not [int]::TryParse($portText, [ref]$port) -or $port -lt 1 -or $port -gt 65535) {
    Write-Host "端口号不正确，请输入 1 到 65535 之间的数字。"
    Write-Host "用法：start.bat            （默认正式模式，端口 8080）"
    Write-Host "      start.bat 8081       （正式模式，指定端口）"
    Write-Host "      start.bat demo       （演示模式，默认端口 8080）"
    Write-Host "      start.bat demo 8081  （演示模式，指定端口）"
    Read-Host "按回车键退出" | Out-Null
    exit 1
}

$javaExe = $null
$javaCommand = Get-Command "java" -ErrorAction SilentlyContinue
if ($javaCommand -ne $null) {
    $javaExe = $javaCommand.Source
} elseif ($env:JAVA_HOME -ne $null -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME "bin\java.exe"))) {
    $javaExe = Join-Path $env:JAVA_HOME "bin\java.exe"
}
if ($javaExe -eq $null) {
    Write-Host "没有找到 Java 运行环境。"
    Write-Host "请先安装 Java 17 或更高版本，并重新打开这个窗口后再试。"
    Read-Host "按回车键退出" | Out-Null
    exit 1
}

$jarPath = $null
$jarInFolder = Join-Path $PSScriptRoot $jarName
$jarInTarget = Join-Path $PSScriptRoot ("target\" + $jarName)
if (Test-Path -LiteralPath $jarInFolder) {
    $jarPath = $jarInFolder
} elseif (Test-Path -LiteralPath $jarInTarget) {
    $jarPath = $jarInTarget
}
if ($jarPath -eq $null) {
    Write-Host "没有找到程序文件 $jarName。"
    Write-Host "如果当前是源代码目录，请先运行：mvnw.cmd -B package"
    Write-Host "或者直接打开已经打包好的交付目录运行 start.bat。"
    Read-Host "按回车键退出" | Out-Null
    exit 1
}

function Test-PortBusy([int]$checkPort) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $async = $client.BeginConnect("127.0.0.1", $checkPort, $null, $null)
        if (-not $async.AsyncWaitHandle.WaitOne(500)) {
            return $false
        }
        $client.EndConnect($async)
        return $true
    } catch {
        return $false
    } finally {
        $client.Close()
    }
}

if (Test-PortBusy $port) {
    Write-Host "端口 $port 已被占用，程序无法启动。"
    Write-Host "解决办法："
    Write-Host "1. 关闭占用该端口的程序，或者关闭之前打开的陈程健身窗口；"
    Write-Host "2. 换一个端口启动，例如：start.bat 8081"
    Write-Host "   演示模式换端口：start.bat demo 8081"
    Read-Host "按回车键退出" | Out-Null
    exit 1
}

if ($isDemo) {
    Write-Host "当前为演示模式：使用独立演示库 data-demo，不会修改正式库 data。"
    Write-Host "首次启动会自动准备 12 名虚构演示会员；已有演示数据时不会重复插入。"
} else {
    Write-Host "当前为正式模式：使用数据库 data。"
}

Write-Host "正在启动陈程健身，请稍候..."
Write-Host "浏览器访问地址：http://127.0.0.1:$port/"
Write-Host "需要停止程序时，在这个窗口按 Ctrl+C。"
Write-Host ""

$javaArgs = @("-jar", $jarPath, "--server.port=$port")
if ($isDemo) {
    $javaArgs += "--spring.profiles.active=demo"
}
& $javaExe @javaArgs
$exitCode = $LASTEXITCODE

if ($exitCode -ne 0) {
    Write-Host ""
    Write-Host "程序未能正常启动（退出码 $exitCode）。"
    Write-Host "常见原因及解决办法："
    Write-Host "1. 端口被占用：关闭占用 $port 端口的程序，或换端口启动，例如 start.bat 8081。"
    Write-Host "2. 数据库正在使用：先关闭另一个正在运行的陈程健身窗口，再重新启动。"
    Write-Host "3. Java 版本过低：请安装 Java 17 或更高版本后重试。"
    Write-Host ""
    Read-Host "按回车键退出" | Out-Null
}
exit $exitCode