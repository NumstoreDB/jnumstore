package org.numstore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DatabaseTest {
    @TempDir
    Path dir;

    Database db;

    @BeforeEach
    void open() {
        db = Database.open(dir.resolve("test.ns"));
    }

    @AfterEach
    void close() {
        db.close();
    }

    static byte[] u32(int... values) {
        ByteBuffer b = ByteBuffer.allocate(values.length * 4).order(ByteOrder.nativeOrder());
        for (int v : values) {
            b.putInt(v);
        }
        return b.array();
    }

    /** A u32 variable holding [0, 1, 2, 3, 4, 5]. */
    void createFoo() {
        db.execute("create foo u32");
        db.write("insert foo 0 6", u32(0, 1, 2, 3, 4, 5));
    }

    ////////////////////////////// Database

    @Test
    void newDatabaseIsEmpty() {
        assertTrue(db.isOpen());
        assertTrue(db.variables().isEmpty());
    }

    @Test
    void closeIsIdempotentAndBlocksUse() {
        db.close();
        db.close();
        assertFalse(db.isOpen());
        assertThrows(IllegalStateException.class, () -> db.execute("create foo u32"));
        assertThrows(IllegalStateException.class, db::begin);
        assertThrows(IllegalStateException.class, db::variables);
    }

    @Test
    void dataSurvivesReopen() {
        createFoo();
        db.close();
        db = Database.open(dir.resolve("test.ns"));
        assertArrayEquals(u32(0, 1, 2, 3, 4, 5), db.read("read foo[0:]"));
    }

    @Test
    void variablesListsEveryVariable() {
        db.execute("create foo u32");
        db.execute("create bar f64");
        List<String> names =
                db.variables().stream().map(Variable::name).sorted().toList();
        assertEquals(List.of("bar", "foo"), names);
    }

    ////////////////////////////// Queries

    @Test
    void readWriteRoundTrip() {
        createFoo();
        assertArrayEquals(u32(0, 1, 2, 3, 4, 5), db.read("read foo[0:]"));
        assertArrayEquals(u32(1, 2), db.read("read foo[1:3]"));
        assertEquals(0, db.read("read foo[6:]").length);
    }

    @Test
    void writeOverwritesInPlace() {
        createFoo();
        assertEquals(2, db.write("write foo[0:2]", u32(9, 8)));
        assertArrayEquals(u32(9, 8, 2, 3, 4, 5), db.read("read foo[0:]"));
    }

    @Test
    void removeDeletesElements() {
        createFoo();
        db.execute("remove foo[0:2]");
        assertArrayEquals(u32(2, 3, 4, 5), db.read("read foo[0:]"));
    }

    @Test
    void deleteRemovesVariable() {
        createFoo();
        db.execute("delete foo");
        assertTrue(db.variables().isEmpty());
    }

    @Test
    void getReturnsMetadata() {
        createFoo();
        Variable v = db.get("get foo");
        assertEquals(new Variable("foo", "u32", 6, 4), v);
        assertEquals(24, v.byteSize());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "garbage", "create foo", "create foo notatype", "read foo[0:"})
    void invalidQueryThrows(String query) {
        assertThrows(NumstoreException.class, () -> db.plan(query));
    }

    @Test
    void missingVariableThrowsWithName() {
        NumstoreException e = assertThrows(NumstoreException.class, () -> db.read("read nope[0:]"));
        assertTrue(e.getMessage().contains("nope"), e.getMessage());
    }

    @Test
    void partialElementWriteThrows() {
        db.execute("create foo u32");
        assertThrows(NumstoreException.class, () -> db.write("insert foo 0 1", new byte[3]));
    }

    ////////////////////////////// Plans

    @Test
    void planRunsManyTimesAndSeesNewData() {
        createFoo();
        try (Plan plan = db.plan("read foo[0:]")) {
            assertEquals(24, plan.readAll().length);
            db.write("insert foo 6 2", u32(6, 7));
            assertEquals(32, plan.readAll().length);
        }
    }

    @Test
    void planReadIntoBufferReturnsElementCount() {
        createFoo();
        try (Plan plan = db.plan("read foo[0:]")) {
            byte[] buf = new byte[64];
            assertEquals(6, plan.read(buf));
            assertArrayEquals(u32(0, 1, 2, 3, 4, 5), Arrays.copyOf(buf, 24));

            byte[] off = new byte[28];
            assertEquals(6, plan.read(null, off, 4, 24));
            assertArrayEquals(u32(0, 1, 2, 3, 4, 5), Arrays.copyOfRange(off, 4, 28));
        }
    }

    @Test
    void planBoundsAreChecked() {
        createFoo();
        try (Plan plan = db.plan("read foo[0:]")) {
            byte[] buf = new byte[8];
            assertThrows(IndexOutOfBoundsException.class, () -> plan.read(null, buf, -1, 4));
            assertThrows(IndexOutOfBoundsException.class, () -> plan.read(null, buf, 4, 8));
            assertThrows(NullPointerException.class, () -> plan.read(null));
        }
    }

    @Test
    void planVariableReturnsMetadata() {
        createFoo();
        try (Plan plan = db.plan("get foo")) {
            assertEquals("foo", plan.variable().name());
        }
    }

    @Test
    void closedPlanThrows() {
        Plan plan = db.plan("create foo u32");
        plan.close();
        plan.close();
        assertThrows(IllegalStateException.class, plan::execute);
    }

    @Test
    void planOutlivingDatabaseCanStillClose() {
        Plan plan = db.plan("create foo u32");
        db.close();
        assertThrows(IllegalStateException.class, plan::execute);
        plan.close();
    }

    ////////////////////////////// Transactions

    @Test
    void commitKeepsChanges() {
        try (Transaction txn = db.begin()) {
            txn.execute("create foo u32");
            txn.write("insert foo 0 2", u32(1, 2));
            assertArrayEquals(u32(1, 2), txn.read("read foo[0:]"));
            txn.commit();
            assertFalse(txn.isOpen());
        }
        assertArrayEquals(u32(1, 2), db.read("read foo[0:]"));
    }

    @Test
    void closeWithoutCommitRollsBack() {
        try (Transaction txn = db.begin()) {
            txn.execute("create foo u32");
        }
        assertTrue(db.variables().isEmpty());
        assertThrows(NumstoreException.class, () -> db.get("get foo"));
    }

    @Test
    void explicitRollbackDiscardsChanges() {
        createFoo();
        Transaction txn = db.begin();
        txn.execute("remove foo[0:6]");
        txn.rollback();
        assertArrayEquals(u32(0, 1, 2, 3, 4, 5), db.read("read foo[0:]"));
    }

    @Test
    void finishedTransactionThrows() {
        Transaction txn = db.begin();
        txn.commit();
        assertThrows(IllegalStateException.class, txn::commit);
        assertThrows(IllegalStateException.class, txn::rollback);
        assertThrows(IllegalStateException.class, () -> txn.execute("create foo u32"));
        txn.close();
    }
}
