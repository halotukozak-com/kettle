# 151-57 surface: references that name a package

Measured with `git grep -n -e packageName -e PackageRooted -e "is KTypeRef.Named" -e "is Scala3TypeRef.TopLevel" -e "is Scala3TypeRef.Alias" -- "*/src/main/*"` at de4a63e2: 162 hits. Every hit that reads or builds the package of a TYPE REFERENCE is listed; the rest (declaration package of `KClassDecl`, `KFileDecl`, `Scala3ClassDef`, `Scala3SourceUnit`, `MinimalClassDef`, `ResolvedStdlibRef`, facade grouping, diagnostics strings) are UNRELATED: those packages are already nullable or never empty.

scalac shape for a reference to a package-less class (SPIKE-C): `TYPEREF <name>` over `TERMREFpkg <empty>`; `NameTableWriter.qualified(null)` already interns the simple name `<empty>`.

Row counts: kettle-model 8, kettle-mapper 6, kettle-metadata-frontend 3, kettle-compiler-plugin 3, kettle-tasty-emitter 6 (26 rows).

| # | Module | File | Site | Class | Planned handling |
|---|--------|------|------|-------|------------------|
| 1 | model | KotlinDecls.kt | `KTypeRef.Shape` / `packageName` getter | CONSUMER | new `Shape.EmptyPackage`; getter stays null |
| 2 | model | KotlinDecls.kt | `KTypeRef.invoke` validation | PRODUCER | `inEmptyPackage` flag; null package valid only with it |
| 3 | model | Scala3Tree.kt | `Scala3TypeRef` variants, `PackageRooted` | CONSUMER | new `EmptyPackageTopLevel`, `EmptyPackageAlias`; `PackageRooted` stays named-only |
| 4 | model | Scala3Tree.kt | `dottedNameFunction` `when` | CONSUMER | both new variants print the bare simple name |
| 5 | model | Scala3Tree.kt | `withTypeArguments` `when` | CONSUMER | copy for both variants |
| 6 | model | Scala3Tree.kt | `Scala3TypeRef.invoke` | PRODUCER | `inEmptyPackage` flag, rejected with a package, owner or type-param; new `inPackage` helper for a nullable package |
| 7 | model | JvmErasure.kt | `internalNameOfFunction` `when` | CONSUMER | `Plain` (no slash); alias goes through expansion |
| 8 | model | JvmErasure.kt | `descriptorOfFunction` `when` (TopLevel branch + final `else`) | CONSUMER | `LPlain;`, applied head erases to the bare class |
| 9 | mapper | Scala3TypeMapping.kt | `ownerQualified` | PRODUCER | `inPackage` for the single segment and the outermost owner |
| 10 | mapper | Scala3TypeMapping.kt | `toScala3` final `else` | PRODUCER | `inPackage(ref.packageName, ...)` |
| 11 | mapper | Scala3TypeMapping.kt | `toScala3` abbreviation branch | UNRELATED | alias package is always named (facade of a named package) |
| 12 | mapper | NestedClassRouting.kt | `buildCompanionObjectDef` ownerRef | PRODUCER | `inPackage(pkg, ...)` |
| 13 | mapper | SealedHierarchySynthesis.kt | `KTypeRef.jvmInternalName` `when` over Shape | CONSUMER | exhaustiveness: `EmptyPackage` -> no prefix (outside the file list, forced by the sealed `when`) |
| 14 | mapper | CompanionSynthesis.kt | `Scala3TypeRef(pkg, ...)` with nullable file package (lines 45, 129) | PRODUCER | NOT edited here (not in the file list); plan 58 lifts the refusal and must switch these to `inPackage` |
| 15 | metadata | MetadataClassExtractor.kt | `outerTypeRefOf` | PRODUCER | `inEmptyPackage = packageName == null` |
| 16 | metadata | MetadataTypeMapperImpl.kt | `classifierRefFunction` KTypeRef build | PRODUCER | `inEmptyPackage = packageName == null` (outside the file list; this is the path every parameter/return/parent type takes) |
| 17 | metadata | MetadataTypeMapperImpl.kt | `typeArgumentsOfFunction` star substitutes | CONSUMER | a null package yields no substitute (`packageName?.let`), unchanged |
| 18 | plugin | IrModuleExtractor.kt | `toKotlin` KTypeRef build | PRODUCER | `inEmptyPackage = ownPackage == null` |
| 19 | plugin | IrModuleExtractor.kt | `toKSealedSubclass` | PRODUCER | same flag |
| 20 | plugin | IrModuleExtractor.kt | star-projection helpers with `NES(packageName)` | CONSUMER | star substitutes are computed only for a named package (a default-package class gets none, like the metadata side), instead of `NES("")` throwing |
| 21 | emitter | Scala3TreePickler.kt | `typeRefFunction` Alias and TopLevel branches | CONSUMER | `TERMREFpkg <empty>` via `names.qualified(null)` |
| 22 | emitter | Scala3TreePickler.kt | `qualifierFunction` | CONSUMER | `TERMREFpkg <empty>` for the two new variants |
| 23 | emitter | Scala3TreePickler.kt | `Scala3ClassDef.selfRef` | PRODUCER | `inPackage` |
| 24 | emitter | Scala3TreePickler.kt | standalone nested object owner | PRODUCER | `inPackage` |
| 25 | emitter | JvmDescriptors.kt | `<repeated>` check | UNRELATED | compares against named `scala` |
| 26 | emitter | RuntimeBackingSpecBuilders.kt | line 596 `Scala3TypeRef(packageName, simpleName)` with a nullable unit package | PRODUCER | NOT edited here (not in the file list); plan 58 |

