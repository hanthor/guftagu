#!/bin/sh
# Builds and tests the assistant server on Cloudflare's machines, before it goes online. Run from agent/remote/.
set -e
npm ci
node ../../web/packs.mjs ../../dist
python3 build.py ../../dist
npm test
