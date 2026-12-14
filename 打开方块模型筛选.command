#!/bin/zsh
set -eu
cd "${0:A:h}"
exec .venv/bin/python tools/block_review/server.py --open
