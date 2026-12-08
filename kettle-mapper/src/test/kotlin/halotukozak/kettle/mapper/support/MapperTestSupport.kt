package halotukozak.kettle.mapper.support

import halotukozak.kettle.mapper.MappedModule
import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KTypeAliasDecl
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import io.kotest.matchers.collections.shouldBeEmpty

internal fun fileWith(
    packageName: NonEmptyString,
    vararg classes: KClassDecl,
    fileName: String = "Fixture.kt"
): KModule = KModule([KFileDecl(packageName, NES(fileName), classes = classes.toList())])

internal fun mapOne(packageName: NonEmptyString, vararg classes: KClassDecl): Scala3SourceUnit {
    val result = fileWith(packageName, *classes).mapped()
    result.diagnostics.shouldBeEmpty()
    return result.units.single().unit
}

internal fun mapAlias(vararg aliases: KTypeAliasDecl): MappedModule = KModule(
    files = [
        KFileDecl(
            packageName = NES("kettle.sample"),
            fileName = NES("Tops.kt"),
            topLevelTypeAliases = aliases.toList(),
        ),
    ],
).mapped()

/** The class mapped for the module's one top-level Kotlin object, or for the one called [name]. */
internal fun MappedModule.objectClass(name: String? = null): Scala3ClassDef = units
    .mapNotNull { it.unit.classDef }
    .single { it.isKotlinObject && (name == null || it.simpleName == NES(name)) }
