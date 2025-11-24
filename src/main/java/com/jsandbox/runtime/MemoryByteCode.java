package com.jsandbox.runtime;

import javax.tools.SimpleJavaFileObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/**
 * Captures compiled class bytes in memory.
 */
final class MemoryByteCode extends SimpleJavaFileObject {
    private final ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

    MemoryByteCode(String className, Kind kind) {
        super(URI.create("mem:///" + className.replace('.', '/') + kind.extension), kind);
    }

    @Override
    public ByteArrayOutputStream openOutputStream() throws IOException {
        return outputStream;
    }

    byte[] getBytes() {
        return outputStream.toByteArray();
    }

    @Override
    public String toString() {
        return outputStream.toString(StandardCharsets.UTF_8);
    }
}
