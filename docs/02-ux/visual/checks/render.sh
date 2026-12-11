#!/bin/sh
# Screenshots every mockup page at the app content sizes the guide supports (1024 x 700 and
# 1440 x 900), in normal, high contrast, larger text and both. The mockup strip is hidden ("shot"),
# so each picture is exactly the app's own area. Scroll bars are left on, as the app shows them.
#   Run from the project root:  sh docs/02-ux/visual/checks/render.sh [filter]
#   filter: only pages whose name contains it, e.g. "photo-view".
# Output: build/visual-checks/shots/<page>[_variant]-<version>-<width>x<height>.png
. "$(dirname "$0")/browser.sh"
SHOTS="$OUT/shots"; mkdir -p "$SHOTS"
SIZES="${SIZES:-1024,700 1440,900}"
PAGES="index my-photos my-photos-hc my-photos-large my-photos-hc-large my-photos-selecting
my-photos-locked my-photos-locked#busy my-photos-locked#first photo-view photo-view#copied photo-view#stacked photo-view#scrolled photo-view#album photo-view#unreach photo-view#damaged
dialog-stop-using dialog-stop-using#frozen dialog-stop-using#dup components polish-ideas"
n=0
for p in $PAGES; do
  case "$p" in *"${1:-}"*) ;; *) continue;; esac
  file="${p%%#*}"; hash=""; case "$p" in *"#"*) hash="#${p#*#}";; esac
  for v in normal hc large "hc&large"; do
    # The fixed-version pages (my-photos-hc, -large, -hc-large) are shown only as they are.
    case "$file" in my-photos-hc|my-photos-large|my-photos-hc-large) [ "$v" = normal ] || continue;; esac
    # The component sheet already shows normal and high contrast side by side, so it has no "?hc" version.
    case "$file:$v" in components:hc*) continue;; esac
    # The polish ideas page is one long page, normal version only, screenshotted whole.
    case "$file:$v" in polish-ideas:normal) ;; polish-ideas:*) continue;; esac
    q="shot"; [ "$v" = normal ] || q="shot&$v"
    sizes="$SIZES"; [ "$file" = polish-ideas ] && sizes="1600,3500"
    for size in $sizes; do
      name="$(echo "$p-$v-$size" | tr '#&,' '_+x')"
      headless --window-size="$size" --screenshot="$(winpath "$SHOTS/$name.png")" "$(url "$MOCKUPS/$file.html")?$q$hash" >/dev/null
      n=$((n+1))
    done
  done
done
echo "$n screenshots in build/visual-checks/shots"
