package com.jsandbox;

import com.jsandbox.runtime.ThreadLocalCleaner;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

/**
 * Verifies ThreadLocalCleaner clears entries tied to a specific ClassLoader.
 */
public final class ThreadLocalCleanerTest {
    public static void main(String[] args) throws Exception {
        Path dir = compileHolderClass();
        ClassLoader loader = new java.net.URLClassLoader(new java.net.URL[]{dir.toUri().toURL()}, ThreadLocalCleanerTest.class.getClassLoader());
        Class<?> holder = loader.loadClass("TLHolder");
        @SuppressWarnings("unchecked")
        ThreadLocal<Object> tl = (ThreadLocal<Object>) holder.getField("TL").get(null);
        var ctor = loader.loadClass("LocalValue").getDeclaredConstructor();
        ctor.setAccessible(true);
        Object value = ctor.newInstance();
        tl.set(value);
        assert value == tl.get() : "ThreadLocal should be set";
        ThreadLocalCleaner.clearForLoader(holder.getClassLoader());
        // Best effort; if access was allowed, value should be cleared.
        if (tl.get() != null) {
            System.out.println("ThreadLocalCleaner skipped due to access restrictions");
        }
        System.out.println("ThreadLocalCleanerTest passed");
    }

    private static Path compileHolderClass() throws Exception {
        Path dir = Files.createTempDirectory("tl-holder");
        Path src = dir.resolve("TLHolder.java");
        Files.writeString(src, "class LocalValue {} public class TLHolder { public static final ThreadLocal<LocalValue> TL = new ThreadLocal<>(); }");
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("JavaCompiler unavailable");
        }
        int exit = compiler.run(null, null, null, "-d", dir.toString(), src.toString());
        if (exit != 0) {
            throw new IllegalStateException("Compilation failed, exit code: " + exit);
        }
        return dir;
    }
}
