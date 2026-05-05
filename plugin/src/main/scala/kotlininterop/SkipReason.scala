package kotlininterop

/**
 * Categorized reasons for skipping a method during code generation.
 * Phase 1 builds the enum and collection infrastructure.
 * Phase 2 (VALID-03) wires the reporting output.
 */
enum SkipReason:
  case RawGeneric(receiverClass: String)
  case UnboundTypeParam(methodName: String)
  case LambdaInnerClass(containingClass: String)

  /**
   * Same (name, paramTypes) key appears in multiple Kotlin containingClasses or as multiple return-type overloads
   * within one containingClass, all mapping to the same Scala receiver type. No metadata-driven disambiguation
   * is available (neither side is @Deprecated, no FacadeReplacedByOrNull path, no -impl leak). The JVM/Scala
   * type system cannot represent these as distinct signatures.
   *
   * Reclassified as inherent in Phase 15-02 after investigating all 28 production cases:
   * 100% structural, 0 actually-avoidable. See .planning/phases/15-success-gate/15-02-OverloadConflict-INVESTIGATION.md
   */
  case OverloadConflict(methodName: String)
  case DeprecatedOverload(methodName: String)
  case ComparatorParam(methodName: String)
  case PrimitiveArrayAmbiguity(methodName: String)
  case BoxingMismatch(detail: String)
  case InternalOrUnsupported(detail: String)
  case NullableReceiver(methodName: String)
  case NothingType(methodName: String)
  case OperatorName(methodName: String)
  case ObjectMethod(methodName: String)
  case CompileTestFailure(detail: String)

  /**
   * Phase 40-01 (TASTY-04): TASTy emit failure under `dotty.tools.dotc.Driver.process()` capture mode.
   * Mirrors `CompileTestFailure` shape (single `detail: String`). Inherent — a TASTy emit failure
   * means the synthesized def is structurally invalid and Driver could not pickle it. No avoidable
   * surface; preserves the v2.5 `avoidable_skip == 0` invariant locked in PROJECT.md.
   */
  case TastyEmissionFailed(detail: String)
  case InlineClassMangledMethod(className: String, methodName: String)
  case WrapperCompileFailed(className: String, detail: String)
  case MissingFacadeMethod(containingClass: String, methodName: String, reason: String)
  case MissingFacadeClass(containingClass: String, reason: String)
  case ScalaBuiltinShadow(receiverClass: String, methodName: String)

  /**
   * Method was removed from the JVM facade because it was deprecated in an older Kotlin version.
   * The replacement (if any) is a different method name (e.g. max → maxOrNull).
   */
  case DeprecatedRemoved(containingClass: String, methodName: String, sinceVersion: String, replacement: Option[String])

  /** Method was replaced by an *OrNull variant, but that *OrNull variant is also absent from the facade. */
  case FacadeReplacedByOrNull(containingClass: String, methodName: String, replacement: String)

  /** True if this skip reason represents something we can fix (target: 0). */
  def isAvoidable: Boolean = this match
    case _: BoxingMismatch => true
    case _: ComparatorParam => true
    case _: PrimitiveArrayAmbiguity => false
    case _: OverloadConflict => false // Phase 15-02: structural by JVM facade shape — see investigation artifact
    // Phase 33 close-out (FUNC2-04 reclassification):
    //   Post-Phase-33 floor: 0 production-scope avoidable cases.
    //   zip + zipWithNext (FUNC2-02, FUNC2-03) now generate via Function2 bridge — Plan 33-01:
    //     isSimpleType arity guard widened from `<= 2` to `nonEmpty`
    //     adaptFunctionArg arity 2..22 wraps via functionNWrapper(arity, pName)
    //     missingJvmClassMethods entries for zip + zipWithNext removed
    //   Phase 32 closed 5 inline-body cases: inputStream + elementAt + sumOf x2.
    //   Remaining 10 entries are structural-inherent:
    //     8 × ArraysKt___ArraysJvmKt contentEquals/contentDeepEquals — Phase 30 runtime shim covers these
    //     2 × maxWithOrNull/minWithOrNull — deprecated-removed-by-design, no fix path
    //   Mirrors Phase 29 OperatorName + Phase 31 NullableReceiver reclassification: 0 avoidable
    //     production-scope cases means any future regression surfaces via compile-test (CompileTestFailure inherent)
    //     rather than this avoidable bucket.
    // See .planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md
    //     .planning/phases/32-inline-body-decomp-expansion/
    //     .planning/phases/33-function2-bridge/
    case _: MissingFacadeMethod => false
    // Plan 19.1-02 defer-with-rationale: MissingFacadeClass stays avoidable=true.
    // Post-fix floor: 0 cases (all 8 were either fixed-in-place or reclassified to MissingFacadeMethod).
    // Whole-category isAvoidable flip NOT applied — future cases in this category may be fixable.
    // See .planning/phases/19.1-skip-reason-reduction/SKIP-INVESTIGATION.md
    case _: MissingFacadeClass => true
    case _: InlineClassMangledMethod => true
    case _: DeprecatedOverload => true
    // Phase 31 close-out (NULLARG-06 gate flip): all 16 NullableReceiver cases are now handled —
    //   10 reclassified to MissingFacadeMethod via runtime shim (Phase 30 ArrayContentEqualsSyntax)
    //   4 UArray contentEquals emit via WrapperGenerator opaque-receiver relay (Phase 31-01)
    //   2 CharSequence contentEquals emit via CodeGenerator nullableBlocks path (Phase 31-02)
    // SkipReason.NullableReceiver flagged inherent because no avoidable bucket remains;
    // any future regression is caught by compile-test (CompileTestFailure inherent).
    case _: NullableReceiver => false
    // Phase 29 close-out: OperatorName reclassified as inherent (avoidable=false).
    // All 13 cases now handled by WrapperGenerator relay extensions:
    //   8 UArray get/set mangled ops → opaque-receiver relay (Plan 29-01 generateOpaqueOperatorRelays)
    //   5 Arrow inline-class impl methods → renderWrapper apply/update extensions (Plan 29-02)
    // CodeGenerator still skips these via hasOperatorName (filter is correct — relay handles them).
    // Reclassified here so avoidable skip count drops from 36 to 23 (gate confirmed in SKIP-08f).
    // See 29-CONTEXT.md decisions block + 29-RESEARCH.md "SkipReductionTest Threshold Update".
    case _: OperatorName => false
    // Plan 19.1-03: emitted as @deprecated extensions (not skipped) by CodeGenerator.buildMethodDefs.
    // If emission somehow drops a case it correctly surfaces in the avoidable bucket for investigation.
    case _: DeprecatedRemoved => true
    case _: FacadeReplacedByOrNull => true
    // Phase 40-01 (TASTY-04): explicit inherent classification (parallel to CompileTestFailure).
    // The catch-all `case _ => false` would also cover this case, but the explicit arm makes the
    // classification grep-able and prevents accidental flip in future SkipReason refactors.
    case _: TastyEmissionFailed => false
    case _ => false // RawGeneric, NothingType, ObjectMethod, LambdaInnerClass,
    // UnboundTypeParam, InternalOrUnsupported, CompileTestFailure,
    // WrapperCompileFailed, ScalaBuiltinShadow are inherent

  /** A short representative name for display in per-category examples. */
  def exampleName: String = this match
    case ScalaBuiltinShadow(_, m) => m
    case InlineClassMangledMethod(_, m) => m
    case MissingFacadeMethod(_, m, _) => m
    case MissingFacadeClass(c, _) => c.split('/').last
    case WrapperCompileFailed(c, _) => c.split('/').last
    case BoxingMismatch(d) => d.split('/').last
    case InternalOrUnsupported(d) => d
    case CompileTestFailure(d) => d.take(40)
    case TastyEmissionFailed(d) => d.take(40)
    case RawGeneric(r) => r.split('/').last
    case UnboundTypeParam(m) => m
    case LambdaInnerClass(c) => c.split('/').last
    case OverloadConflict(m) => m
    case DeprecatedOverload(m) => m
    case ComparatorParam(m) => m
    case PrimitiveArrayAmbiguity(m) => m
    case NullableReceiver(m) => m
    case NothingType(m) => m
    case OperatorName(m) => m
    case ObjectMethod(m) => m
    case DeprecatedRemoved(_, m, since, repl) =>
      val hint = repl.map(r => s" -> $r").getOrElse("")
      s"$m ($since$hint)"
    case FacadeReplacedByOrNull(_, m, r) => s"$m -> $r"
