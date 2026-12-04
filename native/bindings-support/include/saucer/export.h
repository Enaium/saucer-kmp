#pragma once

// saucer-bindings is compiled into a static library that is embedded into the
// Kotlin/Native cinterop klib or linked into the JNI shared library. Symbol
// visibility is irrelevant for this build.
#define SAUCER_EXPORT
#define SAUCER_DESKTOP_EXPORT
#define SAUCER_PDF_EXPORT
#define SAUCER_LOOP_EXPORT
