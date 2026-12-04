#!/usr/bin/env bash
# Universal entry point: runs scripts/mint.py from any directory.
exec python3 "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/scripts/mint.py" "$@"
