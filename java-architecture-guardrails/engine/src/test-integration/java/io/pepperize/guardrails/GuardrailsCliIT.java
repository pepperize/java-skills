package io.pepperize.guardrails;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuardrailsCliIT {
    private static final String LAYERS = """
            {
              "layers": {
                "api": {"packages": "sample.api..", "mayAccess": ["domain"]},
                "domain": {"packages": "sample.domain.."}
              }
            }
            """;

    @TempDir
    Path project;

    @Test
    void givenKnownDebt_shouldReportOnlyNewDependencyWithoutRewritingBaseline() throws Exception {
        writePolicy(LAYERS);
        compile("classes", layerFixture("public void known() { sample.api.Entry.touch(); }"));
        var initialized = run("baseline", "init", "--baseline", "baseline.json", "--classes", "classes");
        assertEquals(0, initialized.exitCode());
        assertEquals("baseline_initialized", initialized.report().path("status").asText());
        assertEquals(1, initialized.report().at("/rules/0/knownCount").asLong());
        Path baseline = project.resolve("baseline.json");
        var original = Files.readString(baseline);

        compile("classes", layerFixture("""


                public void known() { sample.api.Entry.touch(); }
                public void added() { sample.api.Entry.touch(); }
                """));
        var actual = run("check", "--baseline", "baseline.json", "--classes", "classes");

        assertEquals(1, actual.exitCode());
        assertEquals("violations", actual.report().path("status").asText());
        var rule = actual.report().at("/rules/0");
        assertEquals("layer-dependencies", rule.path("ruleId").asText());
        assertEquals(1, rule.path("knownCount").asLong());
        assertEquals(1, rule.path("violationCount").asLong());
        var finding = rule.at("/findings/0");
        assertTrue(finding.path("detail").asText().contains("added"), finding::toString);
        assertEquals("sample.domain.Model", finding.at("/dependencies/0/origin").asText());
        assertEquals("sample.api.Entry", finding.at("/dependencies/0/target").asText());
        assertEquals("Model.java", finding.at("/dependencies/0/sourceFile").asText());
        assertTrue(finding.at("/dependencies/0/line").asInt() > 0);
        assertEquals(original, Files.readString(baseline));
    }

    @Test
    void givenResolvedDebt_shouldPruneItWithoutAcceptingNewViolations() throws Exception {
        writePolicy(LAYERS);
        compile("classes", layerFixture("public sample.api.Entry known;"));
        var initialized = run("baseline", "init", "--baseline", "baseline.json", "--classes", "classes");
        assertEquals(0, initialized.exitCode());

        compile("classes", layerFixture("public sample.api.Entry added;"));
        var pruned = run("baseline", "prune", "--baseline", "baseline.json", "--classes", "classes");
        assertEquals(1, pruned.exitCode());
        assertEquals(0, pruned.report().at("/rules/0/knownCount").asLong());
        assertEquals(1, pruned.report().at("/rules/0/violationCount").asLong());

        compile("classes", layerFixture("public sample.api.Entry known; public sample.api.Entry added;"));
        var actual = run("check", "--baseline", "baseline.json", "--classes", "classes");
        assertEquals(1, actual.exitCode());
        assertEquals(2, actual.report().at("/rules/0/violationCount").asLong());
    }

    @Test
    void givenExistingBaseline_shouldRefuseToInitializeAgain() throws Exception {
        writePolicy(LAYERS);
        compile("classes", layerFixture(""));
        var initialized = run("baseline", "init", "--baseline", "baseline.json", "--classes", "classes");
        assertEquals(0, initialized.exitCode());
        Path baseline = project.resolve("baseline.json");
        var original = Files.readString(baseline);

        compile("classes", layerFixture("public sample.api.Entry added;"));
        var actual = run("baseline", "init", "--baseline", "baseline.json", "--classes", "classes");

        assertEquals(2, actual.exitCode());
        assertEquals("not_checked", actual.report().path("status").asText());
        assertEquals(original, Files.readString(baseline));
    }

    @Test
    void givenDifferentPolicy_shouldRejectBaselineReuse() throws Exception {
        writePolicy(LAYERS);
        compile("classes", layerFixture("public sample.api.Entry known;"));
        var initialized = run("baseline", "init", "--baseline", "baseline.json", "--classes", "classes");
        assertEquals(0, initialized.exitCode());

        writePolicy(LAYERS.replace("sample.domain..", "sample.domain"));
        var actual = run("check", "--baseline", "baseline.json", "--classes", "classes");

        assertEquals(2, actual.exitCode());
        assertEquals("not_checked", actual.report().path("status").asText());
        assertTrue(actual.report().path("message").asText().contains("Baseline does not match"));
    }

    @Test
    void givenCycleAcrossOutputRoots_shouldReportBothEdges() throws Exception {
        writePolicy("""
                {"cycles": "sample.(*).."}
                """);
        compile("classes", cycleFixture());
        Path right = project.resolve("classes/sample/beta/Right.class");
        try (var jar = new JarOutputStream(Files.newOutputStream(project.resolve("beta.jar")))) {
            jar.putNextEntry(new JarEntry("sample/beta/Right.class"));
            Files.copy(right, jar);
            jar.closeEntry();
        }
        Files.delete(right);

        var actual = run("check", "--classes", "classes", "--classes", "beta.jar");

        assertEquals(1, actual.exitCode());
        var rule = actual.report().at("/rules/0");
        assertEquals("no-slice-cycles", rule.path("ruleId").asText());
        assertEquals(1, rule.path("violationCount").asLong());
        var edges = rule.at("/findings/0/dependencies");
        assertEquals(2, edges.size());
        assertEquals("sample.alpha.Left", edges.get(0).path("origin").asText());
        assertEquals("sample.beta.Right", edges.get(1).path("origin").asText());

        var initialized = run("baseline", "init", "--classes", "classes", "--classes", "beta.jar",
                "--baseline", "baseline.json");
        assertEquals(0, initialized.exitCode());
        var frozen = run("check", "--classes", "beta.jar", "--classes", "classes", "--baseline", "baseline.json");
        assertEquals(0, frozen.exitCode());
        assertEquals(1, frozen.report().at("/rules/0/knownCount").asLong());
    }

    @Test
    void givenCycleDetectionLimit_shouldNotWriteAnIncompleteBaseline() throws Exception {
        writePolicy("""
                {"cycles": "sample.(*).."}
                """);
        compile("classes", cycleFixture());

        var actual = runWithJvmOptions(List.of("-Darchunit.cycles.maxNumberToDetect=1"),
                "baseline", "init", "--classes", "classes", "--baseline", "baseline.json");

        assertEquals(2, actual.exitCode());
        assertEquals("not_checked", actual.report().path("status").asText());
        assertTrue(actual.report().path("message").asText().contains("Cycle detection reached"));
        assertFalse(Files.exists(project.resolve("baseline.json")));
    }

    @Test
    void givenAllowedDependencies_shouldPassStrictCheck() throws Exception {
        writePolicy(LAYERS);
        compile("classes", layerFixture("public Model sameLayer;"));

        var actual = run("check", "--classes", "classes");

        assertEquals(0, actual.exitCode());
        assertEquals("passed", actual.report().path("status").asText());
        assertEquals(0, actual.report().at("/rules/0/violationCount").asLong());
    }

    @Test
    void givenAnEmptyRootBesideValidBytecode_shouldNotCreateBaseline() throws Exception {
        writePolicy(LAYERS);
        compile("classes", layerFixture(""));
        Files.createDirectory(project.resolve("empty"));

        var actual = run("baseline", "init", "--classes", "classes", "--classes", "empty",
                "--baseline", "baseline.json");

        assertEquals(2, actual.exitCode());
        assertEquals("not_checked", actual.report().path("status").asText());
        assertTrue(actual.report().path("message").asText().contains("No class files"));
        assertFalse(Files.exists(project.resolve("baseline.json")));
    }

    @Test
    void givenUnreadableClassBesideValidBytecode_shouldNotPassAnIncompleteScan() throws Exception {
        writePolicy(LAYERS);
        compile("classes", layerFixture(""));
        Files.writeString(project.resolve("classes/Broken.class"), "not a classfile");

        var actual = run("check", "--classes", "classes");

        assertEquals(2, actual.exitCode());
        assertEquals("not_checked", actual.report().path("status").asText());
        assertTrue(actual.report().path("message").asText().contains("Expected 3 class files, imported 2"));
    }

    @Test
    void givenNoMatchingSlice_shouldNotPass() throws Exception {
        writePolicy("""
                {"cycles": "other.(*).."}
                """);
        compile("classes", layerFixture(""));

        var actual = run("check", "--classes", "classes");

        assertEquals(2, actual.exitCode());
        assertEquals("not_checked", actual.report().path("status").asText());
        assertTrue(actual.report().path("message").asText().contains("No imported classes match"));
    }

    private Map<String, String> layerFixture(String modelMembers) {
        return Map.of(
                "sample/api/Entry.java", """
                        package sample.api;
                        public class Entry {
                            public sample.domain.Model allowed;
                            public static void touch() {}
                        }
                        """,
                "sample/domain/Model.java", "package sample.domain; public class Model { " + modelMembers + " }"
        );
    }

    private Map<String, String> cycleFixture() {
        return Map.of(
                "sample/alpha/Left.java", "package sample.alpha; public class Left { public sample.beta.Right edge; }",
                "sample/beta/Right.java", "package sample.beta; public class Right { public sample.alpha.Left edge; }"
        );
    }

    private void writePolicy(String contents) throws IOException {
        Files.writeString(project.resolve("policy.json"), contents);
    }

    private void compile(String output, Map<String, String> sourceFiles) throws IOException {
        var compilerArgs = new ArrayList<>(List.of("--release", "21", "-d", project.resolve(output).toString()));
        for (var entry : sourceFiles.entrySet()) {
            Path source = project.resolve("src").resolve(entry.getKey());
            Files.createDirectories(source.getParent());
            Files.writeString(source, entry.getValue());
            compilerArgs.add(source.toString());
        }
        var javac = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, javac.run(null, null, null, compilerArgs.toArray(String[]::new)), "compile fixture");
    }

    private CliResult run(String... args) throws Exception {
        return runWithJvmOptions(List.of(), args);
    }

    private CliResult runWithJvmOptions(List<String> jvmOptions, String... args) throws Exception {
        var java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        var command = new ArrayList<>(List.of(java));
        command.addAll(jvmOptions);
        command.addAll(List.of("-jar", System.getProperty("guardrails.jar")));
        command.addAll(List.of(args));
        command.addAll(List.of("--policy", "policy.json"));
        Path stdout = project.resolve("stdout.json");
        var process = new ProcessBuilder(command).directory(project.toFile())
                .redirectOutput(stdout.toFile()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try {
            assertTrue(process.waitFor(15, TimeUnit.SECONDS), "CLI did not exit in time");
            var report = new JsonMapper().readTree(stdout.toFile());
            return new CliResult(process.exitValue(), report);
        } finally {
            process.destroyForcibly();
        }
    }

    private record CliResult(int exitCode, JsonNode report) {
    }
}
