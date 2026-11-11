#!/usr/bin/env python3
"""Combined Phase 144 / Phase 150 scheduling.

  schedule.py --assign   write `wave:` into every Phase 144 plan (earliest wave after all gates with a free slot under the cap)
  schedule.py --check    verify file-overlap ordering and the cap over ALL Phase 144 and Phase 150 plans (exit 1 on a violation)
  schedule.py --table    print the markdown table that 144-RULES.md section 0 embeds

Run from the repository root with `python3 -B`. Phase 150 plans are read-only: their waves are authoritative.
"""
import glob
import json
import os
import re
import sys

CAP = 3
PH144 = ".planning/phases/144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests"
PH150 = ".planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in"


def parse(path):
    text = open(path, encoding="utf-8").read()
    front = text.split("---")[1]
    plan_id = re.search(r"^plan:\s*(\S+)", front, re.M).group(1)
    wave = int(re.search(r"^wave:\s*(\d+)", front, re.M).group(1))

    def lst(key):
        m = re.search(rf"^{key}:\s*(\[.*\])\s*$", front, re.M)
        return json.loads(m.group(1)) if m else []

    block = re.search(r"^files_modified:\s*\n((?:[ ]+-[^\n]*\n)+)", front, re.M)
    files = [l.strip()[1:].strip() for l in block.group(1).splitlines()] if block else []
    return {"path": path, "wave": wave, "depends": lst("depends_on"), "external": lst("external_dependencies"), "files": set(files)}


def load():
    plans = {}
    for path in sorted(glob.glob(f"{PH150}/150-[0-9][0-9]-PLAN.md")):
        p = parse(path)
        plans["150-" + os.path.basename(path)[4:6]] = p
    for path in sorted(glob.glob(f"{PH144}/144-[0-9][0-9]-PLAN.md")):
        p = parse(path)
        plans["144-" + os.path.basename(path)[4:6]] = p
    return plans


def assign(plans):
    count = {}
    for k, p in plans.items():
        if k.startswith("150-"):
            count[p["wave"]] = count.get(p["wave"], 0) + 1
    todo = [k for k in plans if k.startswith("144-")]
    done = {}
    while todo:
        ready = []
        for k in todo:
            p = plans[k]
            deps = p["depends"] + p["external"]
            if all((d in done) or d.startswith("150-") for d in deps):
                earliest = 1 + max([done[d] if d.startswith("144-") else plans[d]["wave"] for d in deps] or [0])
                ready.append((earliest, k))
        earliest, k = min(ready)
        w = earliest
        while count.get(w, 0) >= CAP:
            w += 1
        count[w] = count.get(w, 0) + 1
        done[k] = w
        todo.remove(k)
    for k, w in done.items():
        path = plans[k]["path"]
        text = open(path, encoding="utf-8").read()
        text = re.sub(r"^wave:\s*\d+", f"wave: {w}", text, count=1, flags=re.M)
        open(path, "w", encoding="utf-8").write(text)
        plans[k]["wave"] = w


def reach(plans, start):
    seen = set()
    stack = [start]
    while stack:
        k = stack.pop()
        for d in plans[k]["depends"] + plans[k]["external"]:
            if d in plans and d not in seen:
                seen.add(d)
                stack.append(d)
    return seen


def check(plans):
    errors = []
    waves = {}
    for k, p in plans.items():
        waves.setdefault(p["wave"], []).append(k)
    for w, ks in sorted(waves.items()):
        if len(ks) > CAP:
            errors.append(f"wave {w} has {len(ks)} plans (cap {CAP}): {' '.join(ks)}")
    keys = sorted(plans)
    for i, a in enumerate(keys):
        for b in keys[i + 1:]:
            shared = plans[a]["files"] & plans[b]["files"]
            if not shared:
                continue
            wa, wb = plans[a]["wave"], plans[b]["wave"]
            if wa == wb:
                errors.append(f"{a} and {b} share wave {wa} and {len(shared)} file(s), e.g. {sorted(shared)[0]}")
                continue
            early, late = (a, b) if wa < wb else (b, a)
            if early.startswith("150-") and late.startswith("150-"):
                continue
            if early not in reach(plans, late):
                errors.append(f"{late} (wave {plans[late]['wave']}) overlaps {early} but does not depend on it, e.g. {sorted(shared)[0]}")
    for k, p in plans.items():
        if k.startswith("144-"):
            for d in p["depends"] + p["external"]:
                if d not in plans:
                    errors.append(f"{k} depends on unknown plan {d}")
                elif plans[d]["wave"] >= p["wave"]:
                    errors.append(f"{k} (wave {p['wave']}) is not after its dependency {d} (wave {plans[d]['wave']})")
    return errors


def modules_of(p):
    mods = set()
    for f in p["files"]:
        m = re.match(r"(kettle-[a-z-]+|buildSrc)/", f)
        if m:
            mods.add(m.group(1))
    return sorted(mods)


def table(plans):
    waves = {}
    for k, p in plans.items():
        waves.setdefault(p["wave"], []).append(k)
    lines = ["| Wave | Plans (Phase 150 + Phase 144) | Count | Modules touched |", "|------|-------------------------------|-------|-----------------|"]
    for w, ks in sorted(waves.items()):
        mods = sorted({m for k in ks for m in modules_of(plans[k])})
        lines.append(f"| {w} | {' '.join(sorted(ks))} | {len(ks)} | {', '.join(mods)} |")
    return "\n".join(lines)


def main():
    plans = load()
    mode = sys.argv[1] if len(sys.argv) > 1 else "--check"
    if mode == "--assign":
        assign(plans)
        mode = "--check"
    if mode == "--table":
        print(table(plans))
        return
    errors = check(plans)
    for e in errors:
        print("VIOLATION:", e)
    waves = {}
    for k, p in plans.items():
        waves.setdefault(p["wave"], []).append(k)
    print("max per wave:", max(len(v) for v in waves.values()), "waves:", len(waves), "plans:", len(plans), "violations:", len(errors))
    sys.exit(1 if errors else 0)


main()
