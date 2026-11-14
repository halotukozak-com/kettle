"""Report broken relative links in Markdown files.

Usage: python3 -I check_md_links.py PATH [PATH ...]
PATH is a Markdown file or a directory walked for *.md.
"""
import os
import re
import sys

LINK = re.compile(r"\[[^\]]*\]\(([^)\s]+)(?:\s+\"[^\"]*\")?\)")
INLINE_CODE = re.compile(r"`[^`]*`")
SKIP_PREFIXES = ("http://", "https://", "mailto:", "#")


def markdown_files(paths):
    for path in paths:
        if os.path.isdir(path):
            for root, dirs, names in os.walk(path):
                dirs.sort()
                for name in sorted(names):
                    if name.endswith(".md"):
                        yield os.path.join(root, name)
        else:
            yield path


def links_in(path):
    fenced = False
    with open(path, encoding="utf-8") as f:
        for number, line in enumerate(f, 1):
            if line.lstrip().startswith(("```", "~~~")):
                fenced = not fenced
                continue
            if fenced:
                continue
            for match in LINK.finditer(INLINE_CODE.sub("", line)):
                yield number, match.group(1)


def check_links(paths):
    broken = []
    files = 0
    links = 0
    for path in markdown_files(paths):
        files += 1
        base = os.path.dirname(path)
        for number, target in links_in(path):
            if target.startswith(SKIP_PREFIXES):
                continue
            links += 1
            relative = re.split(r"[#?]", target, maxsplit=1)[0]
            if not os.path.exists(os.path.join(base, relative)):
                broken.append((path, number, target))
    return broken, files, links


def main(argv):
    broken, files, links = check_links(argv)
    for path, number, target in broken:
        print(f"{path}:{number}: broken link {target}")
    if broken:
        return 1
    print(f"ok: {files} files, {links} links")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
