# kotlinx-html evidence

Real, unmodified `org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0` (`kotlinxHtmlProbe`, system property
`kettle.kotlinxHtmlJvm.files`), derived exactly once through the production `DerivedJarAssembler` (headline
jar only; this probe has zero extra Kotlin-`@Metadata` siblings -- confirmed below).

**Headline finding.** The library's own canonical receiver-lambda tag-builder DSL -- the entire reason this
candidate was swept -- is unreachable from Scala for this derived jar, for three separate, independently
measured reasons (see "Gaps found"). Two genuine value-asserted passes were recovered by bypassing the
broken extension-function sugar entirely and calling `createHTML`/`TagConsumer`'s own plain, non-extension
members directly.

## Scope decision: headline jar only

`DerivedJarAssembler.assemble(plainJar = kotlinx-html-jvm-0.12.0.jar, classpath = siblings, ...)` runs
exactly once. Siblings resolved by the probe: `kotlin-stdlib-2.4.20.jar` (denylisted, never independently
derived), `annotations-13.0.jar` (plain Java, no `@Metadata`). Zero extra Kotlin-`@Metadata` siblings --
matches the Phase 91 research prediction exactly.

## Measured call shapes

Measured with `javap -p` directly against the cached jar before writing any Scala source.

```
public final class kotlinx.html.stream.StreamKt {
  public static final kotlinx.html.TagConsumer<java.lang.String> createHTML(boolean, boolean);
  public static kotlinx.html.TagConsumer createHTML$default(boolean, boolean, int, java.lang.Object);
}

public final class kotlinx.html.Gen_consumer_tagsKt {
  public static final <T, C extends kotlinx.html.TagConsumer<? extends T>> T html(C, java.lang.String, java.lang.String);
  public static final <T, C extends kotlinx.html.TagConsumer<? extends T>> T html(C, java.lang.String, kotlin.jvm.functions.Function1<? super kotlinx.html.HTML, kotlin.Unit>);
  public static java.lang.Object html$default(kotlinx.html.TagConsumer, java.lang.String, java.lang.String, int, java.lang.Object);
  public static java.lang.Object html$default(kotlinx.html.TagConsumer, java.lang.String, kotlin.jvm.functions.Function1, int, java.lang.Object);
  public static final <T, C extends kotlinx.html.TagConsumer<? extends T>> T body(C, java.lang.String, kotlin.jvm.functions.Function1<? super kotlinx.html.BODY, kotlin.Unit>);
  public static java.lang.Object body$default(kotlinx.html.TagConsumer, java.lang.String, kotlin.jvm.functions.Function1, int, java.lang.Object);
  public static final <T, C extends kotlinx.html.TagConsumer<? extends T>> T div(C, java.lang.String, kotlin.jvm.functions.Function1<? super kotlinx.html.DIV, kotlin.Unit>);
  public static java.lang.Object div$default(kotlinx.html.TagConsumer, java.lang.String, kotlin.jvm.functions.Function1, int, java.lang.Object);
  public static final <T, C extends kotlinx.html.TagConsumer<? extends T>> T p(C, java.lang.String, kotlin.jvm.functions.Function1<? super kotlinx.html.P, kotlin.Unit>);
  public static java.lang.Object p$default(kotlinx.html.TagConsumer, java.lang.String, kotlin.jvm.functions.Function1, int, java.lang.Object);
}

// The SAME tag names, declared AGAIN, separately, bound to a SPECIFIC container type instead of any
// TagConsumer (confirmed: this is the real root cause of the body/div collision, see Gaps found #1):
public final class kotlinx.html.Gen_tags_hKt {
  public static final void body(kotlinx.html.HTML, java.lang.String, kotlin.jvm.functions.Function1<? super kotlinx.html.BODY, kotlin.Unit>);
}
public final class kotlinx.html.Gen_tag_groupsKt {
  public static final void div(kotlinx.html.FlowContent, java.lang.String, kotlin.jvm.functions.Function1<? super kotlinx.html.DIV, kotlin.Unit>);
  public static final void p(kotlinx.html.FlowContent, java.lang.String, kotlin.jvm.functions.Function1<? super kotlinx.html.P, kotlin.Unit>);
}

public interface kotlinx.html.TagConsumer<R> {
  public abstract void onTagStart(kotlinx.html.Tag);
  public abstract void onTagContent(java.lang.CharSequence);
  public abstract void onTagEnd(kotlinx.html.Tag);
  public abstract R finalize();
}
```

## Derivation report

Verbatim header and counts, from the real `DerivedJarAssembler.assemble` run (printed before any assertion).
The full `frontEndDiagnostics`/`skipped` lists (291 and 275 entries respectively) are far larger than any
prior sweep-wave library; this evidence file quotes the header, the exact counts, and every entry whose own
declaration matches one of this smoke test's six gated call sites, rather than reproducing all ~650 lines
verbatim. The full lists are reproduced in the test run's own JUnit XML system-out
(`kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.consumer.KotlinxHtmlRealLibraryConsumerProofTest.xml`),
printed unconditionally before any assertion, per the plan's own evidence discipline.

```
Scala matrix leg: 3.9.0
lib jar: kotlinx-html-jvm-0.12.0.jar
siblings: [kotlin-stdlib-2.4.20.jar, annotations-13.0.jar]
derived jar: kotlinx-html-derived.jar

frontEndDiagnostics (291): -- overwhelmingly `extension property (has a receiver type) is not representable
  here` for the library's own huge generated `compatibility.kt`/`gen-attr-traits.kt` on*Event-handler
  attribute set (true_, false_, for_, onTouchcancel, onClick, onFocus, ... -- none of these six gated
  declarations is itself one of these diagnostics' own subject).

skipped (275): -- the vast majority are the SAME single mechanism repeated across ~130 distinct tag
  functions (a, abbr, address, ... html, body, div, p, htmlObject, htmlVar, ...): each one's own `$default`
  reduced-arity bridge, e.g.:
    kettle: expected kotlinx/html/Gen_consumer_tagsKt.html$default(Ljava/lang/Object;Ljava/lang/String;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/Object;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
    kettle: expected kotlinx/html/Gen_consumer_tagsKt.body$default(Ljava/lang/Object;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
    kettle: expected kotlinx/html/Gen_consumer_tagsKt.div$default(Ljava/lang/Object;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
    kettle: expected kotlinx/html/Gen_consumer_tagsKt.p$default(Ljava/lang/Object;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
    kettle: expected kotlinx/html/Gen_consumer_tagsKt.htmlObject$default(Ljava/lang/Object;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
    kettle: expected kotlinx/html/Gen_consumer_tagsKt.htmlVar$default(Ljava/lang/Object;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;, but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
  `createHTML` and `TagConsumer.finalize()` are CLEAN -- neither's own declaration appears anywhere in this
  list (confirmed by grep against the full 275-entry list, zero matches for either).

mapperUnsupported (85): -- includes exactly 2 entries naming `html` by its own declaration, both citing the
  project's own already-tracked default-argument category FIDELITY-01:
    function Gen-consumer-tags.html: omitting its defaulted parameter would produce the JVM signature html(Ljava/lang/Object;Ljava/lang/String;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at gen-consumer-tags.kt] [default argument; tracked as FIDELITY-01]
    function Gen-consumer-tags.html: omitting its defaulted parameter would produce the JVM signature html(Ljava/lang/Object;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at gen-consumer-tags.kt] [default argument; tracked as FIDELITY-01]
  body/div/p/htmlObject/htmlVar/createHTML/finalize do NOT carry their own mapperUnsupported entry (their gap
  is recorded only in `skipped`, confirmed above).

derived .tasty entries (251 total): includes, among others, the exact hyphenated package-object names
  measured directly (not predicted) from the derived jar itself --
  kotlinx/html/Gen-consumer-tags$package.tasty, kotlinx/html/Gen-tags-h$package.tasty,
  kotlinx/html/Gen-tag-groups$package.tasty, kotlinx/html/stream/Stream$package.tasty -- confirmed below
  (Gaps found #3) that the first three have no matching real backing `.class` entry in the derived jar; only
  `Stream$package` (sourced from the non-hyphenated `stream.kt`) does.
```

## Call-site gate

The gate test (`the real jar derives and the tag-builder smoke call sites' gate matches the measured report
exactly`) classifies all six gated declarations against the real report above and PASSES, because it asserts
the MEASURED split exactly rather than a blanket "none skipped": `createHTML` and `finalize` are confirmed
clean; `html`, `body`, `div`, `p`, `htmlObject`, `htmlVar` are confirmed to each carry their own `$default`
skip entry.

**Correction to the plan's own `must_haves.truths` assumption.** The plan assumed only second-level nested
tag calls (`body`/`div`/`p`) would be affected, with `html`, its own `classes` default, and `createHTML`'s
own defaults "all still genuinely, value-asserted reachable." Measured directly: `html`'s own `classes`
default is ALSO affected (via the same `$default`-skip mechanism, plus its own distinct FIDELITY-01
overload-collision entries), and even `html`'s FULL-arity, non-default call is unreachable for an
independent, third reason (Gaps found #2/#3 below). Only `createHTML` and `TagConsumer.finalize()` are
unaffected.

## Smoke results

6 planned assertions (floor 4 + 2 scaling, categories: `generics`, `defaultArgs`). 2 pass as real value
assertions; 4 are pinned, named gaps per the gap-pinning policy -- none fixed, per the milestone's scope
override.

| # | Probe | Expected | Actual | Result |
|---|---|---|---|---|
| 1 | `DefaultsProbe` -- `createHTML()`'s own two Boolean defaults equal the explicit `(true, false)` call, both via `TagConsumer.finalize()` | `true` | `true` | PASS |
| 2 | `TagConsumerProbe` -- `TagConsumer.onTagContent`/`finalize()` (plain interface members, no extension sugar) render real content | `true` | `true` | PASS |
| 3 | `NestedProbe` -- the nested `html { body { p { ... } } } }` receiver-lambda chain | `true\|true\|true` | compile error: cross-package `body` duplicate-toplevel-definition collision | PINNED-GAP |
| 4 | `DivProbe` -- `div`'s own `classes` default, supplied and omitted | `true\|false` | compile error: cross-package `div` duplicate-toplevel-definition collision | PINNED-GAP |
| 5 | `HtmlBlockProbe` -- `html`'s own `Function1`-taking overload, any call shape | (would exercise `classes`/block categories) | compile error: always resolves to `html`'s `(String,String)` sibling instead | PINNED-GAP |
| 6 | `HtmlStringOverloadProbe` -- `html`'s own `(String,String)` overload, the one overload Scala can select | (would render real attribute content) | compiles cleanly, then `NoClassDefFoundError` at real JVM execution | PINNED-GAP |

```
KOTLINX-HTML-E2E-1: true
KOTLINX-HTML-E2E-2: true
```

## Gaps found

All four gaps are isolated into their own `@Test` call site per the gap-pinning policy, with a tripwire
pinning the exact measured failure and a comment stating the value assertion to restore. No fix attempted
for any of them, per this milestone's scope override.

1. **Taxonomy 2 (derivation skip/refuse at a smoke-test call site), confirmed at BOTH the derivation and the
   Scala-compile layer.** Nearly every generated tag name that exists BOTH generically (bound to any
   `TagConsumer`, in `Gen_consumer_tagsKt`) AND specifically (bound to a concrete container type, in a
   per-container/per-letter facade such as `Gen_tags_hKt`/`Gen_tag_groupsKt`) is unreachable from Scala for
   TWO compounding reasons: (a) at derivation time, each one's own `$default` reduced-arity bridge is
   `skipped` ("the real `$default` method genuinely does not exist -- most likely an abstract member"),
   plausibly because `RuntimeBackingPass`'s own host-resolution is confused by the duplicate top-level name
   existing in two separate physical classes; (b) at Scala-compile time, dotty's own TASTY unpickler refuses
   to merge the two same-named top-level declarations from the two separate `$package` units the moment
   either name is referenced at all -- independent of which overload would actually apply, confirmed
   identically for `body` (`NestedProbe`) and `div` (`DivProbe`):
   ```
   -- [E008] Not Found Error: .../NestedProbe.scala:7:8
   value body is not a member of kotlinx.html.HTML.
   Extension methods were tried, but the search failed with:
       Toplevel definition body is defined in
         .../kotlinx-html-derived.jar(kotlinx/html/Gen-tags-h$package.tasty)
       and also in
         .../kotlinx-html-derived.jar(kotlinx/html/Gen-consumer-tags$package.tasty)
       One of these files should be removed from the classpath.
   ```
   (and the identical shape for `div`, naming `Gen-tag-groups$package.tasty`/`Gen-consumer-tags$package.tasty`).
2. **Taxonomy 2 (silent derivation skip, no mapperUnsupported narrative).** `html` itself has no duplicate
   SIBLING name elsewhere, but has TWO overloads of its own sharing the identical leading defaulted `classes`
   parameter (`html(classes,xml: String)` / `html(classes,block: Function1)`). The derivation report's own
   `mapperUnsupported` list explicitly names this, under the project's own already-tracked FIDELITY-01
   category (quoted verbatim above). Measured at the Scala-compile layer (`HtmlBlockProbe`): a call supplying
   a block -- with `classes` present, omitted, or the block entirely empty -- always resolves against the
   `(String,String)` sibling instead, reporting `Found: HTML => Unit; Required: String` at the block's own
   position, for every tested call shape including full, non-default arity.
3. **Taxonomy 3 (compiles but throws at runtime).** The ONE `html` overload a Scala call CAN actually select
   -- `html(classes: String, xml: String)` -- compiles cleanly under `-Werror` but throws at real JVM
   execution (`HtmlStringOverloadProbe`):
   ```
   java.lang.NoClassDefFoundError: kotlinx/html/Gen$minusconsumer$minustags$package$
   Caused by: java.lang.ClassNotFoundException: kotlinx.html.Gen$minusconsumer$minustags$package$
   ```
   The derived package-object backing class for this facade is named from the Kotlin source file's own
   literal, un-sanitized name (`gen-consumer-tags.kt`), Scala-escaped as
   `Gen$minusconsumer$minustags$package$` -- which has no real backing `.class` entry in the derived jar at
   all. The real JVM facade class (confirmed via `javap`) is `Gen_consumer_tagsKt`, using Kotlin's own
   hyphen-to-underscore file-name sanitization rule. `createHTML` (sourced from the non-hyphenated
   `stream.kt`) is unaffected -- confirmed by `DefaultsProbe`'s own pass.

No fix was attempted for any of the three mechanisms above, per this milestone's scope override.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| kotlinx-html | PARTIAL | 6 planned, 2/6 passed (+4 pinned gap tripwires) | generics, defaultArgs | 275 skipped, 85 mapperUnsupported | 6/6 gated declarations checked; 4 of 6 (html, body, div, p -- plus htmlObject/htmlVar, not separately smoke-tested) confirmed present in skipped/mapperUnsupported; 2 of 6 (createHTML, finalize) confirmed clean | 3 (duplicate-toplevel-definition collision: taxonomy 2; html's own Function1-overload loss: taxonomy 2; hyphenated-facade NoClassDefFoundError: taxonomy 3) | kotlin-stdlib-2.4.20.jar (denylisted); annotations-13.0.jar (plain Java, no `@Metadata`) |

KOTLINX-HTML-VERDICT: PARTIAL
