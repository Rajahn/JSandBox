package com.jsandbox.runtime.dependency;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Resolves Maven coordinates to local repository jar paths.
 */
public final class LocalDependencyResolver {
    private final Path repositoryRoot;

    public LocalDependencyResolver(Path repositoryRoot) {
        this.repositoryRoot = Objects.requireNonNull(repositoryRoot, "repositoryRoot");
    }

    public List<Path> resolvePaths(List<String> coordinates) {
        if (coordinates == null || coordinates.isEmpty()) {
            return Collections.emptyList();
        }
        List<Path> paths = new ArrayList<>();
        for (String coord : coordinates) {
            Path p = toPath(coord);
            if (!p.toFile().exists()) {
                throw new IllegalArgumentException("Dependency not found: " + coord + " at " + p);
            }
            paths.add(p);
        }
        return paths;
    }

    private Path toPath(String coordinate) {
        String[] parts = coordinate.split(":");
        if (parts.length != 3) {
            throw new IllegalArgumentException("Invalid coordinate: " + coordinate);
        }
        String group = parts[0].replace('.', File.separatorChar);
        String artifact = parts[1];
        String version = parts[2];
        String fileName = artifact + "-" + version + ".jar";
        return repositoryRoot.resolve(group).resolve(artifact).resolve(version).resolve(fileName);
    }
}
