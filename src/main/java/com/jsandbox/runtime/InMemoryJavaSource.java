package com.jsandbox.runtime;

import javax.tools.SimpleJavaFileObject;
import java.net.URI;

/**
 * Simple in-memory representation of Java source.
 */
final class InMemoryJavaSource extends SimpleJavaFileObject {
    private final String source;

    InMemoryJavaSource(String className, String source) {
        super(URI.create("string:///" + className.replace('.', '/') + ".java"), Kind.SOURCE);
        this.source = source;
    }

    @Override
    public CharSequence getCharContent(boolean ignoreEncodingErrors) {
        return source;
    }
}
