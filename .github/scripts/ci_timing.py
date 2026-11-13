#!/usr/bin/env python3
"""Turns GitHub run and job timing data into wall-clock, queue wait and runner-minutes statistics per event."""


def parse_timestamp(value):
    raise NotImplementedError


def minutes_between(start, end):
    raise NotImplementedError


def percentile(values, p):
    raise NotImplementedError


def run_row(run):
    raise NotImplementedError


def job_row(job):
    raise NotImplementedError


def filter_since(runs, since):
    raise NotImplementedError


def summarize(runs, jobs_by_run, branch="main"):
    raise NotImplementedError


def render_markdown(summary):
    raise NotImplementedError


def render_json(summary):
    raise NotImplementedError


def fetch_runs(runner, workflow="ci.yml", limit=50, repo=None, event=None):
    raise NotImplementedError


def fetch_run(runner, run_id, repo=None):
    raise NotImplementedError


def fetch_jobs(runner, run_id, repo=None):
    raise NotImplementedError


def main(argv=None, runner=None):
    raise NotImplementedError
