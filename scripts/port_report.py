#!/usr/bin/env python3
"""One report for porting the mod to a new TikTok build.

    python3 scripts/port_report.py <tiktok.apk> [version]

Runs the audit, lists the sticker-helper candidates and the date-getter callers,
and writes docs/port-report-<version>.md. Read-only: it changes no source and no target file.
"""
import os
import re
import subprocess
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "kardinebi"))
sys.path.insert(0, os.path.join(ROOT, "scripts"))


def main(argv):
    if not argv:
        print(__doc__)
        return 2
    apk = argv[0]
    version = argv[1] if len(argv) > 1 else "unknown"
    lines = ["# Porting report: TikTok %s" % version, "", "APK: `%s`" % os.path.basename(apk), ""]

    z = zipfile.ZipFile(apk)
    bad = z.testzip()
    dex = [n for n in z.namelist() if n.startswith("classes") and n.endswith(".dex")]
    lines += ["## Integrity", "- zip: %s" % ("ok" if not bad else "BAD: " + bad),
              "- dex files: %d" % len(dex), ""]

    audit = subprocess.run([sys.executable, os.path.join(ROOT, "audit_compatibility.py"), apk],
                           capture_output=True, text=True, cwd=ROOT)
    lines += ["## Audit (audit_compatibility.py)", "```", audit.stdout.strip()[-3000:], "```", ""]

    from dexmeth import read_dex  # noqa
    from findcalls import callers
    stickers = callers(apk, lambda c, m, r, p: r == "V" and 4 <= len(p) <= 6
                       and "Landroid/view/View;" in p and p[-1].endswith("StickerTemplate;"))
    lines += ["## Sticker click handlers (4-6 params, View, StickerTemplate last, returns V)"]
    for x in sorted(set(stickers))[:20]:
        lines.append("- `%s` `%s` called from `%s`" % (x[1], x[2], x[0]))
    lines.append("")

    date = callers(apk, lambda c, m, r, p: c == "Lcom/ss/android/ugc/aweme/feed/model/Aweme;" and m == "getCreateTime")
    feed = [x for x in set(date) if re.search(r"(?i)videoauthorinfo|videodesc|feed/assem", x[1])]
    lines += ["## Date (Aweme.getCreateTime callers inside feed/assem)"]
    for x in sorted(feed)[:20]:
        lines.append("- `%s` `%s` in `%s`" % (x[1], x[2], x[0]))
    lines += ["", "## To do before a build", "- confirm the sticker and date candidates by their callers",
              "- find the hold-to-speed listener and the native settings row by behaviour",
              "- run `MINT_TARGET=%s ./mint build` and send build_log.txt" % version, ""]

    out = os.path.join(ROOT, "docs", "port-report-%s.md" % version)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8") as handle:
        handle.write("\n".join(lines))
    print("wrote %s" % os.path.relpath(out, ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
