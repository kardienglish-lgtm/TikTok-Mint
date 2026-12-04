#!/usr/bin/env python3
"""One entry point for the whole project. Run it from anywhere:

    python3 /path/to/TikTok-Mint-Kardinebi/scripts/mint.py <command>

It finds the project from its own location, so there is no directory to type.

commands
  check      targets/*.json against the code: every anchor in the target is named in dexpatch.py
  dexcheck   a dex file's index counts, against the 65536 limit (the build failure we hit)
  analyze    summary of a journal file (copied from the app's report)
  map        docs/features.md: every mod class with its first doc line
  dryrun     everything before the long build: targets, source, tests, map
  porting    every TikTok class/method the patches depend on (--write -> docs/anchors.md)
  bump       raise the build number by one (BUILD); the version stays
  stickers   methods with StickerTemplate parameters in 47.5.3 (needs baksmali; run in Codespaces)
  build      scripts/build.sh
  all        check + map + dryrun
"""
import json
import os
import re
import struct
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "kardinebi"))
import target  # noqa: E402

JAVA = os.path.join(ROOT, "inject", "java", "cat", "kardinebi")
DEXPATCH = os.path.join(ROOT, "kardinebi", "dexpatch.py")
DEX_LIMIT = 65536


def say(text=""):
    print(text, flush=True)


def check():
    """Every anchor the target file records must be named in the patch code."""
    code = open(DEXPATCH, encoding="utf-8", errors="replace").read()
    data = target.load()
    missing = []
    for key, value in data.get("anchors", {}).items():
        words = re.findall(r"[A-Za-z0-9_$/;<>.()]{3,}", value)
        names = [w for w in words if re.search(r"[A-Z]", w)]
        if not names:
            continue
        if not any(name.split("(")[0].split(";")[0] in code for name in names):
            missing.append((key, value))
    say("target %s (%s): %d anchors recorded" % (data["version"], data.get("status"), len(data.get("anchors", {}))))
    for key, value in missing:
        say("  NOT FOUND in dexpatch.py: %s = %s" % (key, value))
    say("OK" if not missing else "FAIL: %d anchor(s) not named in the code" % len(missing))
    return 0 if not missing else 1


def dexcheck(path):
    """Read a dex header and compare index counts with the 16-bit operand limit.

    Methods, fields and types are referenced by 16-bit operands in invoke and
    field instructions: above 65536 those cannot be written (the build failure).
    Strings are different: const-string/jumbo takes a 32-bit index, so a large
    string table is only a warning.
    """
    with open(path, "rb") as handle:
        head = handle.read(0x70)
    if head[:4] != b"dex\n":
        say("not a dex file: %s" % path)
        return 2
    counts = {
        "strings": struct.unpack_from("<I", head, 0x38)[0],
        "types": struct.unpack_from("<I", head, 0x40)[0],
        "fields": struct.unpack_from("<I", head, 0x50)[0],
        "methods": struct.unpack_from("<I", head, 0x58)[0],
    }
    hard = [n for n in ("types", "fields", "methods") if counts[n] > DEX_LIMIT]
    for name in ("strings", "types", "fields", "methods"):
        value = counts[name]
        if value > DEX_LIMIT:
            note = "  <-- over 65536: needs const-string/jumbo" if name == "strings" else "  <-- over 65536: cannot be a 16-bit operand"
        elif value > DEX_LIMIT * 0.95:
            note = "  <-- within 5% of the limit"
        else:
            note = ""
        say("%-8s %6d%s" % (name, value, note))
    if hard:
        say("FAIL: %s over the 16-bit operand limit; rewrites that touch them cannot be assembled" % ", ".join(hard))
        return 1
    say("OK" + ("  (strings over the limit are a warning only)" if counts["strings"] > DEX_LIMIT else ""))
    return 0


def analyze(path):
    """Summarise a journal: what the mod did, what it took out, what failed."""
    lines = open(path, encoding="utf-8", errors="replace").read().splitlines()
    rules = [
        ("saves", r"save: address source=(\S+)", "address source"),
        ("save failures", r"save: nothing to fetch", None),
        ("audio found", r"audio: found", None),
        ("audio missing", r"audio: no source", None),
        ("mute stripped", r"mute: strip ok", None),
        ("mute failed", r"mute: strip failed", None),
        ("ads filtered", r"ads: switch (on|off), (\d+) in, (\d+) taken out", None),
        ("date rejected", r"date: rejected", None),
        ("date no field", r"date: no create-time field", None),
        ("errors", r"ERROR|uncaught|Exception|failed", None),
    ]
    totals = {}
    sources = {}
    taken = 0
    for line in lines:
        for name, pattern, _ in rules:
            match = re.search(pattern, line)
            if not match:
                continue
            totals[name] = totals.get(name, 0) + 1
            if name == "saves":
                sources[match.group(1)] = sources.get(match.group(1), 0) + 1
            if name == "ads filtered":
                taken += int(match.group(3))
    say("journal: %s (%d lines)" % (os.path.basename(path), len(lines)))
    for name, _, _ in rules:
        if name in totals:
            say("  %-15s %d" % (name, totals[name]))
    if sources:
        say("  address sources: " + ", ".join("%s x%d" % kv for kv in sorted(sources.items())))
    if taken:
        say("  ads taken out in total: %d" % taken)
    if not totals:
        say("  nothing recognised: the journal has no save/ads/date/mute lines")
    return 0


def map_doc():
    """Docs: one row per mod class, with the first sentence of its class comment."""
    rows = []
    for name in sorted(os.listdir(JAVA)):
        if not name.endswith(".java"):
            continue
        text = open(os.path.join(JAVA, name), encoding="utf-8", errors="replace").read()
        match = re.search(r"/\*\*\s*\n\s*\*\s*(.+?)(?:\n|\*/)", text)
        summary = match.group(1).strip().rstrip(".") if match else ""
        rows.append("| `%s` | %s |" % (name, summary.replace("|", "/")))
    out = os.path.join(ROOT, "docs", "features.md")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8") as handle:
        handle.write("# Карта функций мода\n\nСоздано `scripts/mint.py map`. Не править вручную.\n\n")
        handle.write("| Класс | Что делает |\n|---|---|\n")
        handle.write("\n".join(rows) + "\n")
    say("wrote %s (%d classes)" % (os.path.relpath(out, ROOT), len(rows)))
    return 0


def dryrun():
    """Everything that runs before the long build, so breakage shows up in seconds."""
    status = 0
    say("== targets"); status |= check()
    say("== source")
    for name in ("check_apk.py", "audit_compatibility.py", "kardinebi/dexpatch.py", "kardinebi/build.py"):
        ok = os.path.exists(os.path.join(ROOT, name))
        say("  %-26s %s" % (name, "ok" if ok else "MISSING"))
        status |= 0 if ok else 1
    say("== tests")
    tests_dir = os.path.join(ROOT, "tests")
    env = dict(os.environ, PYTHONPATH=os.pathsep.join([ROOT, tests_dir]))
    result = subprocess.run([sys.executable, "-m", "unittest", "discover", "-s", ".", "-p", "test_*.py"],
                            cwd=tests_dir, env=env, capture_output=True, text=True)
    tail = [l for l in result.stderr.splitlines() if l.startswith(("Ran ", "FAILED", "OK"))]
    say("  " + (" | ".join(tail) if tail else "no summary"))
    say("== map"); status |= map_doc()
    say("DRY RUN " + ("OK" if status == 0 else "FAILED"))
    return status


def porting(write):
    """Every TikTok class and method the patch code depends on, grouped by class.

    The target file names only a few anchors; the rest lives in dexpatch.py. This
    lists all of them, so moving to a new build means walking one list.
    """
    text = open(DEXPATCH, encoding="utf-8", errors="replace").read()
    methods = set(re.findall(r"L[A-Za-z0-9_$/]+;->[A-Za-z0-9_$<>]+", text))
    classes = set(re.findall(r'"(L[A-Za-z0-9_$/]+;)"', text))
    tiktok = lambda d: not d.startswith(("Ljava/", "Landroid/", "Lcat/kardinebi/", "Lkotlin/"))
    grouped = {}
    for ref in methods:
        if not tiktok(ref):
            continue
        klass, member = ref.split("->", 1)
        grouped.setdefault(klass, set()).add(member)
    for klass in classes:
        if tiktok(klass):
            grouped.setdefault(klass, set())
    lines = ["# Привязки к TikTok", "",
             "Создано `mint porting`. Это все классы и методы TikTok, от которых зависят патчи.",
             "При переносе на новую версию каждая строка должна быть проверена по APK.", ""]
    for klass in sorted(grouped):
        members = sorted(grouped[klass])
        lines.append("- `%s`" % klass + ((": " + ", ".join("`%s`" % m for m in members)) if members else ""))
    say("\n".join(lines[4:]) if not write else "")
    say("TikTok classes: %d, method anchors: %d" % (len(grouped), sum(len(v) for v in grouped.values())))
    if write:
        out = os.path.join(ROOT, "docs", "anchors.md")
        os.makedirs(os.path.dirname(out), exist_ok=True)
        with open(out, "w", encoding="utf-8") as handle:
            handle.write("\n".join(lines) + "\n")
        say("wrote %s" % os.path.relpath(out, ROOT))
    return 0


def bump():
    """Raise the build number by one. The version (VERSION) stays as it is."""
    path = os.path.join(ROOT, "build-number.txt")
    with open(path, encoding="utf-8") as handle:
        number = int(handle.read().strip())
    with open(path, "w", encoding="utf-8") as handle:
        handle.write("%d\n" % (number + 1))
    say("build %d -> %d (version %s)" % (number, number + 1, open(os.path.join(ROOT, "version.txt"), encoding="utf-8").read().strip()))
    return 0


def build():
    return subprocess.call(["bash", os.path.join(ROOT, "scripts", "build.sh")], cwd=ROOT)


COMMANDS = {
    "check": lambda a: check(),
    "dexcheck": lambda a: dexcheck(a[0]) if a else (say("usage: mint dexcheck <file.dex>"), 2)[1],
    "analyze": lambda a: analyze(a[0]) if a else (say("usage: mint analyze <journal.txt>"), 2)[1],
    "map": lambda a: map_doc(),
    "dryrun": lambda a: dryrun(),
    "porting": lambda a: porting("--write" in a),
    "bump": lambda a: bump(),
    "stickers": lambda a: subprocess.call([sys.executable, os.path.join(ROOT, "scripts", "sticker_sigs.py")] + a),
    "build": lambda a: build(),
    "all": lambda a: check() | map_doc() | dryrun(),
}


def main(argv):
    if not argv or argv[0] not in COMMANDS:
        say(__doc__)
        return 2
    return COMMANDS[argv[0]](argv[1:])


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
