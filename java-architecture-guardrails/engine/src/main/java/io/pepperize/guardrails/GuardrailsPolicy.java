package io.pepperize.guardrails;

import com.tngtech.archunit.core.domain.PackageMatcher;

import java.util.List;
import java.util.Map;

record GuardrailsPolicy(String cycles, Map<String, Layer> layers) {
    GuardrailsPolicy {
        layers = layers == null ? Map.of() : Map.copyOf(layers);
        if (cycles == null && layers.isEmpty()) {
            throw new IllegalArgumentException("Policy must configure cycles, layers, or both");
        }
        if (cycles != null && !cycles.contains("(*)") && !cycles.contains("(**)")) {
            throw new IllegalArgumentException("Cycle pattern must capture a slice with (*) or (**)");
        }
        if (!layers.isEmpty() && layers.size() < 2) {
            throw new IllegalArgumentException("Configure at least two layers for a dependency check");
        }
        for (var entry : layers.entrySet()) {
            String name = entry.getKey();
            if (name.isBlank()) {
                throw new IllegalArgumentException("Layer name must not be blank");
            }
            for (String target : entry.getValue().mayAccess()) {
                if (name.equals(target) || !layers.containsKey(target)) {
                    throw new IllegalArgumentException("Layer " + name + " references invalid target " + target);
                }
            }
        }
    }

    record Layer(String packages, List<String> mayAccess) {
        Layer {
            if (packages == null || packages.isBlank()) {
                throw new IllegalArgumentException("Every layer needs a package pattern");
            }
            PackageMatcher.of(packages);
            mayAccess = mayAccess == null ? List.of() : mayAccess.stream().distinct().sorted().toList();
        }
    }
}
