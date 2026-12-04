#!/usr/bin/env python3
"""Start porting the mod to a new TikTok build.

    python3 scripts/new_target.py 47.6.0

Copies targets/<current>.json to targets/<new>.json with status "in progress",
then prints the checklist of anchors to re-verify against the new apk.
It changes nothing else: CURRENT in kardinebi/target.py stays as it is until the
port is verified.
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "kardinebi"))
import target  # noqa: E402


def main(argv):
    if len(argv) != 2 or not re.fullmatch(r"\d+\.\d+\.\d+(\.\d+)?", argv[1]):
        print("usage: python3 scripts/new_target.py <version>   e.g. 47.6.0", file=sys.stderr)
        return 2
    new = argv[1]
    path = os.path.join(ROOT, "targets", new + ".json")
    if os.path.exists(path):
        print("already exists: %s (not overwritten)" % path, file=sys.stderr)
        return 1
    data = target.load()
    data["version"] = new
    data["status"] = "in progress"
    data["notes"] = "Ported from %s. Re-verify every anchor below against this apk." % target.CURRENT
    with open(path, "w", encoding="utf-8") as handle:
        json.dump(data, handle, ensure_ascii=False, indent=2)
        handle.write("\n")
    print("created %s" % os.path.relpath(path, ROOT))
    print("\nre-verify these, in order:")
    print("  1. python3 audit_compatibility.py <TikTok-%s.apk>" % new)
    for key, value in data.get("anchors", {}).items():
        print("  - anchor %-28s was %s" % (key, value))
    print("  - splash drawable %s, %s, %s" % (
        data["splash"]["drawable_id"], data["splash"]["resource_path"], data["splash"]["layout_path"]))
    print("\nwhen all green: set CURRENT in kardinebi/target.py to %r and run check_apk.py" % new)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
