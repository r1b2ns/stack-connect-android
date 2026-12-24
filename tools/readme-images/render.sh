#!/usr/bin/env bash
# Renders the pictures of the README and the website from index.html with headless Google Chrome:
#   .github/assets/screens/<en|pt>/<n>.jpg   framed screenshots, 600x1304
#   .github/assets/social-preview.png        1280x640, uploaded by hand in Settings > General > Social preview
# Needs macOS (sips and its fonts) and Google Chrome.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CHROME="${CHROME:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"
PORT=8797
PAGE="http://127.0.0.1:$PORT/index.html"
TMP="$(mktemp -d)"

python3 -m http.server "$PORT" --bind 127.0.0.1 --directory "$ROOT/tools/readme-images" >/dev/null 2>&1 &
SERVER=$!
trap 'kill $SERVER; wait $SERVER 2>/dev/null || true; rm -rf "$TMP"' EXIT
sleep 1

shoot() { # size, query, file
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=1 --user-data-dir="$TMP/chrome" \
    --window-size="$1" --virtual-time-budget=3000 --screenshot="$3" "$PAGE?$2" >/dev/null 2>&1
}

for lang in en pt; do
  mkdir -p "$ROOT/.github/assets/screens/$lang"
  for n in 1 2 3 4 5 6 7 8; do
    shoot 1320,2868 "frame=$n&lang=$lang" "$TMP/$n.png"
    sips -Z 1304 -s format jpeg -s formatOptions 82 "$TMP/$n.png" --out "$ROOT/.github/assets/screens/$lang/$n.jpg" >/dev/null
  done
done
shoot 1280,640 "social=1" "$ROOT/.github/assets/social-preview.png"
