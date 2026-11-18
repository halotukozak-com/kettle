# 227 rule-set measurement

Source: scratch branch with `allRules=true` + `buildUponDefaultConfig=true`, baselines removed, over detektMain/detektTest/detektTestFixtures on all modules: 14,134 findings across 94 rules. Scratch branch discarded. Recorded from the 227-03 executor's hand-back (PR #202).

Caveat: analyzer is Kotlin 2.4 against 2.5 syntax and reports thousands of compiler errors, so type-resolved "unused" results are unreliable. Sampling (>=10 per rule) was done only where a sample is quoted; DEFER/REJECT lines otherwise rest on counts.

## ENABLE (in PR #202)
- CyclomaticComplexMethod allowedComplexity 14, main only (23 hits, tail 15..73)
- CognitiveComplexMethod allowedComplexity 15, main only (21 hits, up to 142)
- LongMethod allowedLines 80, main only (11 baselined; tests excluded, 99 hits)
- UnusedParameter (9 true positives baselined; 3 DeepRecursive false positives in kettle-util)
- Fixed instead of baselined: MayBeConstant (3), UnnecessaryAny (1), UseSumOfInsteadOfFlatMapSize (2), UseEmptyCounterpart (1), UnnecessaryFilter (1)

## REJECT (sample evidence)
UnusedImport (ktlint owns it), UnusedPrivateProperty (false positives), MissingUseCall (~4/10 real), NullableToStringCall (10/10 harmless), NestedScopeFunctions (ASM `with` idiom), CastNullableToNonNullableType (10/10 deliberate), UseCheckOrError, UnnecessaryLet, UseRequireNotNull (contradicts the requireNotNull ban), EmptyFunctionBlock (ASM no-ops), NullableBooleanCheck, ImplicitUnitReturnType/OptionalUnit (expression-body idiom), IgnoredReturnValue, ReturnCount, TooManyFunctions, MagicNumber, UseIfInsteadOfWhen, SpreadOperator, ImplicitDefaultLocale, documentation rules (repo is cutting comments), naming/format noise (FunctionNameMaxLength, VariableNaming, UnnamedParameterUse, NamedArguments, MaxLineLength, UnnecessaryParentheses).

## DEFER / not individually sampled
UnusedPrivateFunction (4; two may be real: typedefOf, standaloneNestedModuleSpecsFor), UnusedVariable (3, unchecked), UnnecessaryFullyQualifiedName (77, ~9/10 real but ScalaInterop clashes with Kotlin List), TooGenericExceptionCaught, ComplexCondition, ElseCaseInsteadOfExhaustiveWhen, CanBeNonNullable, NullCheckOnMutableProperty, LongParameterList, StringLiteralDuplication, UseOrEmpty, UseDataClass, PropertyUsedBeforeDeclaration, NoNameShadowing, CouldBeSequence, LabeledExpression.

## Deviations
Baselines live at `<module>/detekt-baseline-<sourceSet>.xml` (not config/detekt/baseline-*.xml); threshold keys in detekt 2.0.0-alpha.6 are allowedComplexity/allowedLines; one stale baseline entry dropped (RuntimeBackingSpecBuilders `objectDef!!`); four new baseline files (mapper, metadata-frontend, model, util main).
