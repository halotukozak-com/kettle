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
