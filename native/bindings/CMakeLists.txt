# saucer-bindings compiled as a single static library.
#
# The upstream CMake project builds a shared library and pins saucer 8.0.4.
# This project compiles a patched copy of the bindings against the saucer
# ver/8.2.0 submodule so the same archive can be embedded into a
# Kotlin/Native klib or linked into the JNI shared library.

set(BINDINGS_DIR "${SAUCER_KMP_BINDINGS_DIR}")
set(BINDINGS_SUPPORT_DIR "${SAUCER_KMP_ROOT}/native/bindings-support")

add_library(saucer_c STATIC
    ${BINDINGS_DIR}/src/app.cpp
    ${BINDINGS_DIR}/src/window.cpp
    ${BINDINGS_DIR}/src/webview.cpp
    ${BINDINGS_DIR}/src/url.cpp
    ${BINDINGS_DIR}/src/icon.cpp
    ${BINDINGS_DIR}/src/stash.cpp
    ${BINDINGS_DIR}/src/scheme.cpp
    ${BINDINGS_DIR}/src/permission.cpp
    ${BINDINGS_DIR}/src/navigation.cpp
    ${BINDINGS_DIR}/src/native.cpp

    ${BINDINGS_DIR}/modules/desktop/src/desktop.cpp
    ${BINDINGS_DIR}/modules/pdf/src/pdf.cpp
    ${BINDINGS_DIR}/modules/loop/src/loop.cpp
)

target_compile_features(saucer_c PRIVATE cxx_std_23)
set_target_properties(saucer_c PROPERTIES
    CXX_STANDARD 23
    CXX_STANDARD_REQUIRED ON
    CXX_EXTENSIONS OFF
)

target_include_directories(saucer_c PUBLIC
    ${BINDINGS_DIR}/include
    ${BINDINGS_DIR}/include/saucer
    ${BINDINGS_SUPPORT_DIR}/include
    ${BINDINGS_SUPPORT_DIR}/include/saucer
    ${BINDINGS_DIR}/modules/desktop/include
    ${BINDINGS_DIR}/modules/pdf/include
    ${BINDINGS_DIR}/modules/loop/include
)

target_include_directories(saucer_c PRIVATE
    ${BINDINGS_DIR}/private
    ${BINDINGS_SUPPORT_DIR}/private
    ${SAUCER_KMP_ROOT}/includes/saucer/include
    ${SAUCER_KMP_ROOT}/includes/saucer/private
    ${BINDINGS_DIR}/modules/desktop/include/saucer
    ${BINDINGS_DIR}/modules/pdf/include/saucer
    ${BINDINGS_DIR}/modules/loop/include/saucer
)

# native.cpp includes saucer's platform "stable" headers. Their platform
# dependencies are private to saucer, so bindings must pull the GTK/WebKit
# include and link flags explicitly.
if (UNIX AND NOT APPLE)
    find_package(PkgConfig REQUIRED)
    pkg_check_modules(saucer_bindings_gtk REQUIRED IMPORTED_TARGET gtk4 webkitgtk-6.0)
    target_link_libraries(saucer_c PRIVATE PkgConfig::saucer_bindings_gtk)
endif ()

# WebView2's include directory and loader library are produced by saucer's
# NuGet setup in the sibling saucer-build directory.
if (WIN32)
    file(GLOB saucer_webview2_roots "${CMAKE_BINARY_DIR}/saucer-build/nuget/packages/Microsoft.Web.WebView2.*")
    foreach (saucer_webview2_root IN LISTS saucer_webview2_roots)
        target_include_directories(saucer_c PRIVATE "${saucer_webview2_root}/build/native/include")
        file(GLOB saucer_webview2_libs "${saucer_webview2_root}/build/native/x64/WebView2LoaderStatic.lib")
        if (saucer_webview2_libs)
            target_link_libraries(saucer_c PRIVATE ${saucer_webview2_libs})
        endif ()
    endforeach ()
endif ()

# native.cpp pulls in the platform "stable" module headers, which include
# Objective-C frameworks on Apple platforms.
if (APPLE)
    set_source_files_properties(${BINDINGS_DIR}/src/native.cpp PROPERTIES LANGUAGE OBJCXX)
endif()

if (WIN32)
    target_compile_definitions(saucer_c PRIVATE NOMINMAX UNICODE _UNICODE)
endif()

target_link_libraries(saucer_c PUBLIC
    saucer::saucer
    saucer::desktop
    saucer::pdf
    saucer::loop
)
