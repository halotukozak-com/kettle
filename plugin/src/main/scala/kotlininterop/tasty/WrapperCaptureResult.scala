package kotlininterop.tasty

import java.nio.file.Path

/**
 * Phase 42-01 (WRAP-01): two-pass capture result returned by
 * `DriverEmissionHarness.emitWithWrappers`.
 *
 * Carries BOTH retained temp output dirs:
 *   - `wrapperPath`: dir containing the Pass-1 wrapper `.tasty + .class` artifacts
 *   - `extensionPath`: dir containing the Pass-2 extension `.tasty + .class` artifacts
 *
 * When `retainOutput=true` (default), both dirs are preserved on success — caller is
 * responsible for cleanup via `Using.resource` (mirrors the single-pass capture contract
 * documented in DriverEmissionHarness.scala).
 *
 * Boundary: this file lives under tasty/ and MUST NOT contain the literal substring
 * forbidden by NoLegacyImportsFromTastyTest (the lint scans .scala files for that exact
 * substring including in comments — see test). The scaladoc above is phrased to avoid it.
 */
case class WrapperCaptureResult(wrapperPath: Path, extensionPath: Path)
