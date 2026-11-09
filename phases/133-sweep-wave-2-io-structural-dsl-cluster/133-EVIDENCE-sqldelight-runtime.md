# sqldelight runtime-jvm evidence

Library: `app.cash.sqldelight:runtime-jvm:2.4.1` (headline jar `runtime-jvm-2.4.1.jar`, selected by exact filename).
Test: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/SqldelightRuntimeRealLibraryConsumerProofTest.kt`.
Scala leg: 3.9.0 (single leg; `kettleScalaLtsVersion` == `kettleScalaLatestVersion`).
All Gradle runs: detached worktree at HEAD `57ad9676`, `--rerun`, JUnit XML cited per run.

## Measured call shapes

`javap -p` re-run 2026-11-09 against
`~/.gradle/caches/modules-2/files-2.1/app.cash.sqldelight/runtime-jvm/2.4.1/ca2286f676b8a70bac0d71e7b7a95a89dfa4a859/runtime-jvm-2.4.1.jar`.
Counts confirmed: `SqlDriver` 7 own abstract + inherited `Closeable.close()` = 8; `SqlCursor` 6; `Query` 2 own
abstract + `ExecutableQuery.execute` = 3 overrides.

```
public interface app.cash.sqldelight.db.SqlDriver extends java.io.Closeable {
  public abstract <R> app.cash.sqldelight.db.QueryResult<R> executeQuery(java.lang.Integer, java.lang.String, kotlin.jvm.functions.Function1<? super app.cash.sqldelight.db.SqlCursor, ? extends app.cash.sqldelight.db.QueryResult<R>>, int, kotlin.jvm.functions.Function1<? super app.cash.sqldelight.db.SqlPreparedStatement, kotlin.Unit>);
  public abstract app.cash.sqldelight.db.QueryResult<java.lang.Long> execute(java.lang.Integer, java.lang.String, int, kotlin.jvm.functions.Function1<? super app.cash.sqldelight.db.SqlPreparedStatement, kotlin.Unit>);
  public abstract app.cash.sqldelight.db.QueryResult<app.cash.sqldelight.Transacter$Transaction> newTransaction();
  public abstract app.cash.sqldelight.Transacter$Transaction currentTransaction();
  public abstract void addListener(java.lang.String[], app.cash.sqldelight.Query$Listener);
  public abstract void removeListener(java.lang.String[], app.cash.sqldelight.Query$Listener);
  public abstract void notifyListeners(java.lang.String...);
}
public interface app.cash.sqldelight.db.SqlCursor {
  public abstract app.cash.sqldelight.db.QueryResult<java.lang.Boolean> next();
  public abstract java.lang.String getString(int);
  public abstract java.lang.Long getLong(int);
  public abstract byte[] getBytes(int);
  public abstract java.lang.Double getDouble(int);
  public abstract java.lang.Boolean getBoolean(int);
}
public abstract class app.cash.sqldelight.ExecutableQuery<RowType> {
  public app.cash.sqldelight.ExecutableQuery(kotlin.jvm.functions.Function1<? super app.cash.sqldelight.db.SqlCursor, ? extends RowType>);
  public final kotlin.jvm.functions.Function1<app.cash.sqldelight.db.SqlCursor, RowType> getMapper();
  public abstract <R> app.cash.sqldelight.db.QueryResult<R> execute(kotlin.jvm.functions.Function1<? super app.cash.sqldelight.db.SqlCursor, ? extends app.cash.sqldelight.db.QueryResult<R>>);
  public final java.util.List<RowType> executeAsList();
  public final RowType executeAsOne();
  public final RowType executeAsOneOrNull();
}
public abstract class app.cash.sqldelight.Query<RowType> extends app.cash.sqldelight.ExecutableQuery<RowType> {
  public app.cash.sqldelight.Query(kotlin.jvm.functions.Function1<? super app.cash.sqldelight.db.SqlCursor, ? extends RowType>);
  public abstract void addListener(app.cash.sqldelight.Query$Listener);
  public abstract void removeListener(app.cash.sqldelight.Query$Listener);
}
public interface app.cash.sqldelight.db.QueryResult<T> {
  public static final app.cash.sqldelight.db.QueryResult$Companion Companion;
  public abstract T getValue();
  public abstract java.lang.Object await(kotlin.coroutines.Continuation<? super T>);
}
public final class app.cash.sqldelight.db.QueryResult$Value<T> implements app.cash.sqldelight.db.QueryResult<T> {
  public T getValue();
  private app.cash.sqldelight.db.QueryResult$Value(java.lang.Object);      // PRIVATE boxing ctor
  public static <T> java.lang.Object constructor-impl(T);
  public static final app.cash.sqldelight.db.QueryResult$Value box-impl(java.lang.Object);
  public final java.lang.Object unbox-impl();
  ... (await-impl/toString-impl/hashCode-impl/equals-impl/equals-impl0)
}
public final class app.cash.sqldelight.EnumColumnAdapter<T extends java.lang.Enum<T>> implements app.cash.sqldelight.ColumnAdapter<T, java.lang.String> {
  public app.cash.sqldelight.EnumColumnAdapter(T[]);
  public T decode(java.lang.String);
  public java.lang.String encode(T);
  public java.lang.Object decode(java.lang.Object);   // bridge
  public java.lang.Object encode(java.lang.Object);   // bridge
}
```

Additional measured facts:
- `SqlDriver.addListener`/`removeListener` are a Kotlin `vararg queryKeys` that is NOT the last parameter
  (Kotlin metadata says vararg; the JVM descriptor is a plain `String[]` with no `ACC_VARARGS`).
- The jar also carries `app/cash/sqldelight/EnumColumnAdapterKt.class` -- a top-level
  `inline fun <reified T : Enum<T>> EnumColumnAdapter()` factory, distinct from the class constructor.
- `QueryResult$Value`'s own boxing constructor is private in the plain jar; the only public entry points are
  the static `constructor-impl`/`box-impl`.

## Derivation report

Verbatim from the Task 1 run's JUnit XML `system-out` (`TEST-dev.kettle.testkit.consumer.SqldelightRuntimeRealLibraryConsumerProofTest.xml`):

```
[SqldelightRuntimeRealLibraryConsumerProofTest] Scala matrix leg: 3.9.0
[SqldelightRuntimeRealLibraryConsumerProofTest] lib jar: /Users/bartlomiejkozak/.gradle/caches/modules-2/files-2.1/app.cash.sqldelight/runtime-jvm/2.4.1/ca2286f676b8a70bac0d71e7b7a95a89dfa4a859/runtime-jvm-2.4.1.jar
[SqldelightRuntimeRealLibraryConsumerProofTest] siblings: [/Users/bartlomiejkozak/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.5.0-Beta2/52dead84884dec9e445c353759d08cc2ccf496fd/kotlin-stdlib-2.5.0-Beta2.jar, /Users/bartlomiejkozak/.gradle/caches/modules-2/files-2.1/org.jetbrains/annotations/13.0/919f0dfe192fb4e063e7dacadee7f8bb9a2672a9/annotations-13.0.jar]
[SqldelightRuntimeRealLibraryConsumerProofTest] derived jar: /var/folders/09/pbm5hfrs7nv_rrjgm6rt3ws40000gn/T/junit-15800012745255145327/sqldelight-runtime-derived.jar
[SqldelightRuntimeRealLibraryConsumerProofTest] frontEndDiagnostics (1):
  MetadataDiagnostic(subject=kotlin/Throwable, reason=unresolved supertype classifier on the classpath, location=Transacter.kt)
[SqldelightRuntimeRealLibraryConsumerProofTest] skipped (0):
[SqldelightRuntimeRealLibraryConsumerProofTest] mapperUnsupported (11):
  function EnumColumnAdapter.EnumColumnAdapter: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at EnumColumnAdapter.kt] [reified type parameter; tracked as FUTURE-01]
  function app.cash.sqldelight.SuspendingTransacter.transactionWithResult: is a suspend function AND has a default-valued parameter; the interaction between the trailing Continuation parameter and kotlinc's own $default overload synthesis has not been measured against a real fixture -- refusing rather than emitting an unverified shape [at Transacter.kt] [suspend function with a default-valued parameter; tracked as SUSPEND-02]
  function app.cash.sqldelight.SuspendingTransacter.transaction: is a suspend function AND has a default-valued parameter; the interaction between the trailing Continuation parameter and kotlinc's own $default overload synthesis has not been measured against a real fixture -- refusing rather than emitting an unverified shape [at Transacter.kt] [suspend function with a default-valued parameter; tracked as SUSPEND-02]
  class app.cash.sqldelight.db.Value: declares its own type parameter(s); a generic @JvmInline value class's box/unbox ABI is not yet representable [at QueryResult.kt] [@JvmInline value class; tracked as FUTURE-05]
  class app.cash.sqldelight.db.AsyncValue: declares its own type parameter(s); a generic @JvmInline value class's box/unbox ABI is not yet representable [at QueryResult.kt] [@JvmInline value class; tracked as FUTURE-05]
  sealed interface app.cash.sqldelight.db.QueryResult: its subclass(es) app.cash.sqldelight.db.QueryResult.AsyncValue, app.cash.sqldelight.db.QueryResult.Value are declared inside another class body, which Kettle does not emit; it is emitted as an ordinary open type instead, so Scala 3 exhaustiveness checking will not apply to it [at QueryResult.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
  property app.cash.sqldelight.db.Companion.Unit: app.cash.sqldelight.db.QueryResult.Value is a @JvmInline value class declaring its own type parameter(s); its box/unbox ABI is not yet representable [at QueryResult.kt] [@JvmInline value class; tracked as FUTURE-05]
  function app.cash.sqldelight.db.SqlDriver.addListener: its vararg parameter 'queryKeys' is not the last parameter; Scala 3 requires a repeated parameter to be last in its clause [at SqlDriver.kt] [unsupported construct; tracked as v1 representability limit]
  function app.cash.sqldelight.db.SqlDriver.removeListener: its vararg parameter 'queryKeys' is not the last parameter; Scala 3 requires a repeated parameter to be last in its clause [at SqlDriver.kt] [unsupported construct; tracked as v1 representability limit]
  function app.cash.sqldelight.logs.LogSqliteDriver.addListener: its vararg parameter 'queryKeys' is not the last parameter; Scala 3 requires a repeated parameter to be last in its clause [at LogSqliteDriver.kt] [unsupported construct; tracked as v1 representability limit]
  function app.cash.sqldelight.logs.LogSqliteDriver.removeListener: its vararg parameter 'queryKeys' is not the last parameter; Scala 3 requires a repeated parameter to be last in its clause [at LogSqliteDriver.kt] [unsupported construct; tracked as v1 representability limit]
[SqldelightRuntimeRealLibraryConsumerProofTest] derived .tasty entries: [app/cash/sqldelight/BaseTransacterImpl.tasty, app/cash/sqldelight/ColumnAdapter.tasty, app/cash/sqldelight/EnumColumnAdapter.tasty, app/cash/sqldelight/ExecutableQuery.tasty, app/cash/sqldelight/Query.tasty, app/cash/sqldelight/SuspendingTransacter.tasty, app/cash/sqldelight/SuspendingTransacterImpl.tasty, app/cash/sqldelight/SuspendingTransactionWithReturn.tasty, app/cash/sqldelight/SuspendingTransactionWithoutReturn.tasty, app/cash/sqldelight/Transacter.tasty, app/cash/sqldelight/TransacterBase.tasty, app/cash/sqldelight/TransacterImpl.tasty, app/cash/sqldelight/TransactionCallbacks.tasty, app/cash/sqldelight/TransactionWithReturn.tasty, app/cash/sqldelight/TransactionWithoutReturn.tasty, app/cash/sqldelight/db/AfterVersion.tasty, app/cash/sqldelight/db/Closeable$package.tasty, app/cash/sqldelight/db/OptimisticLockException.tasty, app/cash/sqldelight/db/QueryResult.tasty, app/cash/sqldelight/db/SqlCursor.tasty, app/cash/sqldelight/db/SqlDriver.tasty, app/cash/sqldelight/db/SqlPreparedStatement.tasty, app/cash/sqldelight/db/SqlSchema.tasty, app/cash/sqldelight/internal/CurrentThreadId$package.tasty, app/cash/sqldelight/logs/LogSqliteDriver.tasty, app/cash/sqldelight/logs/StatementParameterInterceptor.tasty]

SQLDELIGHT-RUNTIME-SKIPPED: 0
SQLDELIGHT-RUNTIME-UNSUPPORTED: 11
```

No whole-jar abort (taxonomy 1 not hit). Underived siblings (measured): `kotlin-stdlib-2.5.0-Beta2.jar`
(denylisted stdlib) and `annotations-13.0.jar` (plain Java, no `@Metadata`) -- zero extra Kotlin-`@Metadata`
siblings, matching `131-ACCEPTANCE-TEMPLATE.md`. No `.tasty` unit exists for `QueryResult$Value` or
`QueryResult$AsyncValue`.

## Call-site gate

`the real jar derives and none of the smoke call sites is skipped or refused` matches the forbidden list on
the mapper's structured `declarationName` (dotted owner.member) and on `MetadataDiagnostic.subject`, not on
the rendered text: a rendered `UnsupportedFeature` line starts with its declaration KIND (`function`,
`class`), so the Exposed-template's `declarationNameOf(render())` comparison would only ever compare against
`function`/`class` and pass vacuously. Harness-authoring correction, not an engine change.

| Declaration (as the mapper names it) | In skipped / mapperUnsupported / frontEndDiagnostics? |
|---|---|
| `app.cash.sqldelight.EnumColumnAdapter` (+ `.decode`, `.encode`) | no |
| `app.cash.sqldelight.db.QueryResult` (+ `.getValue`) | no (sealed-ness downgraded to open, SEALED-01 -- not a call-site refusal) |
| `app.cash.sqldelight.db.SqlDriver` (+ `.executeQuery`, `.notifyListeners`, `.currentTransaction`) | no |
| `app.cash.sqldelight.db.SqlCursor` (+ `.getString`) | no |
| `app.cash.sqldelight.ExecutableQuery` (+ `.executeAsOne`) | no |
| `app.cash.sqldelight.Query` (+ `.execute`, `.addListener`, `.removeListener`) | no |
| `app.cash.sqldelight.db.Value` (= `QueryResult.Value`) | **YES -- FUTURE-05, pinned** |
| `app.cash.sqldelight.db.SqlDriver.addListener` / `.removeListener` | **YES -- non-last vararg, pinned** |

The three pinned refusals are asserted to still fire (tripwires). Their consequences are measured in the
smoke sections below: `QueryResult.Value` blocks the lower-risk floor's value-class probe; the two listener
refusals bear on whether a Scala class can implement the full `SqlDriver` interface.

`EnumColumnAdapter.EnumColumnAdapter` (the reified top-level factory in `EnumColumnAdapterKt`) is refused,
but no probe calls it -- the probes use the class constructor directly.

## Smoke results (lower-risk floor)

Run: `--rerun`, JUnit XML `tests="3" failures="0" errors="0"` (timestamp `2026-11-09T15:15:37.237Z`).
Classpath: derived jar + `kotlin-stdlib-2.5.0-Beta2.jar` + `annotations-13.0.jar`; `-Werror`.

| Probe | Expected | Actual | Result (PASS / PINNED-GAP) |
|---|---|---|---|
| `new EnumColumnAdapter[Suit](Array(Hearts, Spades)).encode(Suit.Hearts)` | `Hearts` | `Hearts` | PASS |
| `adapter.decode("Spades").name()` | `Spades` | `Spades` | PASS |
| `QueryResult.Value[Int](42).getValue()` | `42` | does not compile: `value Value is not a member of object app.cash.sqldelight.db.QueryResult` | PINNED-GAP |
| `QueryResult.Value[String]("ok").getValue()` | `ok` | does not compile: same error | PINNED-GAP |

`Suit` is a Scala 3 `enum Suit extends java.lang.Enum[Suit]`, satisfying `T extends Enum<T>`; it is pure
Scala and never derived. The EnumColumnAdapter probe exercises `generics` (`EnumColumnAdapter<T : Enum<T>>`)
and `enum` (the bound + a real enum constant array).

## Gaps found (lower-risk floor)

- **Taxonomy 2 -- `app.cash.sqldelight.db.QueryResult.Value` (reported as `app.cash.sqldelight.db.Value`)**:
  derivation refuses it (`class app.cash.sqldelight.db.Value: declares its own type parameter(s); a generic
  @JvmInline value class's box/unbox ABI is not yet representable [at QueryResult.kt] [@JvmInline value class;
  tracked as FUTURE-05]`); no `.tasty` unit is emitted for it, so the consumer compile fails with
  `value Value is not a member of object app.cash.sqldelight.db.QueryResult`. Mechanism: the existing
  value-class support covers non-generic value classes (including ones used at generic positions), not a
  value class that declares its own type parameter. Unexpected relative to the plan's "already proven"
  framing -- the prior proof (`ValueClassConsumerProofTest`) only covers non-generic value classes. Not fixed
  (scope override). The same refusal also takes out `QueryResult.AsyncValue` and the `QueryResult.Unit`
  companion property.

## Smoke results (interface-stub direction)

Run: `--rerun`, JUnit XML for the whole file `tests="7" failures="0" errors="0"` (timestamp
`2026-11-09T15:20:48.662Z`). Compile and run classpaths add kettle-runtime's own jar, because the derived
`QueryResult.await` signature returns `T | dev.kettle.runtime.CoroutineSuspended` (same wiring as
`ArrowConsumerProofTest`).

**Compile outcome: the full stub set compiles under `-Werror`.** That set is a `SqlCursor` (all 6 members), a
`SqlDriver` (every member the derived trait declares: `executeQuery[R]`, `execute`, `newTransaction`,
`currentTransaction`, `notifyListeners(String*)`, inherited `close`), a `Query[String]` (`execute[R]`,
`addListener`, `removeListener`), and a minimal `QueryResult[T]` (`value`, suspend `await`). The derived
shapes it had to match, measured through the compiler's own errors (authoring fixes, not engine changes):
- Kotlin function types appear as the invariant `kotlin.jvm.functions.Function1[SqlCursor, QueryResult[R]]`,
  not Scala function types and not wildcarded. A Scala lambda SAM-converts into them; a Scala `Function1`
  value does not.
- `Unit`/`Long`/`Boolean` type arguments are Scala's (`Function1[SqlPreparedStatement, Unit]`,
  `QueryResult[Long]`, `QueryResult[Boolean]`), while nullable boxed returns stay `java.lang.Long`/
  `java.lang.Double`/`java.lang.Boolean`.
- `QueryResult`'s Kotlin `val value: T` is a Scala `val value` (`override def getValue()` "overrides nothing";
  `override def value` "needs to be a stable, immutable value").
- `QueryResult.await` is `def await()(using kotlin.coroutines.Continuation[T]): T | dev.kettle.runtime.CoroutineSuspended`.
- `SqlDriver.addListener`/`removeListener` are absent from the derived trait (refused), so the stub declares
  them as plain methods. Their JVM descriptors `(String[], Query$Listener)` do match the real interface.

| Probe | Expected | Actual | Result (PASS / PINNED-GAP) |
|---|---|---|---|
| `(driver: SqlDriver).currentTransaction()` on the stub | `null` | `null` | PASS |
| `(driver: SqlDriver).close()` (inherited `Closeable`), stub flag read back | `true` | `true` | PASS |
| `(driver: SqlDriver).notifyListeners("a", "b")`, stub buffer read back | `a,b` | `java.lang.NoSuchMethodError: 'void app.cash.sqldelight.db.SqlDriver.notifyListeners(scala.collection.immutable.Seq)'`; the stub's override compiled to `notifyListeners(scala.collection.immutable.Seq)` only (measured by reflection) | PINNED-GAP |
| `new HelloQuery(driver).executeAsOne()` mapped value | `hello` | `java.lang.NoSuchMethodError: 'void app.cash.sqldelight.db.QueryResult.$init$(app.cash.sqldelight.db.QueryResult)'` at `Canned.<init>` | PINNED-GAP |
| precision sub-probe: `driver.addListener(Array("k"), null)` through `SqlDriver` | (not a value assertion) | does not compile: `value addListener is not a member of app.cash.sqldelight.db.SqlDriver` | PINNED (tripwire) |

What the `executeAsOne` stack proves before the failure: real cross-boundary dispatch works in both
directions for non-vararg members, including the generic ones. Kotlin's `ExecutableQuery.executeAsOne`
calls Kotlin's `executeAsOneOrNull`, which calls our Scala `HelloQuery.execute[R]` override. That calls our
`StubDriver.executeQuery[R]` through the `SqlDriver` interface type, which calls Kotlin's own mapper lambda
(`executeAsOneOrNull$lambda$0`), which calls our `CannedCursor.next()`. The run dies at `new Canned` (the
consumer's own `QueryResult` implementation):

```
java.lang.NoSuchMethodError: 'void app.cash.sqldelight.db.QueryResult.$init$(app.cash.sqldelight.db.QueryResult)'
    at kettle.consumer.sqldelight.Canned.<init>(InterfaceStubs.scala:6)
    at kettle.consumer.sqldelight.CannedCursor.next(InterfaceStubs.scala:15)
    at app.cash.sqldelight.ExecutableQuery.executeAsOneOrNull$lambda$0(Unknown Source)
    at kettle.consumer.sqldelight.StubDriver.executeQuery(InterfaceStubs.scala:31)
    at kettle.consumer.sqldelight.HelloQuery.execute(InterfaceStubs.scala:47)
    at app.cash.sqldelight.ExecutableQuery.executeAsOneOrNull(Unknown Source)
    at app.cash.sqldelight.ExecutableQuery.executeAsOne(Unknown Source)
    at kettle.consumer.sqldelight.QueryStubProbe$.run(QueryStubProbe.scala:4)
```

## Gaps found (interface-stub direction)

- **Taxonomy 3 -- `app.cash.sqldelight.db.QueryResult` implemented from Scala (abstract property `value`)**:
  compiles under `-Werror`, then throws
  `java.lang.NoSuchMethodError: 'void app.cash.sqldelight.db.QueryResult.$init$(app.cash.sqldelight.db.QueryResult)'`
  at construction. `javap -p -c` on the consumer's compiled `Canned` shows an `invokestatic QueryResult.$init$`,
  a trait setter `app$cash$sqldelight$db$QueryResult$_setter_$value_$eq`, and a `value()` accessor with no
  `getValue()`. Mechanism hypothesis: the Kotlin interface's abstract `val value: T` is pickled as a concrete
  Scala trait `val` (not a deferred, getter-named member), so dotc treats `QueryResult` as a trait needing
  initialization. A real Kotlin interface has no `$init$`, and even past that, Kotlin's `getValue()` call
  would find no implementation. Consequence: no Scala class can implement `QueryResult`, so with
  `QueryResult.Value` also refused, a Scala `SqlCursor.next()` can never return a result and the `Query`
  mapper idiom cannot complete. No fix attempted.
- **Taxonomy 3 -- `app.cash.sqldelight.db.SqlDriver.notifyListeners` (real Kotlin vararg, `ACC_VARARGS`) on an
  interface**: compiles, then the call through the interface throws
  `java.lang.NoSuchMethodError: 'void app.cash.sqldelight.db.SqlDriver.notifyListeners(scala.collection.immutable.Seq)'`,
  and the Scala override itself erases to `notifyListeners(scala.collection.immutable.Seq)` (reflection on
  the compiled stub), so the real `notifyListeners(String[])` stays unimplemented. Mechanism hypothesis: the
  derived trait declares the parameter as a plain Scala repeated parameter, not a Java-varargs (array)
  repeated parameter, and an interface has no runtime-backing forwarder to bridge `Seq` to `String[]`.
  Calling a vararg on a concrete derived class (the Okio case) is a different path; this gap is specific to
  overriding/calling an abstract interface vararg. No fix attempted.
- **Taxonomy 2 -- `app.cash.sqldelight.db.SqlDriver.addListener` / `.removeListener`**: refused at derivation
  (`its vararg parameter 'queryKeys' is not the last parameter; Scala 3 requires a repeated parameter to be
  last in its clause`), so they are absent from the derived trait: not callable through `SqlDriver` from
  Scala (`value addListener is not a member of app.cash.sqldelight.db.SqlDriver`). An implementor can still
  satisfy the JVM interface with plain `(Array[String], Query.Listener)` methods. Not a planned value
  assertion; pinned as a precision tripwire.

Scope note: the stub's suspend `QueryResult.await` override compiles, but is never invoked (calling it needs
coroutine machinery, out of scope per the plan). It is recorded as compile-only, not as an exercised
`suspend` category.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| `sqldelight runtime-jvm` (`app.cash.sqldelight:runtime-jvm:2.4.1`) | PARTIAL | 8/4 (floor 4: 2 pass + 2 pinned; interface-stub 4: 2 pass + 2 pinned) | `generics` (PASS: `EnumColumnAdapter<T : Enum<T>>`; generic `executeQuery[R]`/`Query[String].execute[R]` overrides dispatched end-to-end up to the `QueryResult` gap), `enum` (PASS), `vararg` (PINNED: interface `notifyListeners`), `valueClass` (PINNED: generic `QueryResult.Value`) | 0 skipped; 11 mapperUnsupported; 1 frontEndDiagnostic (`kotlin/Throwable` unresolved supertype, `Transacter.kt`) | 3: `app.cash.sqldelight.db.Value` (QueryResult.Value), `SqlDriver.addListener`, `SqlDriver.removeListener` | `QueryResult.Value` construction: 2; `QueryResult` implemented from Scala (`$init$`): 3; interface vararg `notifyListeners`: 3; `SqlDriver.addListener`/`removeListener`: 2 | none with Kotlin `@Metadata` (`kotlin-stdlib-2.5.0-Beta2.jar` denylisted, `annotations-13.0.jar` plain Java) |

SQLDELIGHT-RUNTIME-VERDICT: PARTIAL
