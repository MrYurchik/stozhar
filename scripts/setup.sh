#!/usr/bin/env bash
#
# Stozhar: reproducible development environment setup.
#
# Installs pinned versions of the JDK, Android SDK command-line tools,
# platform-tools, platform, build-tools, NDK, CMake, emulator and an x86_64
# system image into a self-contained directory, creates an AVD and verifies
# that the emulator boots (headless, cold boot).
#
# Target platform: Linux x86_64 with KVM (/dev/kvm) for the boot check.
#
# Usage:
#   ./scripts/setup.sh                 install everything and verify emulator boot
#   ./scripts/setup.sh --no-boot       install and configure, skip the boot check
#   ./scripts/setup.sh --verify-boot   only boot the existing AVD and verify it
#   ./scripts/setup.sh --help
#
# Environment variables:
#   STOZHAR_TOOLS_DIR       toolchain root (default: $HOME/.stozhar-dev)
#   STOZHAR_RECREATE_AVD    set to 1 to recreate the AVD (default: 0)
#   STOZHAR_BOOT_TIMEOUT    emulator boot timeout in seconds (default: 900)
#
# After setup, run `source scripts/env.sh` in your shell (or CI step) to get
# JAVA_HOME, ANDROID_HOME and PATH configured for the pinned toolchain.

set -Eeuo pipefail
IFS=$'\n\t'

# ---------------------------------------------------------------------------
# Pinned toolchain versions
# ---------------------------------------------------------------------------
# Bump a pin only deliberately; every pin is asserted after installation so
# the environment cannot silently drift.
JDK_VERSION='21.0.13.1+2'
JDK_DIR_NAME="jdk-${JDK_VERSION}"
JDK_URL='https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz'
JDK_SHA256='bb8a93f9ae6e7a693b2b721e85dbeff26ae1a77447985a8d7afcdd9c7cf6222e'

CMDLINE_TOOLS_VERSION='24.0'
CMDLINE_TOOLS_URL='https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip'
CMDLINE_TOOLS_SHA256='c71a5ad028f8cd0ed744b0876beb0007f93d082a7ba3e215685bb2b6420da9d3'

PLATFORM_TOOLS_VERSION='37.0.3'
EMULATOR_VERSION='37.3.10'
PLATFORM_VERSION='android-37.2'
PLATFORM_REVISION='2.0.0'
BUILD_TOOLS_VERSION='37.0.0'
NDK_VERSION='30.0.16248370'
CMAKE_VERSION='3.31.6'

SYSTEM_IMAGE_PACKAGE='system-images/android-37.2/default/x86_64'
SYSTEM_IMAGE_PACKAGE_ID='system-images;android-37.2;default;x86_64'
SYSTEM_IMAGE_REVISION='8.0.0'

AVD_NAME='stozhar_api37'
AVD_DEVICE='pixel_7'

MIN_FREE_DISK_MB=$((12 * 1024))
DEFAULT_BOOT_TIMEOUT=900

# ---------------------------------------------------------------------------
# Paths and defaults
# ---------------------------------------------------------------------------
SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "${SCRIPT_DIR}/.." && pwd)"

STOZHAR_TOOLS_DIR="${STOZHAR_TOOLS_DIR:-${HOME}/.stozhar-dev}"
mkdir -p "${STOZHAR_TOOLS_DIR}"
STOZHAR_TOOLS_DIR="$(cd -- "${STOZHAR_TOOLS_DIR}" && pwd)"
export STOZHAR_TOOLS_DIR

JDK_DIR="${STOZHAR_TOOLS_DIR}/${JDK_DIR_NAME}"
ANDROID_HOME="${STOZHAR_TOOLS_DIR}/android-sdk"
ANDROID_USER_HOME="${STOZHAR_TOOLS_DIR}/android-user"
ANDROID_AVD_HOME="${STOZHAR_TOOLS_DIR}/avd"
ANDROID_CMDLINE_TOOLS_DIR="${ANDROID_HOME}/cmdline-tools/${CMDLINE_TOOLS_VERSION}"
ANDROID_CLI="${ANDROID_CMDLINE_TOOLS_DIR}/bin/android"
AVDMANAGER="${ANDROID_CMDLINE_TOOLS_DIR}/bin/avdmanager"
ANDROID_ADB="${ANDROID_HOME}/platform-tools/adb"
ANDROID_EMULATOR="${ANDROID_HOME}/emulator/emulator"
DOWNLOADS_DIR="${STOZHAR_TOOLS_DIR}/downloads"
LOGS_DIR="${STOZHAR_TOOLS_DIR}/logs"
ENV_FILE="${STOZHAR_TOOLS_DIR}/env.sh"

RECREATE_AVD="${STOZHAR_RECREATE_AVD:-0}"
BOOT_TIMEOUT="${STOZHAR_BOOT_TIMEOUT:-${DEFAULT_BOOT_TIMEOUT}}"
RUN_BOOT_CHECK=1
VERIFY_BOOT_ONLY=0
EMU_PID=""
EMU_SERIAL=""

# ---------------------------------------------------------------------------
# Logging and helpers
# ---------------------------------------------------------------------------
info() { printf '\033[1;34m[setup]\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m[setup] warning:\033[0m %s\n' "$*" >&2; }
die() { printf '\033[1;31m[setup] error:\033[0m %s\n' "$*" >&2; exit 1; }

usage() {
    awk 'NR == 1 { next } /^#/ { sub(/^# ?/, ""); print; next } { exit }' "${BASH_SOURCE[0]}"
}

cleanup() {
    local rc=$?
    if [[ -n "${EMU_PID}" ]] && kill -0 "${EMU_PID}" 2>/dev/null; then
        if [[ -x "${ANDROID_ADB}" && -n "${EMU_SERIAL}" ]]; then
            "${ANDROID_ADB}" -s "${EMU_SERIAL}" emu kill >/dev/null 2>&1 || true
        fi
        for _ in 1 2 3 4 5; do
            kill -0 "${EMU_PID}" 2>/dev/null || break
            sleep 1
        done
        if kill -0 "${EMU_PID}" 2>/dev/null; then
            kill -9 "${EMU_PID}" 2>/dev/null || true
        fi
    fi
    return "${rc}"
}
trap cleanup EXIT

sha256_of() {
    sha256sum "$1" | awk '{print $1}'
}

download_verified() {
    local url="$1" dest="$2" expected="$3"
    local partial="${dest}.part"

    if [[ -f "${dest}" ]]; then
        if [[ "$(sha256_of "${dest}")" == "${expected}" ]]; then
            info "Using cached $(basename "${dest}")"
            return 0
        fi
        warn "Checksum mismatch for cached $(basename "${dest}"); downloading again"
        command rm -f "${dest}"
    fi

    info "Downloading $(basename "${dest}")"
    curl -fL --retry 5 --retry-delay 2 --connect-timeout 30 --progress-bar \
        -o "${partial}" "${url}"
    local actual
    actual="$(sha256_of "${partial}")"
    if [[ "${actual}" != "${expected}" ]]; then
        command rm -f "${partial}"
        die "SHA-256 mismatch for $(basename "${dest}"): expected ${expected}, got ${actual}"
    fi
    mv "${partial}" "${dest}"
}

# Set or append key=value in an INI file without leaving duplicates.
set_ini_value() {
    local file="$1" key="$2" value="$3" tmp="${1}.tmp"
    grep -v "^${key}=" "${file}" > "${tmp}" || true
    printf '%s=%s\n' "${key}" "${value}" >> "${tmp}"
    mv "${tmp}" "${file}"
}

assert_contains() {
    local file="$1" needle="$2" description="$3"
    grep -q -- "${needle}" "${file}" || die "Pin verification failed: ${description} (expected '${needle}' in ${file})"
}

# ---------------------------------------------------------------------------
# Preflight checks
# ---------------------------------------------------------------------------
preflight() {
    info "Checking host prerequisites"
    [[ "$(uname -s)" == "Linux" ]] || die "Unsupported OS: $(uname -s). This script supports Linux x86_64 only."
    [[ "$(uname -m)" == "x86_64" ]] || die "Unsupported architecture: $(uname -m). This script supports Linux x86_64 only."

    local tool
    for tool in curl tar unzip sha256sum awk grep sed df; do
        command -v "${tool}" >/dev/null 2>&1 || die "Missing required host tool: ${tool}"
    done

    local avail_mb
    avail_mb="$(df -Pk "${STOZHAR_TOOLS_DIR}" | awk 'NR==2 {print $4}')"
    if (( avail_mb < MIN_FREE_DISK_MB )); then
        die "Not enough free disk space under ${STOZHAR_TOOLS_DIR}: ${avail_mb} MB available, about ${MIN_FREE_DISK_MB} MB required."
    fi

    if (( RUN_BOOT_CHECK )); then
        if [[ ! -e /dev/kvm ]]; then
            die "KVM is not available (/dev/kvm missing). The x86_64 emulator boot check needs hardware virtualization; enable KVM or run with --no-boot."
        fi
        if [[ ! -r /dev/kvm || ! -w /dev/kvm ]]; then
            die "KVM is not accessible (/dev/kvm is not readable/writable by $(id -un)). Add the user to the 'kvm' group or run with --no-boot."
        fi
    fi

    info "Host: $(uname -srm)"
    info "Toolchain root: ${STOZHAR_TOOLS_DIR}"
}

# ---------------------------------------------------------------------------
# JDK
# ---------------------------------------------------------------------------
install_jdk() {
    if [[ -x "${JDK_DIR}/bin/java" ]]; then
        info "JDK ${JDK_VERSION} already installed at ${JDK_DIR}"
    else
        mkdir -p "${DOWNLOADS_DIR}" "${STOZHAR_TOOLS_DIR}/tmp"
        local archive="${DOWNLOADS_DIR}/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz"
        download_verified "${JDK_URL}" "${archive}" "${JDK_SHA256}"

        info "Installing JDK ${JDK_VERSION}"
        local tmp
        tmp="$(mktemp -d "${STOZHAR_TOOLS_DIR}/tmp/jdk.XXXXXX")"
        tar -xzf "${archive}" -C "${tmp}"
        [[ -d "${tmp}/${JDK_DIR_NAME}" ]] || die "Unexpected JDK archive layout (missing ${JDK_DIR_NAME}/)"
        mv "${tmp}/${JDK_DIR_NAME}" "${JDK_DIR}"
        rmdir "${tmp}"
    fi

    local version_output
    version_output="$("${JDK_DIR}/bin/java" -version 2>&1 | head -n 1)"
    [[ "${version_output}" == *"\"${JDK_VERSION%+*}\""* ]] \
        || die "JDK pin verification failed: expected ${JDK_VERSION}, got: ${version_output}"
    info "JDK: ${version_output}"
}

# ---------------------------------------------------------------------------
# Android SDK command-line tools
# ---------------------------------------------------------------------------
install_cmdline_tools() {
    if [[ -x "${ANDROID_CLI}" ]]; then
        info "Android command-line tools ${CMDLINE_TOOLS_VERSION} already installed"
    else
        mkdir -p "${DOWNLOADS_DIR}" "${ANDROID_HOME}/cmdline-tools" "${STOZHAR_TOOLS_DIR}/tmp"
        local archive="${DOWNLOADS_DIR}/commandlinetools-linux-17093898_latest.zip"
        download_verified "${CMDLINE_TOOLS_URL}" "${archive}" "${CMDLINE_TOOLS_SHA256}"

        info "Installing Android command-line tools ${CMDLINE_TOOLS_VERSION}"
        local tmp
        tmp="$(mktemp -d "${STOZHAR_TOOLS_DIR}/tmp/cmdline-tools.XXXXXX")"
        unzip -q "${archive}" -d "${tmp}"
        [[ -x "${tmp}/cmdline-tools/bin/android" ]] || die "Unexpected command-line tools archive layout"
        mv "${tmp}/cmdline-tools" "${ANDROID_CMDLINE_TOOLS_DIR}"
        rmdir "${tmp}"
    fi

    assert_contains "${ANDROID_CMDLINE_TOOLS_DIR}/source.properties" "Pkg.Revision=${CMDLINE_TOOLS_VERSION}" \
        "Android command-line tools revision ${CMDLINE_TOOLS_VERSION}"
    info "Android command-line tools: ${CMDLINE_TOOLS_VERSION}"
}

# Run the Android CLI's sdk installer with licenses accepted non-interactively.
android_sdk_install() {
    local rc
    # `yes` gets SIGPIPE once the CLI closes stdin; capture only the CLI's status.
    set +o pipefail
    yes | "${ANDROID_CLI}" --no-metrics --sdk="${ANDROID_HOME}" sdk install "$@"
    rc=${PIPESTATUS[1]}
    set -o pipefail
    (( rc == 0 )) || die "Android SDK package installation failed (exit ${rc})"
}

install_android_sdk_packages() {
    mkdir -p "${ANDROID_HOME}" "${ANDROID_USER_HOME}" "${ANDROID_AVD_HOME}" "${LOGS_DIR}"

    info "Installing pinned Android SDK packages (network download on first run)"
    android_sdk_install \
        "platform-tools@${PLATFORM_TOOLS_VERSION}" \
        "emulator@${EMULATOR_VERSION}" \
        "platforms/${PLATFORM_VERSION}@${PLATFORM_REVISION}" \
        "build-tools/${BUILD_TOOLS_VERSION}@${BUILD_TOOLS_VERSION}" \
        "ndk/${NDK_VERSION}@${NDK_VERSION}" \
        "cmake/${CMAKE_VERSION}@${CMAKE_VERSION}" \
        "${SYSTEM_IMAGE_PACKAGE}@${SYSTEM_IMAGE_REVISION}"

    verify_android_sdk_pins
}

verify_android_sdk_pins() {
    info "Verifying pinned Android SDK package versions"

    local adb_out emulator_out cmake_out
    [[ -x "${ANDROID_ADB}" ]] || die "platform-tools missing: ${ANDROID_ADB}"
    adb_out="$("${ANDROID_ADB}" --version 2>&1)"
    [[ "${adb_out}" == *"Version ${PLATFORM_TOOLS_VERSION}"* ]] \
        || die "platform-tools pin verification failed (expected ${PLATFORM_TOOLS_VERSION}): ${adb_out}"

    [[ -x "${ANDROID_EMULATOR}" ]] || die "emulator missing: ${ANDROID_EMULATOR}"
    emulator_out="$("${ANDROID_EMULATOR}" -version 2>&1 | head -n 3)"
    [[ "${emulator_out}" == *"${EMULATOR_VERSION}"* ]] \
        || die "emulator pin verification failed (expected ${EMULATOR_VERSION}): ${emulator_out}"

    [[ -f "${ANDROID_HOME}/platforms/${PLATFORM_VERSION}/android.jar" ]] \
        || die "platform ${PLATFORM_VERSION} missing"
    [[ -f "${ANDROID_HOME}/platforms/${PLATFORM_VERSION}/source.properties" ]] \
        && assert_contains "${ANDROID_HOME}/platforms/${PLATFORM_VERSION}/source.properties" \
            "AndroidVersion.ApiLevel=37" "platform ${PLATFORM_VERSION} API level"

    assert_contains "${ANDROID_HOME}/build-tools/${BUILD_TOOLS_VERSION}/source.properties" \
        "Pkg.Revision=${BUILD_TOOLS_VERSION}" "build-tools ${BUILD_TOOLS_VERSION}"

    assert_contains "${ANDROID_HOME}/ndk/${NDK_VERSION}/source.properties" \
        "Pkg.Revision = ${NDK_VERSION}" "NDK ${NDK_VERSION}"

    cmake_out="$("${ANDROID_HOME}/cmake/${CMAKE_VERSION}/bin/cmake" --version 2>&1 | head -n 1)"
    [[ "${cmake_out}" == *"${CMAKE_VERSION}"* ]] \
        || die "CMake pin verification failed (expected ${CMAKE_VERSION}): ${cmake_out}"

    [[ -f "${ANDROID_HOME}/${SYSTEM_IMAGE_PACKAGE_ID//;/\/}/system.img" ]] \
        || die "system image ${SYSTEM_IMAGE_PACKAGE_ID} missing"

    local installed
    installed="$("${ANDROID_CLI}" --no-metrics --sdk="${ANDROID_HOME}" sdk list 2>/dev/null)"
    for expected in \
        "platform-tools" \
        "emulator" \
        "platforms/${PLATFORM_VERSION}" \
        "build-tools/${BUILD_TOOLS_VERSION}" \
        "ndk/${NDK_VERSION}" \
        "cmake/${CMAKE_VERSION}" \
        "system-images/"; do
        grep -q -- "${expected}" <<<"${installed}" || die "Android SDK package missing after install: ${expected}"
    done

    info "Android SDK: platform ${PLATFORM_VERSION}, build-tools ${BUILD_TOOLS_VERSION}, NDK ${NDK_VERSION}, CMake ${CMAKE_VERSION}, emulator ${EMULATOR_VERSION}, platform-tools ${PLATFORM_TOOLS_VERSION}"
}

# ---------------------------------------------------------------------------
# AVD
# ---------------------------------------------------------------------------
create_avd() {
    local avd_dir="${ANDROID_AVD_HOME}/${AVD_NAME}.avd"
    local avd_ini="${ANDROID_AVD_HOME}/${AVD_NAME}.ini"

    if [[ -f "${avd_ini}" && -d "${avd_dir}" && "${RECREATE_AVD}" != "1" ]]; then
        info "AVD '${AVD_NAME}' already exists (set STOZHAR_RECREATE_AVD=1 to recreate)"
        return 0
    fi
    if [[ -f "${avd_ini}" || -d "${avd_dir}" ]]; then
        info "Recreating AVD '${AVD_NAME}'"
        echo no | "${AVDMANAGER}" delete avd -n "${AVD_NAME}" >/dev/null 2>&1 || true
        # Only ever remove this AVD's own directory and descriptor.
        [[ "${avd_dir}" == "${ANDROID_AVD_HOME}/"*.avd ]] || die "Refusing to remove unexpected AVD path: ${avd_dir}"
        command rm -rf "${avd_dir}"
        command rm -f "${avd_ini}"
    fi

    mkdir -p "${ANDROID_AVD_HOME}"
    info "Creating AVD '${AVD_NAME}' (device ${AVD_DEVICE}, image ${SYSTEM_IMAGE_PACKAGE_ID})"
    local rc
    set +o pipefail
    echo no | "${AVDMANAGER}" create avd \
        --name "${AVD_NAME}" \
        --package "${SYSTEM_IMAGE_PACKAGE_ID}" \
        --device "${AVD_DEVICE}" \
        --force
    rc=${PIPESTATUS[1]}
    set -o pipefail
    (( rc == 0 )) || die "avdmanager failed to create AVD '${AVD_NAME}'"

    [[ -f "${avd_dir}/config.ini" ]] || die "AVD created but config.ini is missing at ${avd_dir}"

    # Fixed, headless-friendly hardware properties for reproducible tests.
    set_ini_value "${avd_dir}/config.ini" "hw.keyboard" "yes"
    set_ini_value "${avd_dir}/config.ini" "hw.gpu.enabled" "yes"
    set_ini_value "${avd_dir}/config.ini" "hw.gpu.mode" "swiftshader_indirect"
    set_ini_value "${avd_dir}/config.ini" "hw.ramSize" "2048"
    set_ini_value "${avd_dir}/config.ini" "vm.heapSize" "256"
    set_ini_value "${avd_dir}/config.ini" "disk.dataPartition.size" "6G"
    info "AVD '${AVD_NAME}' ready at ${avd_dir}"
}

# ---------------------------------------------------------------------------
# Emulator boot verification
# ---------------------------------------------------------------------------
pick_emulator_port() {
    local p
    for p in 5554 5556 5558 5560 5562 5564 5566 5568; do
        if "${ANDROID_ADB}" devices 2>/dev/null | grep -q "emulator-${p}[[:space:]]"; then
            continue
        fi
        if (exec 3<>"/dev/tcp/127.0.0.1/${p}") 2>/dev/null; then
            exec 3>&- 3<&-
            continue
        fi
        echo "${p}"
        return 0
    done
    return 1
}

verify_emulator_boot() {
    [[ -x "${ANDROID_EMULATOR}" ]] || die "Emulator not installed; run ./scripts/setup.sh first."
    [[ -f "${ANDROID_AVD_HOME}/${AVD_NAME}.ini" ]] || die "AVD '${AVD_NAME}' not found; run ./scripts/setup.sh first."

    local port
    port="$(pick_emulator_port)" || die "No free emulator port in range 5554-5568"
    EMU_SERIAL="emulator-${port}"
    local log="${LOGS_DIR}/emulator-boot.log"
    mkdir -p "${LOGS_DIR}"

    info "Starting emulator '${AVD_NAME}' headless on port ${port} (cold boot)"
    "${ANDROID_EMULATOR}" \
        -avd "${AVD_NAME}" \
        -port "${port}" \
        -no-window \
        -no-audio \
        -no-boot-anim \
        -no-snapshot \
        -gpu swiftshader_indirect \
        -no-metrics \
        >"${log}" 2>&1 &
    EMU_PID=$!

    local deadline=$((SECONDS + BOOT_TIMEOUT))
    local last_report=${SECONDS}
    local booted=0

    info "Waiting for boot (timeout ${BOOT_TIMEOUT}s, log ${log})"
    while (( SECONDS < deadline )); do
        if ! kill -0 "${EMU_PID}" 2>/dev/null; then
            warn "Emulator process exited before boot completed. Last log lines:"
            tail -n 40 "${log}" >&2 || true
            EMU_PID=""
            die "Emulator failed to start"
        fi

        local boot_completed
        boot_completed="$("${ANDROID_ADB}" -s "${EMU_SERIAL}" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' | head -n 1 || true)"
        if [[ "${boot_completed}" == "1" ]]; then
            booted=1
            break
        fi

        if (( SECONDS - last_report >= 15 )); then
            local bootanim
            bootanim="$("${ANDROID_ADB}" -s "${EMU_SERIAL}" shell getprop init.svc.bootanim 2>/dev/null | tr -d '\r' | head -n 1 || true)"
            info "Still booting... ($((SECONDS))s elapsed, bootanim=${bootanim:-unknown})"
            last_report=${SECONDS}
        fi
        sleep 3
    done

    if (( ! booted )); then
        warn "Emulator did not finish booting within ${BOOT_TIMEOUT}s. Last log lines:"
        tail -n 40 "${log}" >&2 || true
        die "Emulator boot check failed; see ${log}"
    fi

    # Confirm the package manager is up, not just the boot flag.
    local pm_ok=0
    local i
    for i in $(seq 1 30); do
        local pm_path
        pm_path="$("${ANDROID_ADB}" -s "${EMU_SERIAL}" shell pm path android 2>/dev/null | tr -d '\r' | head -n 1 || true)"
        if [[ "${pm_path}" == package:* ]]; then
            pm_ok=1
            break
        fi
        sleep 2
    done
    (( pm_ok )) || die "System booted but package manager did not become ready"

    local release sdk abi
    release="$("${ANDROID_ADB}" -s "${EMU_SERIAL}" shell getprop ro.build.version.release 2>/dev/null | tr -d '\r' | head -n 1 || true)"
    sdk="$("${ANDROID_ADB}" -s "${EMU_SERIAL}" shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r' | head -n 1 || true)"
    abi="$("${ANDROID_ADB}" -s "${EMU_SERIAL}" shell getprop ro.product.cpu.abi 2>/dev/null | tr -d '\r' | head -n 1 || true)"
    [[ "${sdk}" == "37" ]] || die "Unexpected emulator API level: '${sdk}' (expected 37)"
    [[ "${abi}" == "x86_64" ]] || die "Unexpected emulator ABI: '${abi}' (expected x86_64)"
    info "Emulator booted: Android ${release} (API ${sdk}, ${abi}) in $((SECONDS))s"

    info "Stopping emulator"
    "${ANDROID_ADB}" -s "${EMU_SERIAL}" emu kill >/dev/null 2>&1 || true
    for i in $(seq 1 30); do
        kill -0 "${EMU_PID}" 2>/dev/null || break
        sleep 1
    done
    if kill -0 "${EMU_PID}" 2>/dev/null; then
        kill "${EMU_PID}" 2>/dev/null || true
        sleep 1
    fi
    if kill -0 "${EMU_PID}" 2>/dev/null; then
        kill -9 "${EMU_PID}" 2>/dev/null || true
    fi
    wait "${EMU_PID}" 2>/dev/null || true
    EMU_PID=""
    EMU_SERIAL=""
}

# ---------------------------------------------------------------------------
# Project integration files
# ---------------------------------------------------------------------------
write_env_file() {
    info "Writing environment file ${ENV_FILE}"
    cat > "${ENV_FILE}" <<EOF
# Generated by scripts/setup.sh. Do not edit by hand.
# Pinned Stozhar development toolchain (JDK ${JDK_VERSION}, Android SDK ${PLATFORM_VERSION}).
export STOZHAR_TOOLS_DIR="${STOZHAR_TOOLS_DIR}"
export JAVA_HOME="${JDK_DIR}"
export ANDROID_HOME="${ANDROID_HOME}"
export ANDROID_SDK_ROOT="${ANDROID_HOME}"
export ANDROID_USER_HOME="${ANDROID_USER_HOME}"
export ANDROID_EMULATOR_HOME="${ANDROID_USER_HOME}"
export ANDROID_AVD_HOME="${ANDROID_AVD_HOME}"
export PATH="\${JAVA_HOME}/bin:\${ANDROID_HOME}/platform-tools:\${ANDROID_HOME}/emulator:\${ANDROID_HOME}/cmdline-tools/${CMDLINE_TOOLS_VERSION}/bin:\${ANDROID_HOME}/cmake/${CMAKE_VERSION}/bin:\${PATH}"
EOF

    cat > "${STOZHAR_TOOLS_DIR}/VERSIONS" <<EOF
jdk=${JDK_VERSION}
cmdline-tools=${CMDLINE_TOOLS_VERSION}
platform-tools=${PLATFORM_TOOLS_VERSION}
emulator=${EMULATOR_VERSION}
platform=${PLATFORM_VERSION}@${PLATFORM_REVISION}
build-tools=${BUILD_TOOLS_VERSION}
ndk=${NDK_VERSION}
cmake=${CMAKE_VERSION}
system-image=${SYSTEM_IMAGE_PACKAGE_ID}@${SYSTEM_IMAGE_REVISION}
avd=${AVD_NAME}
EOF
}

write_local_properties() {
    local file="${REPO_ROOT}/local.properties"
    local desired="sdk.dir=${ANDROID_HOME}"
    if [[ -f "${file}" ]] && [[ "$(cat "${file}")" == "${desired}" ]]; then
        info "local.properties already points to ${ANDROID_HOME}"
    else
        info "Writing ${file}"
        printf '%s\n' "${desired}" > "${file}"
    fi
}

print_summary() {
    local boot_note="verified (cold headless boot)"
    if (( ! RUN_BOOT_CHECK )); then
        boot_note="skipped (--no-boot)"
    fi

    cat <<EOF

Stozhar development environment is ready.

  Toolchain root : ${STOZHAR_TOOLS_DIR}
  JDK            : ${JDK_VERSION} (Eclipse Temurin)
  Android SDK    : ${PLATFORM_VERSION} (rev ${PLATFORM_REVISION})
  Build-Tools    : ${BUILD_TOOLS_VERSION}
  Platform-Tools : ${PLATFORM_TOOLS_VERSION}
  NDK            : ${NDK_VERSION}
  CMake          : ${CMAKE_VERSION}
  Emulator       : ${EMULATOR_VERSION}
  System image   : ${SYSTEM_IMAGE_PACKAGE_ID} (rev ${SYSTEM_IMAGE_REVISION})
  AVD            : ${AVD_NAME} (${AVD_DEVICE}, x86_64)
  Emulator boot  : ${boot_note}

Next steps:
  source scripts/env.sh
  emulator -avd ${AVD_NAME} &    # or: scripts/setup.sh --verify-boot
EOF
}

# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------
parse_args() {
    while (( $# > 0 )); do
        case "$1" in
            -h|--help)
                usage
                exit 0
                ;;
            --no-boot)
                RUN_BOOT_CHECK=0
                ;;
            --verify-boot)
                VERIFY_BOOT_ONLY=1
                RUN_BOOT_CHECK=1
                ;;
            *)
                die "Unknown option: $1 (see --help)"
                ;;
        esac
        shift
    done
}

main() {
    parse_args "$@"
    preflight

    if (( VERIFY_BOOT_ONLY )); then
        [[ -f "${ENV_FILE}" ]] || die "No installed environment found at ${STOZHAR_TOOLS_DIR}; run ./scripts/setup.sh first."
        verify_emulator_boot
        info "Emulator boot check passed"
        return 0
    fi

    install_jdk
    export JAVA_HOME="${JDK_DIR}"
    export ANDROID_USER_HOME
    export ANDROID_EMULATOR_HOME="${ANDROID_USER_HOME}"
    export ANDROID_AVD_HOME
    export PATH="${JAVA_HOME}/bin:${ANDROID_HOME}/platform-tools:${ANDROID_HOME}/emulator:${ANDROID_CMDLINE_TOOLS_DIR}/bin:${ANDROID_HOME}/cmake/${CMAKE_VERSION}/bin:${PATH}"

    install_cmdline_tools
    install_android_sdk_packages

    write_env_file
    write_local_properties
    create_avd

    if (( RUN_BOOT_CHECK )); then
        verify_emulator_boot
    else
        warn "Skipping emulator boot check (--no-boot)"
    fi

    print_summary
}

main "$@"
