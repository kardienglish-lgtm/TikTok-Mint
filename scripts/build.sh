#!/usr/bin/env bash
# Сборка TikTok Mint одной командой.
# Запуск (из папки, где лежит распакованный проект и APK TikTok):
#   ./TikTok-Mint-Kardinebi/scripts/build.sh
set -euo pipefail

HERE="$(cd "$(dirname "$0")/.." && pwd)"   # папка проекта
WS="$(cd "$HERE/.." && pwd)"               # папка рядом: здесь APK
# Версия сборки: MINT_TARGET, если задана; иначе берём её из имени TikTok APK,
# который лежит рядом с проектом (tiktok-47-5-3*.apk -> 47.5.3, tiktok-47-4-42.apk -> 47.4.42).
if [ -z "${MINT_TARGET:-}" ]; then
  FOUND="$(ls "$WS"/tiktok*.apk 2>/dev/null | head -n 1 || true)"
  if [ -n "$FOUND" ]; then
    MINT_TARGET="$(basename "$FOUND" | sed -E 's/^[^0-9]*([0-9]+)[-_.]([0-9]+)[-_.]([0-9]+).*/\1.\2.\3/')"
  fi
  MINT_TARGET="${MINT_TARGET:-47.4.42}"
fi
export MINT_TARGET
TGT="$MINT_TARGET"
APK="${APK:-$(ls "$WS"/tiktok-"$TGT"*.apk 2>/dev/null | head -n 1 || true)}"
[ -n "$APK" ] || APK="$WS/tiktok-$TGT.apk"
OUT="$HERE/build/TikTokMintBETA-on-$(echo "$TGT" | tr . -).apk"
LOG="$WS/build_log.txt"

echo "== проверка"
[ -f "$APK" ] || { echo "ОШИБКА: нет APK $APK"; echo "Положите tiktok-$TGT.apk в папку $WS (мышкой из проводника)"; exit 1; }
command -v java >/dev/null || { echo "ОШИБКА: нет java (нужна JDK 17+)"; exit 1; }
python3 -c "import PIL" 2>/dev/null || {
  echo "ставлю pillow..."
  python3 -m pip install --user --break-system-packages -q pillow
}

echo "== сборка (идёт 15–25 минут, ничего не запускайте параллельно)"
rm -rf "$HERE/build"
mkdir -p "$HERE/build"
cd "$HERE"
chmod +x "$HERE/build.sh"   # право на запуск могло потеряться при распаковке
export PYTHONPATH="$HERE"
if ./build.sh "$APK" --profile mint --accent 9B6DFF --no-push -o "$OUT" > "$LOG" 2>&1 \
   && [ -s "$OUT" ] && [ "$(stat -c%s "$OUT")" -gt 300000000 ]; then
  echo "== СБОРКА УСПЕШНА"
  ls -lh "$OUT"
  sha256sum "$OUT"
else
  echo "== СБОРКА УПАЛА. Последние строки лога:"
  tail -30 "$LOG"
  echo "Полный лог: $LOG"
  exit 1
fi
