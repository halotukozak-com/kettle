# Pinned known gaps in tests

A pin is a test that locks behaviour which is not the target: a refusal Kettle means to lift, a workaround, a
run-time failure that should be fixed. Intended negatives (a JVM name collision, a visibility rule) are not
pins. The repository holds no pins of its own: a behaviour that is not the target is fixed in the same change or
filed as an issue, and a test is not parked behind `@Disabled` or a `KNOWN-GAP:` comment. The detekt
`ForbiddenComment` rule rejects a `KNOWN-GAP` comment other than the upstream one below.

A fixture folder still accepts `knownGapReason=<reason>; flips when <condition>` in `setup.properties`; a value
without `; flips when ` fails the fixture parser, and a description that claims a gap (`gap -- ...`,
`known limitation ...`) without the key fails `ConsumerFixtureKnownGapTest` and `PluginDeriveFixtureKnownGapTest`.

A test that checks many cases at once may keep a known-failures file instead: a list of causes, each naming its
GitHub issue, in which a new miss and a vanished entry both fail (`interactionMatrix/known-failures.txt`,
`tasty-member-known-failures.txt`). It lists no individual member, and its entry is deleted when the issue is fixed.

## List the upstream pins

```
git grep -nE 'KNOWN-GAP-UPSTREAM:|^knownGapUpstreamReason=' -- '*.kt' '*.scala' '*setup.properties'
```

## Upstream gaps

A gap that only an upstream project can fix (a bug in the Scala 3 compiler, say) is the one kind of pin the repository
keeps. It uses its own marker, which must name the upstream issue URL:

```
KNOWN-GAP-UPSTREAM: <reason>; flips when <condition>; https://github.com/<org>/<repo>/issues/<n>
```

In a fixture the key is `knownGapUpstreamReason=`. `.github/scripts/check_known_gaps.py` runs in the `lint` job and fails
on an upstream pin that lacks `; flips when ` or an issue URL. 