# ArchUnit guardrails CLI

During agent verification, the skill handles the commands below. You don't need to create a project policy to get an advisory cycle scan.

The engine lives inside the skill so it works from either a checkout or an installed copy. Build it once with Maven and JDK 21 or later. `verify` also runs the CLI integration fixtures.

```bash
mvn -f /path/to/java-architecture-guardrails/engine/pom.xml verify
```

For agent runs that only need to build the executable, use `package -Dmaven.test.skip=true` instead of `verify`.

From the target project root, compile production classes with the project's build, then scan the outputs. The scanner does not run the target build or edit the target project.

```bash
./mvnw compile # use mvn compile if the project does not have a wrapper
java -jar /path/to/java-architecture-guardrails/engine/target/architecture-guardrails.jar \
  check --policy architecture.json --classes target/classes
```

For Gradle, a common equivalent is `./gradlew classes` and `--classes build/classes/java/main`. Use the actual build outputs for custom source sets or layouts. Repeat `--classes` for all relevant production modules to detect cycles across modules. Each input must be a nonempty class directory or plain JAR. Use class directories for Spring Boot executable, multi-release, or otherwise repackaged JARs. Do not mix outputs that contain the same classes.

## Project policy

Keep the policy in the target project if teammates or CI should reproduce the same check. Configure either or both rules.

```json
{
  "cycles": "com.acme.app.feature.(*)..",
  "layers": {
    "api": {
      "packages": "com.acme.app.api..",
      "mayAccess": ["domain"]
    },
    "domain": {
      "packages": "com.acme.app.domain.."
    },
    "infrastructure": {
      "packages": "com.acme.app.infrastructure..",
      "mayAccess": ["domain"]
    }
  }
}
```

- `cycles` uses an ArchUnit package pattern. Captures such as `(*)` or `(**)` define slice identity. Classes outside the pattern are not checked by this rule.
- `layers` maps each layer to a package pattern and its permitted outgoing dependencies to other configured layers. An omitted or empty `mayAccess` denies all such dependencies. Within-layer dependencies are allowed. Classes outside all configured layers are outside this rule. Each layer must match imported classes and no class may belong to more than one layer.
- These checks examine static dependencies in the supplied production bytecode. They do not prove repository or framework wiring, observe runtime dependencies, or certify an architecture style. Pass all intended class roots and confirm that the policy covers what you mean to enforce.

## Legacy baseline

Run the following commands from the same project-relative working directory with the same class root paths. A baseline is tied to its policy, rule IDs, and input paths.

```bash
# Compile the known starting revision before initializing.
java -jar /path/to/architecture-guardrails.jar baseline init \
  --policy architecture.json --classes target/classes --baseline .archunit-baseline.json

java -jar /path/to/architecture-guardrails.jar check \
  --policy architecture.json --classes target/classes --baseline .archunit-baseline.json

# After fixing known violations, remove those entries without accepting new ones.
java -jar /path/to/architecture-guardrails.jar baseline prune \
  --policy architecture.json --classes target/classes --baseline .archunit-baseline.json
```

`init` refuses to overwrite an existing baseline. `check` never writes the baseline. `prune` removes resolved violations and still reports new violations, if any. Store the baseline in version control for shared use. Review it like a policy change. If the policy or roots change, review a strict check and any replacement baseline separately.

## Reports

The CLI emits a single JSON object on stdout. `--help` prints usage instead. Diagnostic output from the JVM or dependencies goes to stderr.

| Exit | Status | Meaning |
| --- | --- | --- |
| 0 | `passed` | No violations beyond the supplied baseline |
| 0 | `baseline_initialized` | Starting debt was recorded, not necessarily absent |
| 1 | `violations` | One or more violations are not covered by the baseline |
| 2 | `not_checked` | Invalid inputs, incomplete scan, or a baseline operation could not complete |

Each rule result includes `ruleId`, `knownCount`, `violationCount`, and up to 20 findings. Findings include ArchUnit's detail and a sample of dependency edges with source file and line when available. If cycle detection reaches its limit, the CLI reports `not_checked` rather than claiming success or changing a baseline from partial data. Use a narrower slice pattern or increase the limit with `java -Darchunit.cycles.maxNumberToDetect=500 -jar …`.
