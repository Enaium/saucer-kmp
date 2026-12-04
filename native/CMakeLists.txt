cmake_minimum_required(VERSION 4.3)

if (APPLE)
    project(saucer_kmp LANGUAGES C CXX OBJCXX)
else ()
    project(saucer_kmp LANGUAGES C CXX)
endif ()

get_filename_component(SAUCER_KMP_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/.." ABSOLUTE)

# ============================================================================
# saucer + official modules (git submodules)
# ============================================================================

foreach (submodule includes/saucer includes/bindings includes/desktop includes/pdf includes/loop)
    if (NOT EXISTS "${SAUCER_KMP_ROOT}/${submodule}/CMakeLists.txt" AND
        NOT EXISTS "${SAUCER_KMP_ROOT}/${submodule}/src")
        message(FATAL_ERROR
            "Missing submodule '${submodule}'. Run: git submodule update --init --recursive")
    endif ()
endforeach ()

set(SAUCER_KMP_BUILD_JNI OFF CACHE BOOL "Build the JNI shared library")
set(SAUCER_KMP_BUILD_STATIC ON CACHE BOOL "Merge the saucer static libraries")
set(SAUCER_KMP_JNI_SOURCE "${SAUCER_KMP_ROOT}/jni/jni_bridge.cpp" CACHE FILEPATH "")
set(SAUCER_KMP_OUTPUT_DIR "${CMAKE_BINARY_DIR}/dist" CACHE PATH "")

set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(BUILD_SHARED_LIBS OFF)

set(saucer_static ON CACHE BOOL "" FORCE)
set(saucer_install OFF CACHE BOOL "" FORCE)
set(saucer_examples OFF CACHE BOOL "" FORCE)
set(saucer_tests OFF CACHE BOOL "" FORCE)
set(saucer_no_compiler_version_check ON CACHE BOOL "" FORCE)

if (NOT TARGET saucer::saucer)
    add_subdirectory("${SAUCER_KMP_ROOT}/includes/saucer" saucer-build)
endif ()

foreach (module desktop pdf loop)
    if (NOT TARGET saucer::${module})
        add_subdirectory("${SAUCER_KMP_ROOT}/includes/${module}" module-${module}-build)
    endif ()
endforeach ()

# ----------------------------------------------------------------------------
# saucer-bindings: copy to the build tree and apply the 8.2.0 compatibility
# patch. The submodule itself is left untouched.
# ----------------------------------------------------------------------------

set(SAUCER_KMP_BINDINGS_DIR "${CMAKE_BINARY_DIR}/bindings-src")
set(SAUCER_KMP_BINDINGS_STAMP "${SAUCER_KMP_BINDINGS_DIR}/.patched")

file(COPY
    "${SAUCER_KMP_ROOT}/includes/bindings/src"
    "${SAUCER_KMP_ROOT}/includes/bindings/include"
    "${SAUCER_KMP_ROOT}/includes/bindings/private"
    "${SAUCER_KMP_ROOT}/includes/bindings/modules"
    DESTINATION "${SAUCER_KMP_BINDINGS_DIR}"
)
file(REMOVE "${SAUCER_KMP_BINDINGS_STAMP}")

find_package(Git REQUIRED)
execute_process(
    COMMAND "${GIT_EXECUTABLE}" apply -p1 "${SAUCER_KMP_ROOT}/native/patches/bindings-8.2.0.patch"
    WORKING_DIRECTORY "${SAUCER_KMP_BINDINGS_DIR}"
    RESULT_VARIABLE patch_result
    OUTPUT_VARIABLE patch_output
    ERROR_VARIABLE patch_error
)
if (NOT patch_result EQUAL 0)
    message(FATAL_ERROR "Failed to apply bindings patch:\n${patch_output}\n${patch_error}")
endif ()

set(CMAKE_ARCHIVE_OUTPUT_DIRECTORY "${SAUCER_KMP_OUTPUT_DIR}")
set(CMAKE_LIBRARY_OUTPUT_DIRECTORY "${SAUCER_KMP_OUTPUT_DIR}")
set(CMAKE_RUNTIME_OUTPUT_DIRECTORY "${SAUCER_KMP_OUTPUT_DIR}")

add_subdirectory(bindings)

# ============================================================================
# JNI shared library (JVM target)
# ============================================================================

if (SAUCER_KMP_BUILD_JNI)
    if (NOT JNI_INCLUDE_DIR)
        find_package(JNI REQUIRED)
        set(SAUCER_KMP_JNI_INCLUDES ${JNI_INCLUDE_DIRS})
    else ()
        set(SAUCER_KMP_JNI_INCLUDES ${JNI_INCLUDE_DIR})
        if (JNI_INCLUDE_DIR_PLATFORM)
            list(APPEND SAUCER_KMP_JNI_INCLUDES ${JNI_INCLUDE_DIR_PLATFORM})
        endif ()
    endif ()

    if (APPLE)
        # The JNI bridge installs the macOS global menu with AppKit.
        set_source_files_properties("${SAUCER_KMP_JNI_SOURCE}" PROPERTIES LANGUAGE OBJCXX)
    endif ()

    add_library(saucer_kmp_jni SHARED "${SAUCER_KMP_JNI_SOURCE}")
    target_include_directories(saucer_kmp_jni PRIVATE ${SAUCER_KMP_JNI_INCLUDES})
    target_link_libraries(saucer_kmp_jni PRIVATE saucer_c)

    set_target_properties(saucer_kmp_jni PROPERTIES
        OUTPUT_NAME saucer_kmp_jni
        CXX_STANDARD 20
        CXX_STANDARD_REQUIRED ON
    )

    if (WIN32)
        set_target_properties(saucer_kmp_jni PROPERTIES PREFIX "")
    endif ()
endif ()

# ============================================================================
# Single merged archive for Kotlin/Native cinterop
# ============================================================================

if (SAUCER_KMP_BUILD_STATIC)
    set(SAUCER_KMP_STATIC_LIB "${SAUCER_KMP_OUTPUT_DIR}/libsaucer_kmp.a")
    set(SAUCER_KMP_MERGE_INPUT "${CMAKE_BINARY_DIR}/merge-input.txt")

    file(GENERATE OUTPUT "${SAUCER_KMP_MERGE_INPUT}" CONTENT
        "$<TARGET_FILE:saucer_c>\n$<TARGET_FILE:saucer>\n$<TARGET_FILE:coco>\n$<TARGET_FILE:saucer-desktop>\n$<TARGET_FILE:saucer-pdf>\n$<TARGET_FILE:saucer-loop>\n"
    )

    add_custom_command(
        OUTPUT "${SAUCER_KMP_STATIC_LIB}"
        COMMAND "${CMAKE_COMMAND}"
            -DINPUT=${SAUCER_KMP_MERGE_INPUT}
            -DOUTPUT=${SAUCER_KMP_STATIC_LIB}
            -DAR=${CMAKE_AR}
            -P "${SAUCER_KMP_ROOT}/native/merge_static.cmake"
        DEPENDS saucer_c saucer coco saucer-desktop saucer-pdf saucer-loop
        COMMENT "Merging saucer static libraries"
        VERBATIM
    )

    add_custom_target(saucer_kmp_static ALL DEPENDS "${SAUCER_KMP_STATIC_LIB}")
endif ()
