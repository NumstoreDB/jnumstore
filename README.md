jnumstore
=========

Java bindings for [Numstore](https://github.com/NumstoreDB/Numstore), an
embedded ACID database for arrays. Each database is a single file that maps
variable names to typed, growable arrays, and you talk to it with a small
query language.

Java 17+. The jar ships the native library for Linux, macOS and Windows on
both x86_64 and arm64, so there is nothing else to install.

```groovy
repositories {
    maven {
        url = uri('https://maven.pkg.github.com/NumstoreDB/jnumstore')
        credentials { // GitHub Packages needs a token with read:packages
            username = findProperty('gpr.user') ?: System.getenv('GITHUB_ACTOR')
            password = findProperty('gpr.key') ?: System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    implementation 'com.numstore:jnumstore:0.1.0'
}
```

## Quick start

```java
import com.numstore.Database;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

try (Database db = Database.open("data.ns")) {
    db.execute("create temps f64");

    ByteBuffer in = ByteBuffer.allocate(3 * 8).order(ByteOrder.nativeOrder());
    in.putDouble(20.5).putDouble(21.0).putDouble(19.8);
    db.write("insert temps 0 3", in.array());

    byte[] raw = db.read("read temps[0:]");
    double[] temps = new double[raw.length / 8];
    ByteBuffer.wrap(raw).order(ByteOrder.nativeOrder()).asDoubleBuffer().get(temps);

    db.get("get temps"); // Variable[name=temps, type=f64, length=3, typeSize=8]
}
```

Data goes in and out as raw bytes in native byte order, so wrap it in a
`ByteBuffer` with `ByteOrder.nativeOrder()`. A buffer must hold whole
elements. `read` and `write` on a `Plan` count elements, not bytes.

## Queries

| Query               | Does                                     | Run it with |
|---------------------|------------------------------------------|-------------|
| `create foo u32`    | creates `foo`, an empty array of `u32`   | `execute`   |
| `delete foo`        | deletes `foo`                            | `execute`   |
| `get foo`           | returns `foo`'s name, type and length    | `get`       |
| `insert foo 10 3`   | inserts 3 elements at index 10           | `write`     |
| `write foo[0:3]`    | overwrites elements 0, 1 and 2           | `write`     |
| `read foo[0:]`      | returns every element                    | `read`      |
| `remove foo[2:4]`   | removes elements 2 and 3                 | `execute`   |

Types include `i8` to `i64`, `u8` to `u64`, `f16` to `f128` and complex
types such as `cf64`. See Numstore's [query language][ql] and
[type system][types] docs for the full syntax.

A bad query throws `NumstoreException` with Numstore's error message.

[ql]: https://github.com/NumstoreDB/Numstore/blob/main/docs/query-language.md
[types]: https://github.com/NumstoreDB/Numstore/blob/main/docs/types.md

## Transactions

Each query on a `Database` runs in its own transaction and commits right
away. To group queries, use a `Transaction`. It has the same `execute`,
`read`, `write` and `get` methods. If you close it without calling `commit`,
it rolls back.

```java
try (Transaction txn = db.begin()) {
    txn.write("insert temps 0 1", batch);
    txn.write("insert temps 0 1", batch);
    txn.commit();
}
```

## Plans

Every `execute`, `read`, `write` and `get` call compiles its query. To run
the same query many times, compile it once into a `Plan`. A plan is the
compiled query, not a saved result, so each run sees the current data.

```java
try (Plan append = db.plan("insert temps 0 1")) {
    for (byte[] batch : batches) {
        append.write(batch); // or append.write(txn, batch)
    }
}
```

Close plans and transactions before you close their `Database`. None of these
classes are thread-safe.

## Building from source

You need JDK 17+, CMake 3.20+ and a C/C++ compiler (Xcode command line tools,
GCC or Clang, or Visual Studio). Numstore is a git submodule:

```sh
git clone --recurse-submodules https://github.com/NumstoreDB/jnumstore.git
cd jnumstore
./gradlew build                  # builds numstore_jni for this machine, runs tests
./gradlew publishToMavenLocal    # installs to ~/.m2
./gradlew format                 # formats the Java sources
```

A local build only bundles the native library for the machine it runs on.
The [Publish](.github/workflows/publish.yml) workflow builds every platform
and bundles them all into one jar.

To pick up a newer Numstore, move the submodule and commit it:

```sh
git -C numstore fetch && git -C numstore checkout <commit-or-tag>
git add numstore
```

To load a native library from somewhere else, pass its path with
`-Dnumstore.jni.path=/path/to/libnumstore_jni.so`.

## Platforms

| OS      | x86_64 | arm64 | Notes                                    |
|---------|--------|-------|------------------------------------------|
| Linux   | yes    | yes   | glibc 2.35+ (Ubuntu 22.04+, Debian 12+)  |
| macOS   | yes    | yes   | macOS 11+                                |
| Windows | yes    | yes   | arm64 is tested on Java 21 only          |

## License

Apache License 2.0. See [LICENSE](LICENSE).
