package com.termux.api.apis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Victorious Framework regression tests for {@link MediaScannerAPI#walkDirectories}.
 */
public class MediaScannerWalkTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static List<String> walk(File... roots) {
        List<String> seen = new ArrayList<>();
        String[] paths = new String[roots.length];
        for (int i = 0; i < roots.length; i++) paths[i] = roots[i].getPath();
        MediaScannerAPI.walkDirectories(paths, entries -> seen.addAll(Arrays.asList(entries)));
        return seen;
    }

    private File file(File dir, String name) throws IOException {
        File f = new File(dir, name);
        assertTrue(f.createNewFile());
        return f;
    }

    private File dir(File parent, String name) {
        File d = new File(parent, name);
        assertTrue(d.mkdirs());
        return d;
    }

    @Test
    public void reportsEveryEntryOfANestedTree() throws IOException {
        File root = tmp.newFolder("root");
        file(root, "a.mp3");
        File sub = dir(root, "sub");
        file(sub, "b.mp3");
        dir(sub, "deeper");
        file(new File(sub, "deeper"), "c.mp3");

        List<String> seen = walk(root);

        // root: [a.mp3, sub]; sub: [b.mp3, deeper]; deeper: [c.mp3]
        assertEquals(seen.toString(), 5, seen.size());
        assertTrue(seen.contains(new File(root, "a.mp3").getPath()));
        assertTrue(seen.contains(new File(sub, "b.mp3").getPath()));
        assertTrue(seen.contains(new File(new File(sub, "deeper"), "c.mp3").getPath()));
    }

    @Test(timeout = 10_000)
    public void terminatesOnSymlinkCycle() throws IOException {
        File root = tmp.newFolder("root");
        File a = dir(root, "a");
        file(a, "song.mp3");
        try {
            // a/loop -> root, so a naive walk would descend root/a/loop/a/loop/... forever.
            Files.createSymbolicLink(new File(a, "loop").toPath(), root.toPath());
        } catch (UnsupportedOperationException | IOException e) {
            Assume.assumeNoException("symlinks not supported here", e);
        }

        List<String> seen = walk(root);

        // root: [a]; a: [song.mp3, loop]; the loop target is already visited and is not walked again.
        assertEquals(seen.toString(), 3, seen.size());
        assertEquals(1, seen.stream().filter(p -> p.endsWith("song.mp3")).count());
    }

    @Test
    public void directoryReachableTwiceIsWalkedOnce() throws IOException {
        File root = tmp.newFolder("root");
        File real = dir(root, "real");
        file(real, "x.mp3");
        try {
            Files.createSymbolicLink(new File(root, "alias").toPath(), real.toPath());
        } catch (UnsupportedOperationException | IOException e) {
            Assume.assumeNoException("symlinks not supported here", e);
        }

        List<String> seen = walk(root);

        assertEquals(seen.toString(), 1, seen.stream().filter(p -> p.endsWith("x.mp3")).count());
    }

    @Test
    public void unreadableDirectoryDoesNotEndTheWalk() throws IOException {
        File root = tmp.newFolder("root");
        // Entries are walked in sorted order and sub directories are popped last-in-first-out, so
        // "z_locked" is popped BEFORE "a_open". The old loop stopped as soon as it popped a directory
        // it could not read, which silently dropped "a_open" and everything below it.
        File open = dir(root, "a_open");
        File locked = dir(root, "z_locked");
        file(open, "after.mp3");
        file(locked, "hidden.mp3");

        boolean changed = locked.setReadable(false, false);
        // Root (e.g. in some containers) can read everything, so the scenario cannot be created.
        Assume.assumeTrue("cannot make a directory unreadable here", changed && !locked.canRead());
        try {
            List<String> seen = walk(root);
            assertTrue(seen.toString(), seen.contains(new File(open, "after.mp3").getPath()));
        } finally {
            //noinspection ResultOfMethodCallIgnored
            locked.setReadable(true, false);
        }
    }

    @Test
    public void plainFileRootProducesNoDirectoryEntries() throws IOException {
        File f = tmp.newFile("single.mp3");
        assertTrue(walk(f).isEmpty());
    }

    @Test
    public void missingRootIsIgnored() {
        assertTrue(walk(new File(tmp.getRoot(), "does-not-exist")).isEmpty());
    }

}
