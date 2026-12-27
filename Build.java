import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;

import javax.tools.Tool;
import javax.tools.ToolProvider;

/**
 * Does what build.xml does, without ant. It has the same targets, properties and output files. Run it in this directory:
 * <pre>
 * java Build.java [-Dname=value ...] [target ...]                         from Java 11
 * mkdir -p bin; javac -d bin Build.java; java -cp bin Build [...]         from Java 8
 * </pre>
 * This is written in Java 8, as that is what the releases are built with. Differences from ant:
 * <ul>
 * <li>Error Prone 2.0.19 only works on Java 8. Other versions use the javac of the JDK, without the checks of Error Prone.</li>
 * <li>"test" skips classes without tests, such as GrammarTesting, on which ant fails.</li>
 * </ul>
 */
public final class Build {

    private static final String MAVEN = "https://repo1.maven.org/maven2/";
    private static final String DEFAULT_TARGET = "jar";
    private static final boolean IS_JAVA_8 = System.getProperty("java.specification.version").startsWith("1.");
    private static final boolean IS_WINDOWS = File.separatorChar == '\\';

    /** Names of files and directories that ant leaves out by default. */
    private static final Pattern DEFAULT_EXCLUDES = Pattern.compile(
        ".*~|#.*#|\\.#.*|%.*%|\\._.*|CVS|\\.cvsignore|SCCS|vssver\\.scc|\\.svn|\\.git|\\.gitattributes|\\.gitignore|\\.gitmodules"
        + "|\\.hg|\\.hgignore|\\.hgsub|\\.hgsubstate|\\.hgtags|\\.bzr|\\.bzrignore|\\.DS_Store"
    );

    private interface Action {
        void run() throws Exception;
    }

    private static final class Target {
        private final String description;
        private final Action action;
        private final List<String> depends;

        Target(final String description, final Action action, final String... depends) {
            this.description = description;
            this.action = action;
            this.depends = Arrays.asList(depends);
        }
    }

    /** The build cannot go on, for a reason that needs no stack trace. */
    private static final class BuildFailed extends Exception {
        private static final long serialVersionUID = 1L;

        BuildFailed(final String message) {
            super(message);
        }
    }

    private final Map<String, Target> targets = new LinkedHashMap<>();
    private final Map<String, String> properties;

    private final Path build = Paths.get("build");
    private final Path buildTest = Paths.get("buildtest");
    private final Path lib;
    private final Path testLib;
    private final Path srcDir;
    private final Path testDir;
    private final String groovyVersion;
    private final String errorProneVersion;
    private final Path errorProne;

    private Build(final Map<String, String> properties) {
        this.properties = properties;
        lib = Paths.get(get("lib", "release/lib"));
        testLib = Paths.get(get("testlib", "test/lib"));
        srcDir = Paths.get(get("srcdir", "src"));
        testDir = Paths.get(get("testdir", "test"));
        groovyVersion = get("groovy-version", "2.4.12");
        errorProneVersion = get("error-prone-version", "2.0.19");
        errorProne = Paths.get("lib", "error_prone_ant-" + errorProneVersion + ".jar");

        add("jar", "Create release/Magarena.jar (default)", this::jar, "build");
        add("core", "Create release/Magarena-core.jar, without the user interface", this::core, "build");
        add("build", "Compile sources and copy resources to build", this::build, "init", "deps");
        add("buildtest", "Compile test sources to buildtest", this::buildTest, "init", "deps", "build");
        add("test", "Run the tests", this::test, "buildtest");
        add("test-cards", "Check the state ids of the effects of all cards (-Dprocesses=N)", this::testCards, "buildtest");
        add("deps", "Download dependencies (not with -Dskip.download=true)", this::deps);
        add("init", "Create the directories that the build needs", this::init);
        add("clean", "Remove build and buildtest", this::clean);
        add("javadoc", "Generate Javadoc", this::javadoc);
    }

    private void add(final String name, final String description, final Action action, final String... depends) {
        targets.put(name, new Target(description, action, depends));
    }

    private String get(final String property, final String defaultValue) {
        return properties.getOrDefault(property, defaultValue);
    }

    public static void main(final String[] args) {
        final long start = System.nanoTime();
        int status = 0;
        try {
            execute(args);
            System.out.println("\nBUILD SUCCESSFUL");
        } catch (final BuildFailed e) {
            status = 1;
            System.err.println("\nBUILD FAILED\n" + e.getMessage());
        } catch (final Exception e) {
            status = 1;
            System.err.println("\nBUILD FAILED");
            e.printStackTrace();
        }
        System.out.println("Total time: " + (System.nanoTime() - start) / 1_000_000_000 + " seconds");
        System.exit(status);
    }

    private static void execute(final String[] args) throws Exception {
        final Map<String, String> properties = new HashMap<>();
        final List<String> names = new ArrayList<>();
        boolean isHelp = false;
        for (int i = 0; i < args.length; i++) {
            final String arg = args[i];
            if (arg.startsWith("-D")) {
                final String[] property = arg.substring(2).split("=", 2);
                properties.put(property[0], property.length == 2 ? property[1] : "");
            } else if (Arrays.asList("-f", "-file", "-buildfile").contains(arg)) {
                i++;
                if (i == args.length || !Paths.get(args[i]).normalize().equals(Paths.get("build.xml"))) {
                    throw new BuildFailed("This only replaces build.xml, not another build file");
                }
            } else if (Arrays.asList("-p", "-projecthelp", "-h", "-help").contains(arg)) {
                isHelp = true;
            } else if (arg.startsWith("-")) {
                throw new BuildFailed("Unknown argument: " + arg);
            } else {
                names.add(arg);
            }
        }
        final Build build = new Build(properties);
        if (isHelp) {
            build.targets.forEach((name, target) -> System.out.printf(" %-11s %s%n", name, target.description));
            return;
        }
        for (final String name : names) {
            if (!build.targets.containsKey(name)) {
                throw new BuildFailed("Target \"" + name + "\" does not exist");
            }
        }
        if (!Files.isDirectory(build.srcDir)) {
            throw new BuildFailed("There is no " + build.srcDir + " in " + Paths.get("").toAbsolutePath());
        }
        // as in ant, each of these runs what it depends on again, so that "jar clean jar" works
        for (final String name : names.isEmpty() ? Collections.singletonList(DEFAULT_TARGET) : names) {
            build.run(name, new HashSet<>());
        }
    }

    private void run(final String name, final Set<String> done) throws Exception {
        if (done.add(name)) {
            final Target target = targets.get(name);
            for (final String other : target.depends) {
                run(other, done);
            }
            System.out.println("\n" + name + ":");
            target.action.run();
        }
    }

    private static void log(final String task, final String message) {
        System.out.println("[" + task + "] " + message);
    }

    // targets

    private void init() throws IOException {
        for (final Path dir : Arrays.asList(build, buildTest, lib, testLib)) {
            Files.createDirectories(dir);
        }
    }

    private void clean() throws IOException {
        for (final Path dir : Arrays.asList(build, buildTest)) {
            if (Files.isDirectory(dir)) {
                log("delete", "Deleting directory " + dir);
                final List<Path> paths;
                try (Stream<Path> walk = Files.walk(dir)) {
                    paths = walk.collect(Collectors.toList());
                }
                Collections.reverse(paths);
                for (final Path path : paths) {
                    Files.delete(path);
                }
            }
        }
    }

    private void deps() throws IOException, BuildFailed {
        // as in ant, the value makes no difference
        if (properties.containsKey("skip.download")) {
            return;
        }
        download("junit/junit/4.12/junit-4.12.jar", testLib);
        download("org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar", testLib);
        download(
            "org/codehaus/groovy/groovy-all/" + groovyVersion + "/groovy-all-" + groovyVersion + "-indy.jar",
            lib.resolve("groovy-all-" + groovyVersion + ".jar"), true
        );
        download("com/miglayout/miglayout-core/4.2/miglayout-core-4.2.jar", lib);
        download("com/miglayout/miglayout-swing/4.2/miglayout-swing-4.2.jar", lib);
        download("commons-io/commons-io/2.4/commons-io-2.4.jar", lib);
        download("org/pushingpixels/trident/1.3/trident-1.3.jar", lib);
        download("org/json/json/20140107/json-20140107.jar", lib);
        download("com/h2database/h2/1.4.193/h2-1.4.193.jar", lib);
        // no other version of Java can use it
        download(
            "com/google/errorprone/error_prone_ant/" + errorProneVersion + "/" + errorProne.getFileName(), errorProne, IS_JAVA_8
        );
        download("jakarta/activation/jakarta.activation-api/1.2.1/jakarta.activation-api-1.2.1.jar", lib);
    }

    private void build() throws Exception {
        compile(srcDir, build, jars(lib));
        copyResources(Paths.get("resources"), build);
    }

    private void buildTest() throws Exception {
        final List<Path> classpath = new ArrayList<>(jars(testLib));
        classpath.addAll(jars(lib));
        classpath.add(build);
        compile(testDir, buildTest, classpath);
    }

    private void jar() throws IOException {
        final Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("Main-Class", "magic.MagicMain");
        attributes.put("SplashScreen-Image", "magic/data/textures/splash.jpg");
        createJar(Paths.get("release", "Magarena.jar"), attributes, name -> true);
    }

    private void core() throws IOException {
        createJar(
            Paths.get("release", "Magarena-core.jar"), Collections.emptyMap(),
            name -> !name.matches("magic/[^/]*") && !name.startsWith("magic/ui/")
        );
    }

    private void test() throws Exception {
        final List<String> classes = new ArrayList<>();
        for (final Path source : files(testDir)) {
            final String name = source.getFileName().toString();
            if (name.contains("Test") && name.endsWith(".java")) {
                final String className = withoutExtension(slashes(testDir.relativize(source))).replace('/', '.');
                if (new String(Files.readAllBytes(source), StandardCharsets.UTF_8).contains("@Test")) {
                    classes.add(className);
                } else {
                    log("junit", "Skipping " + className + ", it has no tests");
                }
            }
        }
        for (final String className : classes) {
            junit(className);
        }
    }

    private void testCards() throws Exception {
        if (properties.containsKey("processes")) {
            junit("magic.model.AllCardsStateIdCheck", "-Dprocesses=" + properties.get("processes"));
        } else {
            junit("magic.model.AllCardsStateIdCheck");
        }
    }

    private void javadoc() throws Exception {
        final List<String> args = new ArrayList<>(Arrays.asList(
            "-d", "javadoc", "-sourcepath", srcDir.toString(), "-classpath", join(jars(lib)), "-encoding", "UTF-8", "-quiet"
        ));
        try (Stream<Path> packages = Files.list(srcDir)) {
            packages.filter(Files::isDirectory).forEach(path -> {
                args.add("-subpackages");
                args.add(path.getFileName().toString());
            });
        }
        Files.createDirectories(Paths.get("javadoc"));
        final Tool javadoc = ToolProvider.getSystemDocumentationTool();
        if (javadoc == null) {
            throw new BuildFailed("There is no javadoc, a JDK is needed");
        }
        // as in ant, errors in the comments do not fail the build
        if (javadoc.run(null, null, null, args.toArray(new String[0])) != 0) {
            log("javadoc", "There were errors");
        }
    }

    // tasks

    private static void download(final String path, final Path dir) throws IOException, BuildFailed {
        download(path, dir.resolve(path.substring(path.lastIndexOf('/') + 1)), true);
    }

    private static void download(final String path, final Path dest, final boolean isNeeded) throws IOException, BuildFailed {
        if (!isNeeded || Files.exists(dest)) {
            return;
        }
        log("get", "Getting " + MAVEN + path + " to " + dest);
        Files.createDirectories(dest.toAbsolutePath().getParent());
        // not left half done if it is interrupted
        final Path part = Paths.get(dest + ".part");
        final URLConnection connection = URI.create(MAVEN + path).toURL().openConnection();
        connection.setConnectTimeout(30_000);
        connection.setReadTimeout(60_000);
        try (InputStream in = connection.getInputStream()) {
            Files.copy(in, part, StandardCopyOption.REPLACE_EXISTING);
        } catch (final IOException e) {
            Files.deleteIfExists(part);
            throw new BuildFailed("Can't get " + MAVEN + path + ": " + e);
        }
        Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING);
    }

    /** As in ant, only compiles sources that are newer than their class. Use clean to compile what depends on them as well. */
    private void compile(final Path from, final Path to, final List<Path> classpath) throws Exception {
        final List<String> sources = new ArrayList<>();
        for (final Path source : files(from)) {
            if (source.toString().endsWith(".java")
                && isNewer(source, to.resolve(withoutExtension(from.relativize(source).toString()) + ".class"))) {
                sources.add(source.toString());
            }
        }
        if (sources.isEmpty()) {
            return;
        }
        log("javac", "Compiling " + sources.size() + " source files to " + to);

        final List<Path> fullClasspath = new ArrayList<>();
        fullClasspath.add(to);
        fullClasspath.addAll(classpath);
        final List<String> args = new ArrayList<>(Arrays.asList(
            "-d", to.toString(),
            "-classpath", join(fullClasspath),
            "-sourcepath", from.toString(),
            "-encoding", "UTF-8",
            "-g:" + get("debuglevel", "source,lines,vars"),
            getLint()
        ));
        final String source = get("source", "1.8");
        final String target = get("target", "1.8");
        if (!IS_JAVA_8 && source.equals(target)) {
            // also checks that only what is in that version of Java is used
            args.addAll(Arrays.asList("--release", source.replaceFirst("^1\\.", "")));
        } else {
            args.addAll(Arrays.asList("-source", source, "-target", target));
        }
        final int status;
        if (IS_JAVA_8) {
            args.addAll(Arrays.asList("-Xep:ImmutableEnumChecker:OFF", "-Xep:OperatorPrecedence:OFF"));
            args.addAll(sources);
            status = errorProne(args);
        } else {
            log("javac", "Without the checks of Error Prone " + errorProneVersion + ", as it needs Java 8");
            args.addAll(sources);
            final Tool javac = ToolProvider.getSystemJavaCompiler();
            if (javac == null) {
                throw new BuildFailed("There is no javac, a JDK is needed");
            }
            status = javac.run(null, null, null, args.toArray(new String[0]));
        }
        if (status != 0) {
            throw new BuildFailed("Compile failed; see the compiler error output for details.");
        }
    }

    /** Leaves out warnings that Java 8 does not have: that it is old, and "this-escape" from Java 21, which only matters to libraries. */
    private static String getLint() {
        if (IS_JAVA_8) {
            return "-Xlint";
        }
        final int version = Integer.parseInt(System.getProperty("java.specification.version"));
        return "-Xlint:all,-options" + (version >= 21 ? ",-this-escape" : "");
    }

    /** Has to replace classes of the JDK, so it needs its own process. */
    private int errorProne(final List<String> args) throws Exception {
        if (!Files.exists(errorProne)) {
            throw new BuildFailed("There is no " + errorProne + ", run the target deps");
        }
        final Path argFile = Files.createTempFile("javac", ".args");
        try {
            Files.write(argFile, args.stream()
                .map(arg -> '"' + arg.replace("\\", "\\\\") + '"')
                .collect(Collectors.toList()), StandardCharsets.UTF_8);
            return java("-Xbootclasspath/p:" + errorProne, "com.google.errorprone.ErrorProneCompiler", "@" + argFile);
        } finally {
            Files.delete(argFile);
        }
    }

    private static void copyResources(final Path from, final Path to) throws IOException {
        int copied = 0;
        for (final Path file : files(from)) {
            final Path name = from.relativize(file);
            final Path dest = to.resolve(name);
            if (!("/" + slashes(name)).contains("/_excluded/") && isNewer(file, dest)) {
                Files.createDirectories(dest.getParent());
                Files.copy(file, dest, StandardCopyOption.REPLACE_EXISTING);
                copied++;
            }
        }
        if (copied > 0) {
            log("copy", "Copying " + copied + " files to " + to);
        }
    }

    /** Has the files with a dot in their name, as in build.xml. */
    private void createJar(final Path dest, final Map<String, String> attributes, final Predicate<String> isIncluded)
        throws IOException {
        log("jar", "Building jar: " + dest);
        final Manifest manifest = new Manifest();
        final Attributes main = manifest.getMainAttributes();
        main.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        main.putValue("Created-By", System.getProperty("java.runtime.version") + " (" + System.getProperty("java.vm.vendor") + ")");
        attributes.forEach(main::putValue);
        main.putValue("Class-Path", Stream.of(
            "groovy-all-" + groovyVersion, "miglayout-core-4.2", "miglayout-swing-4.2", "commons-io-2.4", "trident-1.3",
            "json-20140107", "h2-1.4.193"
        ).map(name -> "lib/" + name + ".jar").collect(Collectors.joining(" ")));

        // make does not take it for the finished jar if this is interrupted
        final Path part = Paths.get(dest + ".part");
        try (OutputStream out = Files.newOutputStream(part); JarOutputStream jar = new JarOutputStream(out, manifest)) {
            final Set<String> dirs = new HashSet<>();
            for (final Path file : files(build)) {
                final String name = slashes(build.relativize(file));
                if (file.getFileName().toString().contains(".") && isIncluded.test(name)) {
                    for (int i = name.indexOf('/'); i >= 0; i = name.indexOf('/', i + 1)) {
                        final String dir = name.substring(0, i + 1);
                        if (dirs.add(dir)) {
                            jar.putNextEntry(new ZipEntry(dir));
                            jar.closeEntry();
                        }
                    }
                    final ZipEntry entry = new ZipEntry(name);
                    entry.setTime(Files.getLastModifiedTime(file).toMillis());
                    jar.putNextEntry(entry);
                    Files.copy(file, jar);
                    jar.closeEntry();
                }
            }
        }
        Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Runs the tests of a class in their own process and stops the build if one fails. */
    private void junit(final String className, final String... options) throws Exception {
        log("junit", "Testsuite: " + className);
        final List<Path> classpath = new ArrayList<>(Arrays.asList(build.toAbsolutePath(), buildTest.toAbsolutePath()));
        classpath.addAll(jars(testLib));
        classpath.addAll(jars(lib));
        final List<String> args = new ArrayList<>(Arrays.asList(options));
        args.addAll(Arrays.asList("-cp", join(classpath), "org.junit.runner.JUnitCore", className));
        if (java(args.toArray(new String[0])) != 0) {
            throw new BuildFailed("Test " + className + " failed");
        }
    }

    /** @return the exit status */
    private static int java(final String... args) throws IOException, InterruptedException {
        final List<String> command = new ArrayList<>();
        command.add(Paths.get(System.getProperty("java.home"), "bin", IS_WINDOWS ? "java.exe" : "java").toString());
        command.addAll(Arrays.asList(args));
        System.out.flush();
        return new ProcessBuilder(command).inheritIO().start().waitFor();
    }

    // files

    /** @return all files in the directory and those in it, in the same order on every computer */
    private static List<Path> files(final Path dir) throws IOException {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk
                .filter(Files::isRegularFile)
                .filter(file -> {
                    for (final Path name : dir.relativize(file)) {
                        if (DEFAULT_EXCLUDES.matcher(name.toString()).matches()) {
                            return false;
                        }
                    }
                    return true;
                })
                .sorted()
                .collect(Collectors.toList());
        }
    }

    /** @return absolute paths, as a test may start a process in another directory */
    private static List<Path> jars(final Path dir) throws IOException {
        return files(dir).stream()
            .filter(file -> file.toString().endsWith(".jar"))
            .map(Path::toAbsolutePath)
            .collect(Collectors.toList());
    }

    private static boolean isNewer(final Path source, final Path dest) throws IOException {
        return !Files.exists(dest) || Files.getLastModifiedTime(source).compareTo(Files.getLastModifiedTime(dest)) > 0;
    }

    private static String join(final List<Path> paths) {
        return paths.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
    }

    private static String slashes(final Path path) {
        return path.toString().replace(File.separatorChar, '/');
    }

    private static String withoutExtension(final String name) {
        return name.substring(0, name.lastIndexOf('.'));
    }
}
