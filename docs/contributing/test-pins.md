# Pinned known gaps in tests

A pin is a test that locks behaviour which is not the target: a refusal Kettle means to lift, a workaround, a
run-time failure that should be fixed. Intended negatives (a JVM name collision, a visibility rule) are not
pins. Every pin carries one greppable marker so the open gaps can be listed and counted.

## Marker

```
KNOWN-GAP: <reason>; flips when <condition>
```

- `reason` says what the test locks and why it is not the target.
- `condition` says what change makes the assertion wrong, so the test is updated or deleted.

## Where it goes

- Fixture folder: in `setup.properties`, `knownGapReason=<reason>; flips when <condition>`. A malformed value
  (no `; flips when `) fails the fixture parser. A description that claims a gap (`gap -- ...`,
  `known limitation ...`) without the key fails `ConsumerFixtureKnownGapTest` and `PluginDeriveFixtureKnownGapTest`.
- Test source (Kotlin or Scala): a `// KNOWN-GAP: ...` comment on the line above the test's annotations.

## List the open pins

```
git grep -nE 'KNOWN-GAP:|^knownGapReason=' -- '*.kt' '*.scala' '*setup.properties'
```

## Guard

`.github/scripts/check_known_gaps.py` runs in the `lint` job. It fails on a `@Disabled`/`@Ignore` without a marker on the
line above its annotations, on a marker without `; flips when `, and on a pin count above the ceiling in
`.github/known-gaps-budget.txt`. The count may only go down: when a fix removes pins, lower the number in the same
change. A budget above the real count fails the guard too, so the ceiling always equals the count. The script carries an allow-list for files whose `@Disabled` tests are exempt from the marker rule; it is empty, and an entry whose file no longer has a `@Disabled` is reported as stale.

## Upstream gaps

A gap that only an upstream project can fix (a bug in the Scala 3 compiler, say) is counted apart from our own work.
It uses a different marker, which must name the upstream issue URL:

```
KNOWN-GAP-UPSTREAM: <reason>; flips when <condition>; https://github.com/<org>/<repo>/issues/<n>
```

In a fixture the key is `knownGapUpstreamReason=`. The guard counts these pins against their own ceiling in
`.github/known-gaps-upstream-budget.txt`, with the same only-goes-down rule, and fails on one that names no issue URL.
