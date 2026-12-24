#!/bin/sh
# Tests the votes service on Cloudflare's machines, puts it online, and tells it about new recordings. Run from votes/.
# Loading the two files again is safe: they only add what is missing.
set -e
npm test
npx wrangler d1 execute guftagu-votes --remote --yes --file=schema.sql
npx wrangler d1 execute guftagu-votes --remote --yes --file=known.sql
npx wrangler deploy
