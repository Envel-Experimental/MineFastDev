#!/usr/bin/env sh
# Создаёт новый пустой плагин из шаблона ExampleBasic.
# Использование: ./scripts/new-plugin.sh MyPlugin
set -e
cd "$(dirname "$0")/.."

NAME="${1:-}"
if [ -z "$NAME" ]; then
  echo "Использование: ./scripts/new-plugin.sh ИмяПлагина"
  echo "Пример:        ./scripts/new-plugin.sh MyFirstPlugin"
  exit 1
fi

SRC="plugins/ExampleBasic"
DST="plugins/$NAME"

if [ -d "$DST" ]; then
  echo "Папка $DST уже существует."
  exit 1
fi

PKG_NAME=$(echo "$NAME" | tr '[:upper:]' '[:lower:]')
PKG_PATH="minefast/example/$PKG_NAME"

# Чтобы не было имён вида "MyPluginPlugin": добавляем суффикс только если его нет.
case "$NAME" in
  *Plugin) CLASS_NAME="$NAME" ;;
  *)       CLASS_NAME="${NAME}Plugin" ;;
esac
mkdir -p "$DST/src/main/java/$PKG_PATH"
mkdir -p "$DST/src/main/resources"

cp "$SRC/build.gradle.kts" "$DST/build.gradle.kts"
cp "$SRC/src/main/resources/plugin.yml" "$DST/src/main/resources/plugin.yml"

PACKAGE="minefast.example.$PKG_NAME"
cat > "$DST/src/main/java/$PKG_PATH/$CLASS_NAME.java" <<JAVA
package $PACKAGE;

import org.bukkit.plugin.java.JavaPlugin;

public final class $CLASS_NAME extends JavaPlugin {

    @Override
    public void onEnable() {
        getLogger().info("$NAME включён!");
    }

    @Override
    public void onDisable() {
        getLogger().info("$NAME выключен.");
    }
}
JAVA

sed -i.bak "s/ExampleBasicPlugin/$CLASS_NAME/g; s/ExampleBasic/$NAME/g; s/ru\.minefast\.example\.basic/$PACKAGE/g" \
  "$DST/build.gradle.kts" "$DST/src/main/resources/plugin.yml"
rm -f "$DST/build.gradle.kts.bak" "$DST/src/main/resources/plugin.yml.bak"

echo "Готово! Новый плагин: $DST"
echo "Gradle и тестовый сервер найдут его сами — регистрировать нигде не нужно."
