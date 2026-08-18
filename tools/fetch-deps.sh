#!/usr/bin/env bash
# Downloads the jars the offline verification harness needs.
#
# The harness exists because a full Android build needs the Android SDK and the
# Google Maven repository. Where those are unavailable, this fetches everything
# from Maven Central plus the Astronomy Engine source from GitHub, which is
# enough to compile and unit-test every file in the project that does not touch
# the Android framework.
set -euo pipefail

TOOLS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
LIB_DIR="$TOOLS_DIR/lib"
mkdir -p "$LIB_DIR"

KOTLIN_VERSION="2.0.21"
ASTRONOMY_VERSION="v2.1.19"
CENTRAL="https://repo1.maven.org/maven2"

fetch() {
    local path="$1"
    local name
    name="$(basename "$path")"
    if [ -s "$LIB_DIR/$name" ]; then
        echo "  have $name"
        return
    fi
    echo "  get  $name"
    curl -fsSL --retry 3 --max-time 600 -o "$LIB_DIR/$name" "$CENTRAL/$path"
}

echo "Fetching compiler and libraries into tools/lib ..."
fetch "org/jetbrains/kotlin/kotlin-compiler/$KOTLIN_VERSION/kotlin-compiler-$KOTLIN_VERSION.jar"
fetch "org/jetbrains/kotlin/kotlin-stdlib/$KOTLIN_VERSION/kotlin-stdlib-$KOTLIN_VERSION.jar"
fetch "org/jetbrains/kotlin/kotlin-reflect/$KOTLIN_VERSION/kotlin-reflect-$KOTLIN_VERSION.jar"
fetch "org/jetbrains/kotlin/kotlin-script-runtime/$KOTLIN_VERSION/kotlin-script-runtime-$KOTLIN_VERSION.jar"
fetch "org/jetbrains/kotlin/kotlin-daemon-embeddable/$KOTLIN_VERSION/kotlin-daemon-embeddable-$KOTLIN_VERSION.jar"
fetch "org/jetbrains/intellij/deps/trove4j/1.0.20200330/trove4j-1.0.20200330.jar"
fetch "org/jetbrains/annotations/23.0.0/annotations-23.0.0.jar"
fetch "org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.9.0/kotlinx-coroutines-core-jvm-1.9.0.jar"
fetch "com/squareup/moshi/moshi/1.15.1/moshi-1.15.1.jar"
fetch "com/squareup/moshi/moshi-kotlin/1.15.1/moshi-kotlin-1.15.1.jar"
fetch "com/squareup/okio/okio-jvm/3.9.0/okio-jvm-3.9.0.jar"
fetch "com/squareup/okhttp3/okhttp/4.12.0/okhttp-4.12.0.jar"
fetch "com/squareup/retrofit2/retrofit/2.11.0/retrofit-2.11.0.jar"
fetch "com/squareup/retrofit2/converter-moshi/2.11.0/converter-moshi-2.11.0.jar"
fetch "junit/junit/4.13.2/junit-4.13.2.jar"
fetch "org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar"

# Astronomy Engine (MIT) is published to JitPack, which serves no plain source
# jar; the single-file Kotlin source from the matching release tag compiles
# identically and is all the harness needs.
if [ ! -s "$TOOLS_DIR/astronomy.kt" ]; then
    echo "  get  astronomy.kt ($ASTRONOMY_VERSION)"
    curl -fsSL --retry 3 --max-time 300 -o "$TOOLS_DIR/astronomy.kt" \
        "https://raw.githubusercontent.com/cosinekitty/astronomy/$ASTRONOMY_VERSION/source/kotlin/src/main/kotlin/io/github/cosinekitty/astronomy/astronomy.kt"
else
    echo "  have astronomy.kt"
fi

echo "Done."
