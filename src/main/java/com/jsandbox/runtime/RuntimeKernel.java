package com.jsandbox.runtime;

import com.jsandbox.governance.lifecycle.TaskStatusTracker;
import com.jsandbox.governance.lifecycle.WatchDog;
import com.jsandbox.log.LogContext;
import com.jsandbox.log.LogRepository;
import com.jsandbox.log.LogStreamRegistry;
import com.jsandbox.model.ExecutionResult;
import com.jsandbox.model.TaskRequest;
import com.jsandbox.model.TaskStatus;
import com.jsandbox.model.TaskType;
import com.jsandbox.runtime.dependency.LocalDependencyResolver;
import com.jsandbox.spi.ExecutionStrategy;
import com.jsandbox.governance.capacity.CapacityManager;
import com.jsandbox.governance.capacity.LocalCapacityManager;
import com.jsandbox.governance.metrics.TaskMetrics;
import com.jsandbox.governance.router.LocalRouter;
import com.jsandbox.governance.router.TaskRouter;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Runtime coordinator stub. Will be filled with compilation/loading/execution logic.
 */
public final class RuntimeKernel {
    private static final int DEFAULT_TIMEOUT_MS = 5000;

    private final CompilerComponent compiler;
    private final ExecutorService executor;
    private final SecurityChecker securityChecker;
    private final ExecutionStrategy jarStrategy;
    private final LogStreamRegistry logStreamRegistry;
    private final TaskStatusTracker statusTracker;
    private final WatchDog watchDog;
    private final LocalDependencyResolver dependencyResolver;
    private final LogRepository logRepository;
    private final CapacityManager capacityManager;
    private final TaskMetrics metrics;
    private final TaskRouter router;

    public RuntimeKernel() {
        this(Executors.newCachedThreadPool());
    }

    public RuntimeKernel(ExecutorService executor) {
        this(executor, new TaskStatusTracker(), defaultResolver(), defaultCapacity(), new TaskMetrics(), new LocalRouter());
    }

    public RuntimeKernel(ExecutorService executor, TaskStatusTracker tracker, LocalDependencyResolver resolver, CapacityManager capacityManager, TaskMetrics metrics, TaskRouter router) {
        this.compiler = new CompilerComponent();
        this.executor = executor;
        this.securityChecker = new SecurityChecker();
        this.logStreamRegistry = new LogStreamRegistry();
        this.statusTracker = tracker;
        this.dependencyResolver = resolver == null ? defaultResolver() : resolver;
        this.logRepository = new LogRepository();
        this.capacityManager = capacityManager == null ? defaultCapacity() : capacityManager;
        this.metrics = metrics == null ? new TaskMetrics() : metrics;
        this.router = router == null ? new LocalRouter() : router;
        this.watchDog = new WatchDog(tracker);
        JarExecutionStrategy jarStrategy = new JarExecutionStrategy();
        jarStrategy.setWatchDog(this.watchDog);
        jarStrategy.setDependencyResolver(this.dependencyResolver);
        this.jarStrategy = jarStrategy;
    }

    public ExecutionResult execute(TaskRequest request) {
        long start = System.currentTimeMillis();
        LogContext logContext = LogContext.create(request.getLogMode(), logStreamRegistry, logRepository, request.getTaskId());
        SandboxClassLoader loader = null;
        java.net.URLClassLoader depLoader = null;
        boolean acquired = false;
        long waitStart = System.currentTimeMillis();
        try (logContext) {
            long maxWait = Long.getLong("jsandbox.capacity.waitMs", 0L);
            while (!capacityManager.tryAcquire(request.getWeight())) {
                if (maxWait <= 0) {
                    metrics.recordCapacityDenied();
                    return ExecutionResult.builder()
                            .taskId(request.getTaskId())
                            .status(TaskStatus.FAILED)
                            .errorMessage("capacity unavailable")
                            .durationMs(System.currentTimeMillis() - start)
                            .logs(logContext.logs())
                            .build();
                }
                if (System.currentTimeMillis() - waitStart >= maxWait) {
                    metrics.recordCapacityDenied();
                    return ExecutionResult.builder()
                            .taskId(request.getTaskId())
                            .status(TaskStatus.FAILED)
                            .errorMessage("capacity wait timeout")
                            .durationMs(System.currentTimeMillis() - start)
                            .logs(logContext.logs())
                            .build();
                }
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return ExecutionResult.builder()
                            .taskId(request.getTaskId())
                            .status(TaskStatus.FAILED)
                            .errorMessage("interrupted while waiting for capacity")
                            .durationMs(System.currentTimeMillis() - start)
                            .logs(logContext.logs())
                            .build();
                }
            }
            acquired = true;
            metrics.recordWait(System.currentTimeMillis() - waitStart);
            statusTracker.updateStatus(request.getTaskId(), TaskStatus.QUEUED);
            if (request.getType() == TaskType.JAR_URL) {
                statusTracker.updateStatus(request.getTaskId(), TaskStatus.RUNNING);
                ExecutionResult res = jarStrategy.execute(request);
                statusTracker.updateStatus(request.getTaskId(), res.getStatus());
                return res;
            }
            securityChecker.validate(request);
            var deps = dependencyResolver.resolvePaths(request.getDependencies());
            var classpath = deps.stream().map(java.nio.file.Path::toString).toList();
            if (!deps.isEmpty()) {
                java.net.URL[] urls = deps.stream().map(p -> p.toUri()).map(u -> {
                    try {
                        return u.toURL();
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }).toArray(java.net.URL[]::new);
                depLoader = new java.net.URLClassLoader(urls, getClass().getClassLoader());
            }
            CompilationResult compilationResult = compiler.compile(request, classpath);
            ClassLoader parent = depLoader == null ? getClass().getClassLoader() : depLoader;
            loader = new SandboxClassLoader(parent, compilationResult.getByteCodes());
            Class<?> mainClass = loader.loadClass(compilationResult.getPrimaryClassName());
            statusTracker.updateStatus(request.getTaskId(), TaskStatus.RUNNING);
            Object outcome = runWithTimeout(mainClass, loader, request);

            ExecutionResult res = ExecutionResult.builder()
                    .taskId(request.getTaskId())
                    .status(TaskStatus.SUCCESS)
                    .returnValue(outcome == null ? null : String.valueOf(outcome))
                    .durationMs(System.currentTimeMillis() - start)
                    .logs(logContext.logs())
                    .build();
            statusTracker.updateStatus(request.getTaskId(), res.getStatus());
            logRepository.append(request.getTaskId(), res.getLogs());
            return res;
        } catch (SecurityViolationException e) {
            ExecutionResult res = ExecutionResult.builder()
                    .taskId(request.getTaskId())
                    .status(TaskStatus.FAILED)
                    .errorMessage(e.getMessage())
                    .durationMs(System.currentTimeMillis() - start)
                    .logs(logContext.logs())
                    .build();
            statusTracker.updateStatus(request.getTaskId(), res.getStatus());
            logRepository.append(request.getTaskId(), res.getLogs());
            return res;
        } catch (CompilationException e) {
            ExecutionResult res = ExecutionResult.builder()
                    .taskId(request.getTaskId())
                    .status(TaskStatus.COMPILE_ERROR)
                    .errorMessage(e.getMessage())
                    .durationMs(System.currentTimeMillis() - start)
                    .logs(logContext.logs())
                    .build();
            statusTracker.updateStatus(request.getTaskId(), res.getStatus());
            logRepository.append(request.getTaskId(), res.getLogs());
            return res;
        } catch (TimeoutException e) {
            ExecutionResult res = ExecutionResult.builder()
                    .taskId(request.getTaskId())
                    .status(TaskStatus.TIMEOUT)
                    .errorMessage("Execution timed out")
                    .durationMs(System.currentTimeMillis() - start)
                    .logs(logContext.logs())
                    .build();
            metrics.recordTimeout();
            statusTracker.updateStatus(request.getTaskId(), res.getStatus());
            logRepository.append(request.getTaskId(), res.getLogs());
            return res;
        } catch (Exception e) {
            ExecutionResult res = ExecutionResult.builder()
                    .taskId(request.getTaskId())
                    .status(TaskStatus.RUNTIME_ERROR)
                    .errorMessage(e.getMessage())
                    .durationMs(System.currentTimeMillis() - start)
                    .logs(logContext.logs())
                    .build();
            statusTracker.updateStatus(request.getTaskId(), res.getStatus());
            logRepository.append(request.getTaskId(), res.getLogs());
            return res;
        } finally {
            if (acquired) {
                capacityManager.release(request.getWeight());
            }
            ThreadLocalCleaner.clearForLoader(loader);
            if (depLoader != null) {
                try {
                    depLoader.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private Object runWithTimeout(Class<?> mainClass, ClassLoader loader, TaskRequest request) throws Exception {
        long timeout = request.getTimeoutMs() == null ? DEFAULT_TIMEOUT_MS : request.getTimeoutMs();
        Callable<Object> task = () -> {
            try {
                return EntrypointInvoker.invoke(mainClass, request);
            } finally {
                ThreadLocalCleaner.clearForLoader(loader);
            }
        };
        Future<Object> future = executor.submit(task);
        watchDog.watch(request.getTaskId(), future, timeout);
        try {
            return future.get();
        } catch (java.util.concurrent.CancellationException e) {
            throw new TimeoutException("Cancelled by watchdog");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) {
                throw (Exception) cause;
            }
            throw new RuntimeException(cause);
        } finally {
            watchDog.cancel(request.getTaskId());
        }
    }

    /**
     * Helps ensure executor shutdown in tests.
     */
    public void shutdown() {
        executor.shutdownNow();
        watchDog.shutdown();
    }

    public LogStreamRegistry getLogStreamRegistry() {
        return logStreamRegistry;
    }

    public TaskStatusTracker getStatusTracker() {
        return statusTracker;
    }

    public LogRepository getLogRepository() {
        return logRepository;
    }

    public CapacityManager getCapacityManager() {
        return capacityManager;
    }

    public TaskMetrics getMetrics() {
        return metrics;
    }

    public TaskRouter getRouter() {
        return router;
    }

    private static LocalDependencyResolver defaultResolver() {
        String root = System.getProperty("jsandbox.localRepo", System.getProperty("user.home") + "/.m2/repository");
        return new LocalDependencyResolver(java.nio.file.Path.of(root));
    }

    private static CapacityManager defaultCapacity() {
        int total = Integer.getInteger("jsandbox.capacity.total", 100);
        return new LocalCapacityManager(total);
    }
}
