#!/bin/sh
# Measures what the style guide's numbers are derived from, in a real browser:
#  1. text widths (search box hint, Previous / Next labels) from measure.html;
#  2. the photo view at several window sizes, normal and larger text: which layout it uses, and the
#     sizes of the photo area, the photo (a 3:2 landscape), Previous, Next and the details panel;
#  3. named pass/fail checks for the side bar, dialogs, the name box and Images left out (measure-layout.html).
#   Run from the project root:  sh docs/02-ux/visual/checks/measure.sh
# Output: printed, and written to build/visual-checks/measure.txt
. "$(dirname "$0")/browser.sh"
TXT="$OUT/measure.txt"
{
  echo "== Text widths (px)"
  headless --dump-dom "$(url "$CHECKS/measure.html")" | sed -n '/<pre id="o">/,/<\/pre>/p' | sed 's/.*<pre id="o">//; s#</pre>.*##'
  echo "== Photo view: window size (app content, side bar included), text size, chosen layout and sizes"
  headless --virtual-time-budget=10000 --dump-dom "$(url "$CHECKS/measure-photo-view.html")" \
    | sed -n '/<pre id="o">/,/<\/pre>/p' | sed 's/.*<pre id="o">//; s#</pre>.*##'
  echo "== Layout checks: side bar, dialog buttons, name box, Images left out (pass / fail)"
  headless --virtual-time-budget=20000 --dump-dom "$(url "$CHECKS/measure-layout.html")" \
    | sed -n '/<pre id="o">/,/<\/pre>/p' | sed 's/.*<pre id="o">//; s#</pre>.*##'
} | tee "$TXT"
echo "(written to build/visual-checks/measure.txt)"
