#!/usr/bin/env bash
# Offline verification for AstroWeather.
#
# `./gradlew build` remains the authoritative check. This script is what you run
# when the Android SDK or the Google Maven repository is not reachable: it still
# catches the mistakes that a Kotlin/Android project fails on most often.
#
#   1. Kotlin syntax check over every source file (compiler's own parser).
#   2. Cross-file symbol consistency for code the harness cannot type-check.
#   3. Resource validation: every R.* reference resolves, every translation
#      agrees with the default strings on format arguments, XML parses.
#   4. Compile + unit-test every source file that does not touch the Android
#      framework — the whole domain, model and API layer.
#
# Usage:  tools/verify.sh [--quick]
#         --quick  skips step 4 (the JVM compile), which is the slow one.
set -uo pipefail

TOOLS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$TOOLS_DIR/.." && pwd)"
LIB_DIR="$TOOLS_DIR/lib"
BUILD_DIR="$TOOLS_DIR/build"
QUICK=0
[ "${1:-}" = "--quick" ] && QUICK=1

FAILURES=0
step()  { printf '\n\033[1m== %s\033[0m\n' "$1"; }
ok()    { printf '   \033[32mok\033[0m %s\n' "$1"; }
fail()  { printf '   \033[31mFAIL\033[0m %s\n' "$1"; FAILURES=$((FAILURES + 1)); }

if [ ! -s "$LIB_DIR/kotlin-compiler-2.0.21.jar" ] || [ ! -s "$TOOLS_DIR/astronomy.kt" ]; then
    echo "Dependencies missing — running tools/fetch-deps.sh"
    bash "$TOOLS_DIR/fetch-deps.sh" || exit 1
fi

CP="$(find "$LIB_DIR" -name '*.jar' | tr '\n' ':')"
KOTLINC=(java -Xmx2g -cp "$CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler)
mkdir -p "$BUILD_DIR"

# Strip the JAVA_TOOL_OPTIONS banner some environments print to stderr.
run_kotlinc() { "${KOTLINC[@]}" "$@" 2>&1 | grep -v '^Picked up JAVA_TOOL_OPTIONS'; }

# ---------------------------------------------------------------- syntax ----
step "Kotlin syntax"
if [ ! -f "$BUILD_DIR/syntaxcheck/SyntaxCheckKt.class" ]; then
    run_kotlinc "$TOOLS_DIR/src/SyntaxCheck.kt" -no-stdlib -cp "$CP" \
        -d "$BUILD_DIR/syntaxcheck" | grep -E '^(error|warning: unable)' && true
fi
SYNTAX_OUT="$(java -cp "$BUILD_DIR/syntaxcheck:$CP" SyntaxCheckKt \
    $(find "$ROOT_DIR/app/src" -name '*.kt') 2>&1 | grep -v '^Picked up JAVA_TOOL_OPTIONS')"
echo "$SYNTAX_OUT" | grep '^SYNTAX ERROR' && fail "syntax errors found" || ok "$(echo "$SYNTAX_OUT" | tail -1)"

# ------------------------------------------------------ cross-file symbols ---
step "Cross-file symbols"
if [ ! -f "$BUILD_DIR/symbolcheck/ProjectSymbolCheckKt.class" ]; then
    run_kotlinc "$TOOLS_DIR/src/ProjectSymbolCheck.kt" -no-stdlib -cp "$CP" \
        -d "$BUILD_DIR/symbolcheck" | grep -E ' error:' && true
fi
SYMBOL_OUT="$(java -cp "$BUILD_DIR/symbolcheck:$CP" ProjectSymbolCheckKt \
    $(find "$ROOT_DIR/app/src/main/java" -name '*.kt') 2>&1 | grep -v '^Picked up JAVA_TOOL_OPTIONS')"
if echo "$SYMBOL_OUT" | grep -qE 'checked .* 0 cross-file problem'; then
    ok "$(echo "$SYMBOL_OUT" | tail -1)"
else
    echo "$SYMBOL_OUT" | head -30
    fail "cross-file symbol problems"
fi

# ---------------------------------------------------------- kotlin idioms ----
step "Kotlin idioms"
if python3 "$TOOLS_DIR/check_kotlin_idioms.py" "$ROOT_DIR"; then
    ok "delegation imports, locale handling and translatable text are sound"
else
    fail "Kotlin idiom problems found"
fi

# ------------------------------------------------------------- resources ----
step "Resources"
if python3 "$TOOLS_DIR/check_resources.py" "$ROOT_DIR"; then
    ok "resource references and translations consistent"
else
    fail "resource problems found"
fi

if [ "$QUICK" = "1" ]; then
    step "Summary"
    [ "$FAILURES" = "0" ] && { ok "quick checks passed"; exit 0; }
    fail "$FAILURES check(s) failed"; exit 1
fi

# ------------------------------------------------- astronomy engine build ---
step "Astronomy Engine"
if [ ! -d "$BUILD_DIR/astronomy" ]; then
    run_kotlinc "$TOOLS_DIR/astronomy.kt" -no-stdlib -cp "$LIB_DIR/kotlin-stdlib-2.0.21.jar" \
        -d "$BUILD_DIR/astronomy" | grep -E '^.*error:' && fail "astronomy engine build" || ok "built"
else
    ok "cached"
fi

# ----------------------------------------------- JVM-compilable app code ----
step "JVM compile (Android-free sources)"
# The sandbox membership list is deliberate — see tools/jvm-sandbox.txt.
mapfile -t JVM_SOURCES < <(python3 "$TOOLS_DIR/expand_sandbox.py" "$ROOT_DIR")
echo "   ${#JVM_SOURCES[@]} source file(s) in the JVM sandbox"

COMPILE_OUT="$(run_kotlinc "${JVM_SOURCES[@]}" -no-stdlib \
    -cp "$CP:$BUILD_DIR/astronomy" -d "$BUILD_DIR/classes" 2>&1)"
echo "$COMPILE_OUT" | grep -E 'error:' | head -40
if echo "$COMPILE_OUT" | grep -q 'error:'; then
    fail "compilation errors"
else
    ok "compiles clean"
fi

# ------------------------------------------------------------------ tests ---
step "Unit tests"
mapfile -t TEST_CLASSES < <(
    find "$ROOT_DIR/app/src/test/java" -name '*Test.kt' |
    while read -r f; do
        pkg="$(grep -m1 '^package ' "$f" | sed 's/package //;s/[[:space:]]//g')"
        cls="$(basename "$f" .kt)"
        # Only run tests whose source made it into the sandbox.
        if [ -f "$BUILD_DIR/classes/${pkg//.//}/$cls.class" ]; then
            echo "$pkg.$cls"
        fi
    done
)
if [ "${#TEST_CLASSES[@]}" = "0" ]; then
    fail "no test classes were compiled"
else
    echo "   running ${#TEST_CLASSES[@]} test class(es)"
    if java -cp "$BUILD_DIR/classes:$BUILD_DIR/astronomy:$CP" \
        org.junit.runner.JUnitCore "${TEST_CLASSES[@]}" 2>&1 |
        grep -v '^Picked up JAVA_TOOL_OPTIONS' | tail -25 |
        tee "$BUILD_DIR/test-output.txt" | grep -qE '^OK \('; then
        ok "$(grep -E '^OK \(' "$BUILD_DIR/test-output.txt")"
    else
        cat "$BUILD_DIR/test-output.txt"
        fail "unit tests"
    fi
fi

# ---------------------------------------------------------------- summary ---
step "Summary"
if [ "$FAILURES" = "0" ]; then
    ok "all checks passed"
    exit 0
fi
fail "$FAILURES check(s) failed"
exit 1
