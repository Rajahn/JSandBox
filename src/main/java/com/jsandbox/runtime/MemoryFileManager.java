package com.jsandbox.runtime;

import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * File manager that stores compiled outputs in memory.
 */
final class MemoryFileManager extends ForwardingJavaFileManager<JavaFileManager> {
    private final Map<String, MemoryByteCode> byteCodes = new HashMap<>();

    MemoryFileManager(JavaFileManager fileManager) {
        super(fileManager);
    }

    @Override
    public JavaFileObject getJavaFileForOutput(Location location, String className, JavaFileObject.Kind kind, FileObject sibling) throws IOException {
        MemoryByteCode byteCode = new MemoryByteCode(className, kind);
        byteCodes.put(className, byteCode);
        return byteCode;
    }

    Map<String, byte[]> getAllClassBytes() {
        Map<String, byte[]> copy = new HashMap<>();
        for (Map.Entry<String, MemoryByteCode> entry : byteCodes.entrySet()) {
            copy.put(entry.getKey(), entry.getValue().getBytes());
        }
        return Collections.unmodifiableMap(copy);
    }
}
