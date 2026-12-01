@echo off
REM Открывает Minecraft-клиент нужной версии.
REM Путь к лаунчеру можно указать в local.properties: MINECRAFT_LAUNCHER=C:\...
REM
REM NOT AN OFFICIAL MINECRAFT PRODUCT.
REM NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
REM Учебный проект для разработки плагинов; нужна лицензионная копия Minecraft.
cd /d "%~dp0.."

set "LAUNCHER="
if exist local.properties (
  for /f "usebackq tokens=1,* delims==" %%A in ("local.properties") do (
    if /i "%%A"=="MINECRAFT_LAUNCHER" set "LAUNCHER=%%B"
  )
)

REM Если путь не указан — ищем установленный лаунчер в типичных местах.
if not defined LAUNCHER call :try "%ProgramFiles%\Minecraft Launcher\MinecraftLauncher.exe"
if not defined LAUNCHER call :try "%ProgramFiles(x86)%\Minecraft Launcher\MinecraftLauncher.exe"
if not defined LAUNCHER call :try "%LOCALAPPDATA%\Programs\Minecraft Launcher\MinecraftLauncher.exe"
if not defined LAUNCHER call :try "%ProgramFiles%\PrismLauncher\prismlauncher.exe"
if not defined LAUNCHER call :try "%LOCALAPPDATA%\Programs\PrismLauncher\prismlauncher.exe"
if not defined LAUNCHER call :try "%ProgramFiles%\MultiMC\MultiMC.exe"
if not defined LAUNCHER call :try "%APPDATA%\.minecraft\launcher\TLauncher.exe"
if not defined LAUNCHER call :try "%APPDATA%\PrismLauncher\prismlauncher.exe"

if defined LAUNCHER (
  echo ==^> Запускаю клиент: %LAUNCHER%
  REM start без /wait открывает клиент в фоне и сразу освобождает консоль.
  start "" "%LAUNCHER%"
  goto :eof
)

echo Клиент не найден автоматически.
echo Открой свой лаунчер, выбери версию и зайди на сервер localhost:25565.
echo Либо укажи MINECRAFT_LAUNCHER=путь_к_лаунчеру в local.properties.
echo.
echo NOT AN OFFICIAL MINECRAFT PRODUCT.
echo NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
echo Для игры нужна лицензионная копия Minecraft. Только для обучения разработке.
goto :eof

:try
if not defined LAUNCHER if exist %1 set "LAUNCHER=%~1"
goto :eof
