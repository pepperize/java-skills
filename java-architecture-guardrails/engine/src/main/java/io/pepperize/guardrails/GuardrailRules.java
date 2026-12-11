package io.pepperize.guardrails;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.PackageMatcher;
import com.tngtech.archunit.lang.ArchRule;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

final class GuardrailRules {
    static final String CYCLES = "no-slice-cycles";
    static final String LAYERS = "layer-dependencies";

    List<ArchRule> createRules(GuardrailsPolicy policy, JavaClasses classes) {
        var rules = new ArrayList<ArchRule>();
        if (policy.cycles() != null) {
            validateSliceScope(policy.cycles(), classes);
            rules.add(slices().matching(policy.cycles()).should().beFreeOfCycles().as(CYCLES));
        }
        if (!policy.layers().isEmpty()) {
            var layers = new TreeMap<>(policy.layers());
            validateLayerScope(layers, classes);
            rules.add(createLayerRule(layers));
        }
        return List.copyOf(rules);
    }

    private void validateSliceScope(String pattern, JavaClasses classes) {
        var matcher = PackageMatcher.of(pattern);
        boolean hasMatches = classes.stream().anyMatch(type -> matcher.matches(type.getPackageName()));
        if (!hasMatches) {
            throw new IllegalArgumentException("No imported classes match the cycle pattern " + pattern);
        }
    }

    private void validateLayerScope(Map<String, GuardrailsPolicy.Layer> layers, JavaClasses classes) {
        var patterns = new TreeMap<String, PackageMatcher>();
        layers.forEach((name, layer) -> patterns.put(name, PackageMatcher.of(layer.packages())));
        var matchedLayers = new HashSet<String>();
        for (var type : classes) {
            var matches = patterns.entrySet().stream()
                    .filter(entry -> entry.getValue().matches(type.getPackageName()))
                    .map(Map.Entry::getKey).toList();
            if (matches.size() > 1) {
                throw new IllegalArgumentException(type.getName() + " matches multiple layers: " + matches);
            }
            matchedLayers.addAll(matches);
        }
        var missing = layers.keySet().stream().filter(name -> !matchedLayers.contains(name)).toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("No imported classes in required layers: " + missing);
        }
    }

    private ArchRule createLayerRule(Map<String, GuardrailsPolicy.Layer> layers) {
        var architecture = layeredArchitecture().consideringOnlyDependenciesInLayers();
        for (var entry : layers.entrySet()) {
            architecture = architecture.layer(entry.getKey()).definedBy(entry.getValue().packages());
        }
        for (var entry : layers.entrySet()) {
            var constraint = architecture.whereLayer(entry.getKey());
            var allowed = entry.getValue().mayAccess();
            architecture = allowed.isEmpty()
                    ? constraint.mayNotAccessAnyLayer()
                    : constraint.mayOnlyAccessLayers(allowed.toArray(String[]::new));
        }
        return architecture.as(LAYERS);
    }
}
