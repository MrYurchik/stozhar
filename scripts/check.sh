#!/usr/bin/env bash
#
# Stozhar: local and CI quality gate.
#
# Runs ktlint, detekt, Android Lint and JVM unit tests for every module, then
# builds the debug APK. Any violation or failing test makes the script exit
# non-zero, which blocks the pull request in GitHub Actions.
#
# Usage:
#   ./scripts/check.sh [extra Gradle options...]
#
# Environment:
#   STOZHAR_TOOLS_DIR  toolchain root created by scripts/setup.sh
#                      (default: $HOME/.stozhar-dev)
#
# In GitHub Actions JAVA_HOME and ANDROID_HOME are provided by the workflow, so
# scripts/env.sh is only sourced when the environment is not already set up.

set -Eeuo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "${SCRIPT_DIR}/.." && pwd)"
cd -- "${REPO_ROOT}"

if [[ -z "${JAVA_HOME:-}" || -z "${ANDROID_HOME:-}" ]]; then
    _stozhar_env_file="${STOZHAR_TOOLS_DIR:-${HOME}/.stozhar-dev}/env.sh"
    if [[ -f "${_stozhar_env_file}" ]]; then
        # shellcheck disable=SC1091
        source "${SCRIPT_DIR}/env.sh"
    fi
    unset _stozhar_env_file
fi

if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/java" ]]; then
    echo "error: JAVA_HOME is not set to a valid JDK. Run ./scripts/setup.sh and source scripts/env.sh, or set JAVA_HOME to JDK 21." >&2
    exit 1
fi

if [[ -z "${ANDROID_HOME:-}" || ! -d "${ANDROID_HOME}" ]]; then
    echo "error: ANDROID_HOME is not set to a valid Android SDK. Run ./scripts/setup.sh and source scripts/env.sh, or set ANDROID_HOME." >&2
    exit 1
fi

if [[ ! -f "${REPO_ROOT}/local.properties" && -z "${ANDROID_SDK_ROOT:-}" ]]; then
    export ANDROID_SDK_ROOT="${ANDROID_HOME}"
fi

if ! command -v python3 >/dev/null 2>&1; then
    echo "error: python3 is required to verify guides (content/guides/tools/verify_guides.py)." >&2
    exit 1
fi

echo "==> Guide format and verbatim verification"
PYTHONDONTWRITEBYTECODE=1 python3 \
    "${REPO_ROOT}/content/guides/tools/verify_guides.py" --mode ci

echo "==> Guide verifier unit tests"
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover \
    -s "${REPO_ROOT}/content/guides/tools/tests" \
    -t "${REPO_ROOT}/content/guides/tools"

echo "==> Radio directory verification"
PYTHONDONTWRITEBYTECODE=1 python3 \
    "${REPO_ROOT}/content/radio/tools/verify_radio.py"

echo "==> Radio directory verifier unit tests"
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover \
    -s "${REPO_ROOT}/content/radio/tools/tests" \
    -t "${REPO_ROOT}/content/radio/tools"

echo "==> RAG embeddings bundle verification"
PYTHONDONTWRITEBYTECODE=1 python3 \
    "${REPO_ROOT}/content/rag/tools/build_guide_embeddings.py" --verify

echo "==> RAG embeddings tool unit tests"
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover \
    -s "${REPO_ROOT}/content/rag/tools/tests" \
    -t "${REPO_ROOT}/content/rag/tools"

echo "==> deploy-local.sh activity-filter self-test"
"${REPO_ROOT}/scripts/deploy-local.sh" --self-test

echo "==> ktlint, detekt, Android Lint, unit tests and debug APK"
echo "    JAVA_HOME=${JAVA_HOME}"
echo "    ANDROID_HOME=${ANDROID_HOME}"

# --continue reports every failing check in one run; Gradle still exits
# non-zero if any of them failed.
./gradlew --console=plain --continue \
    ktlintCheck \
    detekt \
    lintDebug \
    testDebugUnitTest \
    test \
    assembleDebug \
    "$@"

echo "==> All checks passed"
echo "    Debug APK: ${REPO_ROOT}/app/build/outputs/apk/debug/app-debug.apk"
