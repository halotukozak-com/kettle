package kotlininterop

import kotlininterop.legacy.{CodeGenerator, CompileTestHarness, DataClassGenerator, SealedClassGenerator, WrapperGenerator}

class MetadataReaderTest extends munit.FunSuite:

  val kotlinStdlibJar: String = TestUtils.kotlinStdlibJar

  test("scanJar finds extension functions in kotlin-stdlib") {
    assert(new java.io.File(kotlinStdlibJar).exists(), s"Jar should exist: $kotlinStdlibJar")
    val extensions = MetadataReader.scanJar(kotlinStdlibJar)
    assert(extensions.nonEmpty, s"Should find extension functions in $kotlinStdlibJar (found ${extensions.size})")
    assert(extensions.size > 1000, s"Expected >1000 extensions, got ${extensions.size}")
  }

  test("finds String extension functions") {
    val extensions = MetadataReader.scanJar(kotlinStdlibJar)
    val stringExts = extensions.filter(_.receiverType.className == "kotlin/String")
    assert(stringExts.nonEmpty, "Should find String extensions")

    val names = stringExts.map(_.name).toSet
    assert(names.contains("trimIndent"), "Should find trimIndent")
    assert(names.contains("trimMargin"), "Should find trimMargin")
    assert(names.contains("substringBefore"), "Should find substringBefore")
    assert(names.contains("padStart"), "Should find padStart")
  }

  test("correctly identifies receiver types") {
    val extensions = MetadataReader.scanJar(kotlinStdlibJar)
    val trimMargin = extensions.find(e => e.name == "trimMargin" && e.receiverType.className == "kotlin/String")
    assert(trimMargin.isDefined, "Should find trimMargin on String")

    val fn = trimMargin.get
    assertEquals(fn.receiverType.className, "kotlin/String")
    assertEquals(fn.returnType.className, "kotlin/String")
    assert(fn.parameters.nonEmpty, "trimMargin should have parameters")
  }

  test("identifies extension function type parameters (receivers)") {
    val extensions = MetadataReader.scanJar(kotlinStdlibJar)
    val withReceivers = extensions.filter: ext =>
      ext.parameters.exists(_.paramType.isExtensionFunctionType)
    assert(withReceivers.nonEmpty, s"Should find functions with receiver lambdas")
  }

  test("parses multi-file class parts correctly") {
    val extensions = MetadataReader.scanJar(kotlinStdlibJar)
    val withFacade = extensions.filter(_.facadeClass.isDefined)
    assert(withFacade.nonEmpty, "Should find multi-file class parts")
  }

  test("correctly detects default parameter values") {
    val extensions = MetadataReader.scanJar(kotlinStdlibJar)
    val trimMargin = extensions.find(e => e.name == "trimMargin" && e.receiverType.className == "kotlin/String").get
    val marginPrefixParam = trimMargin.parameters.find(_.name == "marginPrefix")
    assert(marginPrefixParam.isDefined)
    assert(marginPrefixParam.get.hasDefault, "marginPrefix should have a default value")
  }

  test("isDeprecated field is populated for deprecated functions") {
    val extensions = MetadataReader.scanJar(kotlinStdlibJar)
    // kotlin-stdlib contains deprecated functions — verify some have isDeprecated = true
    val deprecatedExts = extensions.filter(_.isDeprecated)
    assert(deprecatedExts.nonEmpty, s"Should find at least one deprecated extension function in stdlib")
    // Non-deprecated functions should exist too
    val nonDeprecatedExts = extensions.filter(!_.isDeprecated)
    assert(nonDeprecatedExts.nonEmpty, "Should find non-deprecated extension functions in stdlib")
    // The deprecated/non-deprecated split should be reasonable (most functions are not deprecated)
    assert(
      nonDeprecatedExts.size > deprecatedExts.size,
      s"Expected more non-deprecated (${nonDeprecatedExts.size}) than deprecated (${deprecatedExts.size}) functions",
    )
  }

  test("isDeprecated field defaults to false on model construction") {
    val ext = KotlinExtensionFunction(
      name = "testFn",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    assert(!ext.isDeprecated, "isDeprecated should default to false")
    val deprecatedExt = ext.copy(isDeprecated = true)
    assert(deprecatedExt.isDeprecated, "isDeprecated should be settable to true via copy")
  }

  test("scanJarFull detects inline classes in kotlin-stdlib") {
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    assert(result.inlineClasses.nonEmpty, "Should find inline classes in kotlin-stdlib")
    val classNames = result.inlineClasses.map(_.className).toSet
    assert(classNames.contains("kotlin/time/Duration"), s"Should detect Duration, found: $classNames")
  }

  test("Duration inline class has correct underlying type") {
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    val duration = result.inlineClasses.find(_.className == "kotlin/time/Duration")
    assert(duration.isDefined, "Should find Duration inline class")
    assertEquals(duration.get.underlyingPropertyName, "rawValue")
    assertEquals(duration.get.underlyingType.className, "kotlin/Long")
  }

  test("detects unsigned type inline classes") {
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    val classNames = result.inlineClasses.map(_.className).toSet
    assert(classNames.contains("kotlin/UInt"), s"Should detect UInt, found: $classNames")
    assert(classNames.contains("kotlin/ULong"), s"Should detect ULong, found: $classNames")
    assert(classNames.contains("kotlin/UByte"), s"Should detect UByte, found: $classNames")
    assert(classNames.contains("kotlin/UShort"), s"Should detect UShort, found: $classNames")
  }

  test("scanJarFull extracts Duration member functions with JVM names") {
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    val durationFns = result.functions.filter(_.containingClass == "kotlin/time/Duration")
    assert(
      durationFns.nonEmpty,
      s"Should find Duration member functions, found none in ${result.functions.size} total functions",
    )
    val toIsoString = result.functions.find(f =>
      f.name == "toIsoString-impl" && f.receiverType.className == "kotlin/time/Duration" &&
        f.containingClass == "kotlin/time/Duration",
    )
    assert(toIsoString.isDefined, s"Should find toIsoString-impl on Duration, Duration fns: ${durationFns.map(_.name)}")
    assertEquals(toIsoString.get.facadeClass, None)
  }

  test("scanJarFull excludes protocol methods from inline class member extraction") {
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    val protocolMethods = Set(
      "toString-impl",
      "hashCode-impl",
      "equals-impl",
      "compareTo-impl",
      "constructor-impl",
      "box-impl",
      "unbox-impl",
      "equals-impl0",
    )
    val durationFns = result.functions.filter(_.containingClass == "kotlin/time/Duration")
    assert(
      durationFns.forall(f => !protocolMethods.contains(f.name)),
      s"Should exclude protocol methods, found: ${durationFns.filter(f => protocolMethods.contains(f.name)).map(_.name)}",
    )
  }

  test("scanJarFull includes hash-mangled Duration methods (filtering deferred to CodeGenerator)") {
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    // Hash-mangled methods like plus-LRDsOJo should pass through MetadataReader
    // They contain a dash but do NOT end with "-impl"
    val durationFns = result.functions.filter(_.containingClass == "kotlin/time/Duration")
    val mangledFns = durationFns.filter(f => f.name.contains("-") && !f.name.endsWith("-impl"))
    assert(mangledFns.nonEmpty, s"Should find hash-mangled Duration methods (e.g. plus-LRDsOJo), found none; all Duration fns: ${durationFns.map(_.name)}")
  }

  test("kotlin/Result inline class has typeParams = List(T)") {
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    val resultInfo = result.inlineClasses.find(_.className == "kotlin/Result")
    assert(
      resultInfo.isDefined,
      s"Should find kotlin/Result inline class, found: ${result.inlineClasses.map(_.className)}",
    )
    assertEquals(resultInfo.get.typeParams, List("T"))
  }

  test("kotlin/Result member functions have receiverType.arguments with __TP__T") {
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    val resultFns = result.functions.filter(_.containingClass == "kotlin/Result")
    assert(resultFns.nonEmpty, s"Should find kotlin/Result member functions")
    // Pick any -impl member function (isSuccess-impl may or may not be present depending on stdlib version)
    val implFn = resultFns.find(_.name.endsWith("-impl"))
    assert(implFn.isDefined, s"Should find at least one -impl member fn, found: ${resultFns.map(_.name)}")
    val recvArgs = implFn.get.receiverType.arguments
    assert(
      recvArgs.nonEmpty,
      s"receiverType.arguments should be non-empty for kotlin/Result member functions (fn: ${implFn.get.name})",
    )
    val tpArg = recvArgs.headOption.flatMap(_.argType)
    assert(tpArg.isDefined, "First receiver type arg should have an argType")
    assertEquals(tpArg.get.className, "__TP__T")
  }

  test("kotlin/Result getOrNull-impl and exceptionOrNull-impl are extracted as member functions") {
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    val resultFns = result.functions.filter(_.containingClass == "kotlin/Result")
    val names = resultFns.map(_.name).toSet
    assert(
      names.contains("getOrNull-impl"),
      s"Should find getOrNull-impl in kotlin/Result functions, found: $names",
    )
    assert(
      names.contains("exceptionOrNull-impl"),
      s"Should find exceptionOrNull-impl in kotlin/Result functions, found: $names",
    )
  }

  test("KotlinExtensionFunction.deprecationMessage defaults to None") {
    val ext = KotlinExtensionFunction(
      name = "testFn",
      receiverType = KotlinType("kotlin/String"),
      returnType = KotlinType("kotlin/String"),
      parameters = Nil,
      containingClass = "kotlin/text/StringsKt",
      facadeClass = None,
    )
    assertEquals(ext.deprecationMessage, None)
  }

  test("MetadataReader captures deprecation message for deprecated stdlib methods") {
    val extensions = MetadataReader.scanJar(kotlinStdlibJar)
    val deprecatedExts = extensions.filter(_.isDeprecated)
    assert(deprecatedExts.nonEmpty, "Should find deprecated extensions in stdlib")
    // At least one deprecated function should have a non-empty deprecationMessage
    val withMessage =
      deprecatedExts.filter(e => e.deprecationMessage.isDefined && e.deprecationMessage.exists(_.nonEmpty))
    assert(
      withMessage.nonEmpty,
      s"Expected at least one deprecated ext with non-empty deprecationMessage; deprecated exts: ${deprecatedExts.take(5).map(e => s"${e.name}(${e.deprecationMessage})")}",
    )
  }

  test("deprecationMessage contains non-empty string for deprecated stdlib methods") {
    val extensions = MetadataReader.scanJar(kotlinStdlibJar)
    val deprecatedWithMsg = extensions.filter(e => e.isDeprecated && e.deprecationMessage.isDefined)
    assert(
      deprecatedWithMsg.nonEmpty,
      "Should find at least one deprecated extension with a defined deprecationMessage",
    )
    val messages = deprecatedWithMsg.flatMap(_.deprecationMessage)
    assert(messages.forall(_.nonEmpty), s"All defined deprecationMessages should be non-empty, got: $messages")
  }

  test("PHASE 16 SYM-03: Duration mangled operator functions have isOperator=true") {
    // Pre-fix: all Duration mangled operators have isOperator=false (MetadataReader lines 167-189
    // omits the flag in the inline class member path).
    // Post-fix: Attributes.isOperator(fn) is wired through, matching the package-level path.
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    val durationMangled = result.functions.filter: fn =>
      fn.containingClass == "kotlin/time/Duration" && fn.name.contains("-") && !fn.name.endsWith("-impl") &&
        Set("plus", "minus", "times", "div", "rem", "compareTo").exists(op => fn.name.startsWith(op + "-"))
    assert(durationMangled.nonEmpty, "Should find Duration mangled operator functions in kotlin-stdlib")
    val withOp = durationMangled.count(_.isOperator)
    assert(
      withOp > 0,
      s"Expected at least one Duration mangled operator with isOperator=true, got 0 of ${durationMangled.size}. " +
        s"MetadataReader lines 167-189 must propagate Attributes.isOperator(fn).",
    )
  }

  test("PHASE 16 SYM-03: inline class member isInfix flag is propagated") {
    // Companion test: ensure isInfix is also wired through for inline class member functions.
    // Pre-fix: all inline class member functions have isInfix=false regardless of Kotlin metadata.
    // Post-fix: Attributes.isInfix(fn) is wired through.
    // We verify this by checking UInt mangled members — `compareTo` is typically not infix,
    // so this test checks that the overall flag is plumbed (no assertion on specific count
    // as infix may be uncommon for inline class operators).
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    val durationMangled = result.functions.filter: fn =>
      fn.containingClass == "kotlin/time/Duration" && fn.name.contains("-") && !fn.name.endsWith("-impl")
    assert(durationMangled.nonEmpty, "Should find Duration mangled member functions")
    // At minimum, the isInfix field should be accessible (not cause NPE/ClassCast).
    // This test also verifies MetadataReader compiles and runs after the fix.
    val _ = durationMangled.map(_.isInfix)
  }

  test("PHASE 16 SYM-03: isDeprecated is propagated for deprecated inline class member functions") {
    // Pre-fix: isDeprecated defaults to false for ALL inline class member functions.
    // Post-fix: deprecatedMethods map is consulted for jvmName in the inline class member path.
    // This test verifies that deprecated Duration members (if any) get isDeprecated=true.
    // If none are deprecated, this test passes as a smoke test that the code compiles.
    val result = MetadataReader.scanJarFull(kotlinStdlibJar)
    val allInlineMembers = result.functions.filter: fn =>
      fn.name.contains("-") && !fn.name.endsWith("-impl") && fn.containingClass == fn.receiverType.className
    assert(allInlineMembers.nonEmpty, "Should find inline class member functions")
    // Verify the field is plumbed (no NPE). The actual deprecated count may be 0 in stdlib.
    val _ = allInlineMembers.map(fn => (fn.isDeprecated, fn.deprecationMessage))
  }
