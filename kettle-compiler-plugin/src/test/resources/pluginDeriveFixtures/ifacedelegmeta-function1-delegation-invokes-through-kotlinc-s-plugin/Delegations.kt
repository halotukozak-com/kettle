package kettle.deleg

interface Greeter { fun greet(name: String): String; val salutation: String; var uses: Int }
class PoliteGreeter : Greeter {
    override fun greet(name: String): String = salutation + ", " + name
    override val salutation: String = "Hello"
    override var uses: Int = 0
}
class LoudGreeter(g: Greeter) : Greeter by g

interface Scorer<T> { fun score(t: T): Int }
class LenScorer : Scorer<String> { override fun score(t: String): Int = t.length }
class StringScorer(s: Scorer<String>) : Scorer<String> by s

interface Box<T> { val v: T; fun peek(): T }
class IntBoxImpl : Box<Int> { override val v: Int = 9; override fun peek(): Int = 8 }
class IntBox(b: Box<Int>) : Box<Int> by b

interface Cell<T> { var value: T }
class IntCellImpl : Cell<Int> { override var value: Int = 0 }
class IntCell(c: Cell<Int>) : Cell<Int> by c

class Registry(m: Map<String, Int>) : Map<String, Int> by m
class Names(l: List<String>) : List<String> by l
class Ints(l: List<Int>) : List<Int> by l
class Text(s: CharSequence) : CharSequence by s
class Doubler(f: (Int) -> Int) : (Int) -> Int by f
class Cmp(c: Comparator<String>) : Comparator<String> by c
