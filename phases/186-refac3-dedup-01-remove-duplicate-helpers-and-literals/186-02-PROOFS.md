# 186-02 proofs (run after merge, PR #136)

base = 7602e63b2 (first parent), head = 32cc5afc2 (merge commit). Detached worktrees, run sequentially (base then head), then removed.
DerivedJarCache: not referenced by kettle-util, kettle-tasty-emitter or ArrowConsumerProofTest (only kettle-consumer-support / gradle-plugin spike tests); ~/.kettle/consumer-cache did not exist, so no clearing was needed.

## Commands (per tree, one module per invocation, logs `^BUILD`)
- ./gradlew :kettle-util:test --rerun
- ./gradlew :kettle-tasty-emitter:test --tests '*ClassFileEditorTest*' --rerun
- ./gradlew :kettle-testkit:test --tests '*ArrowConsumerProofTest*' --rerun
All six: BUILD SUCCESSFUL.

## Per-testcase compare (classname, name, status from build/test-results XML)
- kettle-util: base 22 PASS, head 23 PASS; sole difference is the added ClassLoadingTest case "classes written from bytes are loadable and the loader is closeable(Path)" (new in PR)
- kettle-tasty-emitter (ClassFileEditorTest): 13 PASS vs 13 PASS, identical
- kettle-testkit (ArrowConsumerProofTest): 15 PASS vs 15 PASS, identical (0 FAIL, 0 SKIP)

## javap-parity.py (kettle-util, kettle-tasty-emitter, kettle-testkit; base vs head), verbatim
STRUCTURAL-DIFF kettle-util/build/classes/kotlin/main/halotukozak/kettle/util/ClassLoadingKt.class member-set/order differs; only before: []; only after: ['public static final java.net.URLClassLoader urlClassLoaderOfClasses(java.nio.file.Path, java.util.Map<java.lang.String, byte[]>, java.lang.ClassLoader);']
STRUCTURAL-DIFF kettle-util/build/classes/kotlin/test/halotukozak/kettle/util/ClassLoadingTest.class member-set/order differs; only before: []; only after: ['public final void classes written from bytes are loadable and the loader is closeable(java.nio.file.Path);']
STRUCTURAL-DIFF kettle-tasty-emitter/build/classes/kotlin/test/halotukozak/kettle/emitter/ClassFileEditorTest.class private final java.lang.Class<?> load(java.nio.file.Path, java.lang.String, byte[]); before: invokedynamic #, 0 // InvokeDynamic #:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String; / invokeinterface #, 2 // InterfaceMethod java/nio/file/Path.resolve:(Ljava/lang/String;)Ljava/nio/file/Path; / astore L2 | after: aload L2 / aload L3 / invokestatic # // Method kotlin/TuplesKt.to:(Ljava/lang/Object;Ljava/lang/Object;)Lkotlin/Pair;
STRUCTURAL-DIFF kettle-tasty-emitter/build/classes/kotlin/test/halotukozak/kettle/emitter/ClassFileEditorTest.class private final java.lang.Class<?> loadAll(java.nio.file.Path, java.util.Map<java.lang.String, byte[]>, java.lang.String); before: invokeinterface #, 1 // InterfaceMethod java/util/Map.entrySet:()Ljava/util/Set; / invokeinterface #, 1 // InterfaceMethod java/util/Set.iterator:()Ljava/util/Iterator; / astore L1 | after: aload L1 / invokestatic # // Method java/lang/ClassLoader.getPlatformClassLoader:()Ljava/lang/ClassLoader; / invokestatic # // Method halotukozak/kettle/util/ClassLoadingKt.urlClassLoaderOfClasses:(Ljava/nio/file/Path;Ljava/util/Map;Ljava/lang/ClassLoader;)Ljava/net/URLClassLoader;
STRUCTURAL-DIFF kettle-testkit/build/classes/kotlin/test/halotukozak/kettle/testkit/consumer/ArrowConsumerProofTest.class member-set/order differs; only before: ['private static final java.lang.Object the_derived_reified_catch_handles_a_matching_throwable_and_rethrows_another$lambda$4(java.lang.Object, java.lang.reflect.Method, java.lang.Object[]);', 'private static final java.lang.String no_derived_arrow_ClassTag_variant_reaches_an_unrewritten_reified_body_on_a_real_JVM$lambda$3$0(java.util.jar.JarEntry);', 'private static final boolean no_derived_arrow_ClassTag_variant_reaches_an_unrewritten_reified_body_on_a_real_JVM$lambda$3$1(java.lang.String);', 'private static final java.lang.Object the_derived_reified_catch_handles_a_matching_throwable_and_rethrows_another$action$lambda$3(java.lang.Throwable, java.lang.Object, java.lang.reflect.Method, java.lang.Object[]);', 'private static final java.lang.Object no_derived_arrow_ClassTag_variant_reaches_an_unrewritten_reified_body_on_a_real_JVM$argumentFor$lambda$2(java.lang.Object, java.lang.reflect.Method, java.lang.Object[]);']; only after: ['private static final java.lang.Object the_derived_reified_catch_handles_a_matching_throwable_and_rethrows_another$lambda$3(java.lang.Object, java.lang.reflect.Method, java.lang.Object[]);', 'private static final java.lang.String no_derived_arrow_ClassTag_variant_reaches_an_unrewritten_reified_body_on_a_real_JVM$lambda$2$0(java.util.jar.JarEntry);', 'private static final boolean no
classes compared=2619 normalised-noise=0 differences=4

Reading: classes compared=2619. Five classes differ, all expected: ClassLoadingKt gains urlClassLoaderOfClasses; ClassLoadingTest gains one test; ClassFileEditorTest load/loadAll bodies now call the helper; ArrowConsumerProofTest differs only by synthetic lambda renumbering ($lambda$N -> $lambda$N-1) after the two `.map { toUri().toURL() }` lambdas were removed. The tool's summary line says differences=4 while 5 STRUCTURAL-DIFF lines are printed (not investigated). Every other class is equal.

## NOT run
- Task-graph diff (`gradlew tasks --all -q`): the merged diff touches no build file; not run.
- Full suites of any module (only the three scoped invocations above); other modules not run.
- test-counts.py (it only sums HTML reports, no compare mode) was replaced by an XML per-testcase comparison.
- No CI check, no javap parity for modules other than the three above.
