---
phase: 151-unsup-zero-01-minimize-the-unsupportedconstruct-registry-to-
plan: 27
subsystem: model, docs
tags: [MEMBER_NAME_COLLISION, UNNAMED_PACKAGE]
requirements: [UNSUP-ZERO-01]
status: merged via PR #44; main CI run not yet confirmed green
completed: 2026-11-14
---

# Phase 151 Plan 27: close the naming lane Summary

No constant retired in this lane: `UNNAMED_PACKAGE` was already gone and `MEMBER_NAME_COLLISION` keeps live raise sites.

## What landed

- Pin test that `UNNAMED_PACKAGE` stays unregistered; stale `MEMBER_NAME_COLLISION` KDoc rewritten, each remaining site citing a control fixture or an unreachable-source argument.
- Local: `kettle-model` `UnsupportedFeatureTest` 13/0. Fixture proofs CI-pending.
