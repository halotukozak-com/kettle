import { excerpt, readRepoFile } from './samples.mjs';
import { scalaRanges, scalaSourcePath, showcaseDir } from './showcase.mjs';

const kotlinDir = `${showcaseDir}/kotlin-lib/src/main/kotlin/com/example/features`;
const mirrorFixture = 'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/mirror-a-mirror-driven-show-derivation-for-a-data-class-and-a-sealed-hierarchy';
const suspendFixture = 'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/suspendext-sc2-did-suspend-and-resumed-a-primitive';

const scala = (range) => excerpt(scalaSourcePath, ...scalaRanges[range], { dropNoise: true });

/**
 * The feature cards. Each Kotlin sample and each Scala sample is cut verbatim, by whole lines, from the tested feature
 * showcase. `run` names the recorded output of the Scala sample.
 */
/** The cards of the "More features" disclosure, in order of how much they tend to impress a Scala developer. */
export function featureCards() {
  return [
    {
      name: 'functional',
      title: 'Functional interfaces and lambdas',
      text: 'A fun interface takes a plain Scala lambda, and so does a function-typed parameter.',
      kotlinFile: 'Functional.kt',
      kotlin: excerpt(`${kotlinDir}/Functional.kt`, 'fun interface IntTransformer {', 'fun applyTwice(x: Int, f: (Int) -> Int): Int = f(f(x))', { dropDocComments: true }),
      scala: scala('functional'),
      run: 'functional',
    },
    {
      name: 'defaults',
      title: 'Default and named parameters',
      text: 'Omit a defaulted argument, or name the ones you pass. Scala reads the parameter names from the TASTy.',
      kotlinFile: 'Defaults.kt',
      kotlin: excerpt(`${kotlinDir}/Defaults.kt`, 'fun greet(name: String, greeting: String = "hello"): String = "$greeting, $name"', '}'),
      scala: scala('defaults'),
      run: 'defaults',
    },
    {
      name: 'nullables',
      title: 'Nullable types',
      text: 'A nullable String is a plain String that accepts null. A nullable Int comes back boxed, and can be null.',
      kotlinFile: 'Nullables.kt',
      kotlin: excerpt(`${kotlinDir}/Nullables.kt`, 'fun greetNullable(name: String?): String = "hello " + (name ?: "nobody")', 'fun findEven(x: Int): Int? = if (x % 2 == 0) x else null'),
      scala: scala('nullables'),
      run: 'nullables',
    },
    {
      name: 'extensions',
      title: 'Top-level and extension functions',
      text: 'A Kotlin top-level function becomes a Scala function, and an extension function becomes a method on its receiver.',
      kotlinFile: 'Basics.kt',
      kotlin: excerpt(
        `${kotlinDir}/Basics.kt`,
        'fun describePoint(p: Point): String = "Point(${p.x}, ${p.y})"',
        'fun Point.manhattanDistanceTo(other: Point): Int = Math.abs(x - other.x) + Math.abs(y - other.y)',
        { dropDocComments: true },
      ),
      scala: excerpt(scalaSourcePath, ...scalaRanges.extensions),
      run: 'extensions',
    },
    {
      name: 'delegated',
      title: 'Delegated properties',
      text: 'A property backed by lazy or a custom delegate reads like any other property. Scala can assign to a read-write delegated property.',
      kotlinFile: 'Delegated.kt',
      kotlin: excerpt(`${kotlinDir}/Delegated.kt`, 'class LazyHolder {', '}'),
      scala: scala('delegated'),
      run: 'delegated',
    },
    {
      name: 'operators',
      title: 'Operator overloading',
      text: 'Kotlin operator functions get real Scala operator names, next to the plain-named methods.',
      kotlinFile: 'Operators.kt',
      kotlin: excerpt(`${kotlinDir}/Operators.kt`, 'class Vec(val x: Int, val y: Int) {', '}'),
      scala: scala('operators'),
      run: 'operators',
    },
    {
      name: 'companion',
      title: 'Companion factories',
      text: 'A companion operator fun invoke becomes a Scala apply, so Coord(7, 8) reads like a constructor call.',
      kotlinFile: 'Factory.kt',
      kotlin: excerpt(`${kotlinDir}/Factory.kt`, 'class Coord(val x: Int, val y: Int) {', '}'),
      scala: scala('companion'),
      run: 'companion',
    },
    {
      name: 'enums',
      title: 'Enum classes',
      text: 'A Kotlin enum class becomes a Scala 3 enum with values, valueOf and ordinal.',
      kotlinFile: 'Shapes.kt',
      kotlin: excerpt(`${kotlinDir}/Shapes.kt`, 'enum class Direction { NORTH, SOUTH, EAST, WEST }', '}'),
      scala: scala('enums'),
      run: 'enums',
    },
    {
      name: 'variance',
      title: 'Generics with variance',
      text: 'Kotlin declaration-site variance (out and in) carries over to the Scala type parameters.',
      kotlinFile: 'Variance.kt',
      kotlin: excerpt(`${kotlinDir}/Variance.kt`, 'class Box<out T>(val value: T)', '}', { dropDocComments: true }),
      scala: excerpt(scalaSourcePath, ...scalaRanges.variance),
      run: 'variance',
    },
  ];
}

/** The features promoted to full pairs next to the sealed and context examples; coroutines and mirrors come from plugin-derive fixtures. */
export function promotedPairs() {
  return [
    {
      name: 'value-classes',
      title: 'Value classes',
      text: 'A value class is erased to its underlying type, so Scala passes a plain Double or String.',
      kotlinFile: 'ValueClasses.kt',
      kotlin: excerpt(`${kotlinDir}/ValueClasses.kt`, '@JvmInline value class Meters(val v: Double)', 'fun nameOf(n: Name): String = n.s'),
      scala: scala('valueClasses'),
      run: 'valueClasses',
    },
    {
      name: 'coroutines',
      title: 'Coroutines',
      text: 'A suspend function derives as a method with a trailing using Continuation clause. The kettle-coroutines-runtime module lets plain Scala call kotlinx.coroutines types such as Flow.',
      kotlinFile: 'SuspendExtension.kt',
      kotlin: excerpt(`${suspendFixture}/SuspendExtension.kt`, 'suspend fun Int.doubledLater(gate: Gate): Int = suspendCoroutine { cont ->', '}'),
      scalaFile: 'DoubledLater.scala',
      scala: excerpt(`${suspendFixture}/DoubledLater.scala`, '    val gate = new Gate()', '    s"$completedOnReturn:${Await.result(f, 10.seconds)}"'),
      result: {
        lines: [readRepoFile(`${suspendFixture}/expected.check`).trim()],
        prompt: 'Value run() must return, from the fixture\'s expected.check:',
        source: 'expected.check of the suspendext-sc2-did-suspend-and-resumed-a-primitive fixture, which CI compares with the real result',
      },
    },
    {
      name: 'mirrors',
      title: 'Mirrors and derives',
      text: 'A Kotlin data class gets a Mirror.Product with no Kettle-side code, and a sealed hierarchy gets a Mirror.Sum.',
      kotlinFile: 'Fixture.kt',
      kotlin: excerpt(`${mirrorFixture}/Fixture.kt`, 'data class Point(val x: Int, val y: Int)', 'data class Square(val side: Double) : Shape'),
      scalaFile: 'Consumer.scala',
      scala: excerpt(`${mirrorFixture}/Consumer.scala`, '    given Show[Point] = Show.derived', '    (Point(3, 4).show +: shapes.map(_.show)).mkString("\\n")'),
      result: {
        lines: readRepoFile(`${mirrorFixture}/expected.check`).trim().split('\n'),
        prompt: 'Value run must return, from the fixture\'s expected.check:',
        source: 'expected.check of the mirror-a-mirror-driven-show-derivation-for-a-data-class-and-a-sealed-hierarchy fixture, which CI compares with the real result',
      },
    },
  ];
}
