#!/usr/bin/env python3
"""List the TikTok methods that take a StickerTemplate, from the dex files that mention it.

Needs a disassembler (baksmali.jar) and the 47.5.3 apk. Run it where the build runs
(Codespaces), since the build is what fetches the tools:

    python3 scripts/sticker_sigs.py <apk> <jar with baksmali> [dex ...]

The jar can be a baksmali.jar, or the smali.jar that `./mint build` downloads
into tools/ on the first run (it carries baksmali too).

With no dex names it uses the candidates recorded in targets/<CURRENT>.json under
"sticker_candidates", falling back to the whole list the audit found.
Output: one line per method whose parameters include StickerTemplate, with its
class, return type and parameter list. Those are the places the four sticker
helpers (RQ1, rP, DD2, vQ1) have to be matched against.
"""
import os
import re
import subprocess
import sys
import tempfile
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "kardinebi"))
import target  # noqa: E402

FALLBACK = ["classes39.dex", "classes11.dex", "classes31.dex", "classes36.dex",
            "classes40.dex", "classes27.dex", "classes12.dex", "classes15.dex"]
METHOD = re.compile(r"^\.method (?:[a-z ]*)?([^\s(]+)\((.*)\)(\S+)\s*$")


def candidates():
    data = target.load()
    recorded = data.get("sticker_candidates", {}).get("dex")
    return recorded or FALLBACK


def disassemble(jar, dex_dir, out):
    """Run baksmali from any jar that carries it: a dedicated baksmali.jar, or the
    smali.jar / apktool jar the build downloads into tools/. Their main class differs."""
    classes = ["org.jf.baksmali.Main", "com.android.tools.smali.baksmali.Main"]
    for klass in classes:
        probe = subprocess.run(["java", "-cp", jar, klass, "--help"],
                               capture_output=True, text=True)
        if probe.returncode in (0, 1) and "baksmali" in (probe.stdout + probe.stderr).lower():
            subprocess.run(["java", "-cp", jar, klass, "d", dex_dir, "-o", out], check=True)
            return
    subprocess.run(["java", "-jar", jar, "d", dex_dir, "-o", out], check=True)


def main(argv):
    if len(argv) < 2:
        print(__doc__)
        return 2
    apk, baksmali = argv[0], argv[1]
    dex_names = argv[2:] or candidates()
    with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(apk) as z:
        for name in dex_names:
            with z.open(name) as src, open(os.path.join(tmp, name), "wb") as dst:
                dst.write(src.read())
        out = os.path.join(tmp, "smali")
        disassemble(baksmali, tmp, out)
        found = 0
        for root, _, files in os.walk(out):
            for f in files:
                if not f.endswith(".smali"):
                    continue
                path = os.path.join(root, f)
                klass = None
                with open(path, encoding="utf-8", errors="replace") as handle:
                    for line in handle:
                        if line.startswith(".class "):
                            klass = line.split()[-1]
                        m = METHOD.match(line.rstrip("\n"))
                        if m and klass and "StickerTemplate" in m.group(2):
                            found += 1
                            print("%s->%s(%s)%s" % (klass, m.group(1), m.group(2), m.group(3)))
        print("methods with StickerTemplate parameters: %d" % found)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
