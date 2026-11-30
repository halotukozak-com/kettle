#!/usr/bin/env python3
"""Checks workflow files against the runner and secret-scope rules.

Every file: a job that reads a secret or names an environment must not run on a self-hosted runner, no workflow uses
pull_request_target, and secrets are read only by the job named `publish`. Files named with --publishing also need every
`uses:` pinned to a 40-character commit SHA and a workflow-level `permissions:` block."""

import argparse
import re
import sys
from pathlib import Path

PUBLISH_JOB = "publish"
SHA_PIN = re.compile(r"@[0-9a-f]{40}$")
JOB_START = re.compile(r"^  ([A-Za-z_][\w-]*):\s*$")
SECRET = re.compile(r"\bsecrets\.")
USES = re.compile(r"^\s*-?\s*uses:\s*(\S+)")


def strip_comment(line):
    quote = None
    for index, char in enumerate(line):
        if quote:
            if char == quote:
                quote = None
        elif char in "'\"":
            quote = char
        elif char == "#" and (index == 0 or line[index - 1].isspace()):
            return line[:index].rstrip()
    return line.rstrip()


def split_jobs(lines):
    top, jobs = [], {}
    current = None
    in_jobs = False
    for line in lines:
        if line and not line[0].isspace():
            in_jobs = line.startswith("jobs:")
            current = None
            top.append(line)
        elif in_jobs and (match := JOB_START.match(line)):
            current = jobs.setdefault(match.group(1), [])
        elif in_jobs and current is not None:
            current.append(line)
        else:
            top.append(line)
    return top, jobs


def runs_on(job_lines):
    collected = []
    for index, line in enumerate(job_lines):
        if re.match(r"^    runs-on:", line):
            collected.append(line.split(":", 1)[1])
            for follow in job_lines[index + 1:]:
                if not re.match(r"^      +\S", follow):
                    break
                collected.append(follow)
            break
    return " ".join(collected)


def has_environment(job_lines):
    return any(re.match(r"^    environment:", line) for line in job_lines)


def check(name, text, publishing):
    lines = [strip_comment(line) for line in text.splitlines()]
    top, jobs = split_jobs(lines)
    found = []
    if any("pull_request_target" in line for line in lines):
        found.append(f"{name}:-: pull_request_target is not allowed")
    if any(SECRET.search(line) for line in top):
        found.append(f"{name}:-: secrets are read outside a job")
    if publishing and not any(re.match(r"^permissions:", line) for line in top):
        found.append(f"{name}:-: missing workflow-level permissions")
    for job, job_lines in jobs.items():
        uses_secrets = any(SECRET.search(line) for line in job_lines)
        if (uses_secrets or has_environment(job_lines)) and "self-hosted" in runs_on(job_lines):
            found.append(f"{name}:{job}: secrets or environment on a self-hosted runner")
        if uses_secrets and job != PUBLISH_JOB:
            found.append(f"{name}:{job}: secrets are read outside the {PUBLISH_JOB} job")
        if publishing:
            for line in job_lines:
                match = USES.match(line)
                if match and not match.group(1).startswith("./") and not SHA_PIN.search(match.group(1)):
                    found.append(f"{name}:{job}: {match.group(1)} is not pinned to a 40-character commit SHA")
    return found


def build_parser():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--publishing", action="append", default=[], metavar="NAME[,NAME...]",
                        help="workflow basenames that also need pinned actions and workflow-level permissions")
    parser.add_argument("files", nargs="+", type=Path, metavar="FILE")
    return parser


def main(argv=None):
    args = build_parser().parse_args(argv)
    publishing = {name for value in args.publishing for name in value.split(",") if name}
    found = []
    for file in args.files:
        found += check(file.name, file.read_text(encoding="utf-8"), file.name in publishing)
    for problem in found:
        print(problem, file=sys.stderr)
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
