# 236-06 Summary
SCRATCH=/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad
Measured ref: origin/main 89a371a63 (contains #259 and #266, both MERGED). PR: https://github.com/halotukozak-com/kettle/pull/267 head 8f727ca35 (docs-only, one row in docs/guide/feature-parity.md).
Census (copy of measure-arrow.sh, output in /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p236-06/runs/arrow-failures-<leg>.json), one leg per run, -PscalaTestVersion: 3.3.9, 3.9.0, 3.10.1.
Before = arrow-failures-207-05.json (35f4d7ae2). Totals before/after on all 3 legs: emitted 317/317, refused 81/81, failed 0/0; causes identical (annotation-class 18, reified 70, value-class 2, sealed-child 6, unresolved-supertype-classifier 6, default-arg 3, runtime-backing-skip 4).
Only lane diff: build-tool lanes (gradle/sbt/mill x arrow-core, arrow-fx-coroutines) measured=false before, measured=true (all ok) after, on 3.3.9 run; no 429 seen.
arrow-collectors whole-surface SCALACSUM (members ok failed unreferenced): 3.3.9 79 46 2 31; 3.9.0 79 48 0 31; 3.10.1 79 48 0 31. Spike baseline: typer error / backend assert, 3.3.9 48 of 79 failed.
ArrowCollectorsObjectTypeTest 2/2 on each leg. Census arrow-collectors lane: emitted 9, refused 0, failed 0.
Not verified: javap of the four emitted facade methods, UnsupportedFeature.kt diff, fixtures git log (not run); docs checks beyond CI; PR CI only CodeRabbit reported (path filter skips the rest).
