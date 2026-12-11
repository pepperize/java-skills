package io.pepperize.guardrails;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

record GuardrailsCommand(Mode mode, Path policy, List<Path> roots, Path baseline) {
    enum Mode { CHECK, INIT, PRUNE }

    static GuardrailsCommand parse(String[] args) {
        Mode mode;
        if (args.length > 0 && args[0].equals("check")) {
            mode = Mode.CHECK;
        } else if (args.length > 1 && args[0].equals("baseline")) {
            mode = switch (args[1]) {
                case "init" -> Mode.INIT;
                case "prune" -> Mode.PRUNE;
                default -> throw new IllegalArgumentException("Expected baseline init or baseline prune");
            };
        } else {
            throw new IllegalArgumentException("Expected check, baseline init or baseline prune. See --help");
        }

        Path policy = null;
        Path baseline = null;
        var roots = new ArrayList<Path>();
        for (int index = mode == Mode.CHECK ? 1 : 2; index < args.length; index += 2) {
            String flag = args[index];
            if (index + 1 == args.length || args[index + 1].isBlank() || args[index + 1].startsWith("--")) {
                throw new IllegalArgumentException("Missing path after " + flag);
            }
            Path path = Path.of(args[index + 1]).toAbsolutePath().normalize();
            switch (flag) {
                case "--policy" -> {
                    if (policy != null) {
                        throw new IllegalArgumentException("Supply only one --policy");
                    }
                    policy = path;
                }
                case "--baseline" -> {
                    if (baseline != null) {
                        throw new IllegalArgumentException("Supply only one --baseline");
                    }
                    baseline = path;
                }
                case "--classes" -> roots.add(path);
                default -> throw new IllegalArgumentException("Unknown option " + flag);
            }
        }
        if (policy == null || roots.isEmpty() || (mode != Mode.CHECK && baseline == null)) {
            throw new IllegalArgumentException("Specify --policy and at least one --classes. Baseline commands also need --baseline");
        }
        if (baseline != null && (baseline.equals(policy) || roots.contains(baseline))) {
            throw new IllegalArgumentException("Baseline must be separate from the policy and class roots");
        }
        return new GuardrailsCommand(mode, policy, List.copyOf(roots), baseline);
    }

    List<String> describeRoots() {
        var workingDirectory = Path.of("").toAbsolutePath();
        return roots.stream()
                .map(path -> path.getRoot().equals(workingDirectory.getRoot()) ? workingDirectory.relativize(path) : path)
                .map(path -> path.toString().replace(path.getFileSystem().getSeparator(), "/"))
                .sorted().toList();
    }
}
