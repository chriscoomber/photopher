# ADR 0013: UI kit on Compose Foundation with one token theme; strings in Compose resources

- **Status:** Accepted
- **Date:** 2026-12-11

## Context
The style guide defines every colour, type step, size, shape, shadow and motion, and every
control's look in every state, in four combinations (normal / high contrast × normal / larger
text). No screen may pick its own colours or sizes. Larger text is one fixed scale that must not
multiply with the computer's own text size (V-D16). All words must come from a translatable
source (REQ-NFR-USE-10).

## Decision
- **Tokens:** one theme component holds the style guide's named values as Kotlin data
  (`PhotopherColors`, `PhotopherType`, `PhotopherSizes`, `PhotopherSpacing`, `PhotopherShapes`,
  `PhotopherElevation`, `PhotopherMotion`), built for the current appearance and provided through
  CompositionLocals at the window root.
- **Kit:** shared controls built on **Compose Foundation** (`BasicText`, `clickable`,
  `Modifier.border`, `LazyVerticalGrid`, …). Controls take a kind and a state, never a colour or
  size. Screens build only from kit controls and use spacing tokens for layout.
- **Not Material:** Material 3 components are not used for visuals; their defaults (shapes,
  ripples, colours, minimum sizes) differ from the style guide everywhere.
- **Larger text** swaps type and size tokens; Compose's `fontScale` stays at 1.
- **Strings:** Compose Multiplatform resources (`composeResources/values/strings.xml`,
  generated `Res.string.*`, plurals), part of Compose Multiplatform (Apache-2.0).
- **Enforcement:** source-scan tests fail on colours, font sizes or text styles outside the theme
  package, and literal sizes outside the theme and kit packages; a test recomputes the style
  guide's contrast ratios from the tokens.

## Alternatives considered
- **Material 3 with a custom colour scheme:** faster start, but every control would need its
  defaults overridden, and Material's look would leak in where an override is missed.
- **Font scaling for larger text:** would multiply with the computer's scale and can't express
  the style guide's fixed line heights and control sizes.
- **Hand-written string tables:** CLAUDE.md asks not to hand-write what a standard tool
  generates.

## Consequences
- More kit code at the start (the walking skeleton plus the first features build most controls);
  after that, screens are thin.
- A change in the style guide is one change in one place.
- Accessibility semantics that Material gives for free (roles, state descriptions) are added in
  the kit deliberately.
