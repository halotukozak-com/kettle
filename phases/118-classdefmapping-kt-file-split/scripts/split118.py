#!/usr/bin/env python3
"""Mechanically split ClassDefMapping.kt by PHASE_BASE line ranges (pure relocation, no line edited).

usage: split118.py companion <PHASE_BASE>   # 118-01: create CompanionSynthesis.kt, cut its ranges from ClassDefMapping.kt
       split118.py nested    <PHASE_BASE>   # 118-02: create NestedClassRouting.kt, rewrite ClassDefMapping.kt to its final shape

Every range is read from `git show <PHASE_BASE>:ClassDefMapping.kt` (1126 lines), never from the working tree,
so line numbers stay valid across both stages. Import lists are ordered subsets of the original 40 imports.
Run from the repository root.
"""
import subprocess, sys
stage, ref = sys.argv[1], sys.argv[2]
d = 'kettle-mapper/src/main/kotlin/dev/kettle/mapper/'
base = subprocess.run(['git', 'show', f'{ref}:{d}ClassDefMapping.kt'], capture_output=True, text=True, check=True).stdout.split('\n')[:-1]
assert len(base) == 1126 and base[0] == '@file:OptIn(ExperimentalStdlibApi::class)' and base[2] == 'package dev.kettle.mapper'
for blank in (45, 133, 175, 381, 487, 704, 1055):
    assert base[blank - 1] == '', blank
def lines(first, last): return base[first - 1:last]
def pick(*names):
    wanted = {f'.{n}' for n in names}
    out = [l for l in base[4:44] if any(l.endswith(w) for w in wanted)]
    assert len(out) == len(names), (names, out)
    return out
def write(name, header, imports, ranges):
    body = []
    for first, last in ranges:
        body += [''] + lines(first, last)
    open(d + name, 'w', encoding='utf-8').write('\n'.join(header + [''] + imports + body) + '\n')
OPT_IN = ['@file:OptIn(ExperimentalStdlibApi::class)', '', 'package dev.kettle.mapper']
if stage == 'companion':
    write('CompanionSynthesis.kt', OPT_IN, pick(
        'toScala3', 'KClassDecl', 'KSourceLocation', 'KVisibility', 'UnsupportedConstruct', 'Scala3ClassDef',
        'Scala3DefDef', 'Scala3EnumRoot', 'Scala3ObjectDef', 'Scala3Param', 'Scala3SourceUnit', 'Scala3TypeAlias',
        'Scala3TypeParam', 'Scala3TypeRef', 'Scala3ValDef', 'Scala3ValueClassConstructor', 'Scala3Variance', 'Name',
        'nn', 'nullable', 'replace', 'substringAfterLast'), [(134, 174), (382, 486), (488, 703)])
    remaining = lines(1, 133) + lines(176, 381) + lines(705, 1126)
    open(d + 'ClassDefMapping.kt', 'w', encoding='utf-8').write('\n'.join(remaining) + '\n')
elif stage == 'nested':
    write('NestedClassRouting.kt', ['package dev.kettle.mapper'], pick(
        'toScala3', 'KClassDecl', 'KDeclKind', 'KSealedSubclass', 'KTypeRef', 'KVisibility', 'UnsupportedConstruct',
        'JvmErasure', 'Scala3ClassDef', 'Scala3ObjectDef', 'Scala3SourceUnit', 'Scala3TypeRef', 'BreakContext', 'Name',
        'nn', 'nullable', 'replace', 'substringAfterLast'), [(46, 132), (176, 380), (1056, 1126)])
    write('ClassDefMapping.kt', OPT_IN, pick(
        'toScala3', 'KClassDecl', 'KDeclKind', 'KSealedSubclass', 'KSourceLocation', 'KTypeParam', 'KVisibility',
        'UnsupportedConstruct', 'CONSTRUCTOR_NAME', 'Scala3Annotation', 'Scala3CaseClass', 'Scala3ClassDef',
        'Scala3ClassKind', 'Scala3DefDef', 'Scala3DefaultForward', 'Scala3Param', 'Scala3PlainClass', 'Scala3Trait',
        'Scala3TypeRef', 'Scala3ValDef', 'Scala3ValueClassRoot', 'BreakContext', 'Name', 'assume', 'nn', 'nullable',
        'reason', 'success', 'toNonEmpty'), [(705, 1054)])
else:
    sys.exit('stage must be companion or nested')
