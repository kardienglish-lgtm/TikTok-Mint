# TikTok Mint

Модификация официального приложения TikTok для Android: оформление, настройки,
скачивание видео и несколько функций ленты. Сам APK TikTok в репозиторий не входит:
его нужно положить рядом и собрать модом через `scripts/build.sh`.

Версия мода — `version.txt` (`1.0.0 BETA`), номер сборки — `build-number.txt` (увеличивается командой `mint bump` при каждом изменении).

Версия TikTok, для которой сейчас собран мод, — в `targets/47.4.42.json`.

## Как устроено

- **Патчи байткода** (`kardinebi/dexpatch.py`). Сборка находит в dex-файлах TikTok
  нужные методы по их признакам (что принимают, что возвращают, строки рядом)
  и вставляет туда вызовы классов мода.
- **Код мода** (`inject/java/cat/kardinebi`). Java-классы, которые попадают в APK
  отдельным dex. Каждая функция — свой класс или небольшая группа.
- **Ресурсы** (`kardinebi/arsc.py`, `axml.py`, `manifest.py`). Цвета, иконки, сплэш,
  строки и манифест.
- **Файл цели** (`targets/<версия>.json`). Всё, что привязано к конкретной сборке
  TikTok: пакет, id ресурсов сплэша и пути к ним, известные якоря.
- **Проверка** (`check_apk.py`, `audit_compatibility.py`). Первая проверяет, что APK
  нужной версии; второй показывает, какие якоря найдены в новом APK.
- **Журнал** (`Diary`). Работает на устройстве; при сохранении видео и на фильтрах
  пишет строки, по которым видно, что сработало.

## Где что лежит

| Что | Где |
|---|---|
| Текущая цель (версия TikTok, пакет, якоря, сплэш) | `targets/47.4.42.json` |
| Загрузчик цели и текущая версия (`CURRENT`) | `kardinebi/target.py` |
| Патчи байткода (все привязки к TikTok) | `kardinebi/dexpatch.py` |
| Сборка APK (главный сценарий) | `kardinebi/build.py` |
| Заготовка цели под новую версию | `scripts/new_target.py <версия>` |
| Поиск методов стикеров в новой версии | `scripts/sticker_sigs.py` |
| Проверка APK на нужную версию | `check_apk.py` |
| Аудит якорей в новом APK | `audit_compatibility.py` |
| Код мода (Java) | `inject/java/cat/kardinebi/` |
| Версия мода | `version.txt`, `version-lite.txt`, `inject/java/cat/kardinebi/Version.java` |
| Ресурсы и иконки | `icons/launcher/`, `icon_out/`, `assets/` |
| Сплэш | `assets/splash_mint_banner.png` (сборка проверяет размер 476x138) |
| Бейджи | `badges.json`, `server/` |
| Тесты | `tests/` |
| Инструкция переноса на новую версию | `porting.md` |
| Единая команда проекта | `mint` (исходник `scripts/mint.py`) |
| Карта функций (создаётся командой) | `docs/features.md` |
| Все привязки к TikTok (создаётся командой) | `docs/anchors.md` |

## Одна команда для всего: `mint`

Запускается из любой папки, сам находит проект:

```bash
mint check                  # цели против кода: все якоря названы в dexpatch.py
mint dryrun                 # всё до долгой сборки: цели, исходники, тесты, карта
mint map                    # docs/features.md: класс и его назначение
mint dexcheck classes.dex   # индексы dex против лимита 65536
mint porting --write        # все классы и методы TikTok, от которых зависят патчи → docs/anchors.md
mint analyze journal.txt    # сводка журнала: сохранения, фильтр, даты, ошибки
mint bump                   # номер сборки +1 (версия не меняется)
mint stickers <apk> <baksmali.jar>   # методы со StickerTemplate в 47.5.3 (для переноса стикеров)
mint build                  # scripts/build.sh
mint all                    # check + map + dryrun
```

Исходник — `scripts/mint.py`, обёртка — `mint` в корне.

## Перенос на новую версию TikTok: три команды

```bash
python3 scripts/new_target.py 47.6.0          # заготовка targets/47.6.0.json и список якорей
python3 audit_compatibility.py TikTok-47.6.0.apk   # что найдено, что пропало
# исправить пропавшие якоря в targets/47.6.0.json, затем в kardinebi/target.py поставить CURRENT
```

Подробности и частые ошибки сборки — в `porting.md`.

## Правило для изменений: переносимость

Любая правка должна переживать смену версии TikTok. Перед тем как писать код,
спросите себя: что здесь привязано к сборке?

1. **Ids, пути и имена классов TikTok** — не в коде, а в `targets/<версия>.json`.
   Код читает их оттуда через `kardinebi/target.py`.
2. **Новый якорь** (класс или метод из TikTok) — добавить в `targets/<версия>.json`
   с комментарием, по каким признакам он найден.
3. **Не привязывать** логику к строкам, которые TikTok может переименовать,
   и к номерам ресурсов, если их можно найти по имени.
4. **Не поднимать версию** в `Version.java` и `check_apk.py` вручную: только
   через новый файл цели и `CURRENT` в `kardinebi/target.py`.
5. После правки — `python3 -m unittest discover -s tests`. Тесты должны проходить,
   кроме уже известных нестабильных.

Пошаговый перенос на новый релиз описан в `porting.md`.

## Сборка

```bash
./scripts/build.sh
```

Нужны Java 17+, Python 3 и доступ к интернету (сборка скачивает Android-инструменты).
Результат: `build/TikTokMintBETA-on-47-4-42.apk`. Лог — `build_log.txt`.

## Тесты

```bash
cd tests
python3 -m unittest discover -s . -p "test_*.py"
```

Тесты проверяют исходники и поведение Java-кода в харнессе с заглушками Android.
Они не заменяют проверку APK на устройстве.

## Лицензия

GPL-3.0 (см. `license.txt` и `extra-terms.md`). Авторство — `authors.txt`.
Права на TikTok принадлежат их правообладателям.
