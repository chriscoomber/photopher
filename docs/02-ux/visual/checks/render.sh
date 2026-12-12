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
PAGES="index my-photos my-photos-hc my-photos-large my-photos-hc-large my-photos-selecting images-left-out images-left-out#marked images-left-out#notphotos images-left-out#nonefolder images-left-out#damaged images-left-out#none images-left-out#locked
my-photos-locked my-photos-locked#busy my-photos-locked#first my-photos-locked#added photo-view photo-view#copied photo-view#stacked photo-view#scrolled photo-view#album photo-view#unreach photo-view#damaged
dialog-stop-using dialog-stop-using#frozen dialog-stop-using#stopaway dialog-stop-using#stopnested dialog-stop-using#name dialog-stop-using#taken dialog-stop-using#otherdrive dialog-stop-using#nolabel dialog-stop-using#drive dialog-stop-using#rename dialog-stop-using#dup dialog-stop-using#mustclose dialog-stop-using#none components
full-window full-window#photo full-window#edges full-window#first full-window#last full-window#only full-window#cantreach full-window#damaged full-window#loading full-window#video full-window#busy full-window#locked full-window#frozen"
n=0
for p in $PAGES; do
  case "$p" in *"${1:-}"*) ;; *) continue;; esac
  file="${p%%#*}"; hash=""; case "$p" in *"#"*) hash="#${p#*#}";; esac
  for v in normal hc large "hc&large"; do
    # The fixed-version pages (my-photos-hc, -large, -hc-large) are shown only as they are.
    case "$file" in my-photos-hc|my-photos-large|my-photos-hc-large) [ "$v" = normal ] || continue;; esac
    # The component sheet already shows normal and high contrast side by side, so it has no "?hc" version.
    case "$file:$v" in components:hc*) continue;; esac
    q="shot"; [ "$v" = normal ] || q="shot&$v"
    for size in $SIZES; do
      name="$(echo "$p-$v-$size" | tr '#&,' '_+x')"
      headless --window-size="$size" --screenshot="$(winpath "$SHOTS/$name.png")" "$(url "$MOCKUPS/$file.html")?$q$hash" >/dev/null
      n=$((n+1))
    done
  done
done
echo "$n screenshots in build/visual-checks/shots"
