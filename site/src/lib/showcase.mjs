import { createHash } from 'node:crypto';
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';

// The build and the scripts run from the site directory, so the repository root is its parent.
const repoRoot = () => join(process.cwd(), '..');

export const showcaseDir = 'examples/feature-showcase';
export const scalaSourcePath = `${showcaseDir}/scala-consumer/Main.scala`;

/**
 * The lines of Main.scala that each landing example shows, as [first line, last line], verbatim and inclusive.
 * The landing page cuts its Scala samples from these ranges and the recorder brackets the same ranges, so a sample and
 * its recorded output cannot disagree about which lines they cover.
 */
export const scalaRanges = {
  sealed: [
    '  val shapes: List[Shape] = List(Circle(2.0), Rectangle(3.0, 4.0), Triangle(5.0, 6.0))',
    '    println(s"  ${describeShape(shape)} -> $description")',
  ],
  extensions: [
    '  println(s"describePoint(p1) = ${describePoint(p1)}")',
    '  println(s"p1.manhattanDistanceTo(defaultOrigin) = ${p1.manhattanDistanceTo(defaultOrigin)}")',
  ],
  variance: [
    '  val boxedCircleExplicit: Box[Circle] = new Box[Circle](Circle(1.0))',
    '  circleSink.accept(Circle(9.0))',
  ],
  context: [
    '  val logger = new Logger()',
    '  println(s"greetWithLog(\\"Grace\\") = $greeted, logger.seen = ${logger.seen.toString}")',
  ],
  dataClass: [
    '  val p1 = Point(3, 4)',
    '  println(s"p1.copy(x = 10, y = p1.y) = ${p1.copy(x = 10, y = p1.y)}")',
  ],
  enums: [
    '  val allDirections = Direction.values',
    '  for d <- allDirections do println(s"  $d -> opposite = ${opposite(d)}")',
  ],
  valueClasses: [
    '  val stretched = raw(stretch(3.0))',
    '  println(s"""raw(stretch(3.0)) = $stretched, nameOf(greetName("bob")) = $greeted2""")',
  ],
  companion: [
    '  val c = Coord(7, 8)',
    '  println(s"Coord(7, 8).show() = ${c.show()}")',
  ],
  defaults: [
    '  println(s"greet(\\"Bob\\", \\"hi\\") = ${greet("Bob", "hi")}")',
    '  println(s"r.area() = ${r.area()}, r.resize(newWidth = 10).area() = ${r.resize(newWidth = 10).area()}")',
  ],
  operators: [
    '  val v1 = new Vec(1, 2)',
    '  println(s"(-v1).show() = ${(-v1).show()}")',
  ],
  delegated: [
    '  val lazyHolder = new LazyHolder()',
    '  println(s"lazyHolder.value [by lazy] = ${lazyHolder.value}")',
  ],
  nullables: [
    '  println(s"greetNullable(null) = ${greetNullable(null)}")',
    '  println(s"findEven(4) = ${findEven(4)}, findEven(5) = ${findEven(5)}")',
  ],
  functional: [
    '  println(s"applyTransformer(5, x => x * x) = ${applyTransformer(5, x => x * x)}")',
    '  println(s"applyTwice(3, x => x + 1) = ${applyTwice(3, x => x + 1)}")',
  ],
};

/** Every file whose content decides what the showcase prints: Main.scala and the Kotlin library it calls. */
function showcaseFiles(dir = join(repoRoot(), showcaseDir, 'kotlin-lib/src')) {
  return readdirSync(dir).flatMap((entry) => {
    const path = join(dir, entry);
    return statSync(path).isDirectory() ? showcaseFiles(path) : [path];
  });
}

/** SHA-256 over the showcase sources, in a fixed order, so a recording can tell that the sources moved on. */
export function showcaseSourceHash() {
  const hash = createHash('sha256');
  const files = [join(repoRoot(), scalaSourcePath), ...showcaseFiles().sort()];
  for (const file of files) hash.update(file.slice(repoRoot().length)).update('\0').update(readFileSync(file)).update('\0');
  return hash.digest('hex');
}

/** The println statements of a Scala excerpt. A statement spanning several lines still counts once. */
export function printlns(code) {
  return code.split('\n').filter((line) => /^\s*println\(/.test(line));
}

/** The literal text of a println, split at every interpolation, longest piece first. */
export function staticFragments(printlnLine) {
  const first = printlnLine.indexOf('"');
  const last = printlnLine.lastIndexOf('"');
  const literal = first === -1 || last <= first ? '' : printlnLine.slice(first + 1, last);
  return literal
    .replace(/\\"/g, '"')
    .split(/\$\{[^}]*\}|\$[A-Za-z_][A-Za-z0-9_]*/)
    .filter((piece) => piece.trim().length >= 2)
    .sort((a, b) => b.length - a.length);
}
