package halotukozak.kettle.testkit

import halotukozak.kettle.util.ZipFile
import tastyquery.Contexts
import tastyquery.Exceptions.MemberNotFoundException
import tastyquery.SourceLanguage
import tastyquery.Symbols
import tastyquery.Types
import java.nio.file.Path
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import tastyquery.`Types$ErasedTypeRef$ArrayTypeRef` as ArrayTypeRef
import tastyquery.`Types$ErasedTypeRef$ClassRef` as ClassRef

/**
 * Statically checks that every member a derived jar declares in TASTy has a matching member in a class file.
 *
 * The check walks every `.tasty` entry with tasty-query. For each term symbol Scala code can call it computes
 * the JVM owner class (`X`, the module class `X$`, a facade `Name$package$`) and the erased descriptor the way
 * scalac erases it, then looks the pair up in the derived jar's class files, following superclasses and
 * interfaces into the classpath. A member with no match is a [Miss]: scalac would compile a call to it, and the
 * JVM would throw `NoSuchMethodError` or `NoSuchFieldError` at run time. No compiler runs and no code executes.
 *
 * A construct the erasure computation does not model faithfully is recorded as a [Skip] with its reason, never
 * dropped silently.
 */
object TastyMemberExistence {
    data class Miss(val id: String, val detail: String)

    data class Skip(val reason: String, val id: String)

    class Report(
        val checked: Int,
        val misses: List<Miss>,
        val skips: List<Skip>
    ) {
        val skipCounts: Map<String, Int> get() = skips.groupingBy { it.reason }.eachCount().toSortedMap()
    }

    fun check(derivedJar: Path, classpath: List<Path>): Report {
        val scala2Erased = ZipFile(derivedJar.toFile()).use { zip ->
            zip.tastyFiles().associate { it.name to TastyAttributes.marksScala2Erasure(zip.getBytes(it)) }
        }
        val tastyNames = scala2Erased.keys.sorted()
        val inspector = TastyInspector.open([derivedJar] + classpath)
        ClassUniverse([derivedJar] + classpath).use { universe ->
            val walker = MemberWalker(inspector.context, universe)
            for (entry in tastyNames) walker.walkEntry(entry, scala2Erased.getValue(entry))
            return Report(walker.checked, walker.misses.sortedBy { it.id }, walker.skips.sortedBy { it.id })
        }
    }
}

private class ClassUniverse(jars: List<Path>) : AutoCloseable {
    private val zips = jars.map { ZipFile(it.toFile()) }
    private val cache = HashMap<String, JvmClass?>()

    class JvmClass(val facts: ClassFacts) {
        val methods: Set<String> = facts.methods.mapTo(HashSet()) { "${it.name}${it.descriptor}" }
        val fields: Set<String> = facts.fields.mapTo(HashSet()) { "${it.name}:${it.descriptor}" }
        val superName: String? = facts.superName?.toString()
        val interfaces: List<String> = facts.interfaces.map { it.toString() }
    }

    fun find(internalName: String): JvmClass? = cache.getOrPut(internalName) { load(internalName) }

    private fun load(internalName: String): JvmClass? {
        val entry = "$internalName.class"
        val bytes = zips.firstNotNullOfOrNull { it.getBytes(entry) }
            ?: ClassLoader.getPlatformClassLoader().getResourceAsStream(entry)?.use { it.readBytes() }
        return bytes?.let { JvmClass(ClassFileFacts.read(it)) }
    }

    sealed interface Lookup {
        data object Found : Lookup

        data class NotFound(val searched: List<String>) : Lookup

        data class UnknownClass(val internalName: String) : Lookup
    }

    fun hasMethod(owner: String, signature: String): Lookup = search(owner) { signature in it.methods }

    fun hasField(owner: String, nameAndDescriptor: String): Lookup = search(owner) { nameAndDescriptor in it.fields }

    private fun search(owner: String, matches: (JvmClass) -> Boolean): Lookup {
        val visited = LinkedHashSet<String>()
        val queue = ArrayDeque<String>()
        queue += owner
        while (queue.isNotEmpty()) {
            val name = queue.removeFirst()
            if (!visited.add(name)) continue
            val cls = find(name) ?: return Lookup.UnknownClass(name)
            if (matches(cls)) return Lookup.Found
            cls.superName?.let(queue::addLast)
            cls.interfaces.forEach(queue::addLast)
        }
        find("java/lang/Object")?.let { if (matches(it)) return Lookup.Found }
        return Lookup.NotFound(visited.toList())
    }

    override fun close() = zips.forEach { it.close() }
}

private class MemberWalker(private val context: Contexts.Context, private val universe: ClassUniverse) {
    var checked = 0
        private set
    val misses = mutableListOf<TastyMemberExistence.Miss>()
    val skips = mutableListOf<TastyMemberExistence.Skip>()

    private val erasures = Executors.newCachedThreadPool { task -> Thread(task, "erasure").apply { isDaemon = true } }

    private val nonTerminating = HashSet<String>()

    private class Unmodelled(val reason: String) : RuntimeException(reason, null, false, false)

    private var sourceLanguage = SourceLanguage.valueOf("Scala3")

    fun walkEntry(tastyEntry: String, scala2Erased: Boolean) {
        sourceLanguage = SourceLanguage.valueOf(if (scala2Erased) "Scala2" else "Scala3")
        val fqn = tastyEntry.removeSuffix(".tasty").replace('/', '.')
        try {
            if (!fqn.endsWith($$"$package")) topLevelOrNull { context.findTopLevelClass(fqn) }?.let(::walkClass)
            topLevelOrNull { context.findTopLevelModuleClass(fqn) }?.let(::walkClass)
        } catch (e: RuntimeException) {
            skips += TastyMemberExistence.Skip("tasty-unreadable", "$fqn: ${e::class.simpleName}: ${e.message}")
        }
    }

    private fun topLevelOrNull(find: () -> Symbols.ClassSymbol): Symbols.ClassSymbol? = try {
        find()
    } catch (_: MemberNotFoundException) {
        null
    }

    private fun walkClass(cls: Symbols.ClassSymbol) {
        val owner = internalName(cls)
        checkClass(owner)
        val declarations = cls.declarations(context).toKotlinList()
        for (term in declarations.filter { it.isTerm() }.map { it.asTerm() }) {
            if (term.isPrivate() || term.isModuleVal()) continue
            walkTerm(cls, owner, term)
        }
        for (nested in declarations.filter { it.isClass() }.map { it.asClass() }) {
            if (nested.isPrivate()) {
                skips += TastyMemberExistence.Skip("private class", internalName(nested))
            } else {
                walkClass(nested)
            }
        }
    }

    private fun checkClass(owner: String) {
        checked++
        if (universe.find(owner) == null) misses += TastyMemberExistence.Miss("class $owner", "no class file")
    }

    private fun walkTerm(
        cls: Symbols.ClassSymbol,
        owner: String,
        term: Symbols.TermSymbol
    ) {
        val rawName = term.name().toString()
        val id = "$owner.$rawName"
        try {
            when {
                rawName == "<init>" -> checkConstructor(cls, owner, term)

                isJavaEnumConstant(cls, term) -> checkEnumConstant(cls, owner, term)

                term.isMacro() -> skips += TastyMemberExistence.Skip("macro", id)

                // scalac expands an inline method at the call site, so no class file needs to provide it.
                term.isInline() -> skips += TastyMemberExistence.Skip("inline", id)

                else -> checkMethodLike(cls, owner, term)
            }
        } catch (e: Unmodelled) {
            skips += TastyMemberExistence.Skip(e.reason, id)
        } catch (e: MemberNotFoundException) {
            skips += TastyMemberExistence.Skip("signature type not on the tasty-query classpath", "$id: ${e.message}")
        }
    }

    private fun isJavaEnumConstant(cls: Symbols.ClassSymbol, term: Symbols.TermSymbol): Boolean =
        cls.isModuleClass() && !term.isMethod() &&
            (
                term.isEnumCase() ||
                    cls.companionClass(context).let { it.isDefined && (it.get().isJavaEnum() || it.get().isEnum()) }
            )

    private fun checkEnumConstant(
        cls: Symbols.ClassSymbol,
        owner: String,
        term: Symbols.TermSymbol
    ) {
        val (_, type) = erasedSignature(cls, term)
        val enumClass = owner.removeSuffix("$")
        checked++
        val field = "${encode(term.name().toString())}:$type"
        when (val lookup = universe.hasField(enumClass, field)) {
            ClassUniverse.Lookup.Found -> Unit

            is ClassUniverse.Lookup.NotFound ->
                misses +=
                    TastyMemberExistence.Miss("$enumClass.$field", "no such static field")

            is ClassUniverse.Lookup.UnknownClass ->
                misses += TastyMemberExistence.Miss("$enumClass.$field", "unknown class ${lookup.internalName}")
        }
    }

    private fun checkConstructor(
        cls: Symbols.ClassSymbol,
        owner: String,
        term: Symbols.TermSymbol
    ) {
        if (cls.isTrait() || cls.isModuleClass()) return
        val (params, _) = erasedSignature(cls, term)
        val descriptor = "(${params.joinToString("")})V"
        val isInner = cls.owner().isClass() && !cls.owner().asClass().isModuleClass()
        if (isInner) throw Unmodelled("constructor of an inner class (outer parameter)")
        if (cls.isEnum()) throw Unmodelled("constructor of an enum class")
        expectMethod(owner, "<init>", descriptor)
    }

    private fun checkMethodLike(
        cls: Symbols.ClassSymbol,
        owner: String,
        term: Symbols.TermSymbol
    ) {
        val name = encode(term.targetName(context).toString())
        val (params, result) = erasedSignature(cls, term)
        if (cls.isDerivedValueClass(context) && term.isMethod()) {
            // scalac calls a member of a value class as `name$extension` on the companion, receiver first.
            val receiver = underlyingDescriptor(cls)
            expectMethod(
                "$owner$",
                "$name\$extension",
                "($receiver${params.joinToString("")})$result",
            )
            return
        }
        expectMethod(owner, name, "(${params.joinToString("")})$result")
        if (term.kind().toString() == "Var") {
            // A setter is called by the Scala name: scalac does not carry @targetName over to it.
            expectMethod(owner, "${encode(term.name().toString())}_\$eq", "($result)V")
        }
    }

    /** The erased underlying type of a value class: the one parameter of its constructor. */
    private fun underlyingDescriptor(cls: Symbols.ClassSymbol): String {
        val constructor = cls.declarations(context).toKotlinList().firstOrNull {
            it.isTerm() && it.name().toString() == "<init>"
        } ?: throw Unmodelled("value class without a constructor")
        return erasedSignature(cls, constructor.asTerm()).first.singleOrNull()
            ?: throw Unmodelled("value class constructor without exactly one parameter")
    }

    private fun expectMethod(
        owner: String,
        name: String,
        descriptor: String
    ) {
        checked++
        val lookup = universe.hasMethod(owner, "$name$descriptor")
        val id = "$owner.$name$descriptor"
        when (lookup) {
            ClassUniverse.Lookup.Found -> Unit

            is ClassUniverse.Lookup.NotFound -> misses += TastyMemberExistence.Miss(id, "no such method")

            is ClassUniverse.Lookup.UnknownClass ->
                misses += TastyMemberExistence.Miss(id, "unknown class ${lookup.internalName}")
        }
    }

    private fun erasedSignature(cls: Symbols.ClassSymbol, term: Symbols.TermSymbol): Pair<List<String>, String> {
        val params = mutableListOf<String>()
        var tpe: Types.TypeOrMethodic = term.declaredType()
        while (true) {
            when (val current = tpe) {
                is Types.MethodType -> {
                    current.paramTypes().toKotlinList().mapTo(params) { descriptorOf(cls, it, keepUnit = false) }
                    tpe = current.resultType()
                }

                is Types.PolyType -> {
                    if (current.paramTypeBounds().toKotlinList().any { it.toString().contains("AndType") }) {
                        throw Unmodelled("type parameter with an intersection bound")
                    }
                    tpe = current.resultType()
                }

                is Types.ByNameType -> tpe = current.resultType()

                is Types.Type -> return params to descriptorOf(cls, current, keepUnit = true)

                else -> throw Unmodelled("unrecognised declared type ${current::class.simpleName}")
            }
        }
    }

    private fun descriptorOf(
        cls: Symbols.ClassSymbol,
        tpe: Types.Type,
        keepUnit: Boolean
    ): String {
        if (tpe is Types.AppliedType && tpe.tycon().toString().contains("<repeated>")) {
            return "Lscala/collection/immutable/Seq;"
        }
        return try {
            descriptorOf(erase(tpe, keepUnit))
        } catch (_: MemberNotFoundException) {
            descriptorOfUnresolved(cls, tpe, keepUnit)
        }
    }

    /**
     * tasty-query cannot resolve `TypeRef(ThisType(C), T)` for a class type parameter the derived TASTy does not
     * list among the class declarations. Erasure of such a reference is the erasure of the parameter's upper
     * bound, and erasure of an applied type is the erasure of its constructor.
     */
    private fun descriptorOfUnresolved(
        cls: Symbols.ClassSymbol,
        tpe: Types.Type,
        keepUnit: Boolean
    ): String = when {
        tpe is Types.TypeRef -> {
            val typeParam = enclosingTypeParams(cls).firstOrNull { it.name() == tpe.name() }
                ?: throw Unmodelled("type reference unresolvable by tasty-query")
            descriptorOf(cls, typeParam.declaredBounds().high(), keepUnit)
        }

        tpe is Types.AppliedType && !tpe.tycon().toString().contains("Array") ->
            descriptorOf(cls, tpe.tycon() as Types.Type, keepUnit)

        else -> throw Unmodelled("array or compound type over an unresolvable type reference")
    }

    private fun enclosingTypeParams(cls: Symbols.ClassSymbol): List<Symbols.ClassTypeParamSymbol> =
        generateSequence<Symbols.Symbol>(cls) { it.owner() }
            .takeWhile { it.isClass() }
            .flatMap { it.asClass().typeParams().toKotlinList() }
            .toList()

    private fun erase(tpe: Types.Type, keepUnit: Boolean): Types.ErasedTypeRef {
        val key = tpe.toString()
        if (key in nonTerminating) throw Unmodelled(NON_TERMINATING)
        val erasure = erasures.submit<Types.ErasedTypeRef> {
            Types.ErasedTypeRef.erase(tpe, sourceLanguage, keepUnit, context)
        }
        try {
            return erasure.get(ERASURE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        } catch (_: TimeoutException) {
            nonTerminating += key
            throw Unmodelled(NON_TERMINATING)
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }

    private fun descriptorOf(ref: Types.ErasedTypeRef): String = when (ref) {
        is ArrayTypeRef -> "[".repeat(ref.dimensions()) + descriptorOf(ref.base())
        is ClassRef -> classDescriptor(ref.cls())
    }

    private fun classDescriptor(cls: Symbols.ClassSymbol): String {
        val name = internalName(cls)
        return PRIMITIVES[name] ?: if (cls.isDerivedValueClass(context)) {
            throw Unmodelled("value class in a signature")
        } else {
            "L$name;"
        }
    }

    private fun internalName(cls: Symbols.ClassSymbol): String {
        val own = encode(cls.name().toString())
        val owner = cls.owner()
        return when {
            owner.isPackage() -> packagePath(owner.asPackage()) + own
            owner.isClass() -> owner.asClass().let { internalName(it).removeSuffix("$") } + "$" + own
            else -> throw Unmodelled("class owned by ${owner::class.simpleName}")
        }
    }

    private fun packagePath(pkg: Symbols.PackageSymbol): String {
        val segments = generateSequence<Symbols.PackageSymbol>(pkg) { current ->
            val parent: Symbols.PackageSymbol? = if (current.isRootPackage()) null else current.owner()
            parent
        }.filterNot { it.isRootPackage() || it.isEmptyPackage() }
            .map { it.name().toString() }
            .toList()
            .reversed()
        return segments.joinToString("") { "$it/" }
    }
}

private val PRIMITIVES = mapOf(
    "scala/Int" to "I",
    "scala/Long" to "J",
    "scala/Double" to "D",
    "scala/Float" to "F",
    "scala/Boolean" to "Z",
    "scala/Char" to "C",
    "scala/Byte" to "B",
    "scala/Short" to "S",
    "scala/Unit" to "V",
    "scala/Nothing" to $$"Lscala/runtime/Nothing$;",
    "scala/Null" to $$"Lscala/runtime/Null$;",
)

private const val ERASURE_TIMEOUT_SECONDS = 4L

private const val NON_TERMINATING = "tasty-query erasure does not terminate"

private val OPERATOR_NAMES = mapOf(
    '~' to "tilde",
    '=' to "eq",
    '<' to "less",
    '>' to "greater",
    '!' to "bang",
    '#' to "hash",
    '%' to "percent",
    '^' to "up",
    '&' to "amp",
    '|' to "bar",
    '*' to "times",
    '/' to "div",
    '+' to "plus",
    '-' to "minus",
    ':' to "colon",
    '\\' to "bslash",
    '?' to "qmark",
    '@' to "at",
)

/** The JVM name scalac gives a Scala name: operator characters become `$plus`, `$minus`, ... */
private fun encode(name: String): String {
    if (name.startsWith("<")) return name
    return buildString {
        for (char in name) {
            val operator = OPERATOR_NAMES[char]
            when {
                operator != null -> append('$').append(operator)
                Character.isJavaIdentifierPart(char) && !char.isIdentifierIgnorable() -> append(char)
                else -> append("\$u%04X".format(char.code))
            }
        }
    }
}
