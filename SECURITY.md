# Security policy

## Supported versions

Kettle is a pre-1.0 project under active development. The build version is a development snapshot, and no stable
release line exists yet. Security fixes are made on `main`; once releases are published, only the latest release
will receive fixes.

## How to report a vulnerability

Please report vulnerabilities privately through GitHub private vulnerability reporting:

https://github.com/halotukozak-com/kettle/security/advisories/new

This is the same as opening the Security tab of the repository and choosing "Report a vulnerability". Do not post
vulnerability details in public issues, pull requests or discussions.

## What to include

- The affected module (for example the compiler plugin, the consumer, or a build plugin).
- The Kettle, Kotlin and Scala versions you used. The tested combinations are listed in
  [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md).
- Steps or a minimal project that reproduce the problem, and what you expected to happen instead.

## What happens next

Reports are handled through coordinated disclosure: the maintainer reviews the report privately, works on a fix
with the reporter where useful, and publishes an advisory once a fix is available. Please keep the details
private until then.
