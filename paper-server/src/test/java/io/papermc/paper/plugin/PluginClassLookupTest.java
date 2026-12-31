package io.papermc.paper.plugin;

import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.entrypoint.classloader.PaperPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PaperClassLoaderStorage;
import io.papermc.paper.plugin.provider.classloader.ServerPackages;
import io.papermc.paper.plugin.provider.configuration.PaperPluginMeta;
import io.papermc.paper.plugin.provider.entrypoint.DependencyContext;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.invoke.MethodHandles;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.support.environment.Normal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Normal
public class PluginClassLookupTest {

    private static final String SERVER_CLASS = "org.bukkit.Bukkit";

    @TempDir
    private Path folder;
    private final List<URLClassLoader> loaders = new ArrayList<>();

    @AfterEach
    public void close() throws IOException {
        for (final URLClassLoader loader : this.loaders) {
            if (loader instanceof final PaperPluginClassLoader plugin) {
                PaperClassLoaderStorage.instance().unregisterClassloader(plugin);
            }
            loader.close();
        }
    }

    @Test
    public void knowsTheServersPackages() {
        assertTrue(ServerPackages.mayContain(SERVER_CLASS));
        assertTrue(ServerPackages.mayContain("java.util.List"));
        assertTrue(ServerPackages.mayContain("com.google.common.collect.ImmutableList"));
        assertTrue(ServerPackages.mayContain("NoPackage"));
        assertFalse(ServerPackages.mayContain("test.lookup.Own"));
    }

    @Test
    public void findsAClassWhereItIs() throws Exception {
        final PaperPluginClassLoader dependency = this.plugin("Dependency", this.jar("dependency.jar", "test.dependency.Api", "test.lookup.Shared"), this.library("other.jar", "test.hidden.Library"));
        // One with a class in a package that the server has too
        final PaperPluginClassLoader plugin = this.plugin("Plugin", this.jar("plugin.jar", "test.lookup.Own", "test.lookup.Shared", "org.joml.OnlyInPlugin"), this.library("library.jar", "test.library.Tool"));
        dependency.refreshClassloaderDependencyTree(new Dependencies());
        plugin.refreshClassloaderDependencyTree(new Dependencies());

        assertSame(Bukkit.class, plugin.loadClass(SERVER_CLASS));
        assertSame(plugin, plugin.loadClass("test.lookup.Own").getClassLoader());
        assertSame(plugin.loadClass("test.lookup.Own"), plugin.loadClass("test.lookup.Own"));
        assertSame(plugin, plugin.loadClass("test.lookup.Shared").getClassLoader());
        assertSame(plugin, plugin.loadClass("org.joml.OnlyInPlugin").getClassLoader());
        assertSame(this.loaders.get(2), plugin.loadClass("test.library.Tool").getClassLoader());
        assertSame(dependency, plugin.loadClass("test.dependency.Api").getClassLoader());
    }

    @Test
    public void otherPluginsFindAClassMadeWhileRunning() throws Exception {
        final PaperPluginClassLoader maker = this.plugin("Maker", this.jar("maker.jar", "test.maker.Own"), this.library("maker-library.jar"));
        final PaperPluginClassLoader user = this.plugin("User", this.jar("user.jar", "test.user.Own"), this.library("user-library.jar"));
        maker.refreshClassloaderDependencyTree(new Dependencies());
        user.refreshClassloaderDependencyTree(new Dependencies());

        final Class<?> made = MethodHandles.privateLookupIn(maker.loadClass("test.maker.Own"), MethodHandles.lookup()).defineClass(emptyClass("test.maker.Made"));

        assertSame(made, user.loadClass("test.maker.Made"));
    }

    @Test
    public void aMissingClassSaysWhereItWasLookedFor() throws Exception {
        final PaperPluginClassLoader plugin = this.plugin("Plugin", this.jar("plugin.jar", "test.lookup.Own"), this.library("library.jar", "test.library.Tool"));
        plugin.refreshClassloaderDependencyTree(new Dependencies());

        for (final String missing : List.of("test.lookup.Missing", "org.bukkit.Missing")) {
            final ClassNotFoundException thrown = assertThrows(ClassNotFoundException.class, () -> plugin.loadClass(missing));
            assertEquals(missing, thrown.getMessage());
            assertTrue(thrown.getStackTrace().length > 0);
        }
        assertThrows(ClassNotFoundException.class, () -> plugin.loadClass(SERVER_CLASS, false, false, false));
    }

    @Test
    public void findsAClassInAJarAddedToThePlugin() throws Exception {
        final PaperPluginClassLoader plugin = this.plugin("Plugin", this.jar("plugin.jar", "test.lookup.Own"), this.library("library.jar"), this.jar("added.jar", "test.added.Tool"));
        plugin.refreshClassloaderDependencyTree(new Dependencies());

        assertSame(plugin, plugin.loadClass("test.added.Tool").getClassLoader());
    }

    private PaperPluginClassLoader plugin(final String name, final Path jar, final URLClassLoader library, final Path... added) throws IOException {
        final PaperPluginMeta meta = new PaperPluginMeta();
        meta.setName(name);
        final PaperPluginClassLoader loader = new PaperPluginClassLoader(Logger.getLogger(name), jar, new JarFile(jar.toFile()), meta, this.getClass().getClassLoader(), library, List.of(added));
        this.loaders.add(loader);
        return loader;
    }

    private URLClassLoader library(final String file, final String... classes) throws IOException {
        final URLClassLoader loader = new URLClassLoader(new URL[]{this.jar(file, classes).toUri().toURL()}, this.getClass().getClassLoader());
        this.loaders.add(loader);
        return loader;
    }

    private Path jar(final String file, final String... classes) throws IOException {
        final Path jar = this.folder.resolve(file);
        try (final OutputStream out = Files.newOutputStream(jar); final JarOutputStream zip = new JarOutputStream(out)) {
            for (final String name : classes) {
                zip.putNextEntry(new JarEntry(name.replace('.', '/') + ".class"));
                zip.write(emptyClass(name));
                zip.closeEntry();
            }
        }
        return jar;
    }

    private static byte[] emptyClass(final String name) {
        final ClassWriter writer = new ClassWriter(0);
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, name.replace('.', '/'), null, "java/lang/Object", null);
        return writer.toByteArray();
    }

    /** Lets every plugin use every other one. */
    private static final class Dependencies implements DependencyContext {

        @Override
        public boolean isTransitiveDependency(final PluginMeta plugin, final PluginMeta depend) {
            return true;
        }

        @Override
        public boolean hasDependency(final String pluginIdentifier) {
            return true;
        }
    }
}
