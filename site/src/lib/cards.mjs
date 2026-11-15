import { excerpt } from './samples.mjs';
import { scalaRanges, scalaSourcePath, showcaseDir } from './showcase.mjs';

const kotlinDir = `${showcaseDir}/kotlin-lib/src/main/kotlin/com/example/features`;
const coroutinesTest = 'kettle-coroutines-runtime/src/test/scala/halotukozak/kettle/coroutines/SuspendFlowBridgeTest.scala';

const scala = (range) => excerpt(scalaSourcePath, ...scalaRanges[range], { dropNoise: true });

/**
 * The feature cards. Each Kotlin sample and each Scala sample is cut verbatim, by whole lines, from the tested feature
 * showcase (or, for coroutines, from a test of the runtime bridge). `run` names the recorded output of the Scala sample.
 */
export function featureCards() {
  return [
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
      name: 'value-classes',
      title: 'Value classes',
      text: 'A value class is erased to its underlying type, so Scala passes a plain Double or String.',
      kotlinFile: 'ValueClasses.kt',
      kotlin: excerpt(`${kotlinDir}/ValueClasses.kt`, '@JvmInline value class Meters(val v: Double)', 'fun nameOf(n: Name): String = n.s'),
      scala: scala('valueClasses'),
      run: 'valueClasses',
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
      name: 'defaults',
      title: 'Default and named parameters',
      text: 'Omit a defaulted argument, or name the ones you pass. Scala reads the parameter names from the TASTy.',
      kotlinFile: 'Defaults.kt',
      kotlin: excerpt(`${kotlinDir}/Defaults.kt`, 'fun greet(name: String, greeting: String = "hello"): String = "$greeting, $name"', '}'),
      scala: scala('defaults'),
      run: 'defaults',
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
      name: 'delegated',
      title: 'Delegated properties',
      text: 'A property backed by lazy or a custom delegate reads like any other property. Scala can assign to a read-write delegated property.',
      kotlinFile: 'Delegated.kt',
      kotlin: excerpt(`${kotlinDir}/Delegated.kt`, 'class LazyHolder {', '}'),
      scala: scala('delegated'),
      run: 'delegated',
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
      name: 'functional',
      title: 'Functional interfaces and lambdas',
      text: 'A fun interface takes a plain Scala lambda, and so does a function-typed parameter.',
      kotlinFile: 'Functional.kt',
      kotlin: excerpt(`${kotlinDir}/Functional.kt`, 'fun interface IntTransformer {', 'fun applyTwice(x: Int, f: (Int) -> Int): Int = f(f(x))', { dropDocComments: true }),
      scala: scala('functional'),
      run: 'functional',
    },
    {
      name: 'coroutines',
      title: 'Coroutines',
      text: 'A suspend function derives as a method with a trailing using Continuation clause. The kettle-coroutines-runtime module lets plain Scala call kotlinx.coroutines types such as Flow.',
      scalaFile: 'SuspendFlowBridgeTest.scala',
      scala: excerpt(coroutinesTest, '    val flow: Flow[Integer] = FlowKt.flowOf(1, 2, 3)', '    )'),
      proof: 'From a test of the kettle-coroutines-runtime module.',
      wide: true,
    },
  ];
}
