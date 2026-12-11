package io.pepperize.guardrails;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.EvaluationResult;
import com.tngtech.archunit.lang.ViolationHandler;
import com.tngtech.archunit.library.freeze.FreezingArchRule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

final class GuardrailsScan {
    private static final int MAX_FINDINGS_PER_RULE = 20;
    private static final int MAX_EDGES_PER_FINDING = 12;

    List<RuleResult> evaluate(JavaClasses classes, List<ArchRule> rules, Optional<Baseline> baseline, int cycleLimit) {
        return rules.stream().map(rule -> evaluateRule(classes, rule, baseline, cycleLimit)).toList();
    }

    private RuleResult evaluateRule(JavaClasses classes, ArchRule rule, Optional<Baseline> baseline, int cycleLimit) {
        var evaluation = baseline
                .map(store -> FreezingArchRule.freeze(rule).persistIn(store).evaluate(classes))
                .orElseGet(() -> rule.evaluate(classes));
        var details = evaluation.getFailureReport().getDetails();
        long knownCount = baseline.map(store -> (long) store.getViolations(rule).size()).orElse(0L);
        if (GuardrailRules.CYCLES.equals(rule.getDescription()) && knownCount + details.size() >= cycleLimit) {
            throw new IllegalArgumentException("Cycle detection reached the configured limit of " + cycleLimit
                    + ". Narrow the slice scope or raise the ArchUnit cycles.maxNumberToDetect setting");
        }
        var findings = collectFindings(evaluation, details.stream().limit(MAX_FINDINGS_PER_RULE).toList());
        return new RuleResult(rule.getDescription(), knownCount, details.size(), findings);
    }

    private List<Finding> collectFindings(EvaluationResult evaluation, List<String> visibleDetails) {
        if (visibleDetails.isEmpty()) {
            return List.of();
        }
        var findings = new ArrayList<Finding>();
        ViolationHandler<Dependency> collectDependencies = (dependencies, detail) -> {
            if (visibleDetails.contains(detail)) {
                var edges = dependencies.stream().sorted().limit(MAX_EDGES_PER_FINDING).map(this::describeEdge).toList();
                findings.add(new Finding(detail, edges));
            }
        };
        evaluation.handleViolations(collectDependencies);
        // The text is still useful if ArchUnit supplies no convertible dependency objects for a finding.
        for (String detail : visibleDetails) {
            if (findings.stream().noneMatch(finding -> finding.detail().equals(detail))) {
                findings.add(new Finding(detail, List.of()));
            }
        }
        return findings.stream().sorted(Comparator.comparing(Finding::detail)).limit(MAX_FINDINGS_PER_RULE).toList();
    }

    private DependencyEdge describeEdge(Dependency dependency) {
        var location = dependency.getSourceCodeLocation();
        return new DependencyEdge(dependency.getOriginClass().getName(), dependency.getTargetClass().getName(),
                location.getSourceFileName(), location.getLineNumber() > 0 ? location.getLineNumber() : null);
    }

    record RuleResult(String ruleId, long knownCount, long violationCount, List<Finding> findings) {
    }

    record Finding(String detail, List<DependencyEdge> dependencies) {
    }

    record DependencyEdge(String origin, String target, String sourceFile, Integer line) {
    }
}
