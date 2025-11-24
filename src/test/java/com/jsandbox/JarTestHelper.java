package com.jsandbox;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/**
 * Helpers to build temporary jars for tests without external tools.
 */
final class JarTestHelper {
    private JarTestHelper() {
    }

    static String buildJarWithMain(String className, String source) {
        try {
            Path tempDir = Files.createTempDirectory("jar-test");
            Path srcFile = tempDir.resolve(className + ".java");
            Files.writeString(srcFile, source);

            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) {
                throw new IllegalStateException("JavaCompiler unavailable");
            }
            int exit = compiler.run(null, null, null, "-d", tempDir.toString(), srcFile.toString());
            if (exit != 0) {
                throw new IllegalStateException("Compilation failed, exit code: " + exit);
            }

            Path classFile = tempDir.resolve(className + ".class");
            Path jarPath = Files.createTempFile("demo", ".jar");

            Manifest manifest = new Manifest();
            manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
            manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, className);

            try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jarPath), manifest)) {
                JarEntry entry = new JarEntry(className + ".class");
                jos.putNextEntry(entry);
                jos.write(Files.readAllBytes(classFile));
                jos.closeEntry();
            }
            return jarPath.toString();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
