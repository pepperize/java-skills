# java-skills

Reusable Java agent skills for applying company engineering standards across Java and Spring codebases.

## Quick Start

From your Java project's root, list the available skills or install just the testing skill with the [Skills CLI](https://github.com/vercel-labs/skills):

```bash
npx skills add pepperize/java-skills --list
npx skills add pepperize/java-skills --skill java-testing-style
```

To select more skills or install the full collection, run `npx skills add pepperize/java-skills` and choose what to install. The CLI installs into the current project by default. To work from a checkout instead, see [Local Installation](#local-installation).

Try asking your agent to add a MockMvc test to an existing Spring Boot controller. The testing skill checks the target module's actual Boot version before choosing the slice annotation import, mock override, and test starter. See the [Spring Boot testing guide](java-testing-style/references/spring-boot-test-compatibility.md) and its [Boot 3.3, 3.5, and 4.0 eval cases](evals/cases/java-testing-style/spring-boot-mvc-slice-compatibility.yaml).

Install the collection if you want to use `java-agent-instructions` to set up suite-wide self-review. Its template routes agents to the relevant skills but does not install them.

## Skills

- `java-readable-code`: readable orchestration, responsibility-based class/factory and dependency names, inspectable composition, and `Optional` usage.
- `java-testing-style`: unit and integration testing conventions, London-style defaults, test layout, naming, and verification scope.
- `java-solid-review`: SOLID and related engineering principles, concrete design findings, and non-trivial implementation self-review with Java examples. Testing guidance stays delegated to `java-testing-style`.
- `java-agent-instructions`: installs or updates project-level `AGENTS.md`/`CLAUDE.md` instructions for Java skill self-review.
- `java-logging-exceptions`: logging and exception placement guidance for domain-relevant failures and technical boundaries.
- `java-application-security`: application security guidance for external-input validation and regex safety.
- `java-domain-clarification`: clarification workflow before domain-sensitive implementation changes.
- `java-clean-architecture`: Clean Architecture guidance for Java projects. This skill is guarded and should only be used when the project's main instruction file explicitly states Clean Architecture.
- `java-ddd-architecture`: DDD guidance for Java projects, including Spring configuration placement and Spring web boundary naming. This skill is guarded and should only be used when the project's main instruction file explicitly states DDD or Domain-Driven Design.
- `java-architecture-guardrails`: standalone ArchUnit CLI for project-defined layer dependencies, package-slice cycles, and legacy baselines. [Build and use the CLI](java-architecture-guardrails/references/cli.md).
- `java-spring-security`: Spring Security authorization conventions for controller boundaries, capabilities, roles, and object-scoped permissions.
- `java-flyway-migrations`: Flyway migration creation and timestamp-based version naming conventions.
- `java-api-endpoints`: REST resource responsibilities, separate request/output contracts, authoritative persisted output, and HTTP responses, with a worked Spring MVC example.
- `java-request-validation`: framework binding, Bean Validation, input/application ownership, Problem Details, and browser submission contracts.
- `java-templating`: typed page models, contextual output escaping, and complete localized page/email templates using the established engine.
- `java-authentication-security`: credential policy and migration, login protection, sessions, recovery tokens, and MFA decisions using existing authentication infrastructure.

## Java Conventions And Rule Ownership

The guidance follows established Java and Spring conventions. Preserve established Spring Data names and `Optional` absence contracts, real transaction/flush behavior, the target framework's binding and error policy, and explicit domain invariants. HTTP and presentation examples do not activate an architecture skill or require new infrastructure.

Each rule has an owning skill: readable code owns naming/local operations; API endpoints own resource contracts; request validation owns binding/input errors; templating owns rendered content; authentication and Spring Security own identity lifecycle and access decisions. Cross-links route to those owners rather than duplicating policy. The agent-instruction installer reads its single canonical block from `java-agent-instructions/assets/java-skill-self-review.md`.

## Verification

Behavioral skill evaluations and their execution instructions are in [evals/README.md](evals/README.md). Installer regression checks run without external services:

```bash
python3 -m unittest discover -s java-agent-instructions/tests -v
```

## Architecture Skill Activation

Architecture skills are intentionally conditional. They should not be activated just because a task mentions architecture, refactoring, or design.

Use `java-clean-architecture` only when `AGENTS.md`, `CLAUDE.md`, or the project's equivalent main instruction file explicitly states that the project uses Clean Architecture.

Use `java-ddd-architecture` only when the main instruction file explicitly states that the project uses DDD or Domain-Driven Design.

The Java verification workflow runs the guardrails CLI after production changes when the skill is available. The agent checks the project's declared policy or runs an advisory slice-cycle scan without adding policy files, tests, or dependencies to the target project. Running the CLI does not activate either architecture skill.

## Local Installation

Install or refresh links into the local agent skills directory.

Linux:

```bash
./scripts/install-local-skills.sh
```

macOS:

```bash
./scripts/install-local-skills-macos.sh
```

Windows PowerShell:

```powershell
.\scripts\install-local-skills-windows.ps1
```

Set `AGENTS_SKILLS_DIR` to install somewhere other than `$HOME/.agents/skills`.

## License

This project is licensed under the Apache License 2.0. You may use, copy, modify, distribute, and adapt this skill collection, including for commercial purposes, subject to the terms of the license.

Attribution is appreciated via a link back to the original repository: https://github.com/pepperize/java-skills.

The skill collection is provided "as is", without warranties or conditions of any kind. As summarized from the Apache License 2.0 disclaimer and limitation of liability, except where required by applicable law or agreed in writing, Pepperize UG is not responsible for harm, damages, or losses arising from use of the skill collection.

## Enterprise Customization & Consulting

This repository captures opinionated baseline conventions for modern Java and Spring Boot. In larger engineering organizations, however, AI coding agents often struggle when baseline framework rules collide with internal platform standards – such as proprietary Spring Boot starters, custom security filters, legacy monolith boundaries, or strict compliance requirements.

Instead of forking these skills, you can layer company-specific overrides on top of the baseline rules and enforce them with deterministic build checks. [See a working example](examples/custom-starter-override/README.md) pairing an internal error-factory rule (`java-request-validation`) with ArchUnit and MockMvc verification.
In the benchmark of the example, all eight generated patches passed their HTTP contract checks. The local skill improved factory-policy compliance from **2/4 to 4/4** by telling the model which platform factory staff routes must use. [See the benchmark and run record](evals/benchmarks/acme-local-skill/README.md#result).

The team at **[Pepperize](https://pepperize.com)** helps platform teams and Java architects encode their standards in agent skills and verify specific rules in CI:

* **Custom Internal Skill Suites:** Codify your proprietary Spring starters, domain boundaries, internal API standards, and messaging conventions into private `SKILL.md` modules.
* **Deterministic CI Guardrails:** Pair your agent skills with **ArchUnit** fitness functions, **Checkstyle/SpotBugs** rules, and **OpenRewrite** recipes so generated PRs are verified automatically before human review.
* **Reproducible Eval Pipelines:** Build and maintain model-agnostic `evals/` suites to benchmark agent adherence across Java/Spring upgrades and prevent prompt drift.
* **Agentic Readiness Workshops:** Half-day or multi-day architecture reviews with your Staff Engineers and Platform Leads to audit existing `AGENTS.md` / `CLAUDE.md` setups and eliminate AI-induced technical debt.

**Evaluating this for your engineering org?** [Get in touch with Pepperize](https://pepperize.com) or reach out via GitHub to discuss an architecture workshop or custom skill buildout.
