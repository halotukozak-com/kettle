---
date: "2026-04-27 18:00"
promoted: false
---

TypeMapper.classNameMap should handle kotlin/collections/* → java.util.* mappings via package-translation rule, not hardcoded enumeration. Pattern: strip kotlin/collections/ prefix, strip Mutable prefix, prepend java.util. (with Iterable exception → java.lang). Same rule for kotlin/{Throwable,Exception,Error} → java.lang.*. Keep ~25 language-primitive entries (kotlin/Int, kotlin/Any, kotlin/Unit, kotlin/Nothing, arrays) hardcoded since those are language-mapped, not package-aliased. v2.4 candidate. User flagged 2026-04-27 during v2.3 audit.
