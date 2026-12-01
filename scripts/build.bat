@echo off
REM Собирает все плагины и складывает готовые .jar в папку releases.
cd /d "%~dp0.."

echo ==^> Собираю все модули...
call gradlew.bat release
if errorlevel 1 goto :error

echo.
echo Готово! JAR-файлы лежат в папке releases
goto :eof

:error
echo.
echo Ошибка сборки. Посмотри сообщения выше.
exit /b 1
