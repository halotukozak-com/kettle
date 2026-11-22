# 225-01b summary

Q7 and Q8 measured by real runs (leg 3.10.1, worktree `.claude/worktrees/typeof-q7`, branch `measure/typeof-plugin-q7`, unpushed, no commits, `git status` clean; all scratch fixtures, the println in `ReifiedMarkerScan.kt` and the scratch testkit source set removed).
- Q7 (a) direct typeOf: SUPPORTED-BY-IR-EXTENSION. Q7 (b) delegation: SUPPORTED-BY-IR-EXTENSION for a same-module callee, JAR-MODE-ONLY for a jar callee (not run through the plugin with a real jar callee). Q7 (c) crossinline suspend lambda: JAR-MODE-ONLY. On unfixed main both plugin and jar modes drop all of them (Scala: Not found; plugin: located `[reified type parameter]` warning).
- Q8 ROUTE A PASS (hand-written KSerializer, real testApplication request resolved a `@Resource` class, 200 OK). B, C NOT-RUN. Chosen: A. Q8 GO.
Details, logs and consequences for 225-06..08: 225-01b-MEASUREMENT.md; evidence copied to 225-01-probe/. SCRATCH: /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad
