package halotukozak.kettle.gradle.support

import halotukozak.kettle.testkit.TastyInspector
import org.gradle.testkit.runner.BuildResult

/**
 * Shared, re-runnable helpers for the real-Gradle KMP ground-truth tests
 * (single-target [halotukozak.kettle.gradle.KettleKmpGroundTruthTest], dual-target
 * [halotukozak.kettle.gradle.KettleKmpGroundTruthDualTargetTest]) -- kept here rather than duplicated so both stay in
 * sync on how a real `BuildResult`'s own console output is parsed.
 */
object KmpGroundTruthSupport {
    /**
     * The real logged line carries no task-path prefix of its own (just "w: Kotlin compiler args: ..."), so
     * the task is identified by its surrounding "> Task :taskPath" console section instead.
     */
    fun compilerArgs(result: BuildResult, taskPath: String): String? {
        val marker = "Kotlin compiler args: "
        val lines = result.output.lines()
        val sectionStart = lines.indexOfFirst { it.trim() == "> Task $taskPath" }
        if (sectionStart < 0) return null
        for (i in (sectionStart + 1) until lines.size) {
            val line = lines[i]
            if (line.trim().startsWith("> Task ")) break
            if (marker in line) return line.substringAfter(marker)
        }
        return null
    }

    /** Every task from the real [result] whose own simple name starts with "compile" and contains "Kotlin". */
    fun compileKotlinTaskPaths(result: BuildResult): List<String> = result.tasks
        .map { it.path }
        .filter { path -> path.substringAfterLast(':').let { it.startsWith("compile") && "Kotlin" in it } }
        .sorted()

    /** Every `kettleAttachTasty*` task path that actually RAN, from the real [result]. */
    fun attributionTaskPaths(result: BuildResult): List<String> = result.tasks
        .map { it.path }
        .filter {
            "kettleAttachTasty" in
                it
        }.sorted()

    /**
     * Every `kettleAttachTasty*` task name REGISTERED (not necessarily executed), parsed from a real
     * `tasks --all` console listing.
     */
    fun registeredAttributionTasks(tasksAllOutput: String): List<String> = Regex("""kettleAttachTasty\S*""")
        .findAll(tasksAllOutput)
        .map { it.value }
        .distinct()
        .sorted()
        .toList()

    fun compareStructure(
        kmp: TastyInspector,
        control: TastyInspector,
        fqn: String,
        isModule: Boolean,
    ): Pair<Boolean, String> {
        val kmpCls = if (isModule) kmp.moduleClass(fqn) else kmp.topLevelClass(fqn)
        val controlCls = if (isModule) control.moduleClass(fqn) else control.topLevelClass(fqn)

        val kmpNames = kmp.declaredNames(kmpCls)
        val controlNames = control.declaredNames(controlCls)
        if (kmpNames != controlNames) {
            return false to "$fqn (module=$isModule) declared names differ: kmp=$kmpNames control=$controlNames"
        }
        val kmpParents = kmp.parentNames(kmpCls)
        val controlParents = control.parentNames(controlCls)
        if (kmpParents != controlParents) {
            return false to "$fqn (module=$isModule) parent names differ: kmp=$kmpParents control=$controlParents"
        }
        for (name in controlNames.distinct()) {
            val kmpSigned = kmp.signedNamesOf(kmpCls, name)
            val controlSigned = control.signedNamesOf(controlCls, name)
            if (kmpSigned != controlSigned) {
                return false to
                    "$fqn.$name (module=$isModule) signed names differ: kmp=$kmpSigned control=$controlSigned"
            }
        }
        return true to "$fqn (module=$isModule) structurally equal"
    }

    /** The same `actual` declarations 70-01 compares, shared so a dual-target JVM compile is checked against
     *  the identical declaration list. */
    val STRUCTURAL_COMPARISONS: List<Pair<String, Boolean>> = [
        "com.example.Greeter" to false,
        "com.example.Greeter" to true,
        "com.example.Formatter" to false,
        "com.example.MyAnno" to false,
        "com.example.Registry" to false,
        "com.example.ApiJvm\$package" to true,
        "com.example.Common\$package" to true,
    ]

    /** Redacts the real (symlink-resolved) absolute project dir out of a raw compiler-args line, and keeps
     *  only the flags that reveal the multiplatform fragment/actualization scheme. */
    fun multiplatformFlags(args: String, projectDirString: String): List<String> = args
        .split(" ")
        .filter {
            it.startsWith("-Xmulti-platform") || it.startsWith("-Xfragments") ||
                it.startsWith("-Xfragment-refines") || it.startsWith("-Xfragment-sources") ||
                it.startsWith("-Xcommon-sources")
        }.map { it.replace(projectDirString, "<projectDir>") }
}
