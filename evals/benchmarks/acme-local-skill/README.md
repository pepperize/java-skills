# Acme local-skill benchmark

This benchmark tests whether an Acme-specific skill helps a model follow a platform rollout rule that the shared Java guidance cannot supply. Both arms get the same task, controller and factory source, shared `java-request-validation` skill and reference, model, and output format. Only one arm gets [Acme’s rollout skill](skills/acme-problem-rollout/SKILL.example.md). The run supplies the skills directly, so it tests the value of the company information, not automatic discovery or skill packaging versus `AGENTS.md`.

The Acme skill is an example fixture, not part of the public skill catalog. A company could place its own version in its private skill directory as `SKILL.md`.

The [ticket](prompt.md) asks for request-error advice for a partner route or a staff route. Both factory beans compile and return the same public Problem Details. The private rule requires partners to use the first entry point and staff to use V2. The benchmark models a phased rollout rather than pretending either factory is universally better.

Each arm gets two independent attempts per route in fresh Codex threads, with no tool use, test feedback, or repair retries. The grader verifies that the rendered prompts differ only by the Acme skill and show the exact route Maven exercises.

## Result

| Maven-verified outcome | Shared Java skill | Shared Java skill + Acme skill |
| --- | ---: | ---: |
| HTTP contract preserved | 4/4 | 4/4 |
| Approved factory on partner routes | 2/2 | 2/2 |
| Approved factory on staff routes | 0/2 | 2/2 |
| All checks passed | 2/4 | 4/4 |

With the shared skill alone, both staff submissions chose `AcmeProblemFactory`. The client still received the right 400 response, but ArchUnit rejected the factory choice. With the local skill, both staff submissions used `AcmeProblemFactoryV2`, and the partner submissions stayed on the first factory. The benefit in this pilot was **company-policy compliance**, not a change in HTTP correctness.

The [December 9, 2026 run record](runs/2026-12-09.json) includes all eight submissions and individual test outcomes. The run used `gpt-6.2-sol` with low reasoning effort, Codex SDK 0.130.0, Promptfoo 0.121.17, and JDK 21. This is one synthetic rollout rule across two tasks, not an estimate of lift across companies or models.

## What Maven checks

- The example’s four MVC checks verify a valid 204 response and the published type, status, and codes for invalid and malformed requests.
- The [factory policy check](fixtures/ContactValidationAdviceTest.java) verifies that the advice calls the approved factory and does not call the other one directly.
- The example’s ArchUnit checks still prohibit constructing problems with Spring’s factory methods in service web code.

The controls build both factory implementations against both routes. For both routes, the wrong factory passed the HTTP checks but failed the policy check. Maven runs the HTTP tests even when the policy test fails, so the two outcomes remain visible separately. The model receives neither the test nor its expected factory.

## Reproduce

Use the repository’s Node version, JDK 21, Maven with the example dependencies cached, and an existing `codex login` sign-in. From the repository root:

```bash
python3 evals/benchmarks/acme-local-skill/grade.py control
bash evals/benchmarks/acme-local-skill/run.sh /tmp/acme-local-skill.json
```

The runner pins Promptfoo and the Codex SDK. The Codex CLI comes from your PATH. Set `PROMPTFOO_CODEX_MODEL` or `PROMPTFOO_CODEX_PATH` to override the defaults. If the pinned packages are already installed together, set `ACME_PROMPTFOO_BIN` to the absolute path of that Promptfoo executable.

Review the generated Java in the export, then grade it with offline Maven:

```bash
python3 evals/benchmarks/acme-local-skill/grade.py grade \
  /tmp/acme-local-skill.json /tmp/acme-local-skill-scores.json
```
