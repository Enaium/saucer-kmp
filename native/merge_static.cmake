# Merges all static archives produced by the CMake build into one archive.
#
# Kotlin/Native cinterop accepts a single -staticLibrary per cinterop, so the
# saucer C bindings and their transitive C++ dependencies have to become one
# archive. INPUT is a newline-separated list of archive paths.

file(STRINGS "${INPUT}" ARCHIVES)
list(FILTER ARCHIVES EXCLUDE REGEX "^$")

if (APPLE)
    find_program(LIBTOOL libtool REQUIRED)
    execute_process(
        COMMAND "${LIBTOOL}" -static -o "${OUTPUT}" ${ARCHIVES}
        RESULT_VARIABLE result
        OUTPUT_VARIABLE out
        ERROR_VARIABLE err
    )
elseif (MSVC)
    find_program(MSVC_LIB lib REQUIRED)
    execute_process(
        COMMAND "${MSVC_LIB}" "/OUT:${OUTPUT}" ${ARCHIVES}
        RESULT_VARIABLE result
        OUTPUT_VARIABLE out
        ERROR_VARIABLE err
    )
else ()
    set(mri "CREATE ${OUTPUT}\n")
    foreach (archive IN LISTS ARCHIVES)
        string(APPEND mri "ADDLIB ${archive}\n")
    endforeach ()
    string(APPEND mri "SAVE\nEND\n")

    set(mri_file "${OUTPUT}.mri")
    file(WRITE "${mri_file}" "${mri}")

    execute_process(
        COMMAND "${AR}" -M
        INPUT_FILE "${mri_file}"
        RESULT_VARIABLE result
        OUTPUT_VARIABLE out
        ERROR_VARIABLE err
    )
    file(REMOVE "${mri_file}")
endif ()

if (NOT result EQUAL 0)
    message(FATAL_ERROR "Failed to merge ${OUTPUT}: ${out}\n${err}")
endif ()

message(STATUS "Merged static archive: ${OUTPUT}")
