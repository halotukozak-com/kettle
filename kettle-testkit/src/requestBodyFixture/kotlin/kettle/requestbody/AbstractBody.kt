package kettle.requestbody

/**
 * Phase 32 / 32-01 (ABSTRACT-01) — ROADMAP Phase 32 Success Criterion 3.
 *
 * This is a PLAIN-KOTLINC fixture with NO `dev.kettle` dependency of any kind (source set
 * `requestBodyFixture`, package `kettle.requestbody`).
 *
 * It mirrors `okhttp3.RequestBody`'s own measured `javap -p okhttp3/RequestBody.class` shape
 * member-for-member (32-RESEARCH.md § "Real Library Investigation"), PLUS the two property shapes the
 * `valDef()` half of the fix owns:
 *
 * ```
 * public abstract class okhttp3.RequestBody {
 *   public abstract okhttp3.MediaType contentType();          // genuinely abstract — must STAY abstract
 *   public long contentLength() throws java.io.IOException;   // open, real body — must be NON-abstract
 *   public abstract void writeTo(okio.BufferedSink) ...;      // genuinely abstract — must STAY abstract
 *   public boolean isDuplex();                                // open, real body — must be NON-abstract
 *   public boolean isOneShot();                               // open, real body — must be NON-abstract
 *   public final okio.ByteString sha256() ...;                // FINAL, real body — must be NON-abstract
 * }
 * ```
 *
 * Member-by-member mapping and post-fix expectation:
 * - `contentTypeLike()` mirrors `contentType()` — STAYS abstract. A Scala subclass must still be
 *   required to implement exactly this.
 * - `writeToLike(sink)` mirrors `writeTo(BufferedSink)` — STAYS abstract. (Uses `StringBuilder` as a
 *   stand-in sink so a real JVM execution can observe the write.)
 * - `kindLike` mirrors nothing in real `RequestBody` (which declares zero properties) — it is an
 *   `abstract val`, the property counterpart of the genuinely-abstract methods. STAYS abstract. Real
 *   `RequestBody` has no properties at all, so this fixture is the ONLY place ABSTRACT-01's property
 *   generality is proven (32-RESEARCH.md Open Question 3 — the planner's decision is to land the
 *   `valDef()` half this phase).
 * - `contentLengthLike()` / `isDuplexLike()` / `isOneShotLike()` mirror `contentLength()` /
 *   `isDuplex()` / `isOneShot()` (open, real bodies) — become NON-abstract after the fix.
 * - `sha256Like()` mirrors `sha256()` (final — Kotlin methods are final by default) — becomes
 *   NON-abstract after the fix.
 * - `tag` is a constructor `val` on a PLAIN, non-`data` class — becomes non-abstract after the fix. It
 *   is the `valDef()` half of ABSTRACT-01.
 * - `derivedLabel` is a class-body `val` — becomes non-abstract after the fix. Also `valDef()`.
 *
 * TODAY (pre-32-04): real dotc's `TreeUnpickler.normalizeFlags` computes `Deferred` (Scala's internal
 * "abstract") purely from rhs (body-tree) absence for any ordinary term member. Kettle's `defDef()` /
 * `valDef()` NEVER write a body tree (the project-wide "BODY-01" convention — dispatch is via runtime
 * bytecode backing, never the pickled tree) — so a Scala subclass overriding only the three
 * genuinely-abstract members is wrongly told it must ALSO implement `contentLengthLike` /
 * `isDuplexLike` / `isOneShotLike` / `sha256Like` / `tag` / `derivedLabel`. 32-04 threads `isAbstract`
 * through and emits a minimal placeholder rhs for every non-abstract member.
 *
 * This class is deliberately NOT a `data class`. A `data class` constructor accessor routes through
 * TASTY's `PARAM` tag and is structurally EXEMPT from this bug (32-RESEARCH.md § "Why case-class/
 * data-class constructor accessors are NOT affected" — `normalizeFlags`'s own `tag != PARAM` guard).
 * Using a `data class` here would make the fixture vacuous.
 */
abstract class AbstractBody(val tag: String) {
    abstract fun contentTypeLike(): String

    abstract fun writeToLike(sink: StringBuilder)

    abstract val kindLike: String

    open fun contentLengthLike(): Long = -1L

    open fun isDuplexLike(): Boolean = false

    open fun isOneShotLike(): Boolean = false

    fun sha256Like(): String = "sha256:$tag"

    val derivedLabel: String = "label:$tag"
}
