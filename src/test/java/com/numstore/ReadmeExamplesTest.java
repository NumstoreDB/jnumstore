package com.numstore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The examples in README.md. Keep the two in sync. */
class ReadmeExamplesTest {
    @Test
    void quickStart(@TempDir Path dir) {
        try (Database db = Database.open(dir.resolve("data.ns"))) {
            db.execute("create temps f64");

            ByteBuffer in = ByteBuffer.allocate(3 * 8).order(ByteOrder.nativeOrder());
            in.putDouble(20.5).putDouble(21.0).putDouble(19.8);
            db.write("insert temps 0 3", in.array());

            byte[] raw = db.read("read temps[0:]");
            double[] temps = new double[raw.length / 8];
            ByteBuffer.wrap(raw).order(ByteOrder.nativeOrder()).asDoubleBuffer().get(temps);

            assertArrayEquals(new double[] {20.5, 21.0, 19.8}, temps);
            assertEquals(new Variable("temps", "f64", 3, 8), db.get("get temps"));
        }
    }

    @Test
    void transactionsAndPlans(@TempDir Path dir) {
        try (Database db = Database.open(dir.resolve("data.ns"))) {
            db.execute("create temps f64");
            byte[] batch = ByteBuffer.allocate(8)
                    .order(ByteOrder.nativeOrder())
                    .putDouble(1.0)
                    .array();

            try (Transaction txn = db.begin()) {
                txn.write("insert temps 0 1", batch);
                txn.write("insert temps 0 1", batch);
                txn.commit();
            }

            try (Plan append = db.plan("insert temps 0 1")) {
                for (int i = 0; i < 3; i++) {
                    append.write(batch);
                }
            }

            assertEquals(5, db.get("get temps").length());
        }
    }
}
