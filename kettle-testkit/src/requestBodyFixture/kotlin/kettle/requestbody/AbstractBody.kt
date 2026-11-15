// The members mirror okhttp3.RequestBody one for one, including bodies that return a constant.
@file:Suppress("SameReturnValue")

package kettle.requestbody

/**
 * This is a PLAIN-KOTLINC fixture with NO `halotukozak.kettle` dependency of any kind (source set
 * `requestBodyFixture`, package `kettle.requestbody`).
 *
 * It mirrors `okhttp3.RequestBody`'s own measured `javap -p okhttp3/RequestBody.class` shape
 * member-for-member, PLUS the two property shapes the `valDef()` half of the fix owns:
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
 *   `RequestBody` has no properties at all, so this fixture is the ONLY place the property-abstractness
 *   fix's generality is proven.
 * - `contentLengthLike()` / `isDuplexLike()` / `isOneShotLike()` mirror `contentLength()` /
 *   `isDuplex()` / `isOneShot()` (open, real bodies) — become NON-abstract after the fix.
 * - `sha256Like()` mirrors `sha256()` (final — Kotlin methods are final by default) — becomes
 *   NON-abstract after the fix.
 * - `tag` is a constructor `val` on a PLAIN, non-`data` class — becomes non-abstract after the fix. It
 *   is the `valDef()` half of the fix.
 * - `derivedLabel` is a class-body `val` — becomes non-abstract after the fix. Also `valDef()`.
 *
 * TODAY (before the fix): real dotc's `TreeUnpickler.normalizeFlags` computes `Deferred` (Scala's
 * internal "abstract") purely from rhs (body-tree) absence for any ordinary term member. Kettle's
 * `defDef()` / `valDef()` NEVER write a body tree — dispatch is via runtime bytecode backing, never the
 * pickled tree — so a Scala subclass overriding only the three genuinely-abstract members is wrongly
 * told it must ALSO implement `contentLengthLike` / `isDuplexLike` / `isOneShotLike` / `sha256Like` /
 * `tag` / `derivedLabel`. The fix threads `isAbstract` through and emits a minimal placeholder rhs for
 * every non-abstract member.
 *
 * This class is deliberately NOT a `data class`. A `data class` constructor accessor routes through
 * TASTY's `PARAM` tag and is structurally EXEMPT from this bug (`normalizeFlags`'s own `tag != PARAM`
 * guard). Using a `data class` here would make the fixture vacuous.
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
