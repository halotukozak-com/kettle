package kotlininterop.tasty

/**
 * Phase 41-01 (DUAL-02): emit-mode toggle for GeneratorMain.
 *
 * Read once at GeneratorMain.run entry from system property `kotlinInteropEmitMode`.
 * Default is `Source` — preserves user-facing behavior until Phase 45 cutover (CUTOVER-01).
 *
 * Lives under `kotlininterop.tasty.*` because the toggle exists FOR the new path; the legacy
 * path treats `Source` as default. NoLegacyImportsFromTastyTest enforces no legacy imports here.
 */
enum EmitMode:
  case Source, Tasty, Both

object EmitMode:

  /**
   * Parse the raw `kotlinInteropEmitMode` system-property value.
   *
   * Recognized values (case-insensitive, trimmed): `Source`, `Tasty`, `Both`.
   * Missing or invalid values fall back to `Source` and emit a single WARN line to stderr.
   * Never throws — backward compatibility for callers passing typos.
   *
   * @param raw  `Some(value)` from `sys.props.get("kotlinInteropEmitMode")`, or `None` if unset.
   */
  def parse(raw: Option[String]): EmitMode =
    raw.map(_.trim) match
      case None => Source
      case Some("") =>
        System.err.println(
          "[kettle] WARN: empty kotlinInteropEmitMode value, falling back to Source",
        )
        Source
      case Some(v) =>
        v.toLowerCase match
          case "source" => Source
          case "tasty"  => Tasty
          case "both"   => Both
          case _ =>
            System.err.println(
              s"[kettle] WARN: unknown kotlinInteropEmitMode='$v', falling back to Source",
            )
            Source
