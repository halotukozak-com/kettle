"""Check the repository-level licence and community files.

Usage: python3 -I check_repo_files.py <check|all> <repo-root> [--reference FILE]
Checks: license, headers, files, contributing-vs-ci, templates, text-hygiene,
notice, readme, links. Exit code 1 when any check fails.
"""
import glob
import hashlib
import os
import re
import subprocess
import sys

try:
    import yaml
except ImportError:
    yaml = None

HERE = os.path.dirname(os.path.abspath(__file__))
REQUIRED_FILES = [
    "LICENSE",
    "NOTICE",
    "CONTRIBUTING.md",
    "SECURITY.md",
    ".github/PULL_REQUEST_TEMPLATE.md",
    ".github/ISSUE_TEMPLATE/config.yml",
]
HYGIENE_FILES = [
    "CONTRIBUTING.md",
    "SECURITY.md",
    ".github/PULL_REQUEST_TEMPLATE.md",
]
HEADER_SKIP_DIRS = {"build", ".planning", ".gate-worktrees", ".git", ".gradle", ".kotlin", "out", "node_modules"}
HEADER_PATTERN = re.compile(r"copyright|spdx-license-identifier|licensed under|license", re.IGNORECASE)
HEADER_LINES = 5
HYGIENE_PATTERNS = [
    ("e-mail address", re.compile(r"[\w.+-]+@[\w-]+\.[\w.-]+")),
    ("absolute user path", re.compile(r"/Users/")),
    ("phase/plan reference", re.compile(r"\b(?:phase|plan)\s*\d+", re.IGNORECASE)),
    ("requirement id", re.compile(r"\b[A-Z]{2,}-\d{2}\b")),
    ("planning directory", re.compile(r"\.planning")),
    ("GSD", re.compile(r"\bGSD\b")),
    ("co-author trailer", re.compile(r"Co-Authored-By", re.IGNORECASE)),
]


def _read(path):
    with open(path, encoding="utf-8", errors="replace") as f:
        return f.read()


def _normalise(text):
    return text.replace("\r\n", "\n").rstrip() + "\n"


def _sha(text):
    return hashlib.sha256(_normalise(text).encode("utf-8")).hexdigest()


def check_license(repo, reference_path):
    license_path = os.path.join(repo, "LICENSE")
    if not reference_path or not os.path.isfile(reference_path):
        return ["LICENSE: unverified, no reference Apache-2.0 text given (--reference)"]
    if not os.path.isfile(license_path):
        return ["LICENSE: file is missing"]
    actual, expected = _sha(_read(license_path)), _sha(_read(reference_path))
    if actual != expected:
        return [f"LICENSE: differs from the canonical Apache-2.0 text: repo sha256={actual} reference sha256={expected}"]
    return []


def _tracked_sources(repo):
    for root, dirs, names in os.walk(repo):
        rel = os.path.relpath(root, repo)
        dirs[:] = sorted(
            d for d in dirs if d not in HEADER_SKIP_DIRS and not os.path.join(rel, d).replace("\\", "/").endswith("src/test/resources")
        )
        for name in sorted(names):
            if name.endswith((".kt", ".scala", ".java")):
                yield os.path.join(root, name)


def check_headers(repo):
    failures = []
    for path in _tracked_sources(repo):
        with open(path, encoding="utf-8", errors="replace") as f:
            for number, line in enumerate(f, 1):
                if number > HEADER_LINES:
                    break
                if re.search(r"copyright|spdx-license-identifier", line, re.IGNORECASE) and line.lstrip().startswith(("//", "/*", "*")):
                    failures.append(f"{os.path.relpath(path, repo)}:{number}: licence header line")
                    break
    return failures


def check_files(repo):
    failures = [f"{p}: missing" for p in REQUIRED_FILES if not os.path.isfile(os.path.join(repo, p))]
    forms = [
        p
        for p in glob.glob(os.path.join(repo, ".github", "ISSUE_TEMPLATE", "*.yml"))
        if os.path.basename(p) != "config.yml"
    ]
    if not forms:
        failures.append(".github/ISSUE_TEMPLATE/*.yml: no issue form besides config.yml")
    return failures


def _commands(text, fenced_only):
    fenced = False
    for line in text.splitlines():
        if line.lstrip().startswith(("```", "~~~")):
            fenced = not fenced
            continue
        if fenced_only:
            if fenced and line.strip().startswith("./gradlew"):
                yield line.strip()
        else:
            for match in re.finditer(r"\./gradlew[^`\n]*", line):
                yield match.group(0).strip()


def _tokens(command, keep_x):
    tokens = command.split()[1:]
    result = []
    skip_next = False
    for index, token in enumerate(tokens):
        if skip_next:
            skip_next = False
            continue
        if token.startswith("-"):
            if keep_x and token == "-x" and index + 1 < len(tokens):
                result.append(tokens[index + 1])
                skip_next = True
            continue
        result.append(token)
    return result


def check_contributing_vs_ci(repo):
    contributing = os.path.join(repo, "CONTRIBUTING.md")
    ci = os.path.join(repo, "docs", "contributing", "ci.md")
    failures = [f"{os.path.relpath(p, repo)}: missing" for p in (contributing, ci) if not os.path.isfile(p)]
    if failures:
        return failures
    ci_sets = [set(_tokens(c, True)) for c in _commands(_read(ci), False)]
    for command in _commands(_read(contributing), True):
        tokens = _tokens(command, False)
        if any(set(tokens) <= s for s in ci_sets):
            continue
        covered = [t for t in tokens if any(t in s for s in ci_sets)]
        uncovered = [t for t in tokens if t not in covered] or tokens
        failures.append(f"CONTRIBUTING.md: `{command}` is not covered by one command in docs/contributing/ci.md (tokens: {', '.join(uncovered)})")
    return failures


def _load_yaml(path):
    if yaml is not None:
        return yaml.safe_load(_read(path))
    out = subprocess.run(
        ["ruby", "-ryaml", "-rjson", "-e", "puts JSON.generate(YAML.safe_load(File.read(ARGV[0])))", path],
        capture_output=True, text=True, check=True,
    )
    import json
    return json.loads(out.stdout)


def check_templates(repo):
    failures = []
    directory = os.path.join(repo, ".github", "ISSUE_TEMPLATE")
    paths = sorted(glob.glob(os.path.join(directory, "*.yml")))
    if not paths:
        failures.append(".github/ISSUE_TEMPLATE: no templates")
    for path in paths:
        name = os.path.basename(path)
        try:
            data = _load_yaml(path)
        except Exception as error:
            failures.append(f"ISSUE_TEMPLATE/{name}: does not parse ({type(error).__name__})")
            continue
        if not isinstance(data, dict):
            failures.append(f"ISSUE_TEMPLATE/{name}: top level is not a mapping")
        elif name == "config.yml":
            failures += _config_failures(data)
        else:
            failures += _form_failures(name, data)
    pr = os.path.join(repo, ".github", "PULL_REQUEST_TEMPLATE.md")
    if not os.path.isfile(pr) or not _read(pr).strip():
        failures.append(".github/PULL_REQUEST_TEMPLATE.md: missing or empty")
    elif "- [ ]" not in _read(pr):
        failures.append(".github/PULL_REQUEST_TEMPLATE.md: no `- [ ]` checklist item")
    return failures


def _config_failures(data):
    failures = []
    if not isinstance(data.get("blank_issues_enabled"), bool):
        failures.append("ISSUE_TEMPLATE/config.yml: blank_issues_enabled must be a bool")
    for index, link in enumerate(data.get("contact_links") or []):
        for key in ("name", "url", "about"):
            if not isinstance(link, dict) or key not in link:
                failures.append(f"ISSUE_TEMPLATE/config.yml: contact_links[{index}] lacks {key}")
    return failures


def _form_failures(name, data):
    failures = [f"ISSUE_TEMPLATE/{name}: missing top-level {k}" for k in ("name", "description", "body") if k not in data]
    body = data.get("body")
    if isinstance(body, list):
        for index, element in enumerate(body):
            if not isinstance(element, dict) or "type" not in element:
                failures.append(f"ISSUE_TEMPLATE/{name}: body[{index}] lacks type")
    return failures


def check_text_hygiene(repo, paths):
    failures = []
    for path in paths:
        if not os.path.isfile(path):
            continue
        label = os.path.relpath(path, repo)
        text = _read(path)
        for number, line in enumerate(text.splitlines(), 1):
            for kind, pattern in HYGIENE_PATTERNS:
                if pattern.search(line):
                    failures.append(f"{label}:{number}: {kind}")
        if os.path.basename(path) == "SECURITY.md" and "/security/advisories/new" not in text:
            failures.append(f"{label}: missing private vulnerability reporting link (/security/advisories/new)")
    return failures


def check_notice(repo):
    path = os.path.join(repo, "NOTICE")
    if not os.path.isfile(path):
        return ["NOTICE: missing"]
    text = _read(path)
    failures = []
    if not re.search(r"Copyright\s+[\d-]+\s+\S+", text):
        failures.append("NOTICE: no copyright holder line")
    if HYGIENE_PATTERNS[0][1].search(text):
        failures.append("NOTICE: contains an e-mail address")
    return failures


def check_readme(repo):
    path = os.path.join(repo, "README.md")
    if not os.path.isfile(path):
        return ["README.md: missing"]
    text = _read(path)
    failures = []
    if "Apache License 2.0" not in text:
        failures.append("README.md: lacks the string `Apache License 2.0`")
    if not re.search(r"\]\((?:\./)?LICENSE\)", text):
        failures.append("README.md: lacks a relative link to LICENSE")
    return failures


def check_links(repo):
    targets = [os.path.join(repo, "README.md"), os.path.join(repo, "docs")]
    targets += [os.path.join(repo, n) for n in ("CONTRIBUTING.md", "SECURITY.md") if os.path.isfile(os.path.join(repo, n))]
    result = subprocess.run(
        [sys.executable, "-I", os.path.join(HERE, "check_md_links.py"), *targets],
        capture_output=True, text=True,
    )
    if result.returncode == 0:
        return []
    return [line for line in (result.stdout + result.stderr).splitlines() if line.strip()] or ["check_md_links failed"]


def _hygiene_paths(repo):
    return [os.path.join(repo, p) for p in HYGIENE_FILES]


def _run(name, repo, reference):
    if name == "license":
        return check_license(repo, reference)
    if name == "headers":
        return check_headers(repo)
    if name == "files":
        return check_files(repo)
    if name == "contributing-vs-ci":
        return check_contributing_vs_ci(repo)
    if name == "templates":
        return check_templates(repo)
    if name == "text-hygiene":
        return check_text_hygiene(repo, _hygiene_paths(repo))
    if name == "notice":
        return check_notice(repo)
    if name == "readme":
        return check_readme(repo)
    if name == "links":
        return check_links(repo)
    raise KeyError(name)


CHECKS = ["license", "headers", "notice", "readme", "files", "contributing-vs-ci", "templates", "text-hygiene", "links"]


def main(argv):
    args = list(argv)
    reference = None
    if "--reference" in args:
        index = args.index("--reference")
        reference = args[index + 1]
        del args[index:index + 2]
    if len(args) != 2 or (args[0] != "all" and args[0] not in CHECKS):
        print(__doc__)
        return 2
    names = CHECKS if args[0] == "all" else [args[0]]
    failed = False
    for name in names:
        failures = _run(name, args[1], reference)
        if failures:
            failed = True
            print(f"FAIL {name}")
            for line in failures:
                print(f"  {line}")
        else:
            print(f"PASS {name}")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
