"""Which TikTok build this source is written for, read from targets/<version>.json.

One file per TikTok build holds everything that changes between releases: the
package name, the splash drawable, and the anchor classes the patches look for.
Moving the mod to a new build means adding targets/<new version>.json, checking
each anchor against the new apk, and then pointing CURRENT at it.
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
TARGETS = os.path.join(os.path.dirname(HERE), "targets")
# The build target. Default is the verified 47.4.42; MINT_TARGET=47.5.3 selects a port in progress.
CURRENT = os.environ.get("MINT_TARGET", "47.4.42")


def load(version=CURRENT):
    path = os.path.join(TARGETS, version + ".json")
    if not os.path.exists(path):
        raise SystemExit("no target file for TikTok %s: expected %s" % (version, path))
    with open(path, encoding="utf-8") as handle:
        return json.load(handle)


def expected_version():
    return load()["version"]


def expected_package():
    return load()["package"]
