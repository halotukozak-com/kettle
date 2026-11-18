# 169-01 summary: public-readiness scan (report only)

Scan of origin/main 94d4bb2b8 (4499 tracked files; 6158 commits across all refs). Evidence: 169-AUDIT.md (sections 1-4, 7, 8). No tracked file changed, no PR.

- Secrets: none real. gitleaks 8.30.1 plus a regex fallback: one false positive (a Scala nightly version string in test_scala_legs.py:56). trufflehog not installed.
- Verified by the orchestrator: `origin/planning` exists on the remote; all 2727 main commits carry the same personal gmail author; `/Users/` appears in no tracked file on main.
- Findings: F-01 pushed `origin/planning` (470 commits with local paths); F-02 personal gmail in commit metadata; F-03 process wording in main commit messages (1376 subjects, 76 mentions); F-04 2014 Claude co-author trailers (owner decision); F-05 runner names and shared-machine detail in docs/contributing/ci.md and ci.yml comments; F-06 hard-coded `self-hosted` in scala-nightly.yml; F-07 `self-hosted` default blocks forks; F-08 gitleaks false positive.
- F-01..F-04 are routed to the history purge.
- Not scanned: binaries, entropy, Actions logs and artifacts, issues/PRs, deleted refs, .planning contents. Sections 5-6 belong to 169-02. Only the numbers marked verified above were re-checked.
