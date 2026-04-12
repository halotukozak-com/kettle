package kotlininterop

import org.objectweb.asm.{Type as AsmType, *}
import java.util.jar.JarFile
import scala.collection.mutable
import scala.meta.*
import scala.util.control.NonFatal

/**
 * Decompiles simple Kotlin inline function bytecode into Scala AST.
 *
 * Handles the common pattern:
 *   checkNotNullParameter(param, "name")  // skip
 *   aload_0                               // receiver
 *   aload_1..N                            // params
 *   [getstatic CONST]                     // optional constant args
 *   invokevirtual/invokestatic TARGET     // ← the actual call
 *   checkNotNullExpressionValue(...)       // skip
 *   areturn
 *
 * Generates: `self.targetMethod(param1, param2)` or `Target.staticMethod(self, p1)`
 */
object InlineDecompiler:

  /** Result of decompiling an inline function body */
  enum BodyPattern:
    /** Simple delegation: `target.method(args)` or `Target.method(args)` */
    case Delegation(
      callTarget: String,
      methodName: String,
      isStatic: Boolean,
      extraArgs: List[ExtraArg],
      targetParamCount: Int,
    )

    /** Lambda invoke + return self: `block.invoke(self); self` (also/apply pattern) */
    case InvokeThenReturnSelf

    /** Lambda invoke + return result: `block.invoke(self)` (let/run pattern) */
    case InvokeThenReturnResult

    /** Conditional: `if predicate.invoke(self) then self else null` (takeIf) */
    case ConditionalSelf(negated: Boolean)

    /** Constructor: `new Target(self, args)` - e.g. toBigDecimal() */
    case Constructor(className: String, paramCount: Int)

    /** Field access: `self.field` - property getter inlined as GETFIELD */
    case FieldAccess(fieldName: String)

    /** Chained calls: call1(self[+args]).call2([+args]).call3([+args]) */
    case ChainedCall(links: List[ChainLink])

    /** Binary comparison if/else: if (self OP param) expr1 else expr2 */
    case ComparisonConditional(opcode: Int, thenIsParam: Boolean)

  // Legacy alias for backward compatibility
  type DecompiledBody = BodyPattern.Delegation

  sealed trait ExtraArg
  case class StaticFieldArg(owner: String, name: String, descriptor: String) extends ExtraArg
  case class IntConstArg(value: Int) extends ExtraArg
  case class StringConstArg(value: String) extends ExtraArg

  final case class ChainLink(
    owner: String,
    name: String,
    isStatic: Boolean,
    isInterface: Boolean,
    argCount: Int,
    extraArgs: List[ExtraArg],
  )

  /**
   * Scan a jar and decompile all inline function bodies.
   * Returns a map: (className, methodName, paramCount) → BodyPattern
   */
  def decompileJar(jarPath: String): Map[(String, String, Int), BodyPattern] =
    val results = mutable.Map.empty[(String, String, Int), BodyPattern]
    val jar = new JarFile(jarPath)
    try
      val entries = jar.entries()
      while entries.hasMoreElements do
        val entry = entries.nextElement()
        if entry.getName.endsWith(".class") && !entry.getName.contains("module-info") then
          try
            val is = jar.getInputStream(entry)
            try
              val reader = new ClassReader(is)
              val collector = InlineMethodCollector(results)
              reader.accept(collector, 0) // Need code!
            finally is.close()
          catch case NonFatal(_) => ()
    finally jar.close()
    results.toMap

  /** Generate a scalameta Term for a decompiled inline function body. */
  def generateBody(body: BodyPattern, fn: KotlinExtensionFunction): Option[Term] =
    body match
      case d: BodyPattern.Delegation => generateDelegation(d, fn)
      case BodyPattern.InvokeThenReturnResult => generateLambdaInvoke(fn, returnSelf = false)
      case BodyPattern.InvokeThenReturnSelf => generateLambdaInvoke(fn, returnSelf = true)
      case BodyPattern.ConditionalSelf(negated) => generateConditional(fn, negated)
      case BodyPattern.Constructor(className, _) => generateConstructor(className, fn)
      case BodyPattern.FieldAccess(fieldName) => Some(Term.Select(Term.Name("self"), Term.Name(fieldName)))
      case BodyPattern.ChainedCall(links) => generateChainedCall(links, fn)
      case BodyPattern.ComparisonConditional(opcode, thenIsParam) =>
        generateComparisonConditional(opcode, thenIsParam, fn)

  /** Generate `block(self)` or `{ block(self); self }` for lambda-invoking inline functions */
  private def generateLambdaInvoke(fn: KotlinExtensionFunction, returnSelf: Boolean): Option[Term] =
    // The lambda param is typically the last (or only) parameter
    fn.parameters.find(_.paramType.isFunctionType).map { lp =>
      val self = Term.Name("self")
      val blockName = Term.Name(lp.name)

      // Check if lambda has receiver (extension function type → context function)
      val invokeExpr =
        if lp.paramType.isExtensionFunctionType then
          // T.() -> R  →  block(using self)
          s"${lp.name}(using self)"
            .parse[Term]
            .getOrElse(
              Term.Apply(blockName, Term.ArgClause(List(self))),
            )
        else
          // (T) -> R  →  block(self)
          Term.Apply(blockName, Term.ArgClause(List(self)))

      if returnSelf then Term.Block(List(invokeExpr, self))
      else invokeExpr
    }

  /** Generate `if predicate(self) then self else null` */
  private def generateConditional(fn: KotlinExtensionFunction, negated: Boolean): Option[Term] =
    for
      // Only match if the function param returns Boolean (predicate pattern)
      predParam <- fn.parameters.find(p =>
        p.paramType.isFunctionType && p.paramType.functionReturnType.exists(_.className == "kotlin/Boolean"),
      )
      pName = predParam.name
      expr = if negated then s"if (!$pName(self)) self else null" else s"if ($pName(self)) self else null"
      term <- expr.parse[Term].toOption
    yield term

  /** Generate `new Target(self, params...)` */
  private def generateConstructor(className: String, fn: KotlinExtensionFunction): Option[Term] =
    // Skip Kotlin lambda/anonymous classes (contain $) — they reference enclosing type params
    Option
      .when(!className.contains("$")) {
        val fqn = className.replace('/', '.')
        val paramNames = fn.parameters.map(p => Term.Name(p.name))
        val args = Term.Name("self") :: paramNames
        s"new $fqn(${args.map(_.syntax).mkString(", ")})"
      }
      .flatMap(_.parse[Term].toOption)

  /** Generate delegation body: `self.method(args)` or `Target.method(self, args)` */
  private def generateDelegation(body: BodyPattern.Delegation, fn: KotlinExtensionFunction): Option[Term] =
    val basicGuard =
      !body.methodName.isEmpty && !body.methodName.startsWith("<") &&
        !body.callTarget.contains("kotlin/jvm/internal") && !body.callTarget.contains("kotlin/Unsigned") &&
        // getChars has a different argument order than the Kotlin extension wrapper — skip so JVM fallback is used
        body.methodName != "getChars"

    val argCountOk = body.targetParamCount < 0 || {
      val expectedArgs =
        if body.isStatic then fn.parameters.size + 1 + body.extraArgs.size
        else fn.parameters.size + body.extraArgs.size
      expectedArgs == body.targetParamCount
    }

    val receiverOk = body.isStatic || {
      val receiverJvm = kotlinToJvm(fn.receiverType.className)
      receiverJvm == body.callTarget || isJvmSubtype(receiverJvm, body.callTarget)
    }

    Option
      .when(basicGuard && argCountOk && receiverOk) {
        val paramNames = fn.parameters.map(p => Term.Name(p.name))
        val self = Term.Name("self")

        // append(char) is called with an int constant (e.g. BIPUSH 10 for '\n') — cast to Char so
        // Scala can select the correct overload (Appendable.append(char), not a non-existent append(int))
        val intArgAsChar = !body.isStatic && body.methodName == "append" &&
          body.extraArgs.exists(_.isInstanceOf[IntConstArg])

        val extraArgTerms = body.extraArgs.map {
          case StaticFieldArg(owner, name, _) =>
            val fqOwner = owner.replace('/', '.')
            s"$fqOwner.$name"
              .parse[Term]
              .getOrElse(
                Term.Select(Term.Name(owner.split('/').last), Term.Name(name)),
              )
          case IntConstArg(v) =>
            if intArgAsChar then Lit.Char(v.toChar) else Lit.Int(v)
          case StringConstArg(v) => Lit.String(v)
        }

        (body.isStatic, paramNames, self, extraArgTerms)
      }
      .flatMap { case (isStatic, paramNames, self, extraArgTerms) =>
        if isStatic then
          val receiverJvm = kotlinToJvm(fn.receiverType.className)
          val staticOk = isStaticCallCompatible(receiverJvm, body.callTarget) &&
            !((body.callTarget == "java/lang/Math" || body.callTarget == "java/lang/StrictMath") &&
              fn.receiverType.className == "kotlin/Float")
          Option.when(staticOk) {
            val fqTarget = body.callTarget.replace('/', '.')
            val target = s"$fqTarget.${body.methodName}"
              .parse[Term]
              .getOrElse(
                Term.Select(Term.Name(body.callTarget.split('/').last), Term.Name(body.methodName)),
              )
            val args = (self :: paramNames) ++ extraArgTerms
            Term.Apply(target, Term.ArgClause(args))
          }
        else
          val args = paramNames ++ extraArgTerms
          if args.isEmpty then Some(Term.Select(self, Term.Name(body.methodName)))
          else Some(Term.Apply(Term.Select(self, Term.Name(body.methodName)), Term.ArgClause(args)))
      }

  /**
   * Render one ExtraArg value for a specific link context.
   * IntConstArg on an `append` link is emitted as a Char literal (BIPUSH 10 = '\n').
   */
  private def renderExtraArg(arg: ExtraArg, linkName: String): String =
    arg match
      case StaticFieldArg(owner, name, _) => s"${owner.replace('/', '.')}.$name"
      case IntConstArg(v) =>
        if linkName == "append" then s"'${escapeChar(v.toChar)}'"
        else v.toString
      case StringConstArg(v) => s""""$v""""

  private def escapeChar(c: Char): String = c match
    case '\n' => "\\n"
    case '\t' => "\\t"
    case '\r' => "\\r"
    case '\'' => "\\'"
    case '\\' => "\\\\"
    case other => other.toString

  /**
   * Build the chained call expression string from ordered links and a param name queue.
   *
   * Argument assignment heuristic:
   *   - Link 0 static: receiver is `self` (first arg), remaining argCount-1 come from paramQueue
   *   - Link 0 virtual/interface: receiver is `self` (implicit), argCount explicit args from paramQueue
   *   - Subsequent static: first arg is the previous expression (result), remaining from paramQueue
   *   - Subsequent virtual argCount=0: `.methodName`, no paramQueue consumed
   *   - Subsequent virtual argCount>0: argCount explicit args from paramQueue
   *
   * Link extraArgs are appended after paramQueue args for each link.
   * Returns None for chains longer than 3 links or when paramQueue is exhausted before all links
   * are satisfied.
   */
  private def buildChainString(links: List[ChainLink], paramQueue0: List[String]): Option[String] =
    if links.size > 3 then return None

    var paramQueue = paramQueue0
    var exprSoFar = ""
    var ok = true

    links.zipWithIndex.foreach: (link, idx) =>
      if ok then
        val fqOwner = link.owner.replace('/', '.')
        val extraStrs = link.extraArgs.map(a => renderExtraArg(a, link.name))

        if idx == 0 then
          if link.isStatic then
            // Static first link: (self, p1, p2, ...extraArgs)
            val needed = link.argCount - 1 - link.extraArgs.size
            if needed < 0 || needed > paramQueue.size then ok = false
            else
              val consumed = paramQueue.take(needed)
              paramQueue = paramQueue.drop(needed)
              val allArgs = ("self" :: consumed) ++ extraStrs
              exprSoFar = s"$fqOwner.${link.name}(${allArgs.mkString(", ")})"
          else
            // Virtual/interface first link: self is implicit receiver, argCount explicit args
            val needed = link.argCount - link.extraArgs.size
            if needed < 0 || needed > paramQueue.size then ok = false
            else
              val consumed = paramQueue.take(needed)
              paramQueue = paramQueue.drop(needed)
              val allArgs = consumed ++ extraStrs
              if allArgs.isEmpty then exprSoFar = s"self.${link.name}"
              else exprSoFar = s"self.${link.name}(${allArgs.mkString(", ")})"
        else if link.isStatic then
          // Static subsequent link: (prevExpr, p1, ...extraArgs) — prev result is first arg
          val needed = link.argCount - 1 - link.extraArgs.size
          if needed < 0 || needed > paramQueue.size then ok = false
          else
            val consumed = paramQueue.take(needed)
            paramQueue = paramQueue.drop(needed)
            val allArgs = (exprSoFar :: consumed) ++ extraStrs
            exprSoFar = s"$fqOwner.${link.name}(${allArgs.mkString(", ")})"
        else
          // Virtual/interface subsequent link: prev result is receiver
          val needed = link.argCount - link.extraArgs.size
          if needed < 0 || needed > paramQueue.size then ok = false
          else
            val consumed = paramQueue.take(needed)
            paramQueue = paramQueue.drop(needed)
            val allArgs = consumed ++ extraStrs
            if allArgs.isEmpty then exprSoFar = s"$exprSoFar.${link.name}"
            else exprSoFar = s"$exprSoFar.${link.name}(${allArgs.mkString(", ")})"

    if ok && exprSoFar.nonEmpty then Some(exprSoFar) else None

  /** Generate a chained call body for a Kotlin extension function. */
  private def generateChainedCall(links: List[ChainLink], fn: KotlinExtensionFunction): Option[Term] =
    buildChainString(links, fn.parameters.map(_.name)).flatMap(_.parse[Term].toOption)

  private def generateComparisonConditional(
    opcode: Int,
    thenIsParam: Boolean,
    fn: KotlinExtensionFunction,
  ): Option[Term] =
    if fn.parameters.size != 1 then return None
    val paramName = fn.parameters.head.name
    val op = opcodeToScalaOp(opcode)
    val condStr =
      if thenIsParam then s"if (self $op $paramName) $paramName else self"
      else s"if (self $op $paramName) self else $paramName"
    condStr.parse[Term].toOption

  private def opcodeToScalaOp(opcode: Int): String = opcode match
    case Opcodes.IF_ICMPLT => ">="
    case Opcodes.IF_ICMPGT => "<="
    case Opcodes.IF_ICMPLE => ">"
    case Opcodes.IF_ICMPGE => "<"
    case Opcodes.IF_ICMPEQ => "!="
    case Opcodes.IF_ICMPNE => "=="
    case Opcodes.IFGE => "<"
    case Opcodes.IFLE => ">"
    case Opcodes.IFLT => ">="
    case Opcodes.IFGT => "<="
    case _ => "<"

  private class InlineMethodCollector(
    results: mutable.Map[(String, String, Int), BodyPattern],
  ) extends ClassVisitor(Opcodes.ASM9):
    private var className = ""

    override def visit(
      version: Int,
      access: Int,
      name: String,
      signature: String,
      superName: String,
      interfaces: Array[String],
    ): Unit =
      className = name

    override def visitMethod(access: Int, name: String, descriptor: String, signature: String, exceptions: Array[String])
      : MethodVisitor | Null =
      val isStaticFinal = (access & Opcodes.ACC_STATIC) != 0 && (access & Opcodes.ACC_FINAL) != 0
      val isPrivateStatic = (access & Opcodes.ACC_PRIVATE) != 0 && (access & Opcodes.ACC_STATIC) != 0
      if isStaticFinal || isPrivateStatic then
        val paramCount = AsmType.getArgumentTypes(descriptor).length
        InlineBodyVisitor(className, name, paramCount, results)
      else null

  /** Visits bytecode instructions and extracts the "core" invocation pattern */
  private class InlineBodyVisitor(
    className: String,
    methodName: String,
    paramCount: Int,
    results: mutable.Map[(String, String, Int), BodyPattern],
  ) extends MethodVisitor(Opcodes.ASM9):

    private var invokeOwner: String = ""
    private var invokeName: String = ""
    private var invokeStatic: Boolean = false
    private var invokeIsInterface: Boolean = false
    private var invokeParamCount: Int = 0
    private var invokeCount: Int = 0
    private val extraArgs = mutable.ListBuffer.empty[ExtraArg]
    private var hasReturn = false
    private var hasJumps = false
    private var hasNew = false
    private var hasPop = false
    private var returnsSelf = false
    private var hasLambdaInvoke = false // tracks if ANY invoke was a lambda call
    private val chainLinks = mutable.ListBuffer.empty[ChainLink]
    private val pendingExtraArgs = mutable.ListBuffer.empty[ExtraArg]

    override def visitMethodInsn(opcode: Int, owner: String, name: String, descriptor: String, isInterface: Boolean)
      : Unit =
      // Skip Kotlin intrinsic null checks
      if owner != "kotlin/jvm/internal/Intrinsics" then
        invokeCount += 1
        // Track first lambda invoke (for takeIf/takeUnless where booleanValue follows)
        val isLambda = isInterface && (owner.startsWith("kotlin/jvm/functions/Function") || name == "invoke")
        if isLambda && !hasLambdaInvoke then hasLambdaInvoke = true
        invokeOwner = owner
        invokeName = name
        invokeStatic = opcode == Opcodes.INVOKESTATIC
        invokeIsInterface = isInterface
        invokeParamCount = AsmType.getArgumentTypes(descriptor).length
        if !isLambda then
          chainLinks += ChainLink(
            owner,
            name,
            opcode == Opcodes.INVOKESTATIC,
            isInterface,
            invokeParamCount,
            pendingExtraArgs.toList,
          )
          pendingExtraArgs.clear()

    private var fieldAccessName: String = ""
    private var hasFieldAccess: Boolean = false

    override def visitFieldInsn(opcode: Int, owner: String, name: String, descriptor: String): Unit =
      if opcode == Opcodes.GETSTATIC then
        extraArgs += StaticFieldArg(owner, name, descriptor)
        pendingExtraArgs += StaticFieldArg(owner, name, descriptor)
      else if opcode == Opcodes.GETFIELD then
        hasFieldAccess = true
        fieldAccessName = name
      ()

    private var newClassName: String = ""

    override def visitTypeInsn(opcode: Int, tp: String): Unit =
      if opcode == Opcodes.NEW then
        hasNew = true
        newClassName = tp

    private var conditionalJumpOpcode: Int = -1 // ifeq/ifne only, not goto
    private var comparisonJumpOpcode: Int = -1
    private var hasTypeCmp: Boolean = false
    override def visitJumpInsn(opcode: Int, label: Label): Unit =
      hasJumps = true
      if opcode == Opcodes.IFEQ || opcode == Opcodes.IFNE then conditionalJumpOpcode = opcode
      val isIfIcmp = opcode >= Opcodes.IF_ICMPEQ && opcode <= Opcodes.IF_ICMPLE
      val isSingleBranch = opcode == Opcodes.IFGE || opcode == Opcodes.IFLE || opcode == Opcodes.IFLT ||
        opcode == Opcodes.IFGT
      if isIfIcmp || isSingleBranch then comparisonJumpOpcode = opcode

    private var lastInsn: Int = -1

    override def visitVarInsn(opcode: Int, varIndex: Int): Unit =
      // Track if aload_0 (self) is loaded just before return
      if opcode == Opcodes.ALOAD && varIndex == 0 then returnsSelf = true // tentative - confirmed in visitInsn
      else returnsSelf = false

    override def visitInsn(opcode: Int): Unit =
      if opcode == Opcodes.POP then hasPop = true
      if opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN then hasReturn = true
      else if opcode != Opcodes.POP && opcode != Opcodes.DUP then
        returnsSelf = false // something between aload_0 and return
      if opcode == Opcodes.LCMP || opcode == Opcodes.FCMPG || opcode == Opcodes.FCMPL || opcode == Opcodes.DCMPG ||
        opcode == Opcodes.DCMPL
      then hasTypeCmp = true
      lastInsn = opcode

    override def visitIntInsn(opcode: Int, operand: Int): Unit =
      if opcode == Opcodes.BIPUSH || opcode == Opcodes.SIPUSH then
        extraArgs += IntConstArg(operand)
        pendingExtraArgs += IntConstArg(operand)

    override def visitLdcInsn(value: Any): Unit =
      // Skip string constants used for null checks
      value match
        case _: String => () // these are null-check messages, skip
        case v: Int =>
          extraArgs += IntConstArg(v)
          pendingExtraArgs += IntConstArg(v)
        case _ => ()

    override def visitEnd(): Unit =
      if hasReturn && (invokeCount >= 1 && invokeOwner.nonEmpty || invokeCount == 0 && hasJumps) then
        val key = (className, methodName, paramCount)
        val isLambdaInvoke =
          (invokeCount == 1 && invokeIsInterface &&
            (invokeOwner.startsWith("kotlin/jvm/functions/Function") || invokeName == "invoke")) ||
            // takeIf/takeUnless: invokeCount=2 (Function1.invoke + Boolean.booleanValue), must have jumps
            (invokeCount == 2 && hasLambdaInvoke && invokeName == "booleanValue" && hasJumps)

        // Detect body pattern from bytecode shape
        val detected: Option[BodyPattern] = Seq(
          // Pure numeric comparison (IF_ICMP*, no invoke, no constructor)
          (
            invokeCount == 0 && comparisonJumpOpcode != -1 && !hasNew && !hasLambdaInvoke && hasReturn,
            () => BodyPattern.ComparisonConditional(comparisonJumpOpcode, thenIsParam = true),
          ),
          // compareTo + single-operand branch (Comparable T)
          (
            invokeCount == 1 && comparisonJumpOpcode != -1 && !hasNew && !isLambdaInvoke && invokeName == "compareTo",
            () => BodyPattern.ComparisonConditional(comparisonJumpOpcode, thenIsParam = true),
          ),
          // takeIf / takeUnless: invoke → if/else → self/null
          // ifeq = takeIf (jump if false → return null), ifne = takeUnless (jump if true → return null)
          (isLambdaInvoke && hasJumps, () => BodyPattern.ConditionalSelf(negated = conditionalJumpOpcode == Opcodes.IFNE)),
          // also / apply: invoke → pop → return self
          (isLambdaInvoke && !hasJumps && hasPop && returnsSelf, () => BodyPattern.InvokeThenReturnSelf),
          // let / run: invoke → return result
          (isLambdaInvoke && !hasJumps && !hasPop, () => BodyPattern.InvokeThenReturnResult),
          // Constructor pattern: new Target(self, args) - e.g. toBigDecimal
          (
            !isLambdaInvoke && invokeCount == 1 && hasNew && invokeName == "<init>" && !hasJumps &&
              newClassName.nonEmpty,
            () => BodyPattern.Constructor(newClassName, invokeParamCount),
          ),
          // Field access: self.field (property getter inlined as GETFIELD)
          (
            !isLambdaInvoke && invokeCount == 0 && hasFieldAccess && !hasJumps && !hasNew && fieldAccessName.nonEmpty,
            () => BodyPattern.FieldAccess(fieldAccessName),
          ),
          // Simple delegation: self.method(args) or Target.method(self, args)
          (
            !isLambdaInvoke && invokeCount == 1 && !invokeName.startsWith("<") && !invokeName.contains("-") &&
              !invokeName.contains("$") && !hasJumps && !hasNew,
            () => BodyPattern.Delegation(invokeOwner, invokeName, invokeStatic, extraArgs.toList, invokeParamCount),
          ),
          // Chained calls: multiple invokes without intermediate stores, no jumps, no constructors
          (
            !isLambdaInvoke && invokeCount >= 2 && chainLinks.size >= 2 && !hasJumps && !hasNew &&
              chainLinks.forall(l => !l.name.startsWith("<") && !l.name.contains("-") && !l.name.contains("$")),
            () => BodyPattern.ChainedCall(chainLinks.toList),
          ),
        ).collectFirst { case (true, mkPattern) => mkPattern() }

        detected.foreach(pattern => results(key) = pattern)

  /** Map Kotlin type name to JVM internal class name */
  private def kotlinToJvm(name: String): String = name match
    case "kotlin/String" => "java/lang/String"
    case "kotlin/Any" => "java/lang/Object"
    case "kotlin/CharSequence" => "java/lang/CharSequence"
    case "kotlin/Number" => "java/lang/Number"
    case n if n.startsWith("kotlin/") =>
      // Most kotlin types map to themselves in JVM (kotlin.Pair → kotlin/Pair)
      n
    case other => other

  /** For static calls like Integer.bitCount(self), verify the target wrapper matches the receiver */
  private def isStaticCallCompatible(receiverKotlinJvm: String, callTarget: String): Boolean =
    val receiverWrapper = primitiveWrappers.getOrElse(receiverKotlinJvm, receiverKotlinJvm)
    // Target should be the receiver's wrapper, or same class, or a direct supertype
    receiverWrapper == callTarget || receiverKotlinJvm == callTarget || callTarget == "java/lang/Object" ||
    callTarget == "java/lang/Math" || callTarget == "java/lang/StrictMath" ||
    // Factory methods: Int.toBigDecimal() → BigDecimal.valueOf(self)
    callTarget == "java/math/BigDecimal" || callTarget == "java/math/BigInteger"

  private val primitiveWrappers = Map(
    ("kotlin/Int", "java/lang/Integer"),
    ("kotlin/Long", "java/lang/Long"),
    ("kotlin/Short", "java/lang/Short"),
    ("kotlin/Byte", "java/lang/Byte"),
    ("kotlin/Float", "java/lang/Float"),
    ("kotlin/Double", "java/lang/Double"),
    ("kotlin/Boolean", "java/lang/Boolean"),
    ("kotlin/Char", "java/lang/Character"),
  )

  /** Check if `sub` could be an instance of `sup` (very conservative) */
  private def isJvmSubtype(sub: String, sup: String): Boolean =
    sup == "java/lang/Object" ||
      (sub == "java/lang/String" && sup == "java/lang/CharSequence") ||
      (sub == "java/math/BigDecimal" && sup == "java/lang/Number") ||
      (sub == "java/math/BigInteger" && sup == "java/lang/Number") || sub == sup
