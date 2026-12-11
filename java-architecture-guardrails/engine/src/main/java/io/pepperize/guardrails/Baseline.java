package io.pepperize.guardrails;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.freeze.ViolationStore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;

final class Baseline implements ViolationStore {
    private static final int FORMAT = 1;

    private final Map<String, List<String>> violations = new TreeMap<>();

    void load(ObjectMapper json, Path path, GuardrailsPolicy policy, List<String> roots, Set<String> ruleIds)
            throws IOException {
        var snapshot = json.readValue(path.toFile(), Snapshot.class);
        if (snapshot == null || snapshot.format() != FORMAT || !policy.equals(snapshot.policy())
                || !roots.equals(snapshot.classRoots()) || snapshot.violations() == null
                || !ruleIds.equals(snapshot.violations().keySet())) {
            throw new IllegalArgumentException("Baseline does not match the format, policy, class roots or rule set");
        }
        for (var entry : snapshot.violations().entrySet()) {
            if (entry.getValue() == null || entry.getValue().stream().anyMatch(value -> value == null || value.isBlank())) {
                throw new IllegalArgumentException("Invalid baseline entries for " + entry.getKey());
            }
            violations.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
    }

    void write(ObjectMapper json, Path path, GuardrailsPolicy policy, List<String> roots, boolean initialize)
            throws IOException {
        var snapshot = new Snapshot(FORMAT, policy, roots, violations);
        var bytes = json.writerWithDefaultPrettyPrinter().writeValueAsBytes(snapshot);
        if (initialize) {
            Files.write(path, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return;
        }

        Path pending = Files.createTempFile(path.toAbsolutePath().getParent(), ".guardrails-", ".json");
        try {
            Files.write(pending, bytes);
            Files.move(pending, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    @Override
    public void initialize(Properties properties) {
        // ArchUnit works in memory. The CLI alone controls when a snapshot is written.
    }

    @Override
    public boolean contains(ArchRule rule) {
        return violations.containsKey(rule.getDescription());
    }

    @Override
    public void save(ArchRule rule, List<String> details) {
        violations.put(rule.getDescription(), details.stream().sorted().toList());
    }

    @Override
    public List<String> getViolations(ArchRule rule) {
        return violations.getOrDefault(rule.getDescription(), List.of());
    }

    record Snapshot(int format, GuardrailsPolicy policy, List<String> classRoots, Map<String, List<String>> violations) {
    }
}
