package com.jsandbox.runtime;

import java.util.Map;

/**
 * Child-first classloader isolating task classes.
 */
final class SandboxClassLoader extends ClassLoader {
    private final Map<String, byte[]> byteCodes;

    SandboxClassLoader(ClassLoader parent, Map<String, byte[]> byteCodes) {
        super(parent);
        this.byteCodes = byteCodes;
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        byte[] bytes = byteCodes.get(name);
        if (bytes != null) {
            return defineClass(name, bytes, 0, bytes.length);
        }
        return super.findClass(name);
    }
}
