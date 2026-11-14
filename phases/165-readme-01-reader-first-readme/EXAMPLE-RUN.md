# Feature-showcase run

- Command: `cd examples/feature-showcase && ./run.sh`
- Commit: e9af640e2fb4c7a82962574d9c04696fdc4dbede (origin/main, detached clean worktree, no `build/` directories) plus one local change to `run.sh` (see Deviation)
- Date: 2026-11-14 (UTC start of the successful run: 2026-11-14T11:55:51Z)
- JDK: OpenJDK 21.0.11 (JAVA_HOME from `/usr/libexec/java_home -v 21`)
- scala-cli: 1.16.0 (`/opt/homebrew/bin/scala-cli`)
- Scala version used by the consumer: 3.3.8 (`//> using scala 3.3.8` in `scala-consumer/Main.scala`)
- Wall clock, whole `./run.sh`: 48.660 s (`zsh time`: `4.32s user 0.95s system 10% cpu 48.660 total`; zsh prints no `real` line)
- Warm-cache caveat: `~/.gradle` caches are shared with the developer machine, and the Gradle build cache was already warm from the failed first attempt (step 1/3 took 7 s here, 26 s in attempt 1). A cold step 1 adds about 20 s, so a first run is roughly 70 s plus any dependency downloads. Network: dependency downloads for scala-cli and kotlin-lib are not counted separately.
- Side effects: publishes Kettle to `build/kettle-test-repo` and `kotlin-lib` to `~/.ivy2/local`
- Verdict on "5-minute": TRUE for the measured time (48.7 s warm, about 70 s estimated cold; both well under 5:00). A claim of "under two minutes" is also supported by these numbers. Download time on a slow link is not measured.

## Deviation (real defect found)

Attempt 1 (`EXAMPLE-RUN-attempt1.txt`) failed in step 2/3: `run.sh` step 1 publishes only 5 modules, but the Gradle plugin needs `kettle-util`, `kettle-consumer`, `kettle-metadata-frontend` and `kettle-consumer-support` too; Gradle then looked for `com.halotukozak:kettle-consumer-support:0.1.0-SNAPSHOT` on Maven Central (answered with HTTP 429, but the artifact does not exist there, so this is not a flake). CI publishes 9 modules before the showcase job; `run.sh` was never updated. Attempt 2 used a `run.sh` with the same 9 modules as CI. The fix is committed on branch `docs/readme-facts` as its own commit.

## Note for the README

The program output contains two identity hash codes (`com.example.features.Box@...`) that change on every run; if shown verbatim they will not match a reader's run. Show a trimmed excerpt or state that these lines vary.

## Program output (verbatim slice of EXAMPLE-RUN.txt, lines 167-227)

```text
=== Core Shapes ===
p1 = Point(3, 4), as case class toString: Point(x=3, y=4)
p1.copy(x = 10, y = p1.y) = Point(x=10, y=4)
  Hello, Ada!
  Good day, Dr. Ada.
  Good day, Mx. Ada.
describePoint(p1) = Point(3, 4)
defaultOrigin = Point(x=0, y=0)
p1.manhattanDistanceTo(defaultOrigin) = 7
Registry.describe(a circle) = registry: circle, Registry.count() = 1
counter.value = 10 [written from Scala], counter.increment() = 11, counter.value = 11
  circle -> circle, area = 12.566370614359172
  rectangle -> rectangle, area = 12.0
  triangle -> triangle, area = 15.0
Direction.values.length = 4
  NORTH -> opposite = SOUTH
  SOUTH -> opposite = NORTH
  EAST -> opposite = WEST
  WEST -> opposite = EAST
boxedShape.value = Circle(radius=1.0)
sink.count() = 1
new Box(Circle(1.0)) [inferred] = com.example.features.Box@61dc03ce, Box(Circle(1.0)) [bare, inferred] = com.example.features.Box@50f8360d
Pair(Tag("k"), Circle(2.0)) [both type args inferred] -> k:2.0

=== Extended Fidelity ===
greet("Bob", "hi") = hi, Bob
greet("Bob") [defaulted greeting] = hello, Bob
describePoint(p = p1) [named] = Point(3, 4)
r.area() = 12, r.resize(newWidth = 10).area() = 50
(v1 + v2).show() = 11,22
(-v1).show() = -1,-2
grid(3) = 35
adder(7) = 107
greetNullable(null) = hello nobody
greetNullable("Cleo") = hello Cleo
findEven(4) = 4, findEven(5) = null
lazyHolder.value [by lazy] = computed-once
tracked.current [custom delegate] = 42
mutableTracked.current [custom read-write delegate, written from Scala] = 7
Coord(7, 8).show() = (7, 8)
widget.publicMethod() = widget:gadget:internal-detail
applyTransformer(5, x => x * x) = 25
applyTwice(3, x => x + 1) = 5
build(b => { b.append("hello "); b.append("world") }) = hello world
applyRef(6) [built from ::square] = 36

=== JVM Interop Pain Points row 7: context parameters ===
greetWithLog("Grace") = hello Grace, logger.seen = greeting Grace

=== v0.2 Extended Kotlin Fidelity ===
person.copy(name = "bob") = Person(name=bob, age=30), person.copy(age = 31) = Person(name=ann, age=31)
middleDefault(1, 3) = 5, middleDefault(a = 1, c = 3) = 5
new Sized(3).area() = 15
store.find(7) = row7, store.count = 3, cursor 0->9 (written from Scala), Store as Repo = row1:3
typealias BoxAlias = AliasedBox -- signature=11, Mirror=5, match=8
typealias Handler = (Int) -> String -- applyHandler(n => "n="+n, 3) = n=3
new Outer.Inner(outer, 5).describe() = L:5
raw(stretch(3.0)) = 6.0, nameOf(greetName("bob")) = hi bob
addU(2,3) = 5, wideU(2L,3L) = 5, byteU(7) = 7, shortU(9) = 9

Done.
```
