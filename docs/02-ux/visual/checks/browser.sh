# Shared by render.sh and measure.sh: finds a headless browser already on the computer and the
# folders the checks use. Sourced, not run. Paths are relative to the project root.
ROOT="${ROOT:-$(cd "$(dirname "$0")/../../../.." && pwd)}"
MOCKUPS="$ROOT/docs/02-ux/visual/mockups"
CHECKS="$ROOT/docs/02-ux/visual/checks"
OUT="$ROOT/build/visual-checks"
PROFILE="$OUT/profile"   # throwaway browser profile, so the user's own browser profile is never touched
mkdir -p "$OUT"
for b in "${BROWSER:-}" \
         "/c/Program Files/Google/Chrome/Application/chrome.exe" \
         "/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe" \
         "/c/Program Files/Microsoft/Edge/Application/msedge.exe" \
         "$(command -v google-chrome 2>/dev/null)" "$(command -v chromium 2>/dev/null)" "$(command -v msedge 2>/dev/null)"; do
  [ -n "$b" ] && [ -x "$b" ] && { BROWSER="$b"; break; }
done
[ -x "${BROWSER:-}" ] || { echo "No Chrome or Edge found; set BROWSER=/path/to/browser" >&2; exit 2; }
# The browser is a Windows program on Windows, so it gets Windows-style paths.
winpath() { if command -v cygpath >/dev/null 2>&1; then cygpath -m "$1"; else printf '%s' "$1"; fi; }
url() { printf 'file:///%s' "$(winpath "$1" | sed 's#^/##')"; }
headless() { "$BROWSER" --headless=new --disable-gpu --no-first-run --user-data-dir="$(winpath "$PROFILE")" \
             --allow-file-access-from-files "$@" 2>/dev/null; }
