@echo off
REM Собирает плагины и запускает тестовый Paper-сервер.
cd /d "%~dp0.."

echo ==^> Запускаю тестовый сервер (первый запуск скачает Paper, это долго)...
call gradlew.bat runServer
