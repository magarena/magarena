package magic.model;

import static org.junit.Assert.assertFalse;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.Test;

/** Cards are loaded by several threads, so a target picker and its superclass can be loaded at the same time. */
public class TargetPickerLoadingTest {

    private static final String[] NAMES = {
        "MagicTargetPicker", "MagicPumpTargetPicker", "MagicDestroyTargetPicker", "MagicExileTargetPicker"
    };

    @Test
    public void loadsInSeveralThreads() throws Exception {
        final List<URL> classpath = new ArrayList<>();
        for (final String path : System.getProperty("java.class.path").split(File.pathSeparator)) {
            classpath.add(new File(path).toURI().toURL());
        }
        for (int i = 0; i < 20; i++) {
            // has its own classes, which are not initialized yet
            try (URLClassLoader loader = new URLClassLoader(
                classpath.toArray(new URL[0]), ClassLoader.getPlatformClassLoader()
            )) {
                assertFalse("deadlock", isStuck(loader));
            }
        }
    }

    private static boolean isStuck(final ClassLoader loader) throws Exception {
        final CyclicBarrier start = new CyclicBarrier(NAMES.length);
        final List<FutureTask<Class<?>>> tasks = new ArrayList<>();
        for (final String name : NAMES) {
            // only the initialization is at the same time
            Class.forName("magic.model.target." + name, false, loader);
            final FutureTask<Class<?>> task = new FutureTask<>(() -> {
                start.await();
                return Class.forName("magic.model.target." + name, true, loader);
            });
            tasks.add(task);
            final Thread thread = new Thread(task);
            thread.setDaemon(true);
            thread.start();
        }
        for (final FutureTask<Class<?>> task : tasks) {
            try {
                task.get(10, TimeUnit.SECONDS);
            } catch (final TimeoutException e) {
                return true;
            }
        }
        return false;
    }
}
