#!/usr/bin/env bash
# Сборка TikTok Mint в GitHub Codespace (или любом Linux).
#
#   ./scripts/build-codespace.sh                  # APK уже лежит рядом с проектом
#   ./scripts/build-codespace.sh /путь/tiktok.apk # или указать путь к APK
#   APK_URL=https://... ./scripts/build-codespace.sh   # или скачать APK по ссылке
#
# Сам код сборки остаётся в scripts/build.sh: этот файл только готовит
# окружение и находит APK, чтобы в кодспейсе хватило одной команды.
set -euo pipefail

HERE="$(cd "$(dirname "$0")/.." && pwd)"
WS="$(cd "$HERE/.." && pwd)"
cd "$HERE"

say() { printf '\n== %s\n' "$*"; }

say "Проверка Java (нужен javac, JDK 17+)"
if ! command -v javac >/dev/null 2>&1; then
  if command -v apt-get >/dev/null 2>&1; then
    echo "javac нет: ставлю openjdk-17-jdk-headless"
    sudo apt-get update -qq
    sudo apt-get install -y -qq openjdk-17-jdk-headless unzip
  else
    echo "Установите JDK 17+ (нужен javac) и повторите"; exit 1
  fi
fi
java -version 2>&1 | head -n 1 || true

say "Проверка Python и pillow"
python3 -V
python3 -c "import PIL" 2>/dev/null || \
  python3 -m pip install --user --break-system-packages -q pillow

APK="${1:-${APK:-}}"
if [ -z "$APK" ] && [ -n "${APK_URL:-}" ]; then
  APK="$WS/tiktok.apk"
  say "Скачивание APK"
  if command -v curl >/dev/null 2>&1; then
    curl -L --fail -o "$APK" "$APK_URL"
  else
    wget -O "$APK" "$APK_URL"
  fi
fi
if [ -z "$APK" ]; then
  APK="$(ls "$WS"/tiktok*.apk 2>/dev/null | head -n 1 || true)"
fi
[ -n "$APK" ] && [ -f "$APK" ] || {
  echo "APK не найден. Положите tiktok-*.apk в $WS, укажите путь первым аргументом или задайте APK_URL"
  exit 1
}
say "APK: $APK"

# Имя сборки берётся из версии в имени APK, если она там есть.
if [ -z "${MINT_TARGET:-}" ]; then
  guess="$(printf '%s' "$(basename "$APK")" | sed -E 's/^[^0-9]*([0-9]+)[-_.]([0-9]+)[-_.]([0-9]+).*/\1.\2.\3/')"
  case "$guess" in
    [0-9]*.[0-9]*.[0-9]*) MINT_TARGET="$guess" ;;
  esac
fi

say "Сборка (15-25 минут, лог в $WS/build_log.txt)"
export APK
export MINT_TARGET="${MINT_TARGET:-}"
# Без exec: если сборка упадёт, окно терминала останется и покажет ошибку.
bash "$HERE/scripts/build.sh"
