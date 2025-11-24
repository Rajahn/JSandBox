package com.jsandbox.runtime;

import com.jsandbox.model.EntryType;
import com.jsandbox.model.ExecutionResult;
import com.jsandbox.model.TaskRequest;
import com.jsandbox.model.TaskStatus;
import com.jsandbox.spi.ExecutionStrategy;
import com.jsandbox.runtime.dependency.LocalDependencyResolver;
import com.jsandbox.governance.lifecycle.WatchDog;

import java.io.File;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/**
 * Simple JAR execution using manifest Main-Class and sandboxed loader.
 */
final class JarExecutionStrategy implements ExecutionStrategy {
    private WatchDog watchDog;
    private LocalDependencyResolver dependencyResolver;

    @Override
    public void prepare(TaskRequest request) {
        // No-op placeholder.
    }

    @Override
    public ExecutionResult execute(TaskRequest request) {
        long start = System.currentTimeMillis();
        SandboxJarClassLoader loader = null;
        try {
            File jar = new File(stripFileScheme(request.getContent()));
            if (!jar.exists()) {
                return error(request, "Jar not found: " + jar.getAbsolutePath(), start);
            }
            var depPaths = resolveDependencies(request);
            String mainClassName = readMainClass(jar);
            if (mainClassName == null || mainClassName.isBlank()) {
                return error(request, "Main-Class not found in manifest", start);
            }
            java.util.ArrayList<URL> urls = new java.util.ArrayList<>();
            urls.add(jar.toURI().toURL());
            for (java.nio.file.Path p : depPaths) {
                urls.add(p.toUri().toURL());
            }
            loader = new SandboxJarClassLoader(urls.toArray(URL[]::new), getClass().getClassLoader());
            Class<?> mainClass = loader.loadClass(mainClassName);
            Object result = invokeWithTimeout(mainClass, request);
            return ExecutionResult.builder()
                    .taskId(request.getTaskId())
                    .status(TaskStatus.SUCCESS)
                    .returnValue(result == null ? null : String.valueOf(result))
                    .durationMs(System.currentTimeMillis() - start)
                    .build();
        } catch (Exception e) {
            return ExecutionResult.builder()
                    .taskId(request.getTaskId())
                    .status(TaskStatus.RUNTIME_ERROR)
                    .errorMessage(e.getMessage())
                    .durationMs(System.currentTimeMillis() - start)
                    .build();
        } finally {
            ThreadLocalCleaner.clearForLoader(loader);
            closeQuietly(loader);
        }
    }

    void setWatchDog(WatchDog watchDog) {
        this.watchDog = watchDog;
    }

    void setDependencyResolver(LocalDependencyResolver resolver) {
        this.dependencyResolver = resolver;
    }

    private java.util.List<java.nio.file.Path> resolveDependencies(TaskRequest request) {
        if (dependencyResolver == null) {
            return java.util.List.of();
        }
        return dependencyResolver.resolvePaths(request.getDependencies());
    }

    private Object invoke(Class<?> mainClass, TaskRequest request) throws Exception {
        EntryType entryType = request.getEntryType();
        switch (entryType) {
            case MAIN_METHOD:
                return EntrypointInvoker.invoke(mainClass, request);
            case STATIC_METHOD:
            case INSTANCE_METHOD:
                return EntrypointInvoker.invoke(mainClass, request);
            default:
                throw new IllegalArgumentException("Unsupported entry type: " + entryType);
        }
    }

    private Object invokeWithTimeout(Class<?> mainClass, TaskRequest request) throws Exception {
        ExecutorService exec = Executors.newSingleThreadExecutor();
        Future<Object> future = exec.submit(() -> invoke(mainClass, request));
        long timeout = request.getTimeoutMs() == null ? 5000 : request.getTimeoutMs();
        if (watchDog != null) {
            watchDog.watch(request.getTaskId(), future, timeout);
        }
        try {
            return future.get(timeout, TimeUnit.MILLISECONDS);
        } finally {
            if (watchDog != null) {
                watchDog.cancel(request.getTaskId());
            }
            exec.shutdownNow();
        }
    }

    private String readMainClass(File jar) throws Exception {
        try (JarFile jarFile = new JarFile(jar)) {
            Manifest manifest = jarFile.getManifest();
            if (manifest == null) {
                return null;
            }
            Attributes attrs = manifest.getMainAttributes();
            return attrs.getValue("Main-Class");
        }
    }

    private String stripFileScheme(String content) {
        if (content.startsWith("file://")) {
            return content.substring("file://".length());
        }
        return content;
    }

    private ExecutionResult error(TaskRequest request, String message, long start) {
        return ExecutionResult.builder()
                .taskId(request.getTaskId())
                .status(TaskStatus.RUNTIME_ERROR)
                .errorMessage(message)
                .durationMs(System.currentTimeMillis() - start)
                .build();
    }

    private void closeQuietly(SandboxJarClassLoader loader) {
        if (loader == null) {
            return;
        }
        try {
            loader.close();
        } catch (Exception ignored) {
        }
    }

    @Override
    public void cleanup(TaskRequest request) {
        // No-op placeholder.
    }
}
