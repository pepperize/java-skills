---
name: java-architecture-guardrails
description: Run ArchUnit guardrails automatically when verifying production Java changes, check layer dependencies or package-slice cycles on request, or manage an existing violation baseline.
---

# Java Architecture Guardrails

Run this workflow as part of production Java verification. The agent owns setup and execution.

1. Read [CLI usage and policy](references/cli.md). Reuse the built engine or package it from this skill when missing. Use JDK 21 or later for the engine and preserve the target build's own Java toolchain.
2. Locate the project's declared architecture policy, or look for `architecture.json` in the project root. With neither, derive a temporary cycle-only policy from the actual package tree and run it as an advisory scan. Use a shared package anchor with meaningful sibling packages, for example `com.acme.app.(*)..` when those siblings represent subsystems. If there is no meaningful slice boundary, report that rather than running a vacuous check. Don't invent layer policy or infer Clean Architecture or DDD from package names.
3. Use current production classes from normal verification, or compile the target with its own build. Pass the affected modules' production roots and other relevant production roots together so the checker can see cross-module dependencies. If the build failed, report the blocker instead of scanning stale outputs.
4. Run `check` with the matching declared baseline, or use the root `.archunit-baseline.json` with the root `architecture.json` when present. Without a baseline, report observed findings without claiming the current change introduced them. Temporary policy belongs outside the project. Initialize a persistent baseline only when requested and against a known starting revision. Prune only when requested.
5. Report the result with rule IDs and dependency edges for material findings. Distinguish an advisory scan, a declared-policy result, and exit 2 (not checked).
