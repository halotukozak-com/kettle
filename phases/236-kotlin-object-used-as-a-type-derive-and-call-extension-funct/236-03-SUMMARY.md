# 236-03 Summary: a Kotlin object used as a type becomes a singleton type

Status: complete. Delivered in PR #259 (merge fa2f137ed), together with 236-04. Written after the fact from the PR commits and body; the verification numbers are those recorded in 236-04-SUMMARY, not re-measured.

## Commits (PR #259)
- 46e4971a5 test: pin the object type reference model, mapping and pickling
- d13a62308 feat: map and pickle a Kotlin object type as a singleton type
(fixtures c98b4deda and the arrow-collectors proof 3b755eba1 come from 236-02.)

## What changed
- `KTypeRef.isObject` is set by both front ends: from the IR class kind in plugin mode, from the Kotlin metadata of the referenced class in derived-jar mode (an object from another jar is recognised). Companion objects are never flagged; an unresolvable class leaves it false.
- The mapper turns a flagged reference into `Scala3TypeRef.ModuleSingleton`, nested objects keeping their owner chain. `Unit`, `Nothing`, companions and nullable references keep their mapping.
- The pickler writes `SINGLETONtpt` over a `TERMREF`; the Scala-visible JVM erasure is the module class (`Registry$`, `Outer$Inner$`). Host descriptors still name the object's own class (`withObjectsAsHostClasses`).

## Tests
`JvmErasureTest`, `Scala3TypeMappingTest`, `MetadataObjectTypeReferenceTest` (two jars plus library-not-on-classpath negative), `IrModuleExtractorTest`, `Scala3TreePicklerTest` and a TASTY dump fixture with scalac's own output for `Registry.type` / `Outer.Inner.type`.

## State at the end of this plan
Alone, this change left the object-as-type extension/parameter/return/member fixtures red with `NoSuchMethodError`; 236-04 (same PR) added the module-class forwarders and turned them green. Control and companion-guard fixtures stayed green throughout.

## Not covered here
Parity measurements (see 236-04-SUMMARY) were not repeated for this plan on its own.
