# Totals reconciliation (cause 11)

Source: `~/gsd-dashboard/arrow-failures.json` (schema v2), verified by arithmetic over its lanes.

| Figure | Emitted / refused | What it covers |
|--------|-------------------|----------------|
| 206-05 report | 239 / 122 | Consumer lanes only. This is the dashboard's counted total, which skips the plugin-source lane |
| 206-06 report | 278 / 172 | Arithmetic sum over every lane that has a summary, including the plugin-source lane |
| Difference | 39 / 50 | The plugin-source lane alone (278-239 = 39, 172-122 = 50) |

Conclusion: the two reports do not disagree on any member. They count different lane sets. The recommended headline is the consumer-only 239 / 122, since it is the number the dashboard ratchet and the census list use. The plugin-source 39 / 50 is reported next to it and, after plan 235-01, the two optics plugin jars appear as informational lanes outside both totals.

Plan 235-08 recomputes both figures by script from the regenerated JSON and records any member whose lane changed. Nothing here was re-measured after the change of counting; the figures are from the files as they stood when this plan was written.
