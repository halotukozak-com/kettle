package kettle.requestbody

/**
 * Phase 32 / 32-01 (BYTEARRAY-01) — ROADMAP Phase 32 Success Criteria 1 & 2.
 *
 * This is a PLAIN-KOTLINC fixture (source set `requestBodyFixture`, package `kettle.requestbody`,
 * distinct from every prior fixture package). It has NO `dev.kettle` dependency of any kind — it is
 * compiled by the project's own pinned kotlinc and its jar is layered onto the consumer path by
 * `RequestBodyFixtureTest` (32-01) exactly as `kettle.corrupt.*` (Phase 30) and `kettle.dataobj.*`
 * (Phase 31) are.
 *
 * It mirrors `okhttp3.RequestBody.Companion`'s own overloaded `create(...)` factory cluster. The real,
 * unmodified `okhttp-jvm:5.5.0` shape (32-RESEARCH.md § "Real Library Investigation", `javap -p
 * okhttp3/RequestBody$Companion.class`):
 *
 * ```
 * public final class okhttp3.RequestBody$Companion {
 *   public final okhttp3.RequestBody create(java.lang.String, okhttp3.MediaType);
 *   public final okhttp3.RequestBody create(byte[]);
 *   public final okhttp3.RequestBody create(byte[], okhttp3.MediaType);
 *   ...  // 15 total create overloads, 7 taking byte[]
 * }
 * ```
 *
 * This fixture keeps three overloads on the companion of an `open class`: one clean (`String`), two
 * array-typed (`ByteArray`, `IntArray`).
 *
 * **`create(String)` is the CONTROL.** 32-RESEARCH.md § Bug 1 steps 4-5 measured (real scalac 3.3.8)
 * that calling ONLY this clean overload fails TODAY — purely because its broken `ByteArray`/`IntArray`
 * siblings exist: dotc's own overload resolution must complete every alternative of a same-named
 * overload group to rank them, and completing an alternative whose parameter references the
 * nonexistent `kotlin.ByteArray` class throws `MissingType` for the WHOLE group. The identical
 * `create(String)` call against a sibling fixture that has NO array overloads compiles fine (step 5
 * control). That is what makes SC2 ("ALL overloads remain callable, not just the previously-broken
 * one") mechanically meaningful — post-fix all three must resolve and execute.
 *
 * The overload-poisoning is confirmed real dotc semantics, not Kettle-side refusal — Kettle emits
 * every overload unconditionally; once every candidate's reference resolves, the whole group works
 * with zero other change (32-RESEARCH.md § "Overload-poisoning mechanism").
 */
open class ByteBody(val label: String) {
    fun describe(): String = label

    companion object {
        fun create(text: String): ByteBody = ByteBody("s:$text")

        fun create(bytes: ByteArray): ByteBody = ByteBody("b:${bytes.size}")

        fun create(ints: IntArray): ByteBody = ByteBody("i:${ints.size}")
    }
}
