@echo off
setlocal
REM Создаёт новый пустой плагин из шаблона ExampleBasic.
REM Использование: scripts\new-plugin.bat MyPlugin
cd /d "%~dp0.."

set NAME=%1
if "%NAME%"=="" (
  echo Использование: scripts\new-plugin.bat ИмяПлагина
  echo Пример:        scripts\new-plugin.bat MyFirstPlugin
  exit /b 1
)

set SRC=plugins\ExampleBasic
set DST=plugins\%NAME%

if exist "%DST%" (
  echo Папка %DST% уже существует.
  exit /b 1
)

echo Копирую шаблон...
xcopy /E /I /Q "%SRC%" "%DST%" >nul
if errorlevel 1 goto :error

echo Переименовываю класс и пакет...
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$name = '%NAME%';" ^
  "$pkg = $name.ToLowerInvariant();" ^
  "$class = if ($name.EndsWith('Plugin')) { $name } else { $name + 'Plugin' };" ^
  "$dst = 'plugins\%NAME%';" ^
  "$utf8 = New-Object System.Text.UTF8Encoding($false);" ^
  "Get-ChildItem -LiteralPath $dst -Recurse -File | ForEach-Object {" ^
  "  $c = [IO.File]::ReadAllText($_.FullName);" ^
  "  $c = $c.Replace('ExampleBasicPlugin', $class).Replace('ExampleBasic', $name).Replace('minefast.example.basic', 'minefast.example.' + $pkg);" ^
  "  [IO.File]::WriteAllText($_.FullName, $c, $utf8) };", "$oldDir = Join-Path $dst 'src\main\java\minefast\example\basic';" ^
  "$newDir = Join-Path $dst ('src\main\java\minefast\example\' + $pkg);" ^
  "if (Test-Path $oldDir) {" ^
  "  New-Item -ItemType Directory -Force -Path $newDir | Out-Null;" ^
  "  Move-Item -Force (Join-Path $oldDir 'ExampleBasicPlugin.java') (Join-Path $newDir ($class + '.java'));" ^
  "  Remove-Item -Recurse -Force $oldDir }"
if errorlevel 1 goto :error

echo Готово! Новый плагин: %DST%
echo Gradle и тестовый сервер найдут его сами — регистрировать нигде не нужно.
goto :eof

:error
echo.
echo Не удалось создать плагин. Удали папку %DST% и попробуй снова.
exit /b 1
