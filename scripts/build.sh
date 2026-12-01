#!/usr/bin/env sh
# Собирает все плагины и складывает готовые .jar в папку releases.
set -e
cd "$(dirname "$0")/.."

echo "==> Собираю все модули..."
./gradlew release

echo ""
echo "Готово! JAR-файлы лежат в папке releases"
