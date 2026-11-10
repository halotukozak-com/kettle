package dev.kettle.mapper.support

import dev.kettle.mapper.MappedModule
import dev.kettle.mapper.mapped
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import org.junit.jupiter.api.Assertions.assertTrue

internal fun fileWith(packageName: NonEmptyString, vararg classes: KClassDecl, fileName: String = "Fixture.kt"): KModule =
    KModule([KFileDecl(packageName, NES(fileName), classes = classes.toList())])

internal fun mapOne(packageName: NonEmptyString, vararg classes: KClassDecl): Scala3SourceUnit {
    val result = fileWith(packageName, *classes).mapped()
    assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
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
