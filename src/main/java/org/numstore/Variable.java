package org.numstore;

/**
 * A snapshot of a variable's metadata.
 *
 * <p>This is a copy. It does not change when the variable changes later.
 *
 * @param name the variable name
 * @param type the element type, as numstore prints it (for example {@code u32})
 * @param length the number of elements
 * @param typeSize the size of one element in bytes
 */
public record Variable(String name, String type, long length, long typeSize) {

    /** Copies the metadata out of a native variable handle, then frees the handle. */
    static Variable fromHandle(long handle) {
        try {
            return new Variable(
                    Native.varName(handle), Native.varType(handle), Native.varLength(handle), Native.varTsize(handle));
        } finally {
            Native.varFree(handle);
        }
    }

    /** The size of the whole variable in bytes ({@code length * typeSize}). */
    public long byteSize() {
        return length * typeSize;
    }
}
