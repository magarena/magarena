import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.URI;
import java.net.URLConnection;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import javax.tools.Tool;
import javax.tools.ToolProvider;

/**
 * Builds, tests and packages the game. Run it in this directory with "java Build.java [-Dname=value ...] [target ...]", which
 * needs the JDK that is in the packages or a later one. The option -p lists the targets.
 */
public final class Build {

    private static final String MAVEN = "https://repo1.maven.org/maven2/";
    private static final String GROOVY_VERSION = "2.4.21";
    private static final String GROOVY_SHA256 = "cc8b9ebddf7194240ebed0ef484515eacfd79cd7427baa8ae7759f3961b01d09";
    private static final String JRE = "https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/";
    /** The version of Java that the classes are for, the same as in the packages. */
    private static final String JAVA_VERSION = "25";
    private static final String JRE_DIR = "jdk-25.0.5.1+2-jre";
    private static final String JRE_VERSION = "hotspot_25.0.5.1_2";
    private static final String ROAST_VERSION = "v1.8.0";
    private static final String ROAST = "https://github.com/fourlastor-alexandria/roast/";
    private static final String DEFAULT_TARGET = "jar";

    /** The checks of Error Prone that lint leaves out. */
    private static final List<String> DISABLED_CHECKS = Arrays.asList(
        // not mistakes here: objects such as MagicCard.NONE are compared with ==, and hashCode is for the ids of states
        "ReferenceEquality", "EqualsHashCode", "IdentityHashMapUsage", "ImmutableEnumChecker", "EnumOrdinal",
        // these only change the value of a key that is already in the map
        "ModifyCollectionInEnhancedForLoop",
        // the numbers are small, and the texts in lower case are English or only compared with each other
        "NarrowCalculation", "StringCaseLocaleUsage",
        // style
        "AlmostJavadoc", "AmbiguousMethodReference", "AnnotateFormatMethod", "BoxingComparator", "CatchAndPrintStackTrace",
        "ClassCanBeStatic", "EffectivelyPrivate", "EmptyBlockTag", "EqualsGetClass", "ExposedPrivateType", "IfChainToSwitch",
        "InconsistentCapitalization", "InlineFormatString", "InvalidBlockTag", "JavaTimeDefaultTimeZone", "JavaUtilDate",
        "JdkObsolete", "LoopOverCharArray", "MissingSummary", "MixedMutabilityReturnType", "MutablePublicArray", "NonApiType",
        "NotJavadoc", "OperatorPrecedence", "PatternMatchingInstanceof", "RethrowReflectiveOperationExceptionAsLinkageError",
        "StatementSwitchToExpressionSwitch", "StaticAssignmentInConstructor", "StringConcatToTextBlock", "StringSplitter",
        "ThreadPriorityCheck", "TypeParameterUnusedInFormals", "UnnecessaryParentheses"
    );
    private static final boolean IS_WINDOWS = File.separatorChar == '\\';

    /** Names of files and directories of editors and version control, which are left out. */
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
    private final Path dist = Paths.get("dist");
    private final Path lib;
    private final Path testLib;
    private final Path srcDir;
    private final Path testDir;
    private final String groovyVersion;

    private Build(final Map<String, String> properties) {
        this.properties = properties;
        lib = Paths.get(get("lib", "release/lib"));
        testLib = Paths.get(get("testlib", "test/lib"));
        srcDir = Paths.get(get("srcdir", "src"));
        testDir = Paths.get(get("testdir", "test"));
        groovyVersion = get("groovy-version", GROOVY_VERSION);

        add("jar", "Create release/Magarena.jar (default)", this::jar, "build");
        add("core", "Create release/Magarena-core.jar, without the user interface", this::core, "build");
        add("build", "Compile sources and copy resources to build", this::build, "init", "deps");
        add("buildtest", "Compile test sources to buildtest", this::buildTest, "init", "deps", "build");
        add("test", "Run the tests", this::test, "buildtest");
        add("test-cards", "Check the state ids of the effects of all cards (-Dprocesses=N)", this::testCards, "buildtest");
        add("lint", "Look for common mistakes in the sources and test sources with Error Prone", this::lint, "init", "deps");
        add("deps", "Download dependencies (not with -Dskip.download=true)", this::deps);
        add("init", "Create the directories that the build needs", this::init);
        add("clean", "Remove build and buildtest", this::clean);
        add("package-linux", "Create a package for Linux with its own Java in dist (needs tar)", this::packageLinux, "jar");
        add("package-windows", "Create a package for Windows with its own Java in dist", this::packageWindows, "jar");
        add("package-mac", "Create a package for Mac with its own Java in dist (needs tar and Linux)", this::packageMac, "jar");
        add("package", "Create the packages for all systems", () -> { }, "package-linux", "package-windows", "package-mac");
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
        for (final String arg : args) {
            if (arg.startsWith("-D")) {
                final String[] property = arg.substring(2).split("=", 2);
                properties.put(property[0], property.length == 2 ? property[1] : "");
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
            build.targets.forEach((name, target) -> System.out.printf(" %-15s %s%n", name, target.description));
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
        // each of these runs what it depends on again, so that "jar clean jar" works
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
        delete(build);
        delete(buildTest);
    }

    private void deps() throws IOException, BuildFailed {
        // the value makes no difference
        if (properties.containsKey("skip.download")) {
            return;
        }
        downloadLibrary(
            "junit/junit/4.13.2/junit-4.13.2.jar",
            "8e495b634469d64fb8acfa3495a065cbacc8a0fff55ce1e31007be4c16dc57d3", testLib
        );
        downloadLibrary(
            "org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar",
            "66fdef91e9739348df7a096aa384a5685f4e875584cce89386a7a47251c4d8e9", testLib
        );
        downloadLibraryAs(
            "org/codehaus/groovy/groovy-all/" + groovyVersion + "/groovy-all-" + groovyVersion + "-indy.jar",
            // the checksum of another version is not known
            groovyVersion.equals(GROOVY_VERSION) ? GROOVY_SHA256 : "",
            lib.resolve("groovy-all-" + groovyVersion + ".jar")
        );
        downloadLibrary(
            "com/miglayout/miglayout-core/4.2/miglayout-core-4.2.jar",
            "bf69005361e7c282ac7508ce9e5b6caad46d7ada9946cd9b317ddbd3ebf9b2a2", lib
        );
        downloadLibrary(
            "com/miglayout/miglayout-swing/4.2/miglayout-swing-4.2.jar",
            "7731416056d350b54ed5a5209d9a8728b5400080ccbd1f62b5b0d54d0d8435dd", lib
        );
        downloadLibrary(
            "commons-io/commons-io/2.22.0/commons-io-2.22.0.jar",
            "2b9a7b1f726fb86216dbd2c8321eabe0221dbd5b1be81c18e1cb53811b104758", lib
        );
        downloadLibrary(
            "org/pushingpixels/trident/1.3/trident-1.3.jar",
            "d1732cfc2fa203b259164268546d1d9e920bd6a3335d1e29b40446efff1a71ca", lib
        );
        downloadLibrary(
            "org/json/json/20261213/json-20261213.jar",
            "a7c05b8479650a14f0cd84efc117682b942d911306960c078f4c4d2cfec31a5c", lib
        );
        downloadLibrary(
            "com/h2database/h2/1.4.193/h2-1.4.193.jar",
            "b1cf34c64871014aa73580281cc464dfa72450d8860cc0752fc175e87edd6544", lib
        );
        downloadLibrary(
            "jakarta/activation/jakarta.activation-api/1.2.1/jakarta.activation-api-1.2.1.jar",
            "8b0a0f52fa8b05c5431921a063ed866efaa41dadf2e3a7ee3e1961f2b0d9645b", lib
        );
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

    /** Warnings do not fail the build. Compiles all sources each time, to a temporary directory and not to build. */
    private void lint() throws Exception {
        final List<Path> checker = Arrays.asList(
            downloadOnce(
                MAVEN + "com/google/errorprone/error_prone_core/2.54.0/error_prone_core-2.54.0-with-dependencies.jar",
                "e0d348616bc1634db1e885406c749462e5dbae3dd88cb9020dad1cb89d0af35d"
            ),
            downloadOnce(
                MAVEN + "io/github/eisop/dataflow-errorprone/3.41.0-eisop1/dataflow-errorprone-3.41.0-eisop1.jar",
                "10434fba4e53f55fa9c76904cde414b918932548c9dfc4e2d634ac05ff7a7d10"
            )
        );
        final Path classes = Files.createTempDirectory("magarena-lint");
        try {
            final Path srcClasses = classes.resolve("src");
            lint(srcDir, srcClasses, jars(lib), checker);
            final List<Path> classpath = new ArrayList<>(jars(testLib));
            classpath.addAll(jars(lib));
            classpath.add(srcClasses);
            lint(testDir, classes.resolve("test"), classpath, checker);
        } finally {
            delete(classes);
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
        // errors in the comments do not fail the build
        if (javadoc.run(null, null, null, args.toArray(new String[0])) != 0) {
            log("javadoc", "There were errors");
        }
    }

    // The packages have a launcher that starts Magarena.jar with the Java next to it. It is Roast, see
    // https://github.com/fourlastor-alexandria/roast, which needs app/NAME.json, with the name of the launcher, and runtime.

    private void packageLinux() throws Exception {
        final String name = "Magarena-" + getVersion() + "-linux-x64";
        final Path dir = dist.resolve(name);
        delete(dir);
        copyGame(dir);
        copyData(dir);
        unpackJre(
            "x64_linux", "2edef9e4f81ec5ee426d023336d4cfbd7b4644e99884e7a73a6a867b70b17acf", JRE_DIR, dir.resolve("runtime")
        );
        // not "Magarena", as that is the directory with the data
        addLauncher(
            "linux-x86_64", "a7fd2942410e961b0129715f6c1d6d7c19f9c59caa241d6d378f74f09aeec56b", dir.resolve("magarena")
        );
        addLauncherConfig(dir.resolve("app"), "magarena", "Magarena.jar");
        tar(name);
    }

    private void packageWindows() throws Exception {
        final String name = "Magarena-" + getVersion() + "-windows-x64";
        final Path dir = dist.resolve(name);
        delete(dir);
        copyGame(dir);
        copyData(dir);
        unzipTree(downloadOnce(
            JRE + "OpenJDK25U-jre_x64_windows_" + JRE_VERSION + ".zip",
            "3260a1b9899f30ac80d737daafc053042c525249f52d066101fbf81d78d73f25"
        ), JRE_DIR, dir.resolve("runtime"));
        final Path launcher = dir.resolve("Magarena.exe");
        addLauncher("win-no-gpu-x86_64.exe", "6a1a7b2e38720ca2e3860c85fa6083f357fc0827da6bebe062ea9e79be51ac48", launcher);
        Files.write(launcher, WindowsIcon.add(
            Files.readAllBytes(launcher), Files.readAllBytes(Paths.get("release", "magarena.ico"))
        ));
        addLauncherConfig(dir.resolve("app"), "Magarena", "Magarena.jar");
        final Path archive = dist.resolve(name + ".zip");
        zip(dir, name + "/", archive);
        logPackage(archive);
    }

    /**
     * One application for both kinds of Mac. Nothing in it may change, as it is signed. So it has the data in a zip file, which
     * the game unpacks to the directory in magarena.home. The signature is not from Apple, but a Mac with an ARM processor says
     * that an application without any is damaged.
     */
    private void packageMac() throws Exception {
        final String version = getVersion();
        final String name = "Magarena-" + version + "-mac";
        final Path app = dist.resolve(name).resolve("Magarena.app");
        delete(dist.resolve(name));
        final Path contents = app.resolve("Contents");
        final Path resources = contents.resolve("Resources");
        final Path macOS = Files.createDirectories(contents.resolve("MacOS"));
        copyGame(resources);

        final Path data = dist.resolve(name + "-data");
        delete(data);
        copyData(data);
        Files.move(resources.resolve("README.txt"), data.resolve("README.txt"));
        zip(data, "", resources.resolve("data.zip"));
        delete(data);

        unpackJre(
            "aarch64_mac", "70adbb3ce5cf924c8b60dd84272fdd5fba6d021014aa0c1f5cf66a198bd270c5",
            JRE_DIR + "/Contents/Home", resources.resolve("runtime-aarch64")
        );
        unpackJre(
            "x64_mac", "fac7e81bba96b45cfc3381dbc8bbca6ffd129e3e30aed70493245b61dde7d639",
            JRE_DIR + "/Contents/Home", resources.resolve("runtime-x64")
        );
        addLauncher(
            "macos-universal", "28274a88829f56c8306b3f0de6e6bbae9448d2d244b267d6b321f36867a1b73d", macOS.resolve("Magarena")
        );
        addLauncherConfig(
            resources.resolve("app"), "Magarena", "../Resources/Magarena.jar",
            "-Dapple.laf.useScreenMenuBar=true",
            "-Dapple.awt.application.name=Magarena",
            "-Dmagarena.home=Library/Application Support/Magarena"
        );
        // the launcher looks next to itself, but only programs may be in that directory
        for (final String link : Arrays.asList("app", "runtime-aarch64", "runtime-x64")) {
            Files.createSymbolicLink(macOS.resolve(link), Paths.get("..", "Resources", link));
        }

        final Path original = Paths.get("Magarena.app", "Contents");
        Files.copy(original.resolve("PkgInfo"), contents.resolve("PkgInfo"));
        Files.copy(original.resolve(Paths.get("Resources", "arena.icns")), resources.resolve("arena.icns"));
        final String info = new String(Files.readAllBytes(original.resolve("Info.plist")), StandardCharsets.UTF_8)
            .replaceFirst("(CFBundleShortVersionString</key>\\s*<string>)[^<]*", "$1" + version)
            .replaceFirst("(CFBundleVersion</key>\\s*<string>)[^<]*", "$1" + version)
            .replaceFirst("</dict>", "<key>NSHighResolutionCapable</key>\n<true/>\n</dict>");
        Files.write(contents.resolve("Info.plist"), info.getBytes(StandardCharsets.UTF_8));

        sign(app);
        tar(name);
    }

    private void sign(final Path app) throws Exception {
        final String name = "apple-codesign-0.29.0-x86_64-unknown-linux-musl";
        final Path archive = downloadOnce(
            "https://github.com/indygreg/apple-platform-rs/releases/download/apple-codesign/0.29.0/" + name + ".tar.gz",
            "dbe85cedd8ee4217b64e9a0e4c2aef92ab8bcaaa41f20bde99781ff02e600002"
        );
        execute("tar", "-xzf", archive.toString(), "-C", archive.getParent().toString(), name + "/rcodesign");
        // shallow keeps the signatures that the files of Java already have
        execute(archive.resolveSibling(name).resolve("rcodesign").toString(), "sign", "--shallow", app.toString());
    }

    private void unpackJre(final String system, final String sha256, final String dirInArchive, final Path dest) throws Exception {
        final Path jre = downloadOnce(JRE + "OpenJDK25U-jre_" + system + "_" + JRE_VERSION + ".tar.gz", sha256);
        Files.createDirectories(dest);
        execute(
            "tar", "-xzf", jre.toString(), "-C", dest.toString(),
            "--strip-components=" + dirInArchive.split("/").length, dirInArchive
        );
    }

    private void addLauncher(final String system, final String sha256, final Path launcher) throws IOException, BuildFailed {
        final String name = "roast-" + system;
        unzip(downloadOnce(ROAST + "releases/download/" + ROAST_VERSION + "/" + name + ".zip", sha256), name, launcher);
        if (!launcher.toFile().setExecutable(true, false)) {
            throw new BuildFailed("Can't make " + launcher + " executable");
        }
    }

    private void addLauncherConfig(final Path app, final String launcherName, final String jar, final String... options)
        throws IOException, BuildFailed {
        final String vmArgs = Stream.of(options)
            .map(option -> '"' + option + '"')
            .collect(Collectors.joining(", "));
        Files.createDirectories(app);
        Files.write(app.resolve(launcherName + ".json"), Arrays.asList(
            "{",
            "  \"classPath\": [\"" + jar + "\"],",
            "  \"mainClass\": \"magic.MagicMain\",",
            "  \"vmArgs\": [" + vmArgs + "]",
            "}"
        ), StandardCharsets.UTF_8);
        Files.copy(downloadOnce(
            "https://raw.githubusercontent.com/fourlastor-alexandria/roast/" + ROAST_VERSION + "/LICENSE",
            "182eaf5be73ec3e7b8ca348da27a56f7738a6526d06c9863609bb7f685afa805"
        ), app.resolve("LICENSE-roast.txt"));
    }

    private void copyGame(final Path dir) throws IOException {
        for (final String name : Arrays.asList("Magarena.jar", "README.txt", "gpl-3.0.html")) {
            copyTree(Paths.get("release", name), dir.resolve(name));
        }
        copyTree(lib, dir.resolve("lib"));
    }

    private void copyData(final Path dir) throws IOException, BuildFailed {
        final Path from = Paths.get("release", "Magarena");
        final Path to = dir.resolve("Magarena");
        for (final String name : Arrays.asList(
            "avatars", "decks", "scripts", "scripts_missing", "translations", "mods/ubeefx_cube.txt"
        )) {
            copyTree(from.resolve(name), to.resolve(name));
        }
        final Path themes = Files.createDirectories(to.resolve("themes"));
        Files.copy(downloadOnce(
            "https://github.com/magarena/magarena-themes/releases/download/1.0/felt_theme.zip",
            "8fd377989b8a4a2fabd70362dd4dc841d1d1c91d15366e2acae65dfb3146687b"
        ), themes.resolve("felt_theme.zip"));
    }

    private void tar(final String name) throws Exception {
        final Path archive = dist.resolve(name + ".tar.gz");
        execute("tar", "-czf", archive.toString(), "-C", dist.toString(), name);
        logPackage(archive);
    }

    private static void logPackage(final Path archive) throws IOException {
        log("package", "Created " + archive + ", " + Files.size(archive) / (1 << 20) + " MB");
    }

    private String getVersion() throws IOException, BuildFailed {
        final Path source = srcDir.resolve(Paths.get("magic", "utility", "MagicSystem.java"));
        final Matcher version = Pattern.compile("String VERSION = \"([^\"]+)\"")
            .matcher(new String(Files.readAllBytes(source), StandardCharsets.UTF_8));
        if (!version.find()) {
            throw new BuildFailed("There is no VERSION in " + source);
        }
        return version.group(1);
    }

    // tasks

    private static void downloadLibrary(final String path, final String sha256, final Path dir) throws IOException, BuildFailed {
        downloadLibraryAs(path, sha256, dir.resolve(path.substring(path.lastIndexOf('/') + 1)));
    }

    private static void downloadLibraryAs(final String path, final String sha256, final Path dest) throws IOException, BuildFailed {
        if (!Files.exists(dest)) {
            download(MAVEN + path, dest, sha256);
        }
    }

    /** @return the file, which is kept to not download it each time */
    private Path downloadOnce(final String url, final String sha256) throws IOException, BuildFailed {
        // the start of the checksum tells versions with the same file name apart
        final Path file = dist.resolve("downloads").resolve(sha256.substring(0, 8) + "-" + url.substring(url.lastIndexOf('/') + 1));
        if (!Files.exists(file)) {
            download(url, file, sha256);
        }
        return file;
    }

    /** @param sha256 is not checked if it is empty */
    private static void download(final String url, final Path dest, final String sha256) throws IOException, BuildFailed {
        log("get", "Getting " + url + " to " + dest);
        Files.createDirectories(dest.toAbsolutePath().getParent());
        // not left half done if it is interrupted
        final Path part = Paths.get(dest + ".part");
        final URLConnection connection = URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(30_000);
        connection.setReadTimeout(60_000);
        final MessageDigest digest = sha256();
        try (InputStream in = new DigestInputStream(connection.getInputStream(), digest)) {
            Files.copy(in, part, StandardCopyOption.REPLACE_EXISTING);
        } catch (final IOException e) {
            Files.deleteIfExists(part);
            throw new BuildFailed("Can't get " + url + ": " + e);
        }
        final String actual = String.format("%064x", new BigInteger(1, digest.digest()));
        if (!sha256.isEmpty() && !sha256.equals(actual)) {
            Files.delete(part);
            throw new BuildFailed("The checksum of " + url + " is " + actual + " and not " + sha256);
        }
        Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (final NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }

    private static void unzip(final Path zip, final String name, final Path dest) throws IOException, BuildFailed {
        try (ZipFile file = new ZipFile(zip.toFile())) {
            final ZipEntry entry = file.getEntry(name);
            if (entry == null) {
                throw new BuildFailed("There is no " + name + " in " + zip);
            }
            try (InputStream in = file.getInputStream(entry)) {
                Files.copy(in, dest);
            }
        }
    }

    /** Unpacks a directory in a zip file. */
    private static void unzipTree(final Path zip, final String dir, final Path dest) throws IOException {
        try (ZipFile file = new ZipFile(zip.toFile())) {
            for (final ZipEntry entry : Collections.list(file.entries())) {
                if (!entry.isDirectory() && entry.getName().startsWith(dir + "/")) {
                    final Path to = dest.resolve(entry.getName().substring(dir.length() + 1));
                    Files.createDirectories(to.getParent());
                    try (InputStream in = file.getInputStream(entry)) {
                        Files.copy(in, to);
                    }
                }
            }
        }
    }

    /** Has the files in a directory, with something in front of their names. */
    private static void zip(final Path dir, final String prefix, final Path dest) throws IOException {
        try (OutputStream out = Files.newOutputStream(dest); ZipOutputStream zip = new ZipOutputStream(out)) {
            for (final Path file : files(dir)) {
                final ZipEntry entry = new ZipEntry(prefix + slashes(dir.relativize(file)));
                entry.setTime(Files.getLastModifiedTime(file).toMillis());
                zip.putNextEntry(entry);
                Files.copy(file, zip);
                zip.closeEntry();
            }
        }
    }

    private static void delete(final Path dir) throws IOException {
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

    /** Copies a file, or the files in a directory. */
    private static void copyTree(final Path from, final Path to) throws IOException {
        for (final Path file : files(from)) {
            // resolve("") of a file would add a slash
            final Path dest = file.equals(from) ? to : to.resolve(from.relativize(file));
            Files.createDirectories(dest.getParent());
            Files.copy(file, dest, StandardCopyOption.COPY_ATTRIBUTES);
        }
    }

    /** Only compiles sources that are newer than their class. Use clean to compile what depends on them as well. */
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
            // this only matters to libraries
            "-Xlint:all,-this-escape",
            "--release", get("release", JAVA_VERSION)
        ));
        args.addAll(sources);
        final Tool javac = ToolProvider.getSystemJavaCompiler();
        if (javac == null) {
            throw new BuildFailed("There is no javac, a JDK is needed");
        }
        if (javac.run(null, null, null, args.toArray(new String[0])) != 0) {
            throw new BuildFailed("Compile failed; see the compiler error output for details.");
        }
    }

    /** Runs javac in its own process, as Error Prone needs access to the inside of it. */
    private void lint(final Path from, final Path to, final List<Path> classpath, final List<Path> checker) throws Exception {
        final List<String> sources = files(from).stream()
            .filter(file -> file.toString().endsWith(".java"))
            .map(file -> "\"" + slashes(file) + "\"")
            .collect(Collectors.toList());
        log("lint", "Checking " + sources.size() + " source files in " + from);
        Files.createDirectories(to);
        // all of them are too long for the command line of Windows
        final Path list = Files.write(Paths.get(to + ".txt"), sources);

        final List<String> args = new ArrayList<>();
        for (final String name : Arrays.asList(
            "api", "code", "comp", "file", "main", "model", "parser", "processing", "tree", "util"
        )) {
            args.add("--add-exports=jdk.compiler/com.sun.tools.javac." + name + "=ALL-UNNAMED");
        }
        for (final String name : Arrays.asList("code", "comp")) {
            args.add("--add-opens=jdk.compiler/com.sun.tools.javac." + name + "=ALL-UNNAMED");
        }
        args.addAll(Arrays.asList(
            "-m", "jdk.compiler/com.sun.tools.javac.Main",
            "-d", to.toString(),
            "-classpath", join(classpath),
            "-encoding", "UTF-8",
            "--release", get("release", JAVA_VERSION),
            // the default is to show only 100
            "-Xmaxwarns", "100000",
            "-processorpath", join(checker),
            // Error Prone asks for these
            "-XDcompilePolicy=simple", "-XDaddTypeAnnotationsToSymbol=true", "--should-stop=ifError=FLOW",
            "-Xplugin:ErrorProne -XepAllErrorsAsWarnings " + DISABLED_CHECKS.stream()
                .map(check -> "-Xep:" + check + ":OFF")
                .collect(Collectors.joining(" ")),
            "@" + list
        ));
        if (java(args.toArray(new String[0])) != 0) {
            throw new BuildFailed("Compile failed; see the compiler error output for details.");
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

    /** Has the files with a dot in their name. */
    private void createJar(final Path dest, final Map<String, String> attributes, final Predicate<String> isIncluded)
        throws IOException {
        log("jar", "Building jar: " + dest);
        final Manifest manifest = new Manifest();
        final Attributes main = manifest.getMainAttributes();
        main.put(Attributes.Name.MANIFEST_VERSION, "1.0");
        main.putValue("Created-By", System.getProperty("java.runtime.version") + " (" + System.getProperty("java.vm.vendor") + ")");
        attributes.forEach(main::putValue);
        main.putValue("Class-Path", Stream.of(
            "groovy-all-" + groovyVersion, "miglayout-core-4.2", "miglayout-swing-4.2", "commons-io-2.22.0", "trident-1.3",
            "json-20261213", "h2-1.4.193"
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
        return start(command);
    }

    private static void execute(final String program, final String... args) throws Exception {
        final List<String> command = new ArrayList<>();
        command.add(program);
        command.addAll(Arrays.asList(args));
        if (start(command) != 0) {
            throw new BuildFailed("Failed: " + String.join(" ", command));
        }
    }

    /** @return the exit status */
    private static int start(final List<String> command) throws IOException, InterruptedException {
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

    /**
     * Adds an icon to a 64-bit Windows program. The resources of a program are a tree of type, name and language. This writes it
     * again with the icon in a new section at the end, so that nothing else has to move.
     */
    private static final class WindowsIcon {

        private static final int ICON = 3;
        private static final int ICON_GROUP = 14;
        private static final int ENGLISH = 0x409;
        private static final int SECTION_HEADER_SIZE = 40;
        private static final int SUBDIRECTORY = 0x80000000;
        private static final int READABLE_DATA = 0x40000040;

        private WindowsIcon() {}

        static byte[] add(final byte[] program, final byte[] icon) throws BuildFailed {
            final ByteBuffer exe = ByteBuffer.wrap(program).order(ByteOrder.LITTLE_ENDIAN);
            final int header = exe.getInt(0x3c);
            final int optionalHeader = header + 24;
            if (exe.getInt(header) != 0x4550 || exe.getShort(optionalHeader) != 0x20b) {
                throw new BuildFailed("Not a 64-bit Windows program");
            }
            final int sectionCount = exe.getShort(header + 6);
            final int sections = optionalHeader + exe.getShort(header + 20);
            final int sectionAlignment = exe.getInt(optionalHeader + 32);
            final int fileAlignment = exe.getInt(optionalHeader + 36);
            final int imageSize = exe.getInt(optionalHeader + 56);
            final int headersSize = exe.getInt(optionalHeader + 60);
            final int resourceEntry = optionalHeader + 112 + 2 * 8;
            final int newSection = sections + sectionCount * SECTION_HEADER_SIZE;
            if (newSection + SECTION_HEADER_SIZE > headersSize) {
                throw new BuildFailed("There is no space for another section");
            }

            // type, name, language
            final SortedMap<Integer, SortedMap<Integer, SortedMap<Integer, byte[]>>> resources = new TreeMap<>();
            final int oldAddress = exe.getInt(resourceEntry);
            if (oldAddress != 0) {
                read(exe, sections, sectionCount, oldAddress, resources);
            }
            addIcon(ByteBuffer.wrap(icon).order(ByteOrder.LITTLE_ENDIAN), resources);

            final int address = align(imageSize, sectionAlignment);
            final byte[] data = write(resources, address);
            final int offset = align(program.length, fileAlignment);
            final int size = align(data.length, fileAlignment);
            final ByteBuffer result = ByteBuffer.allocate(offset + size).order(ByteOrder.LITTLE_ENDIAN);
            result.put(program);
            put(result, offset, data);
            put(result, newSection, ".icon".getBytes(StandardCharsets.US_ASCII));
            result.putInt(newSection + 8, data.length);
            result.putInt(newSection + 12, address);
            result.putInt(newSection + 16, size);
            result.putInt(newSection + 20, offset);
            result.putInt(newSection + 36, READABLE_DATA);
            result.putShort(header + 6, (short) (sectionCount + 1));
            result.putInt(optionalHeader + 56, align(address + data.length, sectionAlignment));
            result.putInt(resourceEntry, address);
            result.putInt(resourceEntry + 4, data.length);
            return result.array();
        }

        private static void read(
            final ByteBuffer exe, final int sections, final int sectionCount, final int address,
            final SortedMap<Integer, SortedMap<Integer, SortedMap<Integer, byte[]>>> resources
        ) throws BuildFailed {
            final int start = getOffset(exe, sections, sectionCount, address);
            for (final int[] type : readDirectory(exe, start, 0)) {
                for (final int[] name : readDirectory(exe, start, type[1])) {
                    for (final int[] language : readDirectory(exe, start, name[1])) {
                        final int entry = start + language[1];
                        final byte[] data = new byte[exe.getInt(entry + 4)];
                        get(exe, getOffset(exe, sections, sectionCount, exe.getInt(entry)), data);
                        put(resources, type[0], name[0], language[0], data);
                    }
                }
            }
        }

        /** @return the number and position of the entries */
        private static List<int[]> readDirectory(final ByteBuffer exe, final int start, final int position) throws BuildFailed {
            final int directory = start + position;
            if (exe.getShort(directory + 12) != 0) {
                throw new BuildFailed("Can't read resources that have a text as name");
            }
            final List<int[]> entries = new ArrayList<>();
            for (int i = 0; i < exe.getShort(directory + 14); i++) {
                final int entry = directory + 16 + 8 * i;
                entries.add(new int[]{exe.getInt(entry), exe.getInt(entry + 4) & ~SUBDIRECTORY});
            }
            return entries;
        }

        private static int getOffset(final ByteBuffer exe, final int sections, final int sectionCount, final int address)
            throws BuildFailed {
            for (int i = 0; i < sectionCount; i++) {
                final int section = sections + i * SECTION_HEADER_SIZE;
                final int distance = address - exe.getInt(section + 12);
                if (distance >= 0 && distance < exe.getInt(section + 16)) {
                    return exe.getInt(section + 20) + distance;
                }
            }
            throw new BuildFailed("There is no section with the address " + address);
        }

        /** The file has a list of images. In a program each is a resource, and the list has their names in place of positions. */
        private static void addIcon(
            final ByteBuffer icon, final SortedMap<Integer, SortedMap<Integer, SortedMap<Integer, byte[]>>> resources
        ) {
            final int count = icon.getShort(4);
            final ByteBuffer group = ByteBuffer.allocate(6 + 14 * count).order(ByteOrder.LITTLE_ENDIAN);
            group.putShort((short) 0).putShort((short) 1).putShort((short) count);
            for (int i = 0; i < count; i++) {
                final int entry = 6 + 16 * i;
                final byte[] description = new byte[12];
                get(icon, entry, description);
                group.put(description).putShort((short) (i + 1));
                final byte[] image = new byte[icon.getInt(entry + 8)];
                get(icon, icon.getInt(entry + 12), image);
                put(resources, ICON, i + 1, ENGLISH, image);
            }
            put(resources, ICON_GROUP, 1, ENGLISH, group.array());
        }

        private static byte[] write(
            final SortedMap<Integer, SortedMap<Integer, SortedMap<Integer, byte[]>>> resources, final int address
        ) {
            // the directories of a level are together, then the descriptions of the data, then the data
            int names = 16 + 8 * resources.size();
            int languages = names;
            int entries = 0;
            int size = 0;
            for (final SortedMap<Integer, SortedMap<Integer, byte[]>> type : resources.values()) {
                languages += 16 + 8 * type.size();
                for (final SortedMap<Integer, byte[]> name : type.values()) {
                    entries += 16 + 8 * name.size();
                    for (final byte[] data : name.values()) {
                        size += 16 + align(data.length, 8);
                    }
                }
            }
            entries += languages;
            int content = entries;
            for (final SortedMap<Integer, SortedMap<Integer, byte[]>> type : resources.values()) {
                for (final SortedMap<Integer, byte[]> name : type.values()) {
                    content += 16 * name.size();
                }
            }

            final ByteBuffer out = ByteBuffer.allocate(entries + size).order(ByteOrder.LITTLE_ENDIAN);
            int typeEntry = writeDirectory(out, 0, resources.size());
            for (final Map.Entry<Integer, SortedMap<Integer, SortedMap<Integer, byte[]>>> type : resources.entrySet()) {
                out.putInt(typeEntry, type.getKey()).putInt(typeEntry + 4, names | SUBDIRECTORY);
                typeEntry += 8;
                int nameEntry = writeDirectory(out, names, type.getValue().size());
                names = nameEntry + 8 * type.getValue().size();
                for (final Map.Entry<Integer, SortedMap<Integer, byte[]>> name : type.getValue().entrySet()) {
                    out.putInt(nameEntry, name.getKey()).putInt(nameEntry + 4, languages | SUBDIRECTORY);
                    nameEntry += 8;
                    int languageEntry = writeDirectory(out, languages, name.getValue().size());
                    languages = languageEntry + 8 * name.getValue().size();
                    for (final Map.Entry<Integer, byte[]> language : name.getValue().entrySet()) {
                        final byte[] data = language.getValue();
                        out.putInt(languageEntry, language.getKey()).putInt(languageEntry + 4, entries);
                        languageEntry += 8;
                        out.putInt(entries, address + content).putInt(entries + 4, data.length);
                        entries += 16;
                        put(out, content, data);
                        content += align(data.length, 8);
                    }
                }
            }
            return out.array();
        }

        /** @return the position of the first entry */
        private static int writeDirectory(final ByteBuffer out, final int position, final int count) {
            out.putShort(position + 14, (short) count);
            return position + 16;
        }

        private static void put(
            final SortedMap<Integer, SortedMap<Integer, SortedMap<Integer, byte[]>>> resources,
            final int type, final int name, final int language, final byte[] data
        ) {
            resources.computeIfAbsent(type, key -> new TreeMap<>())
                .computeIfAbsent(name, key -> new TreeMap<>())
                .put(language, data);
        }

        private static void get(final ByteBuffer from, final int position, final byte[] to) {
            for (int i = 0; i < to.length; i++) {
                to[i] = from.get(position + i);
            }
        }

        private static void put(final ByteBuffer to, final int position, final byte[] from) {
            for (int i = 0; i < from.length; i++) {
                to.put(position + i, from[i]);
            }
        }

        private static int align(final int value, final int alignment) {
            return (value + alignment - 1) / alignment * alignment;
        }
    }
}
