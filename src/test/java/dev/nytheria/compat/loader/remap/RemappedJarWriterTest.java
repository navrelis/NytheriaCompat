package dev.nytheria.compat.loader.remap;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A remapped jar has to be the same file on every PC: {@link RemappedJarWriter} may not depend on the order in which the classes
 * were finished, nor on the settings of the PC.
 */
public class RemappedJarWriterTest {
    private static final Map<String, byte[]> ENTRIES = new HashMap<>();

    static {
        for (String name : List.of("META-INF/", "META-INF/MANIFEST.MF", "META-INF/a.toml", "A.class", "a/", "a/B.class", "a/I.class", "a/b.class",
            "a/i.class", "a/ä.json", "a/z.json", "a/B$1.class", "empty.txt"))
            ENTRIES.put(name, name.endsWith("/") || name.equals("empty.txt") ? new byte[0] : ("content of " + name).getBytes(StandardCharsets.UTF_8));
        ENTRIES.put("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\nTest: yes\r\n\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] write(List<String> names) {
        var out = new ByteArrayOutputStream();
        RemappedJarWriter.INSTANCE.write(out, names, ENTRIES::get);
        return out.toByteArray();
    }

    @Test
    void sameBytesForEveryEntryOrder() {
        var names = new ArrayList<>(ENTRIES.keySet());
        Collections.sort(names);
        byte[] expected = write(names);

        for (int seed = 0; seed < 20; seed++) {
            Collections.shuffle(names, new Random(seed));
            assertArrayEquals(expected, write(names));
        }
    }

    @Test
    void sameBytesForEveryCompletionOrder() throws Exception {
        byte[] expected = write(new ArrayList<>(ENTRIES.keySet()));

        for (int seed = 0; seed < 20; seed++) {
            var names = new ArrayList<>(ENTRIES.keySet());
            Collections.shuffle(names, new Random(seed));

            var finished = new ConcurrentHashMap<String, byte[]>();
            var threads = new ArrayList<Thread>();
            for (String name : names)
                threads.add(Thread.ofPlatform().start(() -> finished.put(name, ENTRIES.get(name))));
            for (Thread thread : threads)
                thread.join();

            var out = new ByteArrayOutputStream();
            RemappedJarWriter.INSTANCE.write(out, finished.keySet(), finished::get);
            assertArrayEquals(expected, out.toByteArray());
        }
    }

    @Test
    void sameBytesForEveryTimeZoneAndLocale() {
        var names = new ArrayList<>(ENTRIES.keySet());
        byte[] expected = write(names);
        TimeZone zone = TimeZone.getDefault();
        Locale locale = Locale.getDefault();

        try {
            for (String id : List.of("UTC", "Europe/Vienna", "America/Los_Angeles", "Pacific/Kiritimati", "Asia/Kolkata")) {
                for (String tag : List.of("en-US", "de-AT", "tr-TR", "ar-EG", "th-TH-u-ca-buddhist")) {
                    TimeZone.setDefault(TimeZone.getTimeZone(id));
                    Locale.setDefault(Locale.forLanguageTag(tag));
                    assertArrayEquals(expected, write(names), id + " " + tag);
                }
            }
        } finally {
            TimeZone.setDefault(zone);
            Locale.setDefault(locale);
        }
    }

    @Test
    void entriesAreStoredSortedAndWithoutMetadata(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("test.jar");
        Files.write(file, write(new ArrayList<>(ENTRIES.keySet())));

        try (var zip = new ZipFile(file.toFile())) {
            var entries = zip.stream().toList();
            assertEquals(List.of("META-INF/MANIFEST.MF", "A.class", "META-INF/", "META-INF/a.toml", "a/", "a/B$1.class", "a/B.class", "a/I.class",
                "a/b.class", "a/i.class", "a/z.json", "a/ä.json", "empty.txt"), entries.stream().map(ZipEntry::getName).toList());

            for (ZipEntry entry : entries) {
                assertEquals(ZipEntry.STORED, entry.getMethod(), entry.getName());
                assertEquals(LocalDateTime.of(1980, 2, 1, 0, 0), entry.getTimeLocal(), entry.getName());
                assertNull(entry.getExtra(), entry.getName());
                assertNull(entry.getComment(), entry.getName());
                assertArrayEquals(ENTRIES.get(entry.getName()), zip.getInputStream(entry).readAllBytes(), entry.getName());
            }
        }
    }

    @Test
    void manifestIsFoundByJarInputStream() throws IOException {
        try (var jar = new JarInputStream(new ByteArrayInputStream(write(new ArrayList<>(ENTRIES.keySet()))))) {
            assertNotNull(jar.getManifest());
            assertEquals("yes", jar.getManifest().getMainAttributes().getValue("Test"));
        }
    }

    @Test
    void aFailingEntryIsNotSwallowed() {
        var failure = new IllegalStateException("test");
        var thrown = assertThrows(IllegalStateException.class, () -> RemappedJarWriter.INSTANCE.write(new ByteArrayOutputStream(), List.of("a", "b"), name -> {
            if (name.equals("b"))
                throw failure;
            return new byte[0];
        }));
        assertEquals(failure, thrown);
        assertFalse(thrown.getSuppressed().length > 0);
    }
}
