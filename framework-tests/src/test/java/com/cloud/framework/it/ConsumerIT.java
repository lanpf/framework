package com.cloud.framework.it;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

class ConsumerIT {
    private static final String VERSION = System.getProperty("framework.version");
    private static final Path CONSUMERS = Path.of("target/it/consumers");
    private static final Path REPOSITORY = Path.of("target/it-repo/com/cloud").toAbsolutePath();

    @TestFactory
    List<DynamicTest> shouldRunEachConsumerWithOnlyItsRuntimeDependencies() throws Exception {
        Set<String> modules = values(Path.of("../pom.xml"), "/project/modules/module");
        modules.removeAll(Set.of("framework-bom", "framework-dependencies"));
        assertEquals(modules, values(Path.of("../framework-bom/pom.xml"),
                "/project/dependencyManagement/dependencies/dependency/artifactId"));

        Set<String> samples = new HashSet<>();
        List<DynamicTest> tests = new ArrayList<>();
        for (String sample : values(CONSUMERS.resolve("pom.xml"), "/project/modules/module")) {
            String module = "framework-" + sample;
            samples.add(module);
            for (String entry : List.of("framework-bom", "framework-dependencies")) {
                tests.add(dynamicTest(entry + "/" + sample, () -> verify(entry, sample, module, false)));
            }
        }
        assertEquals(modules, samples);
        Set<String> features = values(CONSUMERS.resolve("pom.xml"), "/project/profiles/profile/modules/module");
        assertEquals(Set.of("hash", "mapper", "core-validation", "message-validation"), features);
        for (String feature : features) {
            String module = switch (feature) {
                case "mapper", "core-validation" -> "framework-core";
                default -> "framework-message";
            };
            tests.add(dynamicTest(feature, () -> verify("framework-dependencies", feature, module, true)));
        }
        return tests;
    }

    private static void verify(String entry, String sample, String module, boolean feature) throws Exception {
        Path build = CONSUMERS.resolve(sample).resolve("target").resolve(entry);
        List<URL> urls = new ArrayList<>();
        urls.add(build.resolve("classes").toUri().toURL());
        Set<Path> expected = new HashSet<>();
        expected.add(artifact(module));
        if (!module.equals("framework-kernel") && !module.equals("framework-audit")) {
            expected.add(artifact("framework-kernel"));
        }
        Set<Path> actual = new HashSet<>();
        String classpath = Files.readString(build.resolve("classpath.txt")).strip();
        for (String element : classpath.split(Pattern.quote(File.pathSeparator))) {
            Path jar = Path.of(element);
            if (!feature || jar.getFileName().toString().startsWith("framework-")) {
                actual.add(jar);
            }
            urls.add(jar.toUri().toURL());
        }
        assertEquals(expected, actual);

        // Exclude Failsafe's own dependencies, including all reactor modules and JUnit.
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(urls.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            thread.setContextClassLoader(loader);
            Callable<?> probe = (Callable<?>) loader.loadClass("Probe").getConstructor().newInstance();
            assertEquals(Boolean.TRUE, probe.call(), sample);
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    private static Path artifact(String module) throws Exception {
        Path directory = REPOSITORY.resolve(module).resolve(VERSION);
        String base = module + "-" + VERSION;
        Path pom = directory.resolve(base + ".pom");
        assertEquals(Set.of(module), values(pom, "/project/artifactId"));
        if (module.equals("framework-lock")) {
            assertEquals(Set.of("framework-kernel"),
                    values(pom, "/project/dependencies/dependency[not(scope='test')]/artifactId"));
        }
        Path jar = directory.resolve(base + ".jar");
        assertTrue(Files.isRegularFile(jar), jar.toString());
        return jar;
    }

    private static Set<String> values(Path pom, String expression) throws Exception {
        Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(pom.toFile());
        XPath xpath = XPathFactory.newInstance().newXPath();
        NodeList nodes = (NodeList) xpath.evaluate(expression, document, XPathConstants.NODESET);
        Set<String> result = new HashSet<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            result.add(nodes.item(i).getTextContent().strip());
        }
        return result;
    }
}
