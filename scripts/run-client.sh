#!/usr/bin/env sh
# Открывает Minecraft-клиент нужной версии.
# Настройки (путь к лаунчеру) можно положить в local.properties.
#
# NOT AN OFFICIAL MINECRAFT PRODUCT.
# NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
# Учебный проект для разработки плагинов; нужна лицензионная копия Minecraft.
set -e
cd "$(dirname "$0")/.."

# С --background клиент откроется в фоне и консоль сразу освободится.
# Нужно для ./gradlew dev, чтобы в том же окне запустить сервер.
BACKGROUND=0
[ "$1" = "--background" ] && BACKGROUND=1

# 1) Явный путь из local.properties имеет приоритет.
LAUNCHER=""
if [ -f local.properties ]; then
  LAUNCHER=$(grep -E '^[[:space:]]*MINECRAFT_LAUNCHER[[:space:]]*=' local.properties | tail -n 1 | cut -d= -f2- | sed 's/^[[:space:]]*//; s/[[:space:]]*$//')
fi

# 2) Если не указан — ищем установленный лаунчер в типичных местах.
if [ -z "$LAUNCHER" ]; then
  for candidate in \
    minecraft-launcher \
    prismlauncher \
    PrismLauncher \
    multimc \
    MultiMC \
    "$HOME/.local/bin/prismlauncher" \
    "$HOME/.local/bin/PrismLauncher" \
    "/usr/bin/minecraft-launcher" \
    "/usr/bin/prismlauncher" \
    "/usr/bin/multimc" \
    "/usr/local/bin/minecraft-launcher" \
    "/opt/prismlauncher/prismlauncher" \
    "/opt/MultiMC/MultiMC" \
    "$HOME/.local/share/PrismLauncher/PrismLauncher" \
    "$HOME/.local/share/multimc/MultiMC"
  do
    if command -v "$candidate" >/dev/null 2>&1; then
      LAUNCHER=$(command -v "$candidate")
      break
    fi
    if [ -x "$candidate" ]; then
      LAUNCHER="$candidate"
      break
    fi
  done
fi

# 3) Flatpak-версии Prism/MultiMC.
if [ -z "$LAUNCHER" ] && command -v flatpak >/dev/null 2>&1; then
  if flatpak info org.prismlauncher.PrismLauncher >/dev/null 2>&1; then
    LAUNCHER="flatpak run org.prismlauncher.PrismLauncher"
  elif flatpak info org.multimc.MultiMC >/dev/null 2>&1; then
    LAUNCHER="flatpak run org.multimc.MultiMC"
  fi
fi

if [ -n "$LAUNCHER" ]; then
  if [ "$BACKGROUND" = "1" ]; then
    echo "==> Запускаю клиент в фоне: $LAUNCHER"
    # shellcheck disable=SC2086
    nohup sh -c "$LAUNCHER" >/dev/null 2>&1 &
    exit 0
  fi
  echo "==> Запускаю клиент: $LAUNCHER"
  # shellcheck disable=SC2086
  exec sh -c "$LAUNCHER"
fi

echo "Клиент не найден автоматически."
echo "Открой свой лаунчер, выбери версию и зайди на сервер localhost:25565."
echo "Либо укажи MINECRAFT_LAUNCHER=/путь/к/лаунчеру в local.properties."
echo
echo "NOT AN OFFICIAL MINECRAFT PRODUCT."
echo "NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT."
echo "Для игры нужна лицензионная копия Minecraft. Только для обучения разработке."
