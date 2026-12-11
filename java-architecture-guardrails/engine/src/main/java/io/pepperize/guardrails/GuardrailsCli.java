package io.pepperize.guardrails;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.tngtech.archunit.ArchConfiguration;
import com.tngtech.archunit.lang.ArchRule;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public final class GuardrailsCli {
    private static final String CYCLE_LIMIT = "cycles.maxNumberToDetect";
    private static final String USAGE = """
            Usage:
              check --policy FILE --classes PATH [--classes PATH ...] [--baseline FILE]
              baseline init --policy FILE --classes PATH [--classes PATH ...] --baseline FILE
              baseline prune --policy FILE --classes PATH [--classes PATH ...] --baseline FILE
            """;

    public static void main(String[] args) {
        System.exit(new GuardrailsCli().run(args, System.out));
    }

    private int run(String[] args, PrintStream out) {
        if (args.length == 1 && "--help".equals(args[0])) {
            out.print(USAGE);
            return 0;
        }

        var json = JsonMapper.builder()
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .build();
        try {
            var command = GuardrailsCommand.parse(args);
            var report = execute(command, json);
            out.println(json.writeValueAsString(report));
            return report.status().equals("violations") ? 1 : 0;
        } catch (IOException | UncheckedIOException | IllegalArgumentException exception) {
            // Diagnostics are report data at the process boundary, not a rule result.
            try {
                out.println(json.writeValueAsString(new Diagnostic("not_checked", exception.getMessage())));
            } catch (IOException outputFailure) {
                throw new UncheckedIOException(outputFailure);
            }
            return 2;
        }
    }

    private Report execute(GuardrailsCommand command, JsonMapper json) throws IOException {
        var policy = json.readValue(command.policy().toFile(), GuardrailsPolicy.class);
        if (policy == null) {
            throw new IllegalArgumentException("Policy must be a JSON object");
        }
        var classes = new ProductionClasses().load(command.roots());
        var rules = new GuardrailRules().createRules(policy, classes);
        var roots = command.describeRoots();
        var baseline = new Baseline();
        if (command.baseline() != null && command.mode() != GuardrailsCommand.Mode.INIT) {
            var ruleIds = rules.stream().map(ArchRule::getDescription).collect(Collectors.toSet());
            baseline.load(json, command.baseline(), policy, roots, ruleIds);
        }

        var configuration = ArchConfiguration.get();
        if (Boolean.parseBoolean(configuration.getPropertyOrDefault("freeze.refreeze", "false"))) {
            throw new IllegalArgumentException("Refreezing is not supported. Use an explicit baseline command");
        }
        int cycleLimit = Integer.parseInt(configuration.getPropertyOrDefault(CYCLE_LIMIT, "100"));
        if (cycleLimit < 1) {
            throw new IllegalArgumentException(CYCLE_LIMIT + " must be positive");
        }
        var scanBaseline = command.baseline() == null ? Optional.<Baseline>empty() : Optional.of(baseline);
        var results = new GuardrailsScan().evaluate(classes, rules, scanBaseline, cycleLimit);
        if (command.mode() != GuardrailsCommand.Mode.CHECK) {
            baseline.write(json, command.baseline(), policy, roots, command.mode() == GuardrailsCommand.Mode.INIT);
        }

        long violationCount = results.stream().mapToLong(GuardrailsScan.RuleResult::violationCount).sum();
        String status = switch (command.mode()) {
            case INIT -> "baseline_initialized";
            case CHECK, PRUNE -> violationCount == 0 ? "passed" : "violations";
        };
        return new Report(status, classes.size(), results);
    }

    private record Report(String status, long classCount, List<GuardrailsScan.RuleResult> rules) {
    }

    private record Diagnostic(String status, String message) {
    }
}
