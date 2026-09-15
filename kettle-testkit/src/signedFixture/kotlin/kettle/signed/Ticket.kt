package kettle.signed

/**
 * The signed-jar half of the fixture: a plain, un-Kettle'd data class whose compiled jar is then signed with the
 * JDK's real `keytool` + `jarsigner` (never a hand-constructed signature). The derived-jar assembler must
 * strip every `META-INF` signature file (`.SF`, `.RSA`, `.DSA`, `.EC`) and regenerate `META-INF/MANIFEST.MF`
 * before the rest of the pipeline ever sees this jar, and the result must still resolve and execute on both
 * Scala 3 matrix legs.
 *
 * Deliberately minimal and distinct in package from every other fixture (`kettle.sample` / `kettle.core` /
 * `kettle.dataenum` / `kettle.extctx`) so all fixture jars can coexist on one classpath.
 */
data class Ticket(val id: Int, val label: String)
