package com.numstore;

/**
 * One-shot queries: each method compiles a plan, runs it once and closes it.
 *
 * <p>{@link Database} and {@link Transaction} both offer these.
 */
abstract class Queries {
    abstract Database database();

    /** The transaction to run in, or {@code null} for an auto-committed one. */
    abstract Transaction transaction();

    /**
     * Runs a query that returns nothing, such as {@code create foo u32}.
     *
     * @throws NumstoreException if the query is invalid or fails
     */
    public void execute(String query) {
        try (Plan plan = database().plan(query)) {
            plan.execute(transaction());
        }
    }

    /**
     * Runs a query that returns data, such as {@code read foo[0:10]}, and returns all of it.
     *
     * @return the raw bytes, in native byte order. Empty if the query matched nothing.
     * @throws NumstoreException if the query is invalid or fails
     */
    public byte[] read(String query) {
        try (Plan plan = database().plan(query)) {
            return plan.readAll(transaction());
        }
    }

    /**
     * Runs a query that takes data, such as {@code insert foo 0 3}.
     *
     * @param data whole elements, in native byte order
     * @return the number of elements written
     * @throws NumstoreException if the query is invalid or fails
     */
    public long write(String query, byte[] data) {
        try (Plan plan = database().plan(query)) {
            return plan.write(transaction(), data);
        }
    }

    /**
     * Runs a {@code get} query, such as {@code get foo}.
     *
     * @return the variable's metadata, or {@code null} if there is none
     * @throws NumstoreException if the query is invalid or fails
     */
    public Variable get(String query) {
        try (Plan plan = database().plan(query)) {
            return plan.variable(transaction());
        }
    }
}
