#!/usr/bin/env python3
"""Turns GitHub run and job timing data into wall-clock, queue wait and runner-minutes statistics per event."""

import argparse
import json
import os
import re
import subprocess
import sys
from datetime import datetime

RUN_FIELDS = "databaseId,event,headBranch,status,conclusion,attempt,createdAt,startedAt,updatedAt"
EVENTS = ["push", "pull_request"]
FINISHED_CONCLUSIONS = {"success", "failure"}
EXCLUSION_REASONS = ["cancelled", "not_finished", "other_branch"]
RUN_ID = re.compile(r"[0-9]+")
SMALL_SAMPLE_NOTE = "N is the number of runs behind each number; p90 is close to the maximum when N is small."
NO_DELTA_NOTE = (
    "Deltas against a baseline are not computed by this script; subtract two tables by hand."
)


def parse_timestamp(value):
    return datetime.fromisoformat(value.replace("Z", "+00:00"))


def minutes_between(start, end):
    if start is None or end is None:
        return None
    return (end - start).total_seconds() / 60


def percentile(values, p):
    if not values:
        return None
    ordered = sorted(values)
    rank = p / 100 * (len(ordered) - 1)
    low = int(rank)
    high = min(low + 1, len(ordered) - 1)
    return ordered[low] + (ordered[high] - ordered[low]) * (rank - low)


def stats(values):
    return {"median": percentile(values, 50), "p90": percentile(values, 90)}


def optional_timestamp(value):
    return parse_timestamp(value) if value else None


def run_row(run):
    row = {
        "id": run["databaseId"],
        "event": run["event"],
        "branch": run.get("headBranch"),
        "attempt": run.get("attempt") or 1,
        "wall": None,
        "excluded": None,
    }
    if run["status"] != "completed":
        row["excluded"] = "not_finished"
    elif run.get("conclusion") not in FINISHED_CONCLUSIONS:
        row["excluded"] = "cancelled"
    else:
        row["wall"] = minutes_between(parse_timestamp(run["startedAt"]), parse_timestamp(run["updatedAt"]))
    return row


def job_row(job):
    labels = "+".join(job.get("labels") or [])
    runner_name = job.get("runner_name")
    started = optional_timestamp(job.get("started_at"))
    completed = optional_timestamp(job.get("completed_at"))
    ran = runner_name is not None and started is not None and completed is not None
    return {
        "name": job["name"],
        "labels": labels,
        "runner_name": runner_name,
        "runner": f"{labels}:{runner_name or 'none'}",
        "ran": ran,
        "duration": minutes_between(started, completed) if ran else None,
        "queue": minutes_between(optional_timestamp(job.get("created_at")), started) if ran else None,
    }


def filter_since(runs, since):
    cutoff = parse_timestamp(since)
    return [run for run in runs if parse_timestamp(run["createdAt"]) >= cutoff]


def exclusion_reason(run, row, branch):
    if run["event"] == "push" and run.get("headBranch") != branch:
        return "other_branch"
    return row["excluded"]


def runner_summary(rows):
    names_by_labels = {}
    for row in rows:
        names_by_labels.setdefault(row["labels"], set()).add(row["runner_name"])
    parts = [f"{labels}:{','.join(sorted(names))}" for labels, names in sorted(names_by_labels.items())]
    return " ; ".join(parts)


def by_job_table(ran_rows):
    names = sorted({row["name"] for row in ran_rows})
    table = {}
    for name in names:
        rows = [row for row in ran_rows if row["name"] == name]
        table[name] = {
            "n": len(rows),
            "duration": stats([row["duration"] for row in rows]),
            "queue": stats([row["queue"] for row in rows]),
            "runner": runner_summary(rows),
        }
    return table


def summarize_group(counted, excluded, jobs_by_run):
    rows_by_run = {run["databaseId"]: [job_row(job) for job in jobs_by_run.get(str(run["databaseId"]), [])]
                   for run in counted}
    all_rows = [row for rows in rows_by_run.values() for row in rows]
    ran_rows = [row for row in all_rows if row["ran"]]
    minutes_per_run = [
        sum(row["duration"] for row in rows if row["ran"])
        for rows in rows_by_run.values()
        if any(row["ran"] for row in rows)
    ]
    walls = [run_row(run)["wall"] for run in counted]
    return {
        "runs": len(counted),
        "jobs": len(ran_rows),
        "jobs_not_run": len(all_rows) - len(ran_rows),
        "reruns": sum(1 for run in counted if run_row(run)["attempt"] > 1),
        "excluded": excluded,
        "wall": stats(walls),
        "minutes": stats(minutes_per_run),
        "queue": stats([row["queue"] for row in ran_rows]),
        "by_job": by_job_table(ran_rows),
    }


def summarize(runs, jobs_by_run, branch="main"):
    summary = {}
    for event in EVENTS:
        counted = []
        excluded = dict.fromkeys(EXCLUSION_REASONS, 0)
        for run in (r for r in runs if r["event"] == event):
            reason = exclusion_reason(run, run_row(run), branch)
            if reason:
                excluded[reason] += 1
            else:
                counted.append(run)
        summary[event] = summarize_group(counted, excluded, jobs_by_run)
    return summary


def fmt(value):
    return "n/a" if value is None else f"{value:.1f}"


def render_group(event, group):
    excluded = ", ".join(f"{count} {reason}" for reason, count in group["excluded"].items())
    lines = [
        f"### {event}",
        "",
        f"{group['runs']} runs, {group['jobs']} jobs; excluded runs: {excluded}; {group['reruns']} reruns; "
        f"{group['jobs_not_run']} jobs that never got a runner are left out of minutes and queue.",
        "",
        "| metric | median | p90 |",
        "|---|---|---|",
        f"| run wall-clock | {fmt(group['wall']['median'])} | {fmt(group['wall']['p90'])} |",
        f"| runner-minutes per run | {fmt(group['minutes']['median'])} | {fmt(group['minutes']['p90'])} |",
        f"| job queue wait | {fmt(group['queue']['median'])} | {fmt(group['queue']['p90'])} |",
        "",
        "| job | n | median min | p90 min | queue median | queue p90 | runner |",
        "|---|---|---|---|---|---|---|",
    ]
    for name, row in sorted(group["by_job"].items()):
        cells = [
            name,
            str(row["n"]),
            fmt(row["duration"]["median"]),
            fmt(row["duration"]["p90"]),
            fmt(row["queue"]["median"]),
            fmt(row["queue"]["p90"]),
            row["runner"],
        ]
        lines.append("| " + " | ".join(cells) + " |")
    lines += ["", SMALL_SAMPLE_NOTE, ""]
    return lines


def render_markdown(summary, events=None):
    lines = []
    for event in events or EVENTS:
        lines += render_group(event, summary[event])
    lines.append(NO_DELTA_NOTE)
    return "\n".join(lines) + "\n"


def render_json(summary):
    return json.dumps(summary, indent=2, sort_keys=True) + "\n"


def gh_runner(argv):
    return subprocess.run(argv, check=True, capture_output=True, text=True).stdout


def require_run_id(run_id):
    if not RUN_ID.fullmatch(str(run_id)):
        raise ValueError(f"run id must be an integer: {run_id!r}")
    return str(run_id)


def repo_args(repo):
    return ["--repo", repo] if repo else []


def fetch_runs(runner, workflow="ci.yml", limit=50, repo=None, event=None):
    argv = ["gh", "run", "list", "--workflow", workflow, "--limit", str(limit), "--json", RUN_FIELDS]
    argv += repo_args(repo)
    if event:
        argv += ["--event", event]
    return json.loads(runner(argv))


def fetch_run(runner, run_id, repo=None):
    argv = ["gh", "run", "view", require_run_id(run_id), "--json", RUN_FIELDS] + repo_args(repo)
    return json.loads(runner(argv))


def fetch_jobs(runner, run_id, repo=None):
    run_id = require_run_id(run_id)
    path = f"repos/{repo or '{owner}/{repo}'}/actions/runs/{run_id}/jobs"
    output = runner(["gh", "api", path, "--paginate", "--jq", ".jobs[]"])
    return [json.loads(line) for line in output.splitlines() if line.strip()]


def load_dump(path):
    if not os.path.isfile(path):
        raise ValueError(f"dump is not a file: {path}")
    with open(path) as f:
        dump = json.load(f)
    if not isinstance(dump, dict) or "runs" not in dump or "jobs" not in dump:
        raise ValueError(f"not a dump with runs and jobs: {path}")
    return dump["runs"], dump["jobs"]


def save_dump(path, runs, jobs):
    with open(path, "w") as f:
        json.dump({"runs": runs, "jobs": jobs}, f, indent=2)
        f.write("\n")


def is_counted(run, branch):
    return exclusion_reason(run, run_row(run), branch) is None


def collect(args, runner):
    if args.run_id:
        runs = [fetch_run(runner, run_id, args.repo) for run_id in args.run_id]
    else:
        event = None if args.event == "all" else args.event
        runs = fetch_runs(runner, args.workflow, args.limit, args.repo, event)
    if args.since:
        runs = filter_since(runs, args.since)
    jobs = {
        str(run["databaseId"]): fetch_jobs(runner, run["databaseId"], args.repo)
        for run in runs
        if is_counted(run, args.branch)
    }
    return runs, jobs


def build_parser():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", help="OWNER/REPO; defaults to the repository of the current directory")
    parser.add_argument("--workflow", default="ci.yml")
    parser.add_argument("--limit", type=int, default=50)
    parser.add_argument("--since", help="ISO instant; runs created before it are ignored")
    parser.add_argument("--event", choices=["pull_request", "push", "all"], default="all")
    parser.add_argument("--branch", default="main", help="branch whose push runs are counted")
    parser.add_argument("--run-id", action="append", help="measure exactly these runs instead of listing")
    parser.add_argument("--input", help="recompute from a dump file; never calls gh")
    parser.add_argument("--dump", help="write the fetched runs and jobs to this file")
    parser.add_argument("--format", choices=["markdown", "json"], default="markdown")
    return parser


def load_or_fetch(args, runner):
    if args.input:
        runs, jobs = load_dump(args.input)
        return (filter_since(runs, args.since) if args.since else runs), jobs
    runs, jobs = collect(args, runner)
    if args.dump:
        save_dump(args.dump, runs, jobs)
    return runs, jobs


def main(argv=None, runner=None):
    args = build_parser().parse_args(argv)
    try:
        runs, jobs = load_or_fetch(args, runner or gh_runner)
    except (ValueError, KeyError, OSError) as error:
        print(f"error: {error}", file=sys.stderr)
        return 2
    except subprocess.CalledProcessError as error:
        print(f"error: gh failed: {error.stderr}", file=sys.stderr)
        return 1
    summary = summarize(runs, jobs, args.branch)
    events = EVENTS if args.event == "all" else [args.event]
    print(render_json(summary) if args.format == "json" else render_markdown(summary, events), end="")
    return 0


if __name__ == "__main__":
    sys.exit(main())
