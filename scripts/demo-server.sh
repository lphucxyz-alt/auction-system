#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
printf '\033]0;%s\007' "server-demo"
export AUCTION_DATA="${AUCTION_DATA:-data/local-demo}"
printf 'Kho demo: %s\n' "$AUCTION_DATA"
bash scripts/server.sh "$@"
