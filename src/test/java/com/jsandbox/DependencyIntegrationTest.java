package com.jsandbox;

import com.jsandbox.governance.lifecycle.TaskStatusTracker;
import com.jsandbox.model.ExecutionResult;
import com.jsandbox.model.TaskRequest;
import com.jsandbox.model.TaskType;
import com.jsandbox.runtime.RuntimeKernel;
import com.jsandbox.runtime.dependency.LocalDependencyResolver;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/**
 * Verifies that dependencies from a local repo path are resolved for compilation.
 */
public final class DependencyIntegrationTest {
    public static void main(String[] args) throws Exception {
        testSourceCompilationWithDependency();
        System.out.println("DependencyIntegrationTest passed");
    }

    private static void testSourceCompilationWithDependency() throws Exception {
        Path repo = Files.createTempDirectory("local-repo");
        String coord = "com.example:dep:1.0";
        Path jarPath = createDependencyJar(repo, coord);

        TaskStatusTracker tracker = new TaskStatusTracker();
        LocalDependencyResolver resolver = new LocalDependencyResolver(repo);
        RuntimeKernel kernel = new RuntimeKernel(
                java.util.concurrent.Executors.newCachedThreadPool(),
                tracker,
                resolver,
                new com.jsandbox.governance.capacity.LocalCapacityManager(100),
                new com.jsandbox.governance.metrics.TaskMetrics(),
                new com.jsandbox.governance.router.LocalRouter());

        String source = "import com.example.Dep; public class Main { public static void main(String[] args){ System.out.println(new Dep().msg()); } }";
        TaskRequest request = TaskRequest.builder()
                .taskId("dep-test")
                .type(TaskType.JAVA_SOURCE)
                .content(source)
                .dependencies(List.of(coord))
                .logMode(com.jsandbox.model.LogMode.PULL)
                .build();
        ExecutionResult result = kernel.execute(request);
        kernel.shutdown();
        assert result.getStatus() == com.jsandbox.model.TaskStatus.SUCCESS : "should compile and run with dep";
        assert result.getLogs().contains("hi-dep") : "log should include dep output";
    }

    private static Path createDependencyJar(Path repoRoot, String coordinate) throws Exception {
        String[] parts = coordinate.split(":");
        String group = parts[0].replace('.', java.io.File.separatorChar);
        String artifact = parts[1];
        String version = parts[2];
        Path targetDir = repoRoot.resolve(group).resolve(artifact).resolve(version);
        Files.createDirectories(targetDir);
        Path classesDir = Files.createTempDirectory("dep-classes");
        Path src = classesDir.resolve("com/example/Dep.java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, "package com.example; public class Dep { public String msg(){ return \"hi-dep\"; } }");
        javax.tools.JavaCompiler compiler = javax.tools.ToolProvider.getSystemJavaCompiler();
        int exit = compiler.run(null, null, null, "-d", classesDir.toString(), src.toString());
        if (exit != 0) {
            throw new IllegalStateException("Compilation failed");
        }
        Path jarPath = targetDir.resolve(artifact + "-" + version + ".jar");
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jarPath), manifest)) {
            Path classFile = classesDir.resolve("com/example/Dep.class");
            JarEntry entry = new JarEntry("com/example/Dep.class");
            jos.putNextEntry(entry);
            jos.write(Files.readAllBytes(classFile));
            jos.closeEntry();
        }
        return jarPath;
    }
}
