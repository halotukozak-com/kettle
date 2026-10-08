#!/usr/bin/env python3
# Rewrite Kotlin 2.1+-only multi-dollar string literals (two-dollar-sign-prefixed ordinary and
# raw/triple-quoted strings) into version-independent escapes that compile on every Kotlin line
# kettle supports (1.9+).
#
# This is a small, hand-rolled Kotlin lexer -- NOT a regex sed -- so it can correctly distinguish
# line comments, block comments (nestable), char literals, ordinary strings, raw (triple-quoted)
# strings, and ${ ... } template expressions (which may themselves contain nested strings, and
# in the multi-dollar case, further multi-dollar literals that must be rewritten recursively).
#
# Kotlin multi-dollar semantics (prefix of N dollars, N >= 2), as consumed here:
#   - Inside a multi-dollar literal: a run of EXACTLY N dollars immediately followed by an
#     identifier-start character or '{' is an interpolation (e.g. two-dollar name -> ${name},
#     two-dollar-brace expr-brace -> ${expr}). A run of MORE than N dollars uses its trailing N
#     dollars as the interpolation trigger; the leading (run_len - N) dollars are literal. A run
#     of FEWER than N dollars is always literal text.
#   - Ordinary (non-raw) strings process backslash escapes as normal; a literal dollar is written
#     as a backslash followed by a dollar sign.
#   - Raw (triple-quoted) strings do NOT process backslash escapes; a literal dollar is written
#     ${'$'} (a bare backslash-dollar would be two literal characters: backslash then dollar).
#
# Usage:
#     python3 rewrite_multidollar.py FILE [FILE ...]
#
# Rewrites every FILE in place. Prints one line per file: "<path> literals=<count>". Exits
# non-zero (after processing every file it can) if any file contains a multi-dollar token this
# lexer could not parse. Idempotent: running it again on already-rewritten files reports
# literals=0 for all of them, since the rewrite never re-introduces an N-dollars-then-quote token.
from __future__ import annotations

import argparse
import sys


def _is_ident_start(ch: str) -> bool:
    return ch.isalpha() or ch == "_"


def _is_ident_continue(ch: str) -> bool:
    return ch.isalnum() or ch == "_"


class MultiDollarRewriteError(ValueError):
    """Raised when the lexer meets a multi-dollar token (or its surrounding syntax) it cannot parse."""


class Rewriter:
    """Scans one Kotlin/Kotlin-script source file's full text and rewrites every multi-dollar
    string literal it finds into a plain (single-dollar) literal of the same kind (ordinary or
    raw), preserving behaviour exactly."""

    def __init__(self, text: str) -> None:
        self.text = text
        self.n = len(text)
        self.literal_count = 0

    def rewrite(self) -> str:
        out, pos = self._scan_block(0, mode="top")
        if pos != self.n:
            raise MultiDollarRewriteError(
                f"internal error: scan stopped at {pos} of {self.n} without consuming the whole file",
            )
        return out

    # ------------------------------------------------------------------
    # Generic Kotlin-source scanning (comments / char literals / strings / brace nesting).
    # mode="top": scan to end of file.
    # mode="brace": scan an interpolation expression body, consuming (but not emitting) the
    #   matching outer closing '}'; nested '{'/'}' pairs inside the expression are tracked.
    # ------------------------------------------------------------------
    def _scan_block(self, pos: int, mode: str) -> tuple[str, int]:
        text = self.text
        n = self.n
        out: list[str] = []
        depth = 0
        while pos < n:
            c = text[pos]
            two = text[pos : pos + 2]

            if two == "//":
                end = text.find("\n", pos)
                end = n if end == -1 else end
                out.append(text[pos:end])
                pos = end
                continue

            if two == "/*":
                start = pos
                pos += 2
                nest = 1
                while pos < n and nest > 0:
                    if text[pos : pos + 2] == "/*":
                        nest += 1
                        pos += 2
                    elif text[pos : pos + 2] == "*/":
                        nest -= 1
                        pos += 2
                    else:
                        pos += 1
                out.append(text[start:pos])
                continue

            if c == "'":
                start = pos
                pos += 1
                if pos < n and text[pos] == "\\":
                    if pos + 1 < n and text[pos + 1] == "u":
                        pos += 6
                    else:
                        pos += 2
                else:
                    pos += 1
                if pos < n and text[pos] == "'":
                    pos += 1
                out.append(text[start:pos])
                continue

            if c == "$":
                run_start = pos
                run_end = pos
                while run_end < n and text[run_end] == "$":
                    run_end += 1
                run_len = run_end - run_start
                if run_len >= 2 and run_end < n and text[run_end] == '"':
                    literal, pos = self._scan_multidollar_string(run_end, run_len)
                    out.append(literal)
                    self.literal_count += 1
                    continue
                out.append(text[run_start:run_end])
                pos = run_end
                continue

            if c == '"':
                if text[pos : pos + 3] == '"""':
                    start = pos
                    pos += 3
                    close = text.find('"""', pos)
                    if close == -1:
                        raise MultiDollarRewriteError("unterminated raw string literal")
                    pos = close + 3
                    out.append(text[start:pos])
                    continue
                start = pos
                pos += 1
                while pos < n:
                    if text[pos] == "\\":
                        if pos + 1 < n and text[pos + 1] == "u":
                            pos += 6
                        else:
                            pos += 2
                        continue
                    if text[pos] == '"':
                        pos += 1
                        break
                    pos += 1
                else:
                    raise MultiDollarRewriteError("unterminated ordinary string literal")
                out.append(text[start:pos])
                continue

            if mode == "brace":
                if c == "{":
                    depth += 1
                    out.append(c)
                    pos += 1
                    continue
                if c == "}":
                    if depth == 0:
                        pos += 1
                        return "".join(out), pos
                    depth -= 1
                    out.append(c)
                    pos += 1
                    continue

            out.append(c)
            pos += 1

        if mode == "brace":
            raise MultiDollarRewriteError("unterminated brace expression in multi-dollar interpolation")
        return "".join(out), pos

    # ------------------------------------------------------------------
    # Multi-dollar literal rewriting.
    # ------------------------------------------------------------------
    def _scan_multidollar_string(self, pos: int, n_dollars: int) -> tuple[str, int]:
        """`pos` points at the opening quote (the N dollars themselves were already consumed by
        the caller). Returns the REWRITTEN plain literal (same ordinary/raw kind, no $$ prefix)
        and the position just past the closing quote(s)."""
        text = self.text
        if text[pos : pos + 3] == '"""':
            content, new_pos = self._scan_multidollar_content(pos + 3, n_dollars, raw=True)
            return '"""' + content + '"""', new_pos
        content, new_pos = self._scan_multidollar_content(pos + 1, n_dollars, raw=False)
        return '"' + content + '"', new_pos

    def _scan_multidollar_content(self, pos: int, n_dollars: int, raw: bool) -> tuple[str, int]:
        text = self.text
        n = self.n
        out: list[str] = []
        esc_dollar = "${'$'}" if raw else "\\$"
        while True:
            if pos >= n:
                raise MultiDollarRewriteError("unterminated multi-dollar string literal")

            if not raw and text[pos] == "\\":
                if pos + 1 < n and text[pos + 1] == "u":
                    out.append(text[pos : pos + 6])
                    pos += 6
                else:
                    out.append(text[pos : pos + 2])
                    pos += 2
                continue

            if raw and text[pos : pos + 3] == '"""':
                return "".join(out), pos + 3

            if not raw and text[pos] == '"':
                return "".join(out), pos + 1

            if text[pos] == "$":
                run_start = pos
                run_end = pos
                while run_end < n and text[run_end] == "$":
                    run_end += 1
                run_len = run_end - run_start
                triggers = (
                    run_len >= n_dollars
                    and run_end < n
                    and (_is_ident_start(text[run_end]) or text[run_end] == "{")
                )
                if triggers:
                    literal_prefix = run_len - n_dollars
                    out.append(esc_dollar * literal_prefix)
                    if text[run_end] == "{":
                        inner, pos = self._scan_block(run_end + 1, mode="brace")
                        out.append("${" + inner + "}")
                    else:
                        id_start = run_end
                        id_end = id_start
                        while id_end < n and _is_ident_continue(text[id_end]):
                            id_end += 1
                        out.append("${" + text[id_start:id_end] + "}")
                        pos = id_end
                    continue
                out.append(esc_dollar * run_len)
                pos = run_end
                continue

            out.append(text[pos])
            pos += 1


def rewrite_file(path: str) -> int:
    with open(path, "r", encoding="utf-8") as f:
        text = f.read()
    rewriter = Rewriter(text)
    new_text = rewriter.rewrite()
    if new_text != text:
        with open(path, "w", encoding="utf-8") as f:
            f.write(new_text)
    return rewriter.literal_count


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser(
        description=(
            "Rewrite Kotlin 2.1+-only multi-dollar string literals ($$\"...\" / $$\"\"\"...\"\"\") "
            "into version-independent ordinary-string (\\$) / raw-string (${'$'}) escapes, in place."
        ),
    )
    parser.add_argument("files", nargs="*", help="Kotlin/Kotlin-script source files to rewrite in place")
    args = parser.parse_args(argv)

    if not args.files:
        parser.print_help()
        return 0

    failures: list[str] = []
    for path in args.files:
        try:
            count = rewrite_file(path)
            print(f"{path} literals={count}")
        except Exception as exc:  # noqa: BLE001 - report and continue, exit non-zero at the end
            print(f"{path} ERROR: {exc}", file=sys.stderr)
            failures.append(path)

    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
