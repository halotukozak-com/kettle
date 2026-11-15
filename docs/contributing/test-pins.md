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
