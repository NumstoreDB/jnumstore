package com.numstore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * The JNI functions in numstore_jni.
 *
 * <p>The library is found in this order:
 *
 * <ol>
 *   <li>the file named by the {@code numstore.jni.path} system property
 *   <li>{@code META-INF/native/<os>-<arch>/} in the jar, copied to a temp file
 *   <li>{@code java.library.path}
 * </ol>
 */
final class Native {
    private static final String LIB_NAME = "numstore_jni";

    static {
        load();
    }

    private Native() {}

    private static void load() {
        String override = System.getProperty("numstore.jni.path");
        if (override != null) {
            System.load(Path.of(override).toAbsolutePath().toString());
            return;
        }

        String fileName = System.mapLibraryName(LIB_NAME);
        String resource = "/META-INF/native/" + platform() + "/" + fileName;
        try (InputStream in = Native.class.getResourceAsStream(resource)) {
            if (in == null) {
                loadFromLibraryPath(resource);
                return;
            }
            String ext = fileName.substring(fileName.lastIndexOf('.'));
            Path tmp = Files.createTempFile(LIB_NAME + "-", ext);
            tmp.toFile().deleteOnExit();
            Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
            System.load(tmp.toAbsolutePath().toString());
        } catch (IOException e) {
            throw new UnsatisfiedLinkError("could not extract " + resource + ": " + e);
        }
    }

    private static void loadFromLibraryPath(String resource) {
        try {
            System.loadLibrary(LIB_NAME);
        } catch (UnsatisfiedLinkError e) {
            UnsatisfiedLinkError err = new UnsatisfiedLinkError("jnumstore has no native library for "
                    + platform() + " (looked for " + resource + " in the jar and " + LIB_NAME
                    + " on java.library.path). Set -Dnumstore.jni.path to a numstore_jni build.");
            err.initCause(e);
            throw err;
        }
    }

    /** The {@code <os>-<arch>} directory name. build.gradle uses the same names. */
    static String platform() {
        String osName = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        String archName = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
        String os = osName.contains("mac") ? "macos" : osName.contains("win") ? "windows" : "linux";
        String arch = (archName.equals("aarch64") || archName.equals("arm64")) ? "aarch64" : "x86_64";
        return os + "-" + arch;
    }

    // Lifecycle
    static native long open(String path);

    static native void close(long db);

    // Transactions
    static native long begin(long db);

    static native void commit(long db, long txn);

    static native void rollback(long db, long txn);

    // Global
    static native long[] getAllVars(long db, long txn);

    // Plans
    static native long planCreate(long db, String query);

    static native void planClose(long plan);

    static native void planExecute(long plan, long txn);

    static native long planGetVar(long plan, long txn);

    static native long planRead(long plan, long txn, byte[] dest, int offset, int len);

    static native byte[] planReadMalloc(long plan, long txn);

    static native long planWrite(long plan, long txn, byte[] src, int offset, int len);

    // Variables
    static native void varFree(long var);

    static native String varName(long var);

    static native long varLength(long var);

    static native long varTsize(long var);

    static native String varType(long var);
}
