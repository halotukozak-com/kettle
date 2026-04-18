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
  /** Same (name, paramTypes) key appears in multiple Kotlin containingClasses or as multiple return-type overloads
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
  case InlineClassMangledMethod(className: String, methodName: String)
  case WrapperCompileFailed(className: String, detail: String)
  case MissingFacadeMethod(containingClass: String, methodName: String, reason: String)
  case MissingFacadeClass(containingClass: String, reason: String)
  case ScalaBuiltinShadow(receiverClass: String, methodName: String)
  /** Method was removed from the JVM facade because it was deprecated in an older Kotlin version.
   * The replacement (if any) is a different method name (e.g. max → maxOrNull). */
  case DeprecatedRemoved(containingClass: String, methodName: String, sinceVersion: String, replacement: Option[String])
  /** Method was replaced by an *OrNull variant, but that *OrNull variant is also absent from the facade. */
  case FacadeReplacedByOrNull(containingClass: String, methodName: String, replacement: String)

  /** True if this skip reason represents something we can fix (target: 0). */
  def isAvoidable: Boolean = this match
    case _: BoxingMismatch           => true
    case _: ComparatorParam          => true
    case _: PrimitiveArrayAmbiguity  => false
    case _: OverloadConflict         => false // Phase 15-02: structural by JVM facade shape — see investigation artifact
    case _: MissingFacadeMethod      => true
    case _: MissingFacadeClass       => true
    case _: InlineClassMangledMethod => true
    case _: DeprecatedOverload       => true
    case _: NullableReceiver         => true // with-args cases are deferred per CONTEXT.md; they stay in AVOIDABLE
                                              // to preserve visibility into the deferred gap — do NOT silently
                                              // reclassify to inherent without user revisiting the v3 deferral
    case _: OperatorName             => true
    case _: DeprecatedRemoved        => false
    case _: FacadeReplacedByOrNull   => false
    case _ => false // RawGeneric, NothingType, ObjectMethod, LambdaInnerClass,
                    // UnboundTypeParam, InternalOrUnsupported, CompileTestFailure,
                    // WrapperCompileFailed, ScalaBuiltinShadow are inherent

  /** A short representative name for display in per-category examples. */
  def exampleName: String = this match
    case ScalaBuiltinShadow(_, m)         => m
    case InlineClassMangledMethod(_, m)   => m
    case MissingFacadeMethod(_, m, _)     => m
    case MissingFacadeClass(c, _)         => c.split('/').last
    case WrapperCompileFailed(c, _)       => c.split('/').last
    case BoxingMismatch(d)                => d.split('/').last
    case InternalOrUnsupported(d)         => d
    case CompileTestFailure(d)            => d.take(40)
    case RawGeneric(r)                    => r.split('/').last
    case UnboundTypeParam(m)              => m
    case LambdaInnerClass(c)              => c.split('/').last
    case OverloadConflict(m)              => m
    case DeprecatedOverload(m)            => m
    case ComparatorParam(m)               => m
    case PrimitiveArrayAmbiguity(m)       => m
    case NullableReceiver(m)              => m
    case NothingType(m)                   => m
    case OperatorName(m)                  => m
    case ObjectMethod(m)                  => m
    case DeprecatedRemoved(_, m, since, repl) =>
      val hint = repl.map(r => s" -> $r").getOrElse("")
      s"$m ($since$hint)"
    case FacadeReplacedByOrNull(_, m, r)  => s"$m -> $r"
