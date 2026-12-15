cmake_minimum_required(VERSION 3.20)

# Builds numstore_jni, the native half of jnumstore. Gradle drives this build
# (see build.gradle). It passes:
#   JNI_HEADER_DIR   - where javac -h wrote com_numstore_Native.h
#   JAVA_HOME        - the JDK whose include/ has jni.h
# Must come before project(). Without it the library only loads on the macOS
# version that built it.
set(CMAKE_OSX_DEPLOYMENT_TARGET "11.0" CACHE STRING "Minimum macOS version")

project(jnumstore LANGUAGES C CXX)

if(NOT JNI_HEADER_DIR)
    message(FATAL_ERROR "Set JNI_HEADER_DIR (run the build through ./gradlew)")
endif()

if(NOT EXISTS ${CMAKE_CURRENT_SOURCE_DIR}/numstore/CMakeLists.txt)
    message(
        FATAL_ERROR
        "numstore/ is empty. Run: git submodule update --init --recursive"
    )
endif()

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)

# Same CRT as libnumstore (see numstore/CMakeLists.txt)
if(MSVC)
    set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreadedDLL")
endif()

#####################################################################
### libnumstore, from the submodule. Only the static library is needed.
set(BUILD_APPS OFF CACHE BOOL "" FORCE)
set(BUILD_SAMPLES OFF CACHE BOOL "" FORCE)
set(BUILD_JAVA_BINDINGS OFF CACHE BOOL "" FORCE)
set(BUILD_PYNUMSTORE_BINDINGS OFF CACHE BOOL "" FORCE)
set(BUILD_RUST_BINDINGS OFF CACHE BOOL "" FORCE)
add_subdirectory(numstore EXCLUDE_FROM_ALL)

#####################################################################
### JNI headers. Only the headers are needed - the JVM loads us, so there is
### nothing to link. FindJNI wants AWT on some JDKs, so look them up directly.
if(NOT JAVA_HOME)
    set(JAVA_HOME $ENV{JAVA_HOME})
endif()
find_path(
    JNI_INCLUDE_DIR jni.h
    HINTS ${JAVA_HOME}/include
    REQUIRED
)
if(WIN32)
    set(JNI_MD_SUBDIR win32)
elseif(APPLE)
    set(JNI_MD_SUBDIR darwin)
elseif(CMAKE_SYSTEM_NAME STREQUAL "FreeBSD")
    set(JNI_MD_SUBDIR freebsd)
else()
    set(JNI_MD_SUBDIR linux)
endif()

#####################################################################
### numstore_jni
add_library(numstore_jni SHARED src/main/c/ns_jni.c)

target_include_directories(
    numstore_jni
    PRIVATE
        ${JNI_INCLUDE_DIR}
        ${JNI_INCLUDE_DIR}/${JNI_MD_SUBDIR}
        ${JNI_HEADER_DIR}
)

target_link_libraries(numstore_jni PRIVATE numstore)

# libnumstore has C++ objects in it, so link with the C++ driver to pull in
# the C++ runtime
set_target_properties(
    numstore_jni
    PROPERTIES
        LINKER_LANGUAGE CXX
        C_VISIBILITY_PRESET hidden
        # $<1:...> stops multi-config generators (MSVC, Xcode) from adding a
        # Release/ or Debug/ subdirectory
        LIBRARY_OUTPUT_DIRECTORY $<1:${CMAKE_BINARY_DIR}/native>
        RUNTIME_OUTPUT_DIRECTORY $<1:${CMAKE_BINARY_DIR}/native>
)

# Export only the JNI functions, so libnumstore's symbols cannot clash with
# other native libraries in the same JVM. (MSVC exports only JNIEXPORT already.)
#
# Linux: also put the C++ runtime inside the .so, so the jar does not depend on
# the libstdc++ version of the machine it runs on
if(APPLE)
    target_link_options(numstore_jni PRIVATE "LINKER:-exported_symbol,_Java_*")
elseif(UNIX)
    target_link_options(
        numstore_jni
        PRIVATE "LINKER:--exclude-libs,ALL" -static-libstdc++ -static-libgcc
    )
endif()
