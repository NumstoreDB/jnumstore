package com.numstore;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * An open numstore database file.
 *
 * <pre>{@code
 * try (Database db = Database.open("data.ns")) {
 *     db.execute("create foo u32");
 *     db.write("insert foo 0 3", bytes);
 *     byte[] all = db.read("read foo[0:]");
 * }
 * }</pre>
 *
 * <p>Queries run in their own auto-committed transaction unless you run them through a {@link Transaction}
 * from {@link #begin()}. Instances are not thread-safe.
 */
public final class Database extends Queries implements AutoCloseable {
    private long handle;

    private Database(long handle) {
        this.handle = handle;
    }

    /**
     * Opens a database, and creates it if it does not exist.
     *
     * @throws NumstoreException if the file cannot be opened
     */
    public static Database open(String path) {
        Objects.requireNonNull(path, "path");
        return new Database(Native.open(path));
    }

    /** Same as {@link #open(String)}. */
    public static Database open(Path path) {
        Objects.requireNonNull(path, "path");
        return open(path.toString());
    }

    /**
     * Starts a transaction. Close it, or call {@link Transaction#commit()} or {@link Transaction#rollback()}, before
     * you close the database.
     */
    public Transaction begin() {
        return new Transaction(this, Native.begin(requireOpen()));
    }

    /**
     * Compiles a query into a {@link Plan} you can run many times.
     *
     * @throws NumstoreException if the query is invalid
     */
    public Plan plan(String query) {
        Objects.requireNonNull(query, "query");
        return new Plan(this, Native.planCreate(requireOpen(), query));
    }

    /** Returns the metadata of every variable in the database. */
    public List<Variable> variables() {
        long[] handles = Native.getAllVars(requireOpen(), 0L);
        List<Variable> out = new ArrayList<>(handles.length);
        int i = 0;
        try {
            for (; i < handles.length; i++) {
                out.add(Variable.fromHandle(handles[i]));
            }
        } finally {
            // Free whatever is left if a copy failed
            for (int j = i + 1; j < handles.length; j++) {
                Native.varFree(handles[j]);
            }
        }
        return out;
    }

    /** Returns {@code true} until {@link #close()} is called. */
    public boolean isOpen() {
        return handle != 0L;
    }

    @Override
    Database database() {
        return this;
    }

    @Override
    Transaction transaction() {
        return null;
    }

    long requireOpen() {
        if (handle == 0L) {
            throw new IllegalStateException("database is closed");
        }
        return handle;
    }

    /** Closes the database. Calling it again does nothing. */
    @Override
    public void close() {
        if (handle != 0L) {
            long h = handle;
            handle = 0L;
            Native.close(h);
        }
    }
}
