package io.pepperize.guardrails;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.Location;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;

final class ProductionClasses {
    JavaClasses load(List<Path> roots) throws IOException {
        var locations = new ArrayList<Location>();
        long classFileCount = 0;
        for (Path root : roots) {
            var input = inspectRoot(root);
            if (input.classCount() == 0) {
                throw new IllegalArgumentException("No class files in " + root);
            }
            classFileCount += input.classCount();
            locations.add(input.location());
        }

        JavaClasses classes = new ClassFileImporter().importLocations(locations);
        // ArchUnit can skip unreadable classes or collapse duplicate binary names.
        if (classes.size() != classFileCount) {
            throw new IllegalArgumentException("Expected " + classFileCount + " class files, imported "
                    + classes.size() + ". Check for unreadable bytecode, duplicate classes or overlapping roots");
        }
        return classes;
    }

    private ClassRoot inspectRoot(Path root) throws IOException {
        if (Files.isDirectory(root)) {
            try (var files = Files.walk(root)) {
                long classCount = files.filter(Files::isRegularFile)
                        .filter(path -> isClassFile(path.getFileName().toString()))
                        .count();
                return new ClassRoot(Location.of(root), classCount);
            }
        }
        if (!Files.isRegularFile(root) || !root.toString().endsWith(".jar")) {
            throw new IllegalArgumentException("Class root must be an existing directory or JAR: " + root);
        }
        try (var jar = new JarFile(root.toFile())) {
            var entries = jar.stream().filter(entry -> !entry.isDirectory())
                    .map(entry -> entry.getName()).filter(this::isClassFile).toList();
            if (entries.stream().anyMatch(name -> name.startsWith("META-INF/versions/")
                    || name.startsWith("BOOT-INF/") || name.startsWith("WEB-INF/"))) {
                throw new IllegalArgumentException("Use production class directories instead of a multi-release or executable JAR: " + root);
            }
            return new ClassRoot(Location.of(jar), entries.size());
        }
    }

    private boolean isClassFile(String name) {
        return name.endsWith(".class") && !name.equals("module-info.class") && !name.endsWith("/module-info.class");
    }

    private record ClassRoot(Location location, long classCount) {
    }
}
