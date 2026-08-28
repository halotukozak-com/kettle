# Third-party attribution: Arrow

`src/main/kotlin/arrow/` is a byte-identical, unmodified vendored copy of a subset of the real
[Arrow](https://github.com/arrow-kt/arrow) Kotlin functional-programming library.

- **License:** Apache License 2.0
- **Upstream project:** https://github.com/arrow-kt/arrow
- **Vendored tag:** `2.2.3`
- **Vendored commit:** `5b3db44c73ff1cda844e02828427b6b5b000fee4`
- **Upstream root:** `arrow-libs/core/`

This copy was taken verbatim from this repository's own pinned, proven-compilable Arrow vendor tree at
`kettle-compiler-plugin/src/test/resources/arrow/` — see that directory's `ARROW-PIN.md` for the exact
per-file provenance table (which upstream `commonMain`/`androidAndJvmMain` source set each file came from)
and the reasoning behind the specific subset chosen (`Either`, `Option`, `Ior`, `NonEmptyList`, the `raise`
package, and their transitive closure). No file under `arrow/` in this module has been reformatted or edited.

A full copy of the Apache License 2.0 is available at
https://www.apache.org/licenses/LICENSE-2.0 and in Arrow's own repository at
https://github.com/arrow-kt/arrow/blob/main/LICENSE.
