"""Decides which CI jobs a run needs: a pull request from the paths it changes, a push without the groups deferred to the nightly."""

import argparse
import re
import subprocess
import sys

JOBS = ["lint", "build", "test-kt", "test-plugin", "test-rest", "test-gradle-plugin", "showcase", "test-launchers"]
REPORT_PRODUCERS = ["test-kt", "test-plugin", "test-rest", "test-gradle-plugin"]
# test-launchers takes about half an hour, so a pull request selects it only through the sbt and Mill plugin rows and EVERYTHING
# leaves it out. Push, schedule and manual runs add it, so the launcher classes also run on main.
EVERYTHING = frozenset(REPORT_PRODUCERS + ["showcase"])
EVERYTHING_ON_MAIN = EVERYTHING | {"test-launchers"}
# What the launcher job downloads before it starts is an input of that job: a change to it runs the job on a pull request.
EVERYTHING_AND_LAUNCHERS = EVERYTHING_ON_MAIN
# A push to main skips these groups; the nightly schedule and manual dispatch still run them.
PUSH_DEFERRED = ("test-kt", "test-gradle-plugin")
PUSH_TESTS = EVERYTHING_ON_MAIN - set(PUSH_DEFERRED)
NOTHING = frozenset()


def jobs(*names):
    return frozenset(names)


# First match wins for a path; the selections of all changed paths are unioned.
# A module's own src/test is read only by that module's test task, which test-rest runs; other modules consume
# a module through its main and testFixtures source sets, which keep selecting everything.
RULES = [
    ("gradle.properties", EVERYTHING),
    ("gradle/**", EVERYTHING),
    ("settings.gradle.kts", EVERYTHING),
    ("build.gradle.kts", EVERYTHING),
    ("buildSrc/**", EVERYTHING),
    ("kettle-util/src/test/**", jobs("test-rest")),
    ("kettle-util/**", EVERYTHING),
    (".github/actions/*-prefetch/**", EVERYTHING_AND_LAUNCHERS),
    (".github/tool-pins/**", EVERYTHING_AND_LAUNCHERS),
    (".github/scripts/prefetch_pins.py", EVERYTHING_AND_LAUNCHERS),
    (".github/scripts/test_prefetch_pins.py", EVERYTHING_AND_LAUNCHERS),
    (".github/scripts/run_without_network.sh", EVERYTHING_AND_LAUNCHERS),
    (".github/scripts/test_run_without_network.py", EVERYTHING_AND_LAUNCHERS),
    (".github/**", EVERYTHING),
    ("scripts/**", EVERYTHING),
    ("kettle-*/build.gradle.kts", EVERYTHING),
    # Read by the build: jar packaging (LICENSE, NOTICE), ktlint, scalafmt and detekt (the rest).
    ("LICENSE*", EVERYTHING),
    ("NOTICE", EVERYTHING),
    (".editorconfig", EVERYTHING),
    (".scalafmt.conf", EVERYTHING),
    ("config/**", EVERYTHING),
    ("docs/**", NOTHING),
    ("*.md", NOTHING),
    (".planning/**", NOTHING),
    ("renovate.json", NOTHING),
    (".gitignore", NOTHING),
    ("examples/**", jobs("showcase")),
    ("kettle-testkit/src/main/**", jobs(*REPORT_PRODUCERS)),
    ("kettle-testkit/src/testFixtures/**", jobs(*REPORT_PRODUCERS)),
    ("kettle-testkit/src/*Fixture*/**", jobs(*REPORT_PRODUCERS)),
    ("kettle-testkit/src/test/**", jobs("test-rest")),
    ("kettle-model/src/test/**", jobs("test-rest")),
    ("kettle-mapper/src/test/**", jobs("test-rest")),
    ("kettle-metadata-frontend/src/test/**", jobs("test-rest")),
    ("kettle-tasty-emitter/src/test/**", jobs("test-rest")),
    ("kettle-consumer/src/test/**", jobs("test-rest")),
    ("kettle-model/**", EVERYTHING),
    ("kettle-mapper/**", EVERYTHING),
    ("kettle-metadata-frontend/**", EVERYTHING),
    ("kettle-tasty-emitter/**", EVERYTHING),
    ("kettle-consumer/**", EVERYTHING),
    ("kettle-consumer-support/**", jobs("test-rest", "test-gradle-plugin", "showcase")),
    ("kettle-compiler-plugin/src/test/**", jobs("test-plugin", "test-kt")),
    ("kettle-compiler-plugin/**", jobs("test-plugin", "test-kt", "test-gradle-plugin", "showcase")),
    ("kettle-gradle-plugin/src/main/**", jobs("test-gradle-plugin", "showcase")),
    ("kettle-gradle-plugin/**", jobs("test-gradle-plugin")),
    ("kettle-sbt-plugin/**", jobs("test-gradle-plugin", "test-launchers")),
    ("kettle-mill-plugin/**", jobs("test-gradle-plugin", "test-launchers")),
    ("kettle-runtime/**", jobs("test-plugin", "test-kt", "test-rest")),
    ("kettle-runtime-reflect/**", jobs("test-plugin", "test-kt", "test-rest")),
    ("kettle-coroutines-runtime/**", jobs("test-rest")),
]


def glob_to_regex(glob):
    """Translate a glob where `**` crosses directories and `*` stays inside one path segment."""
    parts = []
    index = 0
    while index < len(glob):
        if glob.startswith("**/", index):
            parts.append("(?:.*/)?")
            index += 3
        elif glob.startswith("**", index):
            parts.append(".*")
            index += 2
        elif glob[index] == "*":
            parts.append("[^/]*")
            index += 1
        else:
            parts.append(re.escape(glob[index]))
            index += 1
    return "".join(parts)


COMPILED_RULES = [(glob, re.compile(glob_to_regex(glob)), selection) for glob, selection in RULES]


def normalise(paths):
    cleaned = (path.strip().replace("\\", "/").removeprefix("./") for path in paths)
    return [path for path in cleaned if path]


def matching_rule(path):
    for glob, pattern, selection in COMPILED_RULES:
        if pattern.fullmatch(path):
            return glob, selection
    return None


def to_flags(tests, deferred=()):
    producers = [job for job in REPORT_PRODUCERS if job not in deferred]
    flags = {"lint": True, "build": bool(tests)}
    flags.update({job: job in tests for job in JOBS[2:]})
    flags["collect-reports"] = all(job in tests for job in producers)
    return flags


def explain(event, paths):
    if event == "push":
        return to_flags(PUSH_TESTS, PUSH_DEFERRED), f"event push runs everything except {', '.join(PUSH_DEFERRED)}, deferred to the nightly"
    if event != "pull_request":
        return to_flags(EVERYTHING_ON_MAIN), f"event {event} runs everything"
    paths = normalise(paths)
    if not paths:
        return to_flags(EVERYTHING), "no changed paths"
    tests = set()
    used = set()
    everything_reason = None
    for path in paths:
        rule = matching_rule(path)
        if rule is None:
            everything_reason = everything_reason or f"unmapped path {path}"
            tests |= EVERYTHING
            continue
        glob, selection = rule
        if selection == EVERYTHING:
            everything_reason = everything_reason or f"rule {glob} matches everything for {path}"
        tests |= selection
        used.add(glob)
    if everything_reason:
        # A path that selects everything must not drop a job another changed path asks for (the launcher job).
        return to_flags(tests), everything_reason
    return to_flags(tests), f"selected by {len(used)} rules"


def select(event, paths):
    return explain(event, paths)[0]


def changed_paths(args):
    if args.paths_file:
        with open(args.paths_file) as handle:
            return handle.read().splitlines()
    result = subprocess.run(["git", "diff", "--name-only", args.git_range], capture_output=True, text=True)
    if result.returncode != 0:
        raise RuntimeError(f"git diff {args.git_range} failed: {result.stderr.strip()}")
    return result.stdout.splitlines()


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--event", required=True, help="GitHub event name; pull_request narrows by path, push leaves out the deferred groups")
    source = parser.add_mutually_exclusive_group(required=True)
    source.add_argument("--paths-file", help="file with one changed path per line")
    source.add_argument("--git-range", help="BASE...HEAD range passed to git diff --name-only")
    args = parser.parse_args(argv)
    try:
        paths = changed_paths(args)
    except (OSError, RuntimeError) as error:
        print(error, file=sys.stderr)
        return 2
    flags, reason = explain(args.event, paths)
    for key, value in flags.items():
        print(f"{key}={'true' if value else 'false'}")
    print(f"reason={reason}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
