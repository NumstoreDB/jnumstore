package org.numstore;

/**
 * A compiled query from {@link Database#plan(String)}.
 *
 * <p>A plan is the compiled query, not a snapshot of its result. Each run sees the current data. Close plans before
 * you close their database.
 *
 * <p>Each method takes an optional {@link Transaction}. Pass {@code null}, or use the overload without one, to run in
 * an auto-committed transaction.
 *
 * <p>Data goes in and out as raw bytes in native byte order. Buffers must hold whole elements.
 */
public final class Plan implements AutoCloseable {
    private final Database db;
    private long handle;

    Plan(Database db, long handle) {
        this.db = db;
        this.handle = handle;
    }

    /** Runs a query that returns nothing, such as {@code create foo u32} or {@code remove foo[0:2]}. */
    public void execute(Transaction txn) {
        Native.planExecute(requireOpen(), txnHandle(txn));
    }

    /** Same as {@code execute(null)}. */
    public void execute() {
        execute(null);
    }

    /**
     * Returns the metadata of the variable the query names.
     *
     * @return the metadata, or {@code null} if there is none
     */
    public Variable variable(Transaction txn) {
        long h = Native.planGetVar(requireOpen(), txnHandle(txn));
        return h == 0L ? null : Variable.fromHandle(h);
    }

    /** Same as {@code variable(null)}. */
    public Variable variable() {
        return variable(null);
    }

    /**
     * Reads into {@code dest[offset, offset + len)}.
     *
     * @return the number of elements read (not bytes)
     */
    public long read(Transaction txn, byte[] dest, int offset, int len) {
        checkBounds(dest, offset, len);
        return Native.planRead(requireOpen(), txnHandle(txn), dest, offset, len);
    }

    /**
     * Reads into all of {@code dest}.
     *
     * @return the number of elements read (not bytes)
     */
    public long read(Transaction txn, byte[] dest) {
        return read(txn, dest, 0, dest.length);
    }

    /** Same as {@code read(null, dest)}. */
    public long read(byte[] dest) {
        return read(null, dest);
    }

    /** Reads the whole result. Returns an empty array if the query matched nothing. */
    public byte[] readAll(Transaction txn) {
        return Native.planReadMalloc(requireOpen(), txnHandle(txn));
    }

    /** Same as {@code readAll(null)}. */
    public byte[] readAll() {
        return readAll(null);
    }

    /**
     * Writes {@code src[offset, offset + len)}, for a query such as {@code insert foo 0 3} or {@code write foo[0:3]}.
     *
     * @return the number of elements written (not bytes)
     */
    public long write(Transaction txn, byte[] src, int offset, int len) {
        checkBounds(src, offset, len);
        return Native.planWrite(requireOpen(), txnHandle(txn), src, offset, len);
    }

    /**
     * Writes all of {@code src}.
     *
     * @return the number of elements written (not bytes)
     */
    public long write(Transaction txn, byte[] src) {
        return write(txn, src, 0, src.length);
    }

    /** Same as {@code write(null, src)}. */
    public long write(byte[] src) {
        return write(null, src);
    }

    private long requireOpen() {
        if (handle == 0L) {
            throw new IllegalStateException("plan is closed");
        }
        if (!db.isOpen()) {
            throw new IllegalStateException("the database this plan belongs to is closed");
        }
        return handle;
    }

    private static long txnHandle(Transaction txn) {
        return txn == null ? 0L : txn.handle();
    }

    private static void checkBounds(byte[] buf, int offset, int len) {
        if (buf == null) {
            throw new NullPointerException("buffer");
        }
        if (offset < 0 || len < 0 || offset > buf.length - len) {
            throw new IndexOutOfBoundsException("offset " + offset + ", length " + len + ", buffer " + buf.length);
        }
    }

    /** Closes the plan. Calling it again does nothing. */
    @Override
    public void close() {
        if (handle != 0L) {
            long h = handle;
            handle = 0L;
            // Closing the database already freed it
            if (db.isOpen()) {
                Native.planClose(h);
            }
        }
    }
}
