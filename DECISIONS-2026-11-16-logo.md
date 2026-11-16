# Logo decision (2026-11-16, user)

Chosen after a page of options in the local dashboard (kettle shape, liquid, bowl, bowl colour, gradient, wordmark font):

- Mark: kettle in the Kotlin gradient, three round drops of falling size shading from orange to red, a round bowl (C1) in a
  vertical gradient from the Scala red to a dark red. Kettle tilted 34 degrees, spout tip fixed. Internal name "G7 on L3".
- Wordmark: the word "kettle", always lower case, in Bricolage Grotesque 700, outlined (no font needed at use time). Bricolage
  is the display font the docs site already self-hosts under the SIL Open Font License, so the licence is covered.
  Space Grotesk, Helvetica Neue and system-ui were rejected (not on the site; Helvetica Neue is proprietary; system-ui is not a font).
- Rejected: gradient on the kettle alone, every other drop style, the Ink and Violet bowls (kept only as a fallback on the
  comparison page), the 500 weights, JetBrains Mono (700 was a finalist).

Open:

- Where the files go: `site/src/assets/kettle-logo.svg` (the slot `Logo.astro` already reads), favicon files, the Open Graph
  image, the README header. A PR on top of the docs-site PR (#87) or after it merges; not opened yet.
- Site title in `astro.config.mjs` should become `kettle` (lower case) so the header, tab title and search results agree.
- Body text keeps "Kettle" capitalised at the start of sentences; only the logo wordmark is lower case.

Source files (outside the repository, not committed): `~/gsd-dashboard/logo-final/` (mark SVG light, dark and adaptive;
lockup SVG with outlined text in three variants; favicon PNG 16, 32, 64, 128 in light and dark).
