# Deferred items — Phase 55

## STATE.md frontmatter fails strict YAML parsing — pre-existing, not caused by 55-02

`55-02-PLAN.md`'s Task 3 step 3 asks to confirm STATE.md's frontmatter still parses after this plan's
hand-edits, via:

```
python3 -c "import yaml,sys; yaml.safe_load(open('.planning/STATE.md').read().split('---')[1])"
```

This command exits non-zero, both AFTER this plan's edits and, confirmed by checking out the committed HEAD
from immediately before this plan's Task 3 edits (`git show aa58e4f0:.planning/STATE.md`), BEFORE them too.
The failure is unrelated to anything Task 3 touched (`milestone_name:`, the leading `status:` paragraph, the
`progress:` block, `## Current Position`, `### Blockers/Concerns`).

**Root cause:** the `stopped_at:` frontmatter key (first introduced around Phase 49, 2026-09-23, `git log -p`
confirms it predates this plan by six phases) is an UNQUOTED, multi-line plain YAML scalar. Plain YAML
scalars cannot contain a `: ` (colon-space) sequence, because that syntax is reserved for mapping keys. The
`stopped_at:` value's historical narrative text contains ordinary English sentences with colons followed by a
space (e.g. "...not the milestone: v1.7 now has one phase closed..."), which a strict YAML parser reads as an
attempted nested mapping key and rejects with `mapping values are not allowed here`.

**Why this plan does not fix it:** fixing it properly would mean wrapping the entire `stopped_at:` value (and
checking every OTHER unquoted multi-line key in the same frontmatter block, e.g. `last_activity:`) in a
quoted YAML scalar and escaping every embedded `"` throughout hundreds of lines of accumulated historical
narrative spanning v1.5, v1.6, and v1.7 — a large, mechanical, high-risk rewrite of content this plan did not
author and has no mandate to rewrite. It is out of this closing plan's own narrow scope (Task 3 names four
specific edits: `milestone_name`, a new leading `status` paragraph, the `progress` block, and `## Current
Position`/`### Blockers/Concerns`), and no phase from 49 through 54 attempted or was asked to fix it either.

**Verified non-regression:** this plan's own additions to the `status:` field contain zero raw (un-escaped)
`"` characters, so they do not change the pre-existing quote balance of that field. `milestone_name:` (a
single-line, unquoted plain scalar with no colons in its own value) parses cleanly in isolation. The failure
is confined entirely to the pre-existing `stopped_at:`/`last_activity:` narrative blob.

**Recommendation:** a future doc-hygiene phase (or `/gsd:audit-milestone` itself) should either quote
`stopped_at:`/`last_activity:` properly, or replace the informal "growing narrative string" frontmatter
convention with a structured field + a separate Markdown body section, so the frontmatter round-trips through
a real YAML parser. Not fixed here.
