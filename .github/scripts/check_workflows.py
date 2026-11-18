#!/usr/bin/env python3
"""Checks workflow files for runner-safety and secret-scope invariants.

Usage: check_workflows.py [--publishing NAME[,NAME...]]... FILE [FILE...]

Rules for every file: no `secrets.` or `environment:` on a job that can run on a self-hosted runner, no
`pull_request_target` trigger, and `secrets.` only inside the job named `publish`. Files named by --publishing
(matched by basename) additionally need every remote `uses:` pinned to a 40-character commit SHA and a workflow-level
`permissions:` key.

Uses only stdlib and a small indentation-based reader, so it needs no YAML dependency.
"""

import argparse
import os
import re
import sys

PUBLISH_JOB = "publish"
SHA_PIN = re.compile(r"@[0-9a-f]{40}$")
KEY = re.compile(r"^(\s*)(?:- )?([A-Za-z0-9_-]+):(.*)$")


def strip_comment(line):
    stripped = line.lstrip()
    if stripped.startswith("#"):
        return ""
    return re.sub(r"\s#.*$", "", line).rstrip()


def indent_of(line):
    return len(line) - len(line.lstrip())


def split_jobs(lines):
    """Returns (top_level_keys, outside_lines, jobs) where jobs maps a job name to its (indent, lines)."""
    top_keys = set()
    outside = []
    jobs = {}
    in_jobs = False
    job_indent = None
    current = None
    for line in lines:
        if not line.strip():
            continue
        indent = indent_of(line)
        if indent == 0:
            match = KEY.match(line)
            top_keys.add(match.group(2) if match else line)
            in_jobs = bool(match) and match.group(2) == "jobs"
            current = None
            outside.append(line)
            continue
        if not in_jobs:
            outside.append(line)
            continue
        if job_indent is None:
            job_indent = indent
        match = KEY.match(line)
        if indent == job_indent and match:
            current = match.group(2)
            jobs[current] = (indent, [])
            continue
        jobs[current][1].append(line)
    return top_keys, outside, jobs


def job_runs_on_self_hosted(job_indent, body):
    for position, line in enumerate(body):
        match = KEY.match(line)
        if not match or match.group(2) != "runs-on" or indent_of(line) <= job_indent:
            continue
        value = [match.group(3)]
        for follow in body[position + 1 :]:
            if indent_of(follow) <= indent_of(line):
                break
            value.append(follow)
        return "self-hosted" in " ".join(value).lower()
    return False


def job_has_environment(job_indent, body):
    for line in body:
        match = KEY.match(line)
        if match and match.group(2) == "environment" and indent_of(line) == job_indent + 2:
            return True
    return False


def unpinned_uses(lines):
    for line in lines:
        match = KEY.match(line)
        if not match or match.group(2) != "uses":
            continue
        reference = match.group(3).strip().strip("'\"")
        if reference.startswith(("./", "docker://")):
            continue
        if not SHA_PIN.search(reference):
            yield reference


def has_trigger(outside, name):
    return any(re.search(rf"\b{name}\b", line) for line in outside)


def check_text(name, text, publishing):
    lines = [stripped for stripped in (strip_comment(line) for line in text.splitlines()) if stripped]
    top_keys, outside, jobs = split_jobs(lines)
    base = os.path.basename(name)
    problems = []

    if has_trigger(outside, "pull_request_target"):
        problems.append(f"{name}: pull_request_target is forbidden")
    if any("secrets." in line for line in outside):
        problems.append(f"{name}:<workflow>: secrets. outside the {PUBLISH_JOB} job")

    for job, (job_indent, body) in jobs.items():
        uses_secrets = any("secrets." in line for line in body)
        if job != PUBLISH_JOB and uses_secrets:
            problems.append(f"{name}:{job}: secrets. outside the {PUBLISH_JOB} job")
        if (uses_secrets or job_has_environment(job_indent, body)) and job_runs_on_self_hosted(job_indent, body):
            problems.append(f"{name}:{job}: secrets or environment on a self-hosted runner")

    if base in publishing:
        if "permissions" not in top_keys:
            problems.append(f"{name}: permissions: missing at workflow level")
        for job, (_, body) in jobs.items():
            for reference in unpinned_uses(body):
                problems.append(f"{name}:{job}: uses: {reference} is not pinned to a 40-character commit SHA")
    return problems


def is_publishing(path, publishing):
    return os.path.basename(path) in publishing


def parse_args(argv):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--publishing", action="append", default=[], metavar="NAME[,NAME...]")
    parser.add_argument("files", nargs="+", metavar="FILE")
    args = parser.parse_args(argv)
    args.publishing = {name for value in args.publishing for name in value.split(",") if name}
    return args


def main(argv=None):
    args = parse_args(sys.argv[1:] if argv is None else argv)
    problems = []
    for path in args.files:
        with open(path, encoding="utf-8") as handle:
            text = handle.read()
        problems += check_text(path, text, args.publishing)
    for problem in problems:
        print(problem)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
