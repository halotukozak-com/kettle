import { excerpt, readRepoFile } from './samples.mjs';
import { scalaRanges, scalaSourcePath, showcaseDir } from './showcase.mjs';

const kotlinDir = `${showcaseDir}/kotlin-lib/src/main/kotlin/com/example/features`;
const mirrorFixture = 'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/mirror-a-mirror-driven-show-derivation-for-a-data-class-and-a-sealed-hierarchy';
const flowBridgeTest = 'kettle-coroutines-runtime/src/test/scala/halotukozak/kettle/coroutines/SuspendFlowBridgeTest.scala';
const reifiedFixture = 'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/reified-ktype-argument';
const valueClassFixture = 'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/generic-vc-top-level-defaults';
const suspendFixture = 'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/suspendabi-suspend-fun-triple-x-composes-correctly-with-a';

const scala = (range) => excerpt(scalaSourcePath, ...scalaRanges[range], { dropNoise: true });

/**
 * The feature cards. Each Kotlin sample and each Scala sample is cut verbatim, by whole lines, from the tested feature
 * showcase. `run` names the recorded output of the Scala sample.
 */
/** The cards of the "More features" disclosure, in order of how much they tend to impress a Scala developer. */
export function featureCards() {
  return [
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
      name: 'extensions',
      title: 'Top-level and extension functions',
      text: 'A Kotlin top-level function becomes a Scala function, an extension function becomes a method on its receiver, and an extension property reads like a field.',
      kotlinFile: 'Basics.kt',
      kotlin: excerpt(
        `${kotlinDir}/Basics.kt`,
        'fun describePoint(p: Point): String = "Point(${p.x}, ${p.y})"',
        'val Point.isOrigin: Boolean get() = x == 0 && y == 0',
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
      name: 'coroutines',
      title: 'Coroutines',
      text: 'A suspend function derives as a method with a trailing using Continuation clause.',
      kotlinFile: 'Suspend.kt',
      kotlin: excerpt(`${suspendFixture}/Suspend.kt`, 'suspend fun triple(x: Int): Int = x * 3', 'suspend fun triple(x: Int): Int = x * 3'),
      scalaFile: 'NonZeroArity.scala',
      scala: excerpt(`${suspendFixture}/NonZeroArity.scala`, '  def run: Int = Await.result(Future.fromSuspend(triple(7)), Duration.Inf)', '  def run: Int = Await.result(Future.fromSuspend(triple(7)), Duration.Inf)').replace('def run: Int = ', '') +
        '\n\n' +
        excerpt(flowBridgeTest, '    val decorated: Flow[Int] = flowOf(1, 2, 3).onEach(suspend { (v: Int) =>', '    })'),
      result: {
        lines: [readRepoFile(`${suspendFixture}/expected.check`).trim()],
      },
    },
    {
      name: 'reified',
      title: 'Reified type parameters and KType',
      text: 'An inline function with a reified type parameter derives as a method that takes the type as a ClassTag, and a Kotlin function that takes a KType accepts the KTypeOf given of a Scala type.',
      kotlinFile: 'Probe.kt',
      kotlin: excerpt(`${reifiedFixture}/Probe.kt`, 'inline fun <reified T> isA(value: Any?): Boolean = value is T', 'fun describe(type: KType): String = "${type.arguments.size} type argument, nullable=${type.isMarkedNullable}"'),
      scalaFile: 'Consumer.scala',
      scala: excerpt(`${reifiedFixture}/Consumer.scala`, '    val tagged = isA[String]("x")', '    s"$tagged|$described"'),
      result: {
        lines: [readRepoFile(`${reifiedFixture}/expected.check`).trim()],
      },
    },
    {
      name: 'valueclass',
      title: 'Value classes',
      text: 'A Kotlin value class keeps its own Scala type as a parameter, a return value and a receiver, defaulted parameters included.',
      kotlinFile: 'Box.kt',
      kotlin: excerpt(`${valueClassFixture}/Box.kt`, '@JvmInline', 'fun Box<String>.shout(n: Int = 1): String = v.uppercase() + n'),
      scalaFile: 'Consumer.scala',
      scala: excerpt(`${valueClassFixture}/Consumer.scala`, '    val greeted = greet(Box("a"), 2)', '    List(greeted, greetedByDefault, wrapped, wrappedByDefault, shouted).mkString("|")'),
      result: {
        lines: [readRepoFile(`${valueClassFixture}/expected.check`).trim()],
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
      },
    },
  ];
}
