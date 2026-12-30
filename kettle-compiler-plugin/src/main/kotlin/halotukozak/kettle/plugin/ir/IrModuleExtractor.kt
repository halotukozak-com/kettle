@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.plugin.ir

import halotukozak.kettle.metadata.InlineCalleeReader
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KClassShape
import halotukozak.kettle.model.intermediate.KDeclKind
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KSecondaryConstructor
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeAliasDecl
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVariance
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.PropertyExtraction
import halotukozak.kettle.model.intermediate.extensionPropertyAccessors
import halotukozak.kettle.util.DeepRecursiveFunction3
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.OUTER_BASE_NAME
import halotukozak.kettle.util.asExtension
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.callRecursive
import halotukozak.kettle.util.freshName
import halotukozak.kettle.util.holds
import halotukozak.kettle.util.invoke
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.toNonEmpty
import halotukozak.kettle.util.toNonEmptyOrNull
import org.jetbrains.kotlin.backend.jvm.lower.getFileClassInfo
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.DescriptorVisibility
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrEnumEntry
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrTypeAlias
import org.jetbrains.kotlin.ir.declarations.IrTypeParameter
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.symbols.IrClassSymbol
import org.jetbrains.kotlin.ir.symbols.IrTypeParameterSymbol
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.IrTypeProjection
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.classifierOrNull
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.isNothing
import org.jetbrains.kotlin.ir.types.isNullableNothing
import org.jetbrains.kotlin.ir.types.makeNullable
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.util.classId
import org.jetbrains.kotlin.ir.util.classIdOrFail
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.util.isInterface
import org.jetbrains.kotlin.ir.util.primaryConstructor
import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.kotlin.types.Variance

/**
 * Reads a finished Kotlin IR module into the language-neutral [KModule] the mapper consumes.
 *
 * Runs from `IrGenerationExtension.generate` -- after Fir2Ir, before any JVM lowering: `IrFile.declarations`
 * holds top-level functions/properties DIRECTLY (no `FooKt` facade class yet), and no `.class` file has
 * been written, so nothing here may touch compiler output. Nothing in the returned model references
 * `org.jetbrains.kotlin.*` -- the whole point of the seam, enforced from the other side by
 * `:kettle-model:checkModelPurity`. Parameter navigation (regular/context/extension-receiver/dispatch-receiver)
 * goes through the seam in `ir/IrCompat.kt`, one file per supported Kotlin-major line.
 *
 * Kotlin's own synthetic data-class members (`equals`/`hashCode`/`toString` when Fir2Ir-generated, `copy`,
 * `componentN`) and enum statics (`values`/`valueOf`/`entries`) are deliberately excluded -- Kettle
 * synthesizes the Scala-shaped equivalents fresh instead of copying Kotlin's, which differ in name, arity
 * convention and protocol surface (verified against real kotlinc by
 * [DataClassIrOriginTest][halotukozak.kettle.plugin.DataClassIrOriginTest]).
 *
 * `DispatchReceiver` is ignored unconditionally -- already correct for a member extension function, which
 * carries BOTH a DispatchReceiver for the enclosing class's `this` AND an ExtensionReceiver for the
 * extended type (verified by [ExtensionReceiverIrProbeTest][halotukozak.kettle.plugin.ExtensionReceiverIrProbeTest]).
 */
internal class IrModuleExtractor(
    private val jvmActualOfExpectClass: (String) -> String? = { null },
    private val inlineCallees: InlineCalleeReader? = null,
) {
    companion {
        private val COMPONENT_N = Regex("^component[0-9]+$")
        private val DATA_CLASS_OVERRIDABLE = ["equals", "hashCode", "toString"]
        private val ENUM_SYNTHETIC_NAMES = ["values", "valueOf", "entries"]

        // Verified against a real kotlinc; must stay in sync with
        // halotukozak.kettle.plugin.DataClassIrOriginTest.SYNTHESIZED_MEMBER_ORIGIN_NAME.
        private const val SYNTHESIZED_MEMBER_ORIGIN = "GENERATED_DATA_CLASS_MEMBER"

        /** Kettle's synthesized extension-receiver name when Kotlin's own IR name is not a legal identifier. */
        internal const val RECEIVER_BASE_NAME: String = "self"

        private val PLAIN_IDENTIFIER = Regex("^[A-Za-z_][A-Za-z0-9_]*$")

        /** Kotlin's 8 JVM-primitive-backed builtins -- the same key set `Scala3TypeMapping.NULLABLE_PRIMITIVE_BOXES` uses. */
        private val PRIMITIVE_BACKED_BUILTINS = [
            NES("kotlin.Int"),
            NES("kotlin.Long"),
            NES("kotlin.Short"),
            NES("kotlin.Byte"),
            NES("kotlin.Boolean"),
            NES("kotlin.Char"),
            NES("kotlin.Float"),
            NES("kotlin.Double"),
        ]
    }

    /**
     * Identifies one parameter of an `expect` function or constructor by its function's fully qualified
     * name, its regular parameter types and its own name -- everything an `actual` counterpart repeats
     * verbatim, since Kotlin requires the two signatures to match.
     */
    private data class ParameterKey(
        val owner: String,
        val parameterTypes: List<KTypeRef>,
        val name: String
    )

    /**
     * The parameters that carry a default value on their `expect` declaration. A K1 front end (Kotlin 1.9)
     * keeps `expect` declarations in the IR beside their `actual`s and leaves the default values on the
     * `expect` side only; K2 drops the `expect` declarations and puts the defaults on the `actual`. Empty
     * on K2, so the lookup in [toKotlin] never changes anything there.
     */
    private var expectDefaults: Set<ParameterKey> = emptySet()

    internal fun extract(module: IrModuleFragment): KModule {
        expectDefaults = collectExpectDefaults(module.files.flatMap { it.declarations })
        return KModule(files = module.files.map { extractFile(it) })
    }

    /** Walks the declarations with an explicit work list, so a deeply nested class chain cannot overflow the stack. */
    private fun collectExpectDefaults(roots: List<IrDeclaration>): Set<ParameterKey> {
        val keys = mutableSetOf<ParameterKey>()
        val pending = ArrayDeque(roots)
        while (pending.isNotEmpty()) {
            when (val declaration = pending.removeLast()) {
                is IrClass -> pending.addAll(declaration.declarations)

                is IrFunction if declaration.isExpect ->
                    declaration
                        .regularParameters
                        .filter { it.defaultValue != null }
                        .mapTo(keys) { it.parameterKey(declaration) }

                else -> {}
            }
        }
        return keys
    }

    private fun IrValueParameter.parameterKey(function: IrFunction): ParameterKey = ParameterKey(
        owner = function.fqNameWhenAvailable?.asString().orEmpty(),
        parameterTypes = function.regularParameters.map { it.type.toKotlin() },
        name = name.asString(),
    )

    private fun IrValueParameter.hasDefaultValue(): Boolean = defaultValue != null ||
        (parent as? IrFunction)?.let { parameterKey(it) in expectDefaults } == true

    private fun extractFile(file: IrFile): KFileDecl {
        val pkg = file.packageFqName.asString()
        val classes = mutableListOf<KClassDecl>()
        val functions = mutableListOf<KFunctionDecl>()
        val properties = mutableListOf<KPropertyDecl>()
        val typeAliases = mutableListOf<KTypeAliasDecl>()
        for (decl in file.declarations) {
            when (decl) {
                is IrClass if !decl.isExpect -> extractClass(pkg, decl, file)?.let(classes::add)

                is IrSimpleFunction if !decl.isExpect && decl.isEligibleMember() ->
                    functions +=
                        extractFunction(decl, file)

                is IrProperty if !decl.isExpect && !decl.isUnrepresentableContextual() -> {
                    val extracted = extractProperty(decl, file)
                    properties += extracted.properties
                    functions += extracted.functions
                }

                is IrTypeAlias if decl.visibility.toKVisibility() == KVisibility.PUBLIC -> {
                    typeAliases += KTypeAliasDecl(
                        name = NES(decl.name.asString()),
                        target = decl.expandedType.toKotlin(),
                        // A GENERIC alias is carried through (not filtered) so the mapper -- the only
                        // component with an UnsupportedFeature channel -- can refuse it with a location.
                        typeParameterNames = decl.typeParameters.map { it.name.asString() },
                        location = decl.locationIn(file),
                    )
                }

                else -> {
                    // IrScript, IrField, non-public type aliases, fake overrides: out of scope
                }
            }
        }
        // KFileDecl.jvmFacadeInternalName's own contract: null when the file declares no top-level
        // functions or properties -- there is then nothing a runtime-backing forwarder would ever need to
        // target on this file's facade, and computing it unconditionally would be a wasted IR read. A type
        // alias is a pure TASTY-level declaration with no JVM member behind it, so a typealias-only file
        // still has no facade name -- kotlinc emits no facade class for it to target.
        val facadeInternalName = ifOrNull(functions.isNotEmpty() || properties.isNotEmpty()) {
            file.jvmFacadeInternalName()
        }
        return KFileDecl(
            packageName = pkg.toNonEmptyOrNull(),
            fileName = NES(file.fileEntry.name.substringAfterLast('/')),
            classes = classes,
            topLevelFunctions = functions.map { it.copy(jvmOwnerInternalName = facadeInternalName) },
            topLevelProperties = properties.map { it.copy(jvmOwnerInternalName = facadeInternalName) },
            jvmFacadeInternalName = facadeInternalName,
            topLevelTypeAliases = typeAliases,
        )
    }

    /**
     * The real JVM internal name of the class kotlinc emits for [this] file's top-level declarations —
     * `arrow/core/EitherKt` for `@file:JvmMultifileClass` + `@file:JvmName("EitherKt")`, `kettle/sample/Custom`
     * for `@file:JvmName("Custom")`, `kettle/sample/TopsKt` for a plain file.
     *
     * Reuses `getFileClassInfo(IrFile)` — the same utility Kotlin's own `FileClassLowering` JVM-backend
     * pass uses to build the real `FooKt` facade class later — rather than re-deriving the naming rule from
     * `@JvmName`/`@JvmMultifileClass` annotations by hand. [JvmFileClassInfo.getFacadeClassFqName] is used
     * (not `getFileClassFqName`) because a `@file:JvmMultifileClass` facade — not either part class —
     * carries the public static forwarders a runtime-backing forwarder must target.
     */
    private fun IrFile.jvmFacadeInternalName(): JvmInternalName =
        JvmInternalName(getFileClassInfo().facadeClassFqName.asString().replace('.', '/'))

    private class ExtractionSite(val pkg: String, val file: IrFile)

    private val extractClassFunction: DeepRecursiveFunction3<IrClass, ExtractionSite, JvmInternalName?, KClassDecl?> =
        DeepRecursiveFunction { [irClass, site, ownerInternalName] ->
            val pkg = site.pkg
            val file = site.file
            nullable {
                // ANNOTATION_CLASS/ENUM_ENTRY stay out of scope (toKDeclKind returns null for both, as a
                // defensive backstop for any caller that bypasses this guard). A single unsupported declaration
                // skips gracefully here rather than aborting the whole module's extraction.
                assume(irClass.kind != ClassKind.ANNOTATION_CLASS && irClass.kind != ClassKind.ENUM_ENTRY)
                // superTypes is FLAT with no guaranteed ordering — partition, never index.
                val [interfaces, classes] = irClass.superTypes.partition { it.isInterfaceType() }
                require(classes.size <= 1) {
                    "${irClass.name}: a Kotlin class has at most one superclass, got " +
                        classes.joinToString { it.toString() }
                }
                val kind = irClass.kind.toKDeclKind().nn()
                // `kotlin.Any` appears as a class-kind entry in `superTypes` ONLY when a class or interface
                // declares literally zero explicit supertypes (`class Foo` -> [Any]); it is omitted the moment ANY
                // explicit supertype is present, even an interface-only one. So for an INTERFACE, the single
                // class-kind entry -- if present -- IS that placeholder Any, which KClassDecl's invariant says
                // interfaces never carry as a superClass; drop it there rather than surface a phantom superclass.
                // For a CLASS/OBJECT with interface-only supertypes, `classes` is legitimately empty and
                // `superClass` is null -- callers must treat null as "implicitly kotlin.Any".
                val superClass = ifOrNull(kind != KDeclKind.INTERFACE) { classes.singleOrNull()?.toKotlin() }
                val ctorParams = extractPrimaryConstructorParams(irClass)
                val secondaryConstructors = extractSecondaryConstructors(irClass, file)
                // Generic-outer-refusal detection: an inner class's OWN typeParameters never exposes the captured
                // outer type parameter (e.g. GInner's typeParameters is always just ["Q"]), so the actual signal is
                // whether the OUTER class itself declares its own type parameters.
                val isOuterGeneric = irClass.isInner &&
                    (irClass.parent as? IrClass)?.typeParameters?.isNotEmpty() ?: false
                // IrEnumEntry is a distinct IR declaration type, not an IrClass, so it is invisible to every
                // filterIsInstance<IrClass>() walk in this class; read separately, only for an ENUM_CLASS. List
                // order is IR declaration order, which is Kotlin's ordinal order.
                val entries = if (kind == KDeclKind.ENUM_CLASS) {
                    irClass.declarations.filterIsInstance<IrEnumEntry>().map {
                        KEnumEntry(name = NES(it.name.asString()), hasBodyOverride = it.correspondingClass != null)
                    }
                } else {
                    []
                }
                // Sealed subclasses are read, not computed: Kotlin's K2 frontend runs
                // FirSealedClassInheritorsProcessor as a two-pass collector/transformer over every file in the
                // module, and Fir2Ir copies the result onto IrClass.sealedSubclasses -- all strictly before
                // IrGenerationExtension.generate is invoked. The list is DIRECT children only, at every nesting
                // level (a grandchild attaches to its own immediate sealed parent, never an ancestor). Kotlin's own
                // JVM backend trusts this same field to emit the Java 17+ PermittedSubclasses attribute.
                val isSealed = irClass.modality == Modality.SEALED
                val sealedChildren = if (isSealed) irClass.sealedSubclasses.map { it.toKSealedSubclass() } else []
                val classInternalName = jvmInternalNameOf(pkg, irClass, ownerInternalName)
                val shape: KClassShape = when (kind) {
                    KDeclKind.CLASS -> KPlainClass(
                        isData = irClass.isData,
                        isInner = irClass.isInner,
                        isOuterGeneric = isOuterGeneric,
                        isValueClass = irClass.isValue,
                        isSealed = isSealed,
                        sealedSubclasses = sealedChildren,
                    )

                    KDeclKind.INTERFACE -> KInterface(isSealed = isSealed, sealedSubclasses = sealedChildren)

                    KDeclKind.OBJECT -> KObject(isCompanion = irClass.isCompanion, isData = irClass.isData)

                    KDeclKind.ENUM_CLASS -> KEnumClass(entries = entries)
                }
                // Kotlin synthesizes `entries` as a PROPERTY (`val entries: EnumEntries<T>`), not a function --
                // `isEligibleMember()` below only screens IrSimpleFunction, so without this filter the property
                // leaks straight into the mapper, which has no representation for the generic
                // `kotlin.enums.EnumEntries` type and reports a diagnostic on every real Kotlin enum.
                //
                // `!it.isFakeOverride` matters here too: every `enum class` genuinely inherits `name`/`ordinal`
                // from `kotlin.Enum<T>` as real, materialized FAKE_OVERRIDE `IrProperty` declarations in the
                // enum's own `declarations` list, and without this filter both leak into `KClassDecl.properties`
                // as if they were user-declared members.
                val extractedProperties = irClass.declarations
                    .asSequence()
                    .filterIsInstance<IrProperty>()
                    .filter { !it.isFakeOverride }
                    .filter { !(kind == KDeclKind.ENUM_CLASS && it.name.asString() in ENUM_SYNTHETIC_NAMES) }
                    .filter { !it.isUnrepresentableContextual() }
                    .map { it to extractProperty(it, file, ownerIsValueClass = irClass.isValue) }
                    .toList()
                KClassDecl(
                    packageName = pkg.toNonEmptyOrNull(),
                    simpleName = NES(irClass.name.asString()),
                    shape = shape,
                    typeParameters = irClass.typeParameters.map { it.toKotlin() },
                    superClass = superClass,
                    superInterfaces = interfaces.map { it.toKotlin() },
                    functions = irClass.declarations
                        .asSequence()
                        .filterIsInstance<IrSimpleFunction>()
                        .filter { it.isEligibleMember() }
                        .map {
                            val function = extractFunction(it, file, ownerIsValueClass = irClass.isValue)
                            function.copy(
                                jvmOwnerInternalName = classInternalName,
                                hasDispatchableTwin = function.hasDispatchableTwin &&
                                    !(irClass.isPlainObject && it.hasJvmStatic),
                            )
                        }.toList() +
                        extractedProperties.flatMap { (_, extraction) ->
                            extraction.functions.map { it.copy(jvmOwnerInternalName = classInternalName) }
                        },
                    properties = extractedProperties.flatMap { (property, extraction) ->
                        extraction.properties.map {
                            it.copy(
                                jvmOwnerInternalName = classInternalName,
                                jvmGetterIsStatic = irClass.isPlainObject && property.isJvmStatic(),
                            )
                        }
                    },
                    primaryConstructorParams = ctorParams,
                    secondaryConstructors = secondaryConstructors,
                    nested = irClass.declarations.filterIsInstance<IrClass>().mapNotNull {
                        callRecursive(it, site, classInternalName)
                    },
                    primaryConstructorVisibility = irClass.primaryConstructor?.visibility?.toKVisibility()
                        ?: KVisibility.PUBLIC,
                    hasPrimaryConstructor = irClass.primaryConstructor != null,
                    // A Kotlin `sealed class` cannot be instantiated — its Scala 3 counterpart is a
                    // `sealed abstract class`, so the ABSTRACT flag is set here too.
                    isAbstract = irClass.modality == Modality.ABSTRACT || irClass.modality == Modality.SEALED ||
                        irClass.kind == ClassKind.INTERFACE,
                    visibility = irClass.visibility.toKVisibility(),
                    location = irClass.locationIn(file),
                )
            }
        }

    private fun extractClass(
        pkg: String,
        irClass: IrClass,
        file: IrFile,
        /**
         * The JVM internal name of the OUTER class [irClass] is nested inside, or null for a top-level
         * class. A companion object is reached through this SAME recursive [nested] walk — without this,
         * its own [classInternalName] would compute as if it were top-level (`kettle/sample/Companion`
         * instead of the real `$`-joined `kettle/sample/Point$Companion`), giving the companion's own
         * functions/properties the wrong `jvmOwnerInternalName` and a NoSuchMethodError at runtime. Only a
         * `$`-join is needed: a class nested more than one level down is out of scope elsewhere in this
         * pipeline.
         */
        ownerInternalName: JvmInternalName? = null,
    ): KClassDecl? = extractClassFunction(irClass, ExtractionSite(pkg, file), ownerInternalName)

    private fun extractPrimaryConstructorParams(irClass: IrClass): List<KValueParam> {
        // Extracted for every class, not just data classes — sealed subtypes need primary-constructor
        // parameters too, and a non-data class's parameters are otherwise unreachable.
        val declaredCtorParams = irClass.primaryConstructor
            ?.regularParameters
            ?.asSequence()
            ?.map { it.toKotlin() }
            ?.toList()
            .orEmpty()

        // An `inner class`'s primary constructor additionally carries a leading dispatch-receiver
        // parameter holding the OUTER INSTANCE, as the first JVM argument
        // (`Outer$Inner.<init>(Lkettle/sample/Outer;I)V`). Without it, the regular-parameters read above
        // drops it silently, producing a wrong-arity constructor and a NoSuchMethodError at runtime. It is folded in
        // here as an ORDINARY LEADING VALUE PARAMETER -- the same move already made for an extension
        // receiver, so the mapper, pickler and every runtime-backing path need no change at all: they
        // already treat every entry in primaryConstructorParams uniformly. The IR name of this parameter
        // is a compiler-internal synthetic and not a legal Scala identifier, so a collision-safe name is
        // synthesized from OUTER_BASE_NAME exactly as receiverName() does from RECEIVER_BASE_NAME.
        val outerParam = ifOrNull(irClass.isInner) {
            irClass.primaryConstructor
                ?.dispatchReceiver
                ?.let { dispatch ->
                    KValueParam(
                        name = freshName(OUTER_BASE_NAME, declaredCtorParams.map { it.name }),
                        type = dispatch.type.toKotlin(),
                    )
                }
        }
        return listOfNotNull(outerParam) + declaredCtorParams
    }

    private fun extractSecondaryConstructors(irClass: IrClass, file: IrFile): List<KSecondaryConstructor> {
        // `IrConstructor` is a distinct IR type from `IrSimpleFunction` and stays excluded from every
        // `filterIsInstance<IrSimpleFunction>()` walk below; this is the one additional `IrConstructor` read.
        return irClass.declarations
            .asSequence()
            .filterIsInstance<IrConstructor>()
            .filter { !it.isPrimary && !it.isHiddenDeprecated }
            .map { ctor ->
                KSecondaryConstructor(
                    params = ctor.regularParameters.map { it.toKotlin() },
                    location = ctor.locationIn(file),
                    visibility = ctor.visibility.toKVisibility(),
                )
            }.toList()
    }

    private fun jvmInternalNameOf(
        pkg: String,
        irClass: IrClass,
        ownerInternalName: JvmInternalName?
    ): JvmInternalName {
        // The owning class/object's own JVM class -- `<pkg>/<ClassName>` for a top-level declaration (e.g.
        // `kettle/sample/Solo`), or `<ownerInternalName>$<ClassName>` for one nested one level down (e.g. a
        // companion object) -- matching kotlinc's own `$`-joined nested-class naming.
        return when {
            ownerInternalName != null -> ownerInternalName.child(irClass.name.asString())
            pkg.isEmpty() -> JvmInternalName(irClass.name.asString())
            else -> JvmInternalName("${pkg.replace('.', '/')}/${irClass.name.asString()}")
        }
    }

    private fun extractFunction(
        function: IrSimpleFunction,
        file: IrFile,
        ownerIsValueClass: Boolean = false,
    ): KFunctionDecl {
        val regular = function.regularParameters
        val receiver = function.extensionReceiver
        // Kotlin context parameters (`context(name: Type)`) are represented here, like the ExtensionReceiver
        // above. The raw IR name is used DIRECTLY -- ContextParameterIrProbeTest verified it is already a legal identifier (e.g.
        // "logger"), so no receiverName()-style synthesis is needed.
        val contextParams = function.contextParameters
        val returnType = function.returnType.toKotlin().markedIfBoxedOverrideOf(function)
        val delegates = function.delegatesToSiblingOverload()
        return KFunctionDecl(
            name = NES(function.name.asString()),
            returnType = returnType,
            typeParameters = function.typeParameters.map { it.toKotlin() },
            valueParameters = regular.map { it.toKotlin() },
            extensionReceiver = receiver?.let {
                KValueParam(
                    name = receiverName(
                        it,
                        regular.map { p -> p.name.asString() } + contextParams.map { p -> p.name.asString() },
                    ),
                    type = it.type.toKotlin(),
                )
            },
            contextParameters = contextParams.map { it.toKotlin() },
            hasParameterClause = true,
            isAbstract = function.modality == Modality.ABSTRACT,
            isFinal = function.modality == Modality.FINAL,
            visibility = function.visibility.toKVisibility(),
            location = function.locationIn(file),
            isOperator = function.isOperator,
            isSuspend = function.isSuspend,
            jvmMethodName = function.jvmNameAnnotation?.takeIf { it != function.name.asString() }?.toNonEmptyOrNull(),
            // Only a value class's own member can compile static-only (measured: an ordinary interface
            // override or an Any member like equals/hashCode/toString always has a real instance twin) --
            // every other function keeps the default `true` unconditionally.
            hasDispatchableTwin = !ownerIsValueClass || function.overriddenSymbols.isNotEmpty(),
            hostHoldsReifiedMarker = function.hostHoldsReifiedMarker(inlineCallees),
            reifiedMarkersAreSimple = delegates || function.reifiedMarkersAreSimple(inlineCallees),
            reifiedDelegatesToOverload = delegates,
            reifiedKTypeParameterNames = function.reifiedTypeOfParameterNames(inlineCallees),
        )
    }

    private fun KTypeRef.markedIfBoxedOverrideOf(accessor: IrSimpleFunction?): KTypeRef =
        if (dottedName in PRIMITIVE_BACKED_BUILTINS && accessor?.overridesBoxedSupertypeReturn() == true) {
            copy(overridesPrimitiveGenericSupertypeMember = true)
        } else {
            this
        }

    /**
     * True when [this@overridesBoxedSupertypeReturn] overrides, at any level, a member whose own DECLARED return type
     * is not itself a non-null primitive-backed builtin -- a bare type parameter of the owner (`GRepo<T> { fun of(): T }`
     * overridden by `AppliedIntRepo : GRepo<Int>`) or a reference type (`open fun valueToDB(): Any` overridden by
     * `override fun valueToDB(): Int`). kotlinc compiles a primitive return that narrows a reference one as the box, and
     * keeps the box in every further override of that member.
     */
    private fun IrSimpleFunction.overridesBoxedSupertypeReturn(): Boolean = overriddenSymbols.any { symbol ->
        val overridden = symbol.owner
        val returnType = overridden.returnType
        returnType.isMarkedNullable() ||
            returnType.classFqName?.asString()?.let { NES(it) } !in PRIMITIVE_BACKED_BUILTINS ||
            overridden.overridesBoxedSupertypeReturn()
    }

    /** A nullable primitive (`Long?`) is boxed, and an override that narrows it to `Long` keeps the boxed return. */
    private fun IrSimpleFunction.overridesNullableReturn(): Boolean =
        overriddenSymbols.any { it.owner.returnType.isMarkedNullable() }

    /**
     * The name Kettle gives an extension receiver in emitted TASTY.
     *
     * Kotlin's own IR name for this parameter is a compiler-internal synthetic (`<this>`, verified by
     * `ExtensionReceiverIrProbeTest`) and is NOT guaranteed to be a legal Scala identifier, so it is used
     * ONLY when it happens to be one. Otherwise a deterministic [RECEIVER_BASE_NAME] is synthesized, with
     * `_` appended as many times as needed to avoid colliding with a name in [takenNames] (a collision
     * would violate `KFunctionDecl`'s own invariant and throw during a real Kotlin build).
     *
     * [takenNames] must include both the function's own value-parameter names and its context-parameter
     * names — Kotlin's own compiler already rejects a source-level collision between a context parameter
     * and a value parameter, but nothing stops a SYNTHESIZED receiver name from colliding with a real
     * context-parameter name unless it is included here too.
     */
    private fun receiverName(receiver: IrValueParameter, takenNames: List<String>): NonEmptyString {
        val raw = receiver.name.asString()
        val base = if (PLAIN_IDENTIFIER.matches(raw)) raw else RECEIVER_BASE_NAME
        return generateSequence(base) { it + "_" }.first { it !in takenNames }.toNonEmpty()
    }

    /**
     * An ordinary property becomes a [KPropertyDecl]. An extension property has no property shape, so it becomes
     * the getter, and for a `var` the setter, it compiles to (see [extensionPropertyAccessors]); its own type
     * parameters live on those accessor functions in IR, so they stay on the declaration and never need an
     * enclosing class to be qualified against. An accessor's `@JvmName` supplies its real compiled name.
     */
    private fun extractProperty(
        property: IrProperty,
        file: IrFile,
        ownerIsValueClass: Boolean = false,
    ): PropertyExtraction = if (property.hasExtensionReceiver()) {
        PropertyExtraction(functions = extractExtensionAccessors(property, file))
    } else {
        PropertyExtraction(properties = [extractOrdinaryProperty(property, file, ownerIsValueClass)])
    }

    private fun extractExtensionAccessors(property: IrProperty, file: IrFile): List<KFunctionDecl> {
        val getter = property.getter ?: return []
        val receiver = getter.extensionReceiver ?: return []
        val setter = property.setter
        val name = property.name.asString()
        return extensionPropertyAccessors(
            name = NES(name),
            receiver = KValueParam(name = receiverName(receiver, []), type = receiver.type.toKotlin()),
            typeParameters = getter.typeParameters.map { it.toKotlin() },
            contextParameters = getter.contextParameters.map { it.toKotlin() },
            type = getter.returnType.toKotlin(),
            getterJvmName = (getter.jvmNameAnnotation ?: JvmAbi.getterName(name)).toNonEmpty(),
            setterJvmName = setter?.let { (it.jvmNameAnnotation ?: JvmAbi.setterName(name)).toNonEmpty() },
            isAbstract = property.modality == Modality.ABSTRACT,
            isFinal = property.modality == Modality.FINAL,
            visibility = property.visibility.toKVisibility(),
            location = property.locationIn(file),
            jvmOwnerInternalName = null,
        )
    }

    private fun extractOrdinaryProperty(
        property: IrProperty,
        file: IrFile,
        ownerIsValueClass: Boolean
    ): KPropertyDecl {
        val type = property.getter?.returnType
            ?: property.backingField?.type
            ?: error("${property.name}: property has neither a getter nor a backing field to read a type from")
        val isOverride = property.getter
            ?.overriddenSymbols
            .orEmpty()
            .isNotEmpty()
        return KPropertyDecl(
            name = NES(property.name.asString()),
            type = type.toKotlin().let {
                if (property.origin.isDelegatedMember || property.getter?.overridesNullableReturn() == true) {
                    it.markedIfBoxedOverrideOf(property.getter)
                } else {
                    it
                }
            },
            // An internal setter is compiled under a mangled name that a consumer cannot call.
            isMutable = property.isVar && property.setter?.visibility?.toKVisibility() != KVisibility.INTERNAL,
            isAbstract = property.modality == Modality.ABSTRACT,
            isFinal = property.modality == Modality.FINAL,
            visibility = property.visibility.toKVisibility(),
            location = property.locationIn(file),
            // Pre-JVM-lowering IR names a getter `<get-x>`; the real compiled name follows kotlinc's
            // own getX/isX convention (JvmAbi.getterName) unless @JvmName renames it, not the IR symbol's raw
            // name. A `const val`
            // compiles to a public static field and no getter at all, which the metadata front end reports
            // as the field name with no getter name, so the IR route reports the same. A `@JvmField` property has no
            // accessors either.
            jvmGetterName = ifOrNull(!property.isConst && !property.isJvmField()) {
                property.getter
                    ?.let { it.jvmNameAnnotation ?: JvmAbi.getterName(property.name.asString()) }
                    ?.toNonEmpty()
            },
            jvmFieldName = ifOrNull(property.isConst || property.isJvmField()) { NES(property.name.asString()) },
            isOverride = isOverride,
            overridesAliasedVar = property.getter?.overridesAliasedType() == true,
            // Only the underlying property of a value class keeps an instance getter; any other member property
            // compiles to a static getX-impl, plus an instance getter only when it overrides something.
            hasDispatchableTwin = !ownerIsValueClass || property.backingField != null || isOverride,
        )
    }

    private fun IrSimpleFunction.overridesAliasedType(): Boolean = overriddenSymbols.any {
        val overridden = it.owner
        overridden.returnType.isAliasedVarType() || overridden.overridesAliasedType()
    }

    private fun IrType.isAliasedVarType(): Boolean =
        classifierOrNull is IrTypeParameterSymbol || isNothing() || isNullableNothing() ||
            classOrNull?.owner?.isValue == true

    /**
     * One place in Kotlin source for [this] declaration, resolved from [file]'s own line table.
     *
     * `startOffset` is `UNDEFINED_OFFSET` (a negative sentinel) for compiler-synthesized declarations —
     * guarded here so a synthetic declaration never throws. `getLineNumber` is 0-based, hence the `+ 1`.
     */
    private fun IrDeclaration.locationIn(file: IrFile): KSourceLocation = KSourceLocation(
        NES(file.fileEntry.name.substringAfterLast('/')),
        if (startOffset < 0) 0 else file.fileEntry.getLineNumber(startOffset) + 1,
    )

    private fun IrProperty.hasExtensionReceiver(): Boolean = (getter ?: setter)?.extensionReceiver != null

    private val IrClass.isPlainObject: Boolean get() = kind == ClassKind.OBJECT && !isCompanion

    /** True when [this] property, or its backing field, carries `@kotlin.jvm.JvmField`. */
    private fun IrProperty.isJvmField(): Boolean = hasJvmField || backingField?.hasJvmField == true

    /** True when [this] property (or its getter) carries `@kotlin.jvm.JvmStatic`. */
    private fun IrProperty.isJvmStatic(): Boolean = hasJvmStatic || getter?.hasJvmStatic == true

    /**
     * A Kotlin PROPERTY may itself declare context parameters (`context(l: Logger) val summary: String`).
     * Only an EXTENSION property carries them through, as the leading parameters of its accessor functions.
     * `extractOrdinaryProperty` reads only the getter's RETURN type, so an ordinary contextual property would be
     * emitted as a plain zero-parameter member whose real JVM getter takes an extra leading argument -- a
     * NoSuchMethodError waiting to happen -- and is skipped here.
     */
    private fun IrProperty.isUnrepresentableContextual(): Boolean =
        !hasExtensionReceiver() && getter?.contextParameters.orEmpty().isNotEmpty()

    /**
     * Excludes compiler-generated members this extractor does not model: fake overrides (a member
     * inherited unchanged from a supertype, materialised into every subclass's IR), property accessors
     * (read from [IrProperty.getGetter]/[IrProperty.getSetter] by [extractProperty] instead of being
     * double-counted here), Kotlin's synthesized data-class members ([isSynthesizedDataClassMember]) and
     * enum statics ([isSynthesizedEnumMember]). Constructors are `IrConstructor`, a distinct IR type from
     * `IrSimpleFunction`, so they are excluded automatically by the `filterIsInstance<IrSimpleFunction>()`
     * call sites and never reach this check. [extractClass] separately reads secondary constructors (via a
     * narrow `filterIsInstance<IrConstructor>()`, never routed through this check) purely to DIAGNOSE a
     * defaulted secondary-constructor parameter, never to represent/emit it; see
     * [KSecondaryConstructor][halotukozak.kettle.model.intermediate.KSecondaryConstructor]'s own KDoc.
     */
    private fun IrSimpleFunction.isEligibleMember(): Boolean = !isFakeOverride &&
        !isHiddenDeprecated &&
        correspondingPropertySymbol == null &&
        !isSynthesizedDataClassMember() &&
        !isSynthesizedEnumMember()

    /**
     * Kotlin's Fir2Ir generates equals/hashCode/toString with bodies (origin
     * GENERATED_DATA_CLASS_MEMBER) and copy/componentN as ordinary declarations whose bodies are filled in
     * later. Kettle discards ALL of them and synthesizes the Scala-shaped members instead: the two
     * languages' generated members differ in name, arity convention and protocol surface, so copying
     * Kotlin's would produce a class that is not a case class.
     *
     * copy/componentN are discarded unconditionally because Kotlin forbids overriding them. equals/
     * hashCode/toString are discarded ONLY when the origin says Kotlin synthesized them — a user override
     * is real user logic and is preserved (its body is handled elsewhere, its signature is not).
     */
    private fun IrSimpleFunction.isSynthesizedDataClassMember(): Boolean = holds {
        val simple = name.asString()
        val p = parent
        assume(p is IrClass && p.isData)
        simple == "copy" || COMPONENT_N.matches(simple) ||
            (simple in DATA_CLASS_OVERRIDABLE && origin.toString() == SYNTHESIZED_MEMBER_ORIGIN)
    }

    /**
     * `values`/`valueOf`/`entries` are Kotlin's own enum statics; Scala 3's equivalents are synthesized
     * fresh by the mapper.
     */
    private fun IrSimpleFunction.isSynthesizedEnumMember(): Boolean =
        (parent as? IrClass)?.kind == ClassKind.ENUM_CLASS && name.asString() in ENUM_SYNTHETIC_NAMES

    private fun ClassKind.toKDeclKind(): KDeclKind? = when (this) {
        ClassKind.CLASS -> KDeclKind.CLASS
        ClassKind.INTERFACE -> KDeclKind.INTERFACE
        ClassKind.OBJECT -> KDeclKind.OBJECT
        ClassKind.ENUM_CLASS -> KDeclKind.ENUM_CLASS
        ClassKind.ENUM_ENTRY, ClassKind.ANNOTATION_CLASS -> null
    }

    private fun Variance.toKotlin(): KVariance = when (this) {
        Variance.INVARIANT -> KVariance.INVARIANT
        Variance.IN_VARIANCE -> KVariance.IN
        Variance.OUT_VARIANCE -> KVariance.OUT
    }

    private fun IrTypeParameter.toKotlin(): KTypeParam = KTypeParam(
        name = NES(name.asString()),
        variance = variance.toKotlin(),
        upperBounds = superTypes.map { it.toKotlin() },
        isReified = isReified,
    )

    private fun IrValueParameter.toKotlin(): KValueParam = KValueParam(
        name = NES(name.asString()),
        type = type.toKotlin(),
        // kotlinc always compiles a default-valued parameter to a real, separate
        // `<name>$default(..., int mask, Object marker)` synthetic static method alongside the real one --
        // this flag just records which parameters carry a Kotlin default so KotlinToScala3Mapper can find
        // a function's trailing default run.
        hasDefault = hasDefaultValue(),
        varargElementType = this.varargElementType?.toKotlin(),
    )

    private val toKotlin: IrType.() -> KTypeRef = DeepRecursiveFunction<IrType, KTypeRef> { ref ->
        with(ref) {
            val classifier = classifierOrNull
            if (classifier is IrTypeParameterSymbol) {
                return@DeepRecursiveFunction KTypeRef.typeParameter(NES(classifier.owner.name.asString()))
            }
            val classSymbol = classOrNull
                ?: error("$this: type has neither a type-parameter nor a class classifier")
            val owner = classSymbol.owner
            // An anonymous object has no class id, and kotlinc itself shows its supertype wherever the type is exposed.
            if (owner.classId == null) {
                val supertype = owner.superTypes.firstOrNull { it.classOrNull?.owner?.isInterface == false }
                    ?: owner.superTypes.first()
                val exposed = if (isMarkedNullable()) supertype.makeNullable() else supertype
                return@DeepRecursiveFunction callRecursive(exposed)
            }
            val classId = owner.classIdOrFail
            val jvmActual = jvmActualOfExpectClass(classId.asSingleFqName().asString())
            val packageName = jvmActual?.substringBeforeLast('.') ?: classId.packageFqName.asString()
            val simpleName = jvmActual?.substringAfterLast('.') ?: classId.relativeClassName.asString()
            val ownPackage = packageName.toNonEmptyOrNull()
            // A star projection (`typeOrNull == null`) keeps its slot as a sound substitute or a wildcard, the same
            // rule the metadata front end applies, so both producer paths agree on the same reference's arity.
            val arguments = (this as? IrSimpleType)?.arguments.orEmpty()
            val ownParameters = classSymbol.owner.typeParameters
            val slots = arguments.mapIndexed { index, argument ->
                val argumentType = argument.typeOrNull
                when {
                    argumentType != null -> callRecursive(argumentType).copy(
                        useSiteVariance = (argument as? IrTypeProjection)?.variance?.toKotlin() ?: KVariance.INVARIANT,
                    )

                    ownPackage == null -> null

                    else -> KTypeRef.arrayStarProjection(ownPackage, NES(classId.relativeClassName.asString()))
                        ?: ownParameters.getOrNull(index).let { parameter ->
                            KTypeRef.starProjectionArgument(
                                ownPackage,
                                parameter?.variance?.toKotlin(),
                                boundedOnlyByAny = parameter?.superTypes?.all { it.isKotlinAnyClassifier() } == true,
                            )
                        }
                }
            }
            val typeArguments = KTypeRef.starProjectedArguments(slots)
            val isSuspendFunction = ownPackage?.toString() == "kotlin.coroutines" &&
                classId.relativeClassName.asString().startsWith("SuspendFunction")
            if (isSuspendFunction) {
                return@DeepRecursiveFunction KTypeRef.suspendFunction(
                    parameterTypes = typeArguments.dropLast(1),
                    returnType = typeArguments.last(),
                    isNullable = isNullable,
                )
            }
            return@DeepRecursiveFunction KTypeRef(
                packageName = ownPackage,
                simpleName = NES(simpleName),
                typeArguments = typeArguments,
                isTypeParameterRef = false,
                inEmptyPackage = ownPackage == null,
                isNullable = isNullable,
                isInterface = classSymbol.owner.kind == ClassKind.INTERFACE,
                isValueClass = classSymbol.owner.isValue,
                isObject = classSymbol.owner.kind == ClassKind.OBJECT && !classSymbol.owner.isCompanion,
                // A source `@JvmInline value class` (and `kotlin.UInt`/`ULong`/`UByte`/`UShort`, which expose
                // an IR-identical shape) carries its single underlying field as its primary constructor's one
                // regular parameter. Reading it here lets `Scala3TypeMapping.tableStakesValueClassUnderlying`
                // erase a table-stakes value class to that underlying at a direct non-nullable param/return
                // position. A primitive underlying is not itself a value class, so this terminates; a nested
                // value class recurses once and is then rejected by the mapper's allowlist.
                valueClassUnderlying = ifOrNull(classSymbol.owner.isValue) {
                    classSymbol.owner.primaryConstructor
                        ?.regularParameters
                        ?.singleOrNull()
                        ?.type
                        ?.let { callRecursive(it.erasedToNonNullBound()) }
                },
                // A value class implementing an interface (`Ordinal : Comparable<Ordinal>`) is kept refused.
                // `classSymbol.owner.superTypes` is an ordinary, always-populated IrClass property already read
                // on the same owner by `extractClass` -- no not-yet-run phase, no lowering dependency.
                valueClassHasExtraSupertype =
                    classSymbol.owner.isValue && classSymbol.owner.superTypes.any { !it.isKotlinAny() },
            )
        }
    }.asExtension()

    /**
     * A type parameter with a non-null class bound (`T : CharSequence`) stands for that bound where a value class
     * reads its underlying type: kotlinc erases the value class to it, so a nullable use of the class is the bare
     * bound or null, never a box. Every other type is returned unchanged.
     */
    private fun IrType.erasedToNonNullBound(): IrType {
        val parameter = classifierOrNull as? IrTypeParameterSymbol ?: return this
        return parameter.owner.superTypes.firstOrNull { it.classOrNull != null && !it.isNullable } ?: this
    }

    /**
     * True when [this] refers to `kotlin.Any` — used by [toKotlin] to decide whether a `@JvmInline value
     * class` declares an EXTRA supertype (an interface). kotlinc omits the implicit `Any` from a class's
     * `superTypes` the moment any explicit supertype is present, so an interface-implementing value class's
     * `superTypes` is `[Comparable<...>]` (no `Any`) while a plain one's is `[Any]`; checking explicitly is
     * correct either way.
     */
    private fun IrType.isKotlinAny(): Boolean = classOrNull?.owner?.classIdOrFail?.let {
        it.packageFqName.asString() == "kotlin" && it.relativeClassName.asString() == "Any"
    } ?: false

    /**
     * True when [this] bound's own classifier is `kotlin.Any` -- used to decide whether a type parameter is
     * bounded only by `Any`, the precondition for substituting a covariant star with `kotlin.Any`
     * ([KTypeRef.starProjectionSubstitute]). `IrTypeParameter.superTypes` always carries an explicit
     * `kotlin.Any?` entry for an unconstrained parameter (Fir2Ir materializes it), unlike metadata's
     * `upperBounds`, which is empty for the same case -- `all { }` on an empty list is vacuously true, so
     * both producer paths agree on an unconstrained parameter without this helper needing a separate branch.
     */
    private fun IrType.isKotlinAnyClassifier(): Boolean =
        (classifierOrNull as? IrClassSymbol)?.owner?.classIdOrFail?.asString() == "kotlin/Any"

    /**
     * Safe here: `IrGenerationExtension.generate` runs after IR construction is complete, and every symbol
     * in `sealedSubclasses` was bound during Fir2Ir.
     */
    private fun IrClassSymbol.toKSealedSubclass(): KSealedSubclass {
        val subclass = owner
        val classId = subclass.classIdOrFail
        return KSealedSubclass(
            type = classId.packageFqName.asString().let { pkg ->
                KTypeRef(
                    packageName = pkg.toNonEmptyOrNull(),
                    simpleName = NES(classId.relativeClassName.asString()),
                    inEmptyPackage = pkg.isEmpty(),
                )
            },
            isObject = subclass.kind == ClassKind.OBJECT,
            isTopLevel = subclass.parent is IrFile,
        )
    }

    private fun DescriptorVisibility.toKVisibility(): KVisibility = when (name) {
        "public" -> KVisibility.PUBLIC
        "protected" -> KVisibility.PROTECTED
        "internal" -> KVisibility.INTERNAL
        "private" -> KVisibility.PRIVATE
        else -> KVisibility.PUBLIC // local/synthetic/inherited visibilities: default conservatively
    }
}

/**
 * Named distinctly from Kotlin's own `IrUtilsKt.isInterface(IrClass)` extension so an accidental
 * import of that extension cannot silently shadow this one.
 */
internal fun IrType.isInterfaceType(): Boolean = classOrNull?.owner?.kind == ClassKind.INTERFACE
