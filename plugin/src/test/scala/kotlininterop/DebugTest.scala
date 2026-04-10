package kotlininterop

class DebugTest extends munit.FunSuite:
  test("debug toCharArray extension function") {
    val jar = TestUtils.kotlinStdlibJar
    val exts = MetadataReader.scanJar(jar)
    val fns = exts.filter(_.name == "toCharArray")
    println(s"toCharArray extensions: ${fns.size}")
    fns.foreach { e =>
      println(
        s"  ${e.name}: receiver=${e.receiverType.className} containingClass=${e.containingClass} isInline=${e.isInline} params=${e.parameters
            .map(p => s"${p.name}:${p.paramType.className}")}",
      )
    }
    val appLine = exts.filter(_.name == "appendLine")
    println(s"appendLine extensions: ${appLine.size}")
    appLine.foreach { e =>
      println(
        s"  ${e.name}: receiver=${e.receiverType.className} containingClass=${e.containingClass} isInline=${e.isInline}",
      )
    }
    assert(true)
  }
