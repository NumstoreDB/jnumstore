package org.numstore;

/**
 * A transaction from {@link Database#begin()}.
 *
 * <p>Run queries through it, then call {@link #commit()}. If you close it without a commit, it rolls back.
 *
 * <pre>{@code
 * try (Transaction txn = db.begin()) {
 *     txn.execute("create foo u32");
 *     txn.write("insert foo 0 3", bytes);
 *     txn.commit();
 * }
 * }</pre>
 */
public final class Transaction extends Queries implements AutoCloseable {
    private final Database db;
    private long handle;

    Transaction(Database db, long handle) {
        this.db = db;
        this.handle = handle;
    }

    /**
     * Commits the transaction. After this, the transaction is closed.
     *
     * @throws NumstoreException if the commit fails
     */
    public void commit() {
        long h = takeHandle();
        Native.commit(db.requireOpen(), h);
    }

    /** Rolls back the transaction. After this, the transaction is closed. */
    public void rollback() {
        long h = takeHandle();
        Native.rollback(db.requireOpen(), h);
    }

    /** Returns {@code true} until the transaction commits, rolls back or closes. */
    public boolean isOpen() {
        return handle != 0L;
    }

    @Override
    Database database() {
        return db;
    }

    @Override
    Transaction transaction() {
        return this;
    }

    long handle() {
        if (handle == 0L) {
            throw new IllegalStateException("transaction is closed");
        }
        return handle;
    }

    private long takeHandle() {
        long h = handle();
        handle = 0L;
        return h;
    }

    /** Rolls back if the transaction is still open. */
    @Override
    public void close() {
        if (handle != 0L && db.isOpen()) {
            rollback();
        }
    }
}
