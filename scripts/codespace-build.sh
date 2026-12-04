#!/usr/bin/env bash
# Сборка TikTok Mint в GitHub Codespace одной командой.
#
# Что нужно положить в /workspaces (перетащить мышкой в дерево файлов):
#   TikTok-Mint-knb.zip   — архив исходников (этот)
#   tiktok-47.4.42.apk    — официальный TikTok нужной версии
#
# Запуск:
#   bash codespace-build.sh
# или с путями:
#   PROJECT=/workspaces/TikTok-Mint-knb/TikTok-Mint-Kardinebi \
#   APK=/workspaces/tiktok-47.4.42.apk bash codespace-build.sh
# или скачать APK по ссылке:
#   APK_URL=https://... bash codespace-build.sh
#
# Скрипт сам: ставит JDK и pillow, при необходимости распаковывает архив,
# находит APK, включает экономный режим (1 поток, 2 ГБ heap для 8 ГБ RAM)
# и кладёт готовый APK рядом с архивом.
set -euo pipefail

say() { printf '\n== %s\n' "$*"; }

WS="${WS:-/workspaces}"
[ -d "$WS" ] || WS="$HOME"
MINT_TARGET="${MINT_TARGET:-47.4.42}"

# ---------------------------------------------------------------- окружение
say "Java (нужен javac, JDK 17+)"
if ! command -v javac >/dev/null 2>&1; then
  if command -v apt-get >/dev/null 2>&1; then
    sudo apt-get update -qq
    sudo apt-get install -y -qq openjdk-17-jdk-headless unzip
  else
    echo "Установите JDK 17+ (javac) и unzip, затем повторите"; exit 1
  fi
fi
java -version 2>&1 | head -n 1 || true
command -v unzip >/dev/null 2>&1 || \
  { command -v apt-get >/dev/null 2>&1 && sudo apt-get install -y -qq unzip; } || true

say "Python и pillow"
python3 -V
python3 -c "import PIL" 2>/dev/null || \
  python3 -m pip install --user --break-system-packages -q pillow

# ------------------------------------------------------------------ проект
PROJECT="${PROJECT:-}"
if [ -z "$PROJECT" ]; then
  PROJECT="$(find "$WS" -maxdepth 4 -type f -path '*/TikTok-Mint-Kardinebi/build.sh' 2>/dev/null | head -n 1 || true)"
  if [ -n "$PROJECT" ]; then PROJECT="$(dirname "$PROJECT")"; fi
fi
if [ -z "$PROJECT" ] || [ ! -f "$PROJECT/build.sh" ]; then
  say "Исходников нет — распаковываю архив"
  ZIP="$(ls "$WS"/*TikTok-Mint*.zip "$WS"/tiktok-mint*.zip 2>/dev/null | head -n 1 || true)"
  [ -n "$ZIP" ] || { echo "Нет ни проекта, ни архива TikTok-Mint*.zip в $WS"; exit 1; }
  echo "архив: $ZIP"
  unzip -q -o "$ZIP" -d "$WS"
  PROJECT="$(find "$WS" -maxdepth 4 -type f -path '*/TikTok-Mint-Kardinebi/build.sh' 2>/dev/null | head -n 1 || true)"
  [ -n "$PROJECT" ] || { echo "В архиве нет TikTok-Mint-Kardinebi/build.sh"; exit 1; }
  PROJECT="$(dirname "$PROJECT")"
fi
say "Проект: $PROJECT"

# --------------------------------------------------------------------- APK
APK="${1:-${APK:-}}"
if [ -z "$APK" ] && [ -n "${APK_URL:-}" ]; then
  APK="$WS/tiktok-$MINT_TARGET.apk"
  say "Скачивание APK"
  if command -v curl >/dev/null 2>&1; then curl -L --fail -o "$APK" "$APK_URL"
  else wget -O "$APK" "$APK_URL"; fi
fi
if [ -z "$APK" ]; then
  APK="$(ls "$WS"/tiktok*.apk 2>/dev/null | head -n 1 || true)"
fi
[ -n "$APK" ] && [ -f "$APK" ] || {
  echo "APK не найден: положите tiktok-*.apk в $WS, передайте путь первым аргументом или задайте APK_URL"
  exit 1
}
# Версия сборки — из имени APK, чтобы не пришлось вписывать вручную.
guess="$(basename "$APK" | sed -E 's/^[^0-9]*([0-9]+)[-_.]([0-9]+)[-_.]([0-9]+).*/\1.\2.\3/')"
case "$guess" in
  [0-9]*.[0-9]*.[0-9]*) MINT_TARGET="$guess" ;;
esac
export MINT_TARGET
say "APK: $APK  (сборка для TikTok $MINT_TARGET)"

# ------------------------------------------------------------------ сборка
# 8 ГБ RAM без swap: один поток и heap 2 ГБ, иначе javac/d8 убивает память.
export KARDINEBI_WORKERS="${KARDINEBI_WORKERS:-1}"
export KARDINEBI_HEAP="${KARDINEBI_HEAP:-2g}"
say "Сборка (15–25 минут): потоков $KARDINEBI_WORKERS, heap $KARDINEBI_HEAP"
chmod +x "$PROJECT/scripts/build-codespace.sh" "$PROJECT/build.sh" 2>/dev/null || true
bash "$PROJECT/scripts/build-codespace.sh" "$APK" || {
  echo; echo "== СБОРКА УПАЛА. Хвост лога:"
  for log in "$WS/build_log.txt" "$(dirname "$PROJECT")/build_log.txt"; do
    [ -f "$log" ] && { echo "--- $log"; tail -n 40 "$log"; }
  done
  exit 1
}

# ------------------------------------------------------------- готовый файл
OUT="$(ls -t "$PROJECT"/build/*.apk 2>/dev/null | head -n 1 || true)"
if [ -n "$OUT" ]; then
  cp -f "$OUT" "$WS/TikTokMintBETA.apk"
  say "Готово"
  ls -lh "$WS/TikTokMintBETA.apk"
  sha256sum "$WS/TikTokMintBETA.apk"
else
  echo "Сборка завершилась, но APK в $PROJECT/build не найден"
  exit 1
fi
