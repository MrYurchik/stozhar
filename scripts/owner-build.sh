#!/usr/bin/env bash
#
# Stozhar: build an owner checkpoint APK and its handoff artifacts.
#
# Builds a signed arm64-v8a owner checkpoint APK with a persistent key stored
# outside the repository (`:app:assembleAlpha` / `ua.stozhar.app.alpha`, or
# `:benchmark-llm:assembleRelease` / `ua.stozhar.benchmark.llm` for CP-1), then writes:
#
#   survival-CP-N-<version>-<commit>.apk
#   survival-CP-N-<version>-<commit>.apk.sha256
#   changelog.md
#   owner-message.md
#
# Usage:
#   ./scripts/owner-build.sh CP-N [options]
#   ./scripts/owner-build.sh --help
#
# The first run creates a persistent PKCS12 keystore and a private properties
# file under $HOME/.stozhar-signing (outside the repository). Later runs reuse
# the same key and increase versionCode so a new APK installs over the previous
# one without losing data.
#
# Environment variables:
#   STOZHAR_TOOLS_DIR          toolchain root (default: $HOME/.stozhar-dev)
#   STOZHAR_SIGNING_DIR        external signing/state directory
#                              (default: $HOME/.stozhar-signing)
#   STOZHAR_SIGNING_PROPERTIES external keystore properties file
#                              (default: $STOZHAR_SIGNING_DIR/keystore.properties)
#   STOZHAR_SIGNING_KEYSTORE   keystore path created on the first run
#                              (default: $STOZHAR_SIGNING_DIR/stozhar-owner.jks)

set -Eeuo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "${SCRIPT_DIR}/.." && pwd)"

usage() {
    cat <<'EOF'
Usage: ./scripts/owner-build.sh CP-N [options]

Build a signed alpha APK for an owner checkpoint and generate the SHA-256
file, changelog and owner message draft.

  CP-N   checkpoint id, for example CP-0 (must match CP-<number>)

Options:
  --out <dir>         output directory (default: <repo>/build/owner/<CP-N>)
  --version-code <n>  explicit versionCode; must be higher than the previous
                      owner build (default: previous versionCode + 1)
  --since <rev>       changelog base revision (default: last owner build
                      commit, or the full history on the first build)
  --title <text>      checkpoint title for the message draft
  --allow-dirty       build even if the working tree has uncommitted changes
  -h, --help          show this help

Environment variables:
  STOZHAR_TOOLS_DIR          toolchain root (default: $HOME/.stozhar-dev)
  STOZHAR_SIGNING_DIR        external signing/state directory
                             (default: $HOME/.stozhar-signing)
  STOZHAR_SIGNING_PROPERTIES external keystore properties file
                             (default: $STOZHAR_SIGNING_DIR/keystore.properties)
  STOZHAR_SIGNING_KEYSTORE   keystore path created on the first run
                             (default: $STOZHAR_SIGNING_DIR/stozhar-owner.jks)
EOF
}

fail() {
    echo "error: $*" >&2
    exit 1
}

CP=''
OUT_DIR=''
VERSION_CODE_ARG=''
SINCE_ARG=''
TITLE_ARG=''
ALLOW_DIRTY=0

while [[ $# -gt 0 ]]; do
    case "$1" in
        -h|--help)
            usage
            exit 0
            ;;
        --out)
            [[ $# -ge 2 ]] || fail "--out requires a directory argument"
            OUT_DIR="$2"
            shift 2
            ;;
        --out=*)
            OUT_DIR="${1#--out=}"
            shift
            ;;
        --version-code)
            [[ $# -ge 2 ]] || fail "--version-code requires a number"
            VERSION_CODE_ARG="$2"
            shift 2
            ;;
        --version-code=*)
            VERSION_CODE_ARG="${1#--version-code=}"
            shift
            ;;
        --since)
            [[ $# -ge 2 ]] || fail "--since requires a revision"
            SINCE_ARG="$2"
            shift 2
            ;;
        --since=*)
            SINCE_ARG="${1#--since=}"
            shift
            ;;
        --title)
            [[ $# -ge 2 ]] || fail "--title requires text"
            TITLE_ARG="$2"
            shift 2
            ;;
        --title=*)
            TITLE_ARG="${1#--title=}"
            shift
            ;;
        --allow-dirty)
            ALLOW_DIRTY=1
            shift
            ;;
        -*)
            echo "error: unknown option: $1" >&2
            usage >&2
            exit 2
            ;;
        *)
            if [[ -n "${CP}" ]]; then
                echo "error: only one checkpoint id may be given" >&2
                usage >&2
                exit 2
            fi
            CP="$1"
            shift
            ;;
    esac
done

if [[ -z "${CP}" ]]; then
    echo "error: missing checkpoint id (for example CP-0)" >&2
    usage >&2
    exit 2
fi
if [[ ! "${CP}" =~ ^CP-[0-9]+$ ]]; then
    fail "checkpoint id must look like CP-<number>, got '${CP}'"
fi
if [[ -n "${VERSION_CODE_ARG}" && ! "${VERSION_CODE_ARG}" =~ ^[1-9][0-9]*$ ]]; then
    fail "--version-code must be a positive integer, got '${VERSION_CODE_ARG}'"
fi

cd -- "${REPO_ROOT}"

# ---------------------------------------------------------------------------
# Toolchain
# ---------------------------------------------------------------------------
if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/java" ||
    -z "${ANDROID_HOME:-}" || ! -d "${ANDROID_HOME}" ]]; then
    _stozhar_env_file="${STOZHAR_TOOLS_DIR:-${HOME}/.stozhar-dev}/env.sh"
    if [[ -f "${_stozhar_env_file}" ]]; then
        # shellcheck disable=SC1091
        source "${SCRIPT_DIR}/env.sh"
    fi
    unset _stozhar_env_file
fi

[[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]] ||
    fail "JAVA_HOME is not set to a valid JDK. Run ./scripts/setup.sh and source scripts/env.sh."
[[ -n "${ANDROID_HOME:-}" && -d "${ANDROID_HOME}" ]] ||
    fail "ANDROID_HOME is not set to a valid Android SDK. Run ./scripts/setup.sh and source scripts/env.sh."
if [[ ! -f "${REPO_ROOT}/local.properties" && -z "${ANDROID_SDK_ROOT:-}" ]]; then
    export ANDROID_SDK_ROOT="${ANDROID_HOME}"
fi
[[ -x "${REPO_ROOT}/gradlew" ]] || fail "Gradle wrapper not executable at ${REPO_ROOT}/gradlew"
for tool in git sha256sum; do
    command -v "${tool}" >/dev/null 2>&1 || fail "${tool} not found on PATH"
done

# ---------------------------------------------------------------------------
# Signing and state paths (always outside the repository)
# ---------------------------------------------------------------------------
SIGNING_DIR="$(realpath -m -- "${STOZHAR_SIGNING_DIR:-${HOME}/.stozhar-signing}")"
SIGNING_PROPERTIES="$(realpath -m -- "${STOZHAR_SIGNING_PROPERTIES:-${SIGNING_DIR}/keystore.properties}")"
SIGNING_KEYSTORE="$(realpath -m -- "${STOZHAR_SIGNING_KEYSTORE:-${SIGNING_DIR}/stozhar-owner.jks}")"
STATE_FILE="${SIGNING_DIR}/owner-build.state"

for protected_path in "${SIGNING_DIR}" "${SIGNING_PROPERTIES}" "${SIGNING_KEYSTORE}" "${STATE_FILE}"; do
    if [[ "${protected_path}" == "${REPO_ROOT}" || "${protected_path}" == "${REPO_ROOT}/"* ]]; then
        fail "signing/state path must be outside the repository: ${protected_path}"
    fi
done

if [[ -z "${OUT_DIR}" ]]; then
    OUT_DIR="${REPO_ROOT}/build/owner/${CP}"
elif [[ "${OUT_DIR}" != /* ]]; then
    OUT_DIR="${REPO_ROOT}/${OUT_DIR}"
fi
OUT_DIR="$(realpath -m -- "${OUT_DIR}")"
if [[ "${OUT_DIR}" == '/' ]]; then
    fail "refusing to use '/' as the output directory"
fi

# ---------------------------------------------------------------------------
# Git revision and cleanliness
# ---------------------------------------------------------------------------
if ! git rev-parse --git-dir >/dev/null 2>&1; then
    fail "not inside a git repository: ${REPO_ROOT}"
fi
if [[ -n "$(git status --porcelain --untracked-files=normal)" ]]; then
    if [[ "${ALLOW_DIRTY}" -eq 0 ]]; then
        fail "working tree has uncommitted changes; commit them or pass --allow-dirty"
    fi
    echo "warning: building from a dirty working tree; the APK does not match HEAD exactly" >&2
fi

COMMIT_FULL="$(git rev-parse HEAD)"
COMMIT_SHORT="$(git rev-parse --short=7 HEAD)"
BUILD_ISO="$(date -u +%Y-%m-%dT%H:%M:%SZ)"

case "${CP}" in
    CP-0) DEFAULT_TITLE='First build' ;;
    CP-1) DEFAULT_TITLE='AI test' ;;
    CP-2) DEFAULT_TITLE='Alpha-1' ;;
    CP-3) DEFAULT_TITLE='Shelters' ;;
    CP-4) DEFAULT_TITLE='Alpha-2' ;;
    CP-5) DEFAULT_TITLE='Alpha-3' ;;
    CP-6) DEFAULT_TITLE='Release candidate' ;;
    *) DEFAULT_TITLE="${CP}" ;;
esac
CP_TITLE="${TITLE_ARG:-${DEFAULT_TITLE}}"

# ---------------------------------------------------------------------------
# Previous owner build state
# ---------------------------------------------------------------------------
LAST_VERSION_CODE=0
LAST_COMMIT=''
if [[ -f "${STATE_FILE}" ]]; then
    while IFS='=' read -r state_key state_value; do
        case "${state_key}" in
            version_code)
                if [[ "${state_value}" =~ ^[0-9]+$ ]]; then
                    LAST_VERSION_CODE="${state_value}"
                fi
                ;;
            last_commit)
                LAST_COMMIT="${state_value}"
                ;;
            *)
                ;;
        esac
    done < "${STATE_FILE}"
fi

if [[ -n "${VERSION_CODE_ARG}" ]]; then
    VERSION_CODE="${VERSION_CODE_ARG}"
    if ((VERSION_CODE <= LAST_VERSION_CODE)); then
        fail "--version-code ${VERSION_CODE} must be higher than the previous owner build (${LAST_VERSION_CODE})"
    fi
else
    VERSION_CODE=$((LAST_VERSION_CODE + 1))
fi

# ---------------------------------------------------------------------------
# Persistent external signing key
# ---------------------------------------------------------------------------
ensure_parent_dir() {
    local dir="$1"
    if [[ ! -d "${dir}" ]]; then
        mkdir -p -- "${dir}"
        if [[ "${dir}" == "${SIGNING_DIR}" ]]; then
            chmod 700 -- "${dir}"
        fi
    fi
}

generate_password() {
    if command -v openssl >/dev/null 2>&1; then
        openssl rand -hex 24
    else
        od -An -N24 -tx1 /dev/urandom | tr -d ' \n'
    fi
}

ensure_parent_dir "${SIGNING_DIR}"
ensure_parent_dir "$(dirname -- "${SIGNING_PROPERTIES}")"
ensure_parent_dir "$(dirname -- "${SIGNING_KEYSTORE}")"

if [[ -f "${SIGNING_PROPERTIES}" ]]; then
    for required_key in storeFile storePassword keyAlias keyPassword; do
        if ! grep -q "^${required_key}=" "${SIGNING_PROPERTIES}"; then
            fail "signing properties ${SIGNING_PROPERTIES} is missing ${required_key}"
        fi
    done
    CONFIGURED_STORE_FILE="$(sed -n 's/^storeFile=//p' "${SIGNING_PROPERTIES}" | sed -n '1p' | tr -d '\r')"
    if [[ -z "${CONFIGURED_STORE_FILE}" ]]; then
        fail "signing properties ${SIGNING_PROPERTIES} has an empty storeFile"
    fi
    if [[ "${CONFIGURED_STORE_FILE}" != /* ]]; then
        CONFIGURED_STORE_FILE="$(dirname -- "${SIGNING_PROPERTIES}")/${CONFIGURED_STORE_FILE}"
    fi
    if [[ ! -f "${CONFIGURED_STORE_FILE}" ]]; then
        fail "keystore not found at ${CONFIGURED_STORE_FILE} (configured in ${SIGNING_PROPERTIES}); refusing to replace the persistent key"
    fi
    echo "==> Reusing persistent signing key from ${SIGNING_PROPERTIES}"
else
    if [[ -e "${SIGNING_KEYSTORE}" ]]; then
        fail "keystore exists at ${SIGNING_KEYSTORE} but ${SIGNING_PROPERTIES} is missing; restore the properties file instead of generating a new key"
    fi
    command -v keytool >/dev/null 2>&1 || fail "keytool not found on PATH (set JAVA_HOME to a JDK)"
    echo "==> Creating persistent owner signing key at ${SIGNING_KEYSTORE} (outside the repository)"
    KEYSTORE_PASSWORD="$(generate_password)"
    "${JAVA_HOME}/bin/keytool" -genkeypair \
        -keystore "${SIGNING_KEYSTORE}" \
        -storetype PKCS12 \
        -alias stozhar-owner \
        -keyalg RSA \
        -keysize 4096 \
        -validity 10000 \
        -dname "CN=Stozhar Owner Build, OU=Stozhar, O=Stozhar, C=UA" \
        -storepass "${KEYSTORE_PASSWORD}" \
        -keypass "${KEYSTORE_PASSWORD}" \
        -noprompt >/dev/null
    chmod 600 -- "${SIGNING_KEYSTORE}"
    (
        umask 077
        cat > "${SIGNING_PROPERTIES}" <<EOF
# Stozhar owner signing configuration (generated by scripts/owner-build.sh).
# Lives outside the repository; never commit this file or the keystore.
storeFile=${SIGNING_KEYSTORE}
storePassword=${KEYSTORE_PASSWORD}
keyAlias=stozhar-owner
keyPassword=${KEYSTORE_PASSWORD}
storeType=PKCS12
EOF
    )
    chmod 600 -- "${SIGNING_PROPERTIES}"
    unset KEYSTORE_PASSWORD
fi
export STOZHAR_SIGNING_PROPERTIES="${SIGNING_PROPERTIES}"

# ---------------------------------------------------------------------------
# Build
# ---------------------------------------------------------------------------
mkdir -p -- "${OUT_DIR}"
rm -f -- \
    "${OUT_DIR}/changelog.md" \
    "${OUT_DIR}/owner-message.md" \
    "${OUT_DIR}/build.log" \
    "${OUT_DIR}/apksigner-verify.txt" \
    "${OUT_DIR}/survival-${CP}-"*.apk \
    "${OUT_DIR}/survival-${CP}-"*.apk.sha256

if [[ "${CP}" == 'CP-1' ]]; then
    APK_LABEL='benchmark'
    GRADLE_TASK=':benchmark-llm:assembleRelease'
    BUILT_APK="${REPO_ROOT}/benchmark-llm/build/outputs/apk/release/benchmark-llm-release.apk"
    EXPECTED_PACKAGE='ua.stozhar.benchmark.llm'
else
    APK_LABEL='alpha'
    GRADLE_TASK=':app:assembleAlpha'
    BUILT_APK="${REPO_ROOT}/app/build/outputs/apk/alpha/app-alpha.apk"
    EXPECTED_PACKAGE='ua.stozhar.app.alpha'
fi

echo "==> Building ${APK_LABEL} APK (${CP}, ${GRADLE_TASK}, versionCode ${VERSION_CODE}, commit ${COMMIT_SHORT})"
set +e
./gradlew --console=plain "${GRADLE_TASK}" \
    -Pstozhar.versionCode="${VERSION_CODE}" \
    2>&1 | tee "${OUT_DIR}/build.log"
build_rc="${PIPESTATUS[0]}"
set -e
if [[ "${build_rc}" -ne 0 ]]; then
    fail "Gradle ${GRADLE_TASK} failed (exit ${build_rc}); see ${OUT_DIR}/build.log"
fi

if [[ ! -s "${BUILT_APK}" ]]; then
    fail "${APK_LABEL} APK not found at ${BUILT_APK}"
fi

# ---------------------------------------------------------------------------
# Inspect the built APK
# ---------------------------------------------------------------------------
AAPT2=''
for candidate in "${ANDROID_HOME}"/build-tools/*/aapt2; do
    if [[ -x "${candidate}" ]]; then
        if [[ -z "${AAPT2}" || "${candidate}" > "${AAPT2}" ]]; then
            AAPT2="${candidate}"
        fi
    fi
done
[[ -n "${AAPT2}" ]] || fail "aapt2 not found under ${ANDROID_HOME}/build-tools"

PACKAGE_LINE="$("${AAPT2}" dump badging "${BUILT_APK}" 2>/dev/null | grep '^package:' | sed -n '1p' | tr -d '\r')"
if [[ -z "${PACKAGE_LINE}" ]]; then
    fail "could not read package metadata from ${BUILT_APK}"
fi
case "${PACKAGE_LINE}" in
    *"name='${EXPECTED_PACKAGE}'"*) ;;
    *) fail "${APK_LABEL} APK has unexpected package: ${PACKAGE_LINE}" ;;
esac
VERSION_NAME="$(printf '%s\n' "${PACKAGE_LINE}" | sed -n "s/.*versionName='\([^']*\)'.*/\1/p")"
ACTUAL_VERSION_CODE="$(printf '%s\n' "${PACKAGE_LINE}" | sed -n "s/.*versionCode='\([0-9]*\)'.*/\1/p")"
[[ -n "${VERSION_NAME}" ]] || fail "could not determine versionName from ${BUILT_APK}"
[[ -n "${ACTUAL_VERSION_CODE}" ]] || fail "could not determine versionCode from ${BUILT_APK}"
if [[ "${ACTUAL_VERSION_CODE}" != "${VERSION_CODE}" ]]; then
    fail "built APK versionCode ${ACTUAL_VERSION_CODE} does not match requested ${VERSION_CODE}"
fi

APKSIGNER="$(dirname -- "${AAPT2}")/apksigner"
if [[ -x "${APKSIGNER}" ]]; then
    if ! "${APKSIGNER}" verify --verbose --print-certs "${BUILT_APK}" \
        > "${OUT_DIR}/apksigner-verify.txt" 2>&1; then
        cat "${OUT_DIR}/apksigner-verify.txt" >&2
        fail "APK signature verification failed"
    fi
else
    echo "warning: apksigner not found next to aapt2; skipping signature verification" >&2
fi

APK_NAME="survival-${CP}-${VERSION_NAME}-${COMMIT_SHORT}.apk"
cp -f -- "${BUILT_APK}" "${OUT_DIR}/${APK_NAME}"
APK_SHA256="$(sha256sum "${OUT_DIR}/${APK_NAME}" | cut -d' ' -f1)"
printf '%s  %s\n' "${APK_SHA256}" "${APK_NAME}" > "${OUT_DIR}/${APK_NAME}.sha256"

# ---------------------------------------------------------------------------
# Changelog
# ---------------------------------------------------------------------------
SINCE_REF=''
if [[ -n "${SINCE_ARG}" ]]; then
    if ! git rev-parse --verify --quiet "${SINCE_ARG}^{commit}" >/dev/null; then
        fail "unknown --since revision: ${SINCE_ARG}"
    fi
    SINCE_REF="${SINCE_ARG}"
elif [[ -n "${LAST_COMMIT}" ]] &&
    git cat-file -e "${LAST_COMMIT}^{commit}" 2>/dev/null &&
    git merge-base --is-ancestor "${LAST_COMMIT}" HEAD 2>/dev/null; then
    SINCE_REF="${LAST_COMMIT}"
fi

if [[ -n "${SINCE_REF}" ]]; then
    CHANGES="$(git log --pretty=format:'- %h %s' --no-merges "${SINCE_REF}..HEAD")"
else
    CHANGES="$(git log --pretty=format:'- %h %s' --no-merges HEAD)"
fi
if [[ -z "${CHANGES}" ]]; then
    if [[ -n "${SINCE_REF}" ]]; then
        CHANGES="- No new commits since ${SINCE_REF:0:7}."
    else
        CHANGES='- No commits found.'
    fi
fi

{
    echo "# Changelog: ${CP} ${VERSION_NAME} (${ACTUAL_VERSION_CODE})"
    echo
    echo "- Checkpoint: ${CP}"
    echo "- APK: ${APK_NAME}"
    echo "- SHA-256: ${APK_SHA256}"
    echo "- Version: ${VERSION_NAME} (versionCode ${ACTUAL_VERSION_CODE})"
    echo "- Commit: ${COMMIT_FULL}"
    echo "- Built: ${BUILD_ISO}"
    if [[ -n "${SINCE_REF}" ]]; then
        echo "- Changes since: ${SINCE_REF}"
    else
        echo "- Changes since: initial commit"
    fi
    if [[ "${ALLOW_DIRTY}" -eq 1 ]]; then
        echo "- Working tree: dirty (--allow-dirty)"
    fi
    echo
    echo "## Changes"
    echo
    printf '%s\n' "${CHANGES}"
} > "${OUT_DIR}/changelog.md"

# ---------------------------------------------------------------------------
# Owner message draft (English template from AGENTS.md)
# ---------------------------------------------------------------------------
{
    echo "${CP}: ${CP_TITLE}. Your test is needed."
    echo "APK: ${APK_NAME}"
    echo "Version: ${VERSION_NAME} (versionCode ${ACTUAL_VERSION_CODE}), commit ${COMMIT_SHORT}"
    echo "SHA-256: ${APK_SHA256}"
    echo
    echo "What's new:"
    printf '%s\n' "${CHANGES}"
    echo
    echo "What to check (up to 7 items):"
    echo '1. <action> -> <expected result>'
    echo
    echo 'Extra download size: <size>'
    echo 'Known issues: <none or list>'
    echo 'Blocks: <tasks or "nothing">'
    echo
    echo 'Reply: OK or a description of the issue, optionally with a screenshot.'
} > "${OUT_DIR}/owner-message.md"

# ---------------------------------------------------------------------------
# Remember this build for the next versionCode and changelog range
# ---------------------------------------------------------------------------
(
    umask 077
    {
        echo "version_code=${ACTUAL_VERSION_CODE}"
        echo "last_commit=${COMMIT_FULL}"
    } > "${STATE_FILE}"
)

echo
echo "Owner build complete"
echo "  APK:            ${OUT_DIR}/${APK_NAME}"
echo "  SHA-256:        ${APK_SHA256}"
echo "  Version:        ${VERSION_NAME} (versionCode ${ACTUAL_VERSION_CODE}), commit ${COMMIT_SHORT}"
echo "  Changelog:      ${OUT_DIR}/changelog.md"
echo "  Message draft:  ${OUT_DIR}/owner-message.md"
echo "  Signing config: ${SIGNING_PROPERTIES} (outside the repository)"
