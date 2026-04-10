package kotlininterop

/**
 * Generates Scala 3 opaque type wrapper files from InlineClassInfo data.
 *
 * Output contract: generate returns Map[String, String] (fileName -> content),
 * following the same contract as SealedClassGenerator.generate.
 */
object WrapperGenerator:

  /**
   * Generate opaque type wrapper files for detected inline classes.
   * Returns Map[String, String] of (fileName -> content), following the
   * SealedClassGenerator.generate output contract.
   */
  def generate(inlineClasses: List[InlineClassInfo]): Map[String, String] =
    inlineClasses.map { ic =>
      fileNameFor(ic) -> renderWrapper(ic)
    }.toMap

  /**
   * Generate type alias fallback content for when wrapper compilation fails.
   * Preserves the FQN so extension methods still compile with a named type.
   */
  def renderTypeAliasFallback(ic: InlineClassInfo): String =
    val (scalaPackage, simpleName) = packageAndName(ic)
    val underlyingScala = TypeMapper.toScala(ic.underlyingType.copy(isNullable = false))
    val tpDecl = if ic.typeParams.nonEmpty then s"[${ic.typeParams.mkString(", ")}]" else ""
    s"""|// Auto-generated type alias fallback for $scalaPackage.$simpleName
        |// (wrapper compilation failed - using type alias for named type preservation)
        |// Note: extensions referencing $simpleName in return position are removed by compile-test.
        |package $scalaPackage
        |
        |type $simpleName$tpDecl = $underlyingScala
        |""".stripMargin

  /**
   * Compute the output file name for an inline class wrapper.
   * Convention: package_ClassName_wrapper.scala (mirrors _extensions, _mirrors patterns).
   */
  def fileNameFor(ic: InlineClassInfo): String =
    ic.className.replace('/', '_') + "_wrapper.scala"

  private def renderWrapper(ic: InlineClassInfo): String =
    val (scalaPackage, simpleName) = packageAndName(ic)
    val underlyingScala = TypeMapper.toScala(ic.underlyingType.copy(isNullable = false))
    val propName = ic.underlyingPropertyName

    val header = s"// Auto-generated opaque type wrapper for Kotlin inline class $scalaPackage.$simpleName\n"
    val pkgDecl = s"package $scalaPackage\n\n"
    val body =
      s"""opaque type $simpleName = $underlyingScala
object $simpleName:
  inline def apply($propName: $underlyingScala): $simpleName = $propName
  extension (self: $simpleName)
    inline def $propName: $underlyingScala = self
    def toString: String = self.toString
"""
    s"$header$pkgDecl$body"

  private def packageAndName(ic: InlineClassInfo): (String, String) =
    val parts = ic.className.replace('/', '.').split('.')
    val scalaPackage = parts.dropRight(1).mkString(".")
    val simpleName = parts.last
    (scalaPackage, simpleName)
