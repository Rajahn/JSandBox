package com.jsandbox.runtime;

import com.jsandbox.model.TaskRequest;
import com.jsandbox.model.TaskType;

import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import java.util.List;
import java.io.File;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compiles source code into in-memory bytecode.
 */
final class CompilerComponent {
    private static final Pattern CLASS_PATTERN = Pattern.compile("class\\s+([A-Za-z_$][A-Za-z\\d_$]*)");

    CompilationResult compile(TaskRequest request, List<String> classpath) throws CompilationException {
        if (request.getType() != TaskType.JAVA_SOURCE) {
            throw new CompilationException("Only JAVA_SOURCE is supported in CompilerComponent");
        }
        String source = request.getContent();
        String className = extractPrimaryClassName(source);

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new CompilationException("System JavaCompiler is not available");
        }

        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        MemoryFileManager fileManager = new MemoryFileManager(compiler.getStandardFileManager(diagnostics, null, null));
        List<String> options = classpath == null || classpath.isEmpty()
                ? null
                : List.of("-classpath", String.join(File.pathSeparator, classpath));
        JavaCompiler.CompilationTask task = compiler.getTask(
                null,
                fileManager,
                diagnostics,
                options,
                null,
                List.of(new InMemoryJavaSource(className, source))
        );
        boolean success = Boolean.TRUE.equals(task.call());
        if (!success) {
            throw new CompilationException(diagnostics.getDiagnostics().toString());
        }
        Map<String, byte[]> output = fileManager.getAllClassBytes();
        return new CompilationResult(className, output);
    }

    private String extractPrimaryClassName(String source) throws CompilationException {
        Matcher matcher = CLASS_PATTERN.matcher(source);
        if (matcher.find()) {
            return matcher.group(1);
        }
        throw new CompilationException("No class declaration found in source");
    }
}
