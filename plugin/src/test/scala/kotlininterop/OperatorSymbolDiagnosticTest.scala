package kotlininterop

import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}

class OperatorSymbolDiagnosticTest extends munit.FunSuite:

  private val operatorNames: Set[String] = Set(
    "plus",
    "minus",
    "times",
    "div",
    "rem",
    "compareTo",
    "unaryPlus",
    "unaryMinus",
    "inc",
    "dec",
    "not",
    "get",
    "set",
    "invoke",
  )

  private def stripMangle(name: String): String =
    val i = name.indexOf('-')
    if i > 0 && !name.endsWith("-impl") then name.substring(0, i) else name

  private def familyOf(cls: String): String =
    if cls == "kotlin/UInt" then "kotlin/UInt"
    else if cls == "kotlin/ULong" then "kotlin/ULong"
    else if cls == "kotlin/UByte" then "kotlin/UByte"
    else if cls == "kotlin/UShort" then "kotlin/UShort"
    else if cls == "kotlin/time/Duration" then "kotlin/time/Duration"
    else "other"

  test("DIAGNOSTIC: isOperator flag on mangled inline-class member operators") {
    val result = MetadataReader.scanJarFull(TestUtils.kotlinStdlibJar)
    val mangledMembers = result.functions.filter: fn =>
      fn.name.contains("-") && !fn.name.endsWith("-impl") && fn.containingClass == fn.receiverType.className
    val operatorCandidates = mangledMembers.filter(fn => operatorNames.contains(stripMangle(fn.name)))

    assert(
      operatorCandidates.nonEmpty,
      s"Diagnostic found zero mangled operator candidates in kotlin-stdlib — scan may be broken",
    )

    val grouped = operatorCandidates.groupBy(fn => familyOf(fn.containingClass))

    println("")
    println("=== OPERATOR SYMBOL DIAGNOSTIC (Phase 16 SYM-01) ===")
    println(f"${"family"}%-25s | ${"total"}%5s | ${"isOp=true"}%9s | ${"isOp=false"}%10s | sample names")
    println("-" * 100)
    grouped.toList
      .sortBy(_._1)
      .foreach: (family, fns) =>
        val total = fns.size
        val trueCount = fns.count(_.isOperator)
        val falseCount = total - trueCount
        val samples = fns.take(3).map(_.name).mkString(", ")
        println(f"$family%-25s | $total%5d | $trueCount%9d | $falseCount%10d | $samples")
    println("")

    val grandTotal = operatorCandidates.size
    val grandTrue = operatorCandidates.count(_.isOperator)
    val pct = if grandTotal == 0 then 0.0 else 100.0 * grandTrue / grandTotal
    println(f"Grand total: $grandTotal mangled-operator candidates, $grandTrue with isOperator=true ($pct%.1f%%)")

    val hint =
      if pct < 5.0 then "VERDICT HINT: bug likely — isOperator flag not propagated for mangled inline class members"
      else if pct > 95.0 then
        "VERDICT HINT: structural likely — flag is present; symbol suppression must be elsewhere (WrapperGenerator relay path)"
      else "VERDICT HINT: mixed — treat as bug per 16-CONTEXT.md"
    println(hint)
    println("=== END DIAGNOSTIC ===")
    println("")
  }

  test("POSITIVE CONTROL: package-level operator functions DO have isOperator=true") {
    val result = MetadataReader.scanJarFull(TestUtils.kotlinStdlibJar)
    // Package-level extension functions with name "plus" — these go through MetadataReader lines 249-273
    // which DO set isOperator = Attributes.isOperator(fn).
    val pkgPlus = result.functions.filter(fn => fn.name == "plus" && !fn.name.contains("-"))
    assert(pkgPlus.nonEmpty, "Should find at least one package-level plus extension in kotlin-stdlib")
    val withOp = pkgPlus.count(_.isOperator)
    assert(
      withOp > 0,
      s"Positive control FAILED: zero of ${pkgPlus.size} package-level 'plus' functions have isOperator=true. " +
        s"This indicates a broader metadata scan issue — escalate before proceeding with Phase 16 verdict.",
    )
    println(s"Positive control OK: $withOp/${pkgPlus.size} package-level 'plus' functions have isOperator=true")
  }
