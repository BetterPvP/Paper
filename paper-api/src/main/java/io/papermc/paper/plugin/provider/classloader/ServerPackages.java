package io.papermc.paper.plugin.provider.classloader;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The packages of Java and of the server's own classpath.
 * <p>
 * A plugin's class loader asks the server's class loader first, which goes through all of its jars before it gives up.
 * That is a waste for a package that only a plugin or a library has.
 */
@NullMarked
@ApiStatus.Internal
public final class ServerPackages {

    // Null when the server's class loader can't tell what it holds
    private static final @Nullable Set<String> PACKAGES = find();

    private ServerPackages() {
    }

    /**
     * {@return whether the server's class loader may have the class. False means that only a plugin or a library can}
     */
    public static boolean mayContain(final String className) {
        final int dot = className.lastIndexOf('.');
        return PACKAGES == null || dot == -1 || PACKAGES.contains(className.substring(0, dot));
    }

    private static @Nullable Set<String> find() {
        final ClassLoader loader = ServerPackages.class.getClassLoader();
        final List<Path> classpath = new ArrayList<>();
        try {
            if (loader instanceof final URLClassLoader urls) {
                for (final URL url : urls.getURLs()) {
                    classpath.add(Path.of(url.toURI()));
                }
            } else if (loader == ClassLoader.getSystemClassLoader()) {
                for (final String entry : System.getProperty("java.class.path").split(System.getProperty("path.separator"))) {
                    classpath.add(Path.of(entry));
                }
            } else {
                return null;
            }

            final Set<String> packages = new HashSet<>();
            ModuleLayer.boot().modules().forEach(module -> packages.addAll(module.getPackages()));
            for (final Path entry : classpath) {
                if (Files.isDirectory(entry)) {
                    addFolder(entry, packages);
                } else if (Files.isRegularFile(entry)) {
                    addJar(entry, packages);
                }
            }
            return packages;
        } catch (final IOException | URISyntaxException | IllegalArgumentException ex) {
            return null;
        }
    }

    private static void addFolder(final Path folder, final Set<String> packages) throws IOException {
        try (final Stream<Path> files = Files.walk(folder)) {
            files.filter(Files::isDirectory).forEach(file -> packages.add(folder.relativize(file).toString().replace(file.getFileSystem().getSeparator(), ".")));
        }
    }

    private static void addJar(final Path jar, final Set<String> packages) throws IOException {
        try (final ZipFile zip = new ZipFile(jar.toFile())) {
            zip.stream().forEach(entry -> {
                String name = entry.getName();
                if (name.startsWith("META-INF/versions/")) {
                    // Classes for one version of Java, META-INF/versions/<version>/<package>
                    name = name.substring(name.indexOf('/', "META-INF/versions/".length()) + 1);
                }
                final int slash = name.lastIndexOf('/');
                if (slash > 0) {
                    packages.add(name.substring(0, slash).replace('/', '.'));
                }
            });
        }
    }

    /**
     * Thrown when one of many plugins doesn't have a class, which the caller expects. Filling in where it was thrown
     * is most of the cost.
     */
    public static final class NotInPlugin extends ClassNotFoundException {

        public NotInPlugin(final String className) {
            super(className);
        }

        @Override
        public Throwable fillInStackTrace() {
            return this;
        }
    }
}
