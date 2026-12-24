#!/usr/bin/env bash
#
# Stozhar: local deploy and smoke test.
#
# Builds the debug APK, installs it on a connected emulator or device, launches
# the main activity, runs the Maestro smoke flow, captures a screenshot and the
# app logcat, and writes a report to build/reports/smoke/.
#
# Usage:
#   ./scripts/deploy-local.sh <serial>
#   ./scripts/deploy-local.sh --help
#
# The <serial> argument is an adb device serial (see `adb devices`), for
# example emulator-5554. Every adb call is scoped to that device.
#
# Environment variables:
#   STOZHAR_TOOLS_DIR         toolchain root (default: $HOME/.stozhar-dev)
#   STOZHAR_SMOKE_REPORT_DIR  report directory (default: <repo>/build/reports/smoke)
#   STOZHAR_SMOKE_FLOW        Maestro flow file (default: <repo>/.maestro/smoke.yaml)
#   MAESTRO_BIN               path to the Maestro CLI (auto-detected, else installed)
#   MAESTRO_VERSION           pinned Maestro CLI version to install (default: 2.14.0)
#   MAESTRO_SHA256            expected SHA-256 of maestro.zip for that version

set -Eeuo pipefail
IFS=$'\n\t'

# Pinned Maestro CLI used when the script has to install it automatically.
DEFAULT_MAESTRO_VERSION='2.14.0'
DEFAULT_MAESTRO_SHA256='8ec4d45b57d8fe1cabac5063fba93fe8badd1b0768a01918be2c192b28b96500'

APP_ID='ua.stozhar.app.dev'
MAIN_ACTIVITY="${APP_ID}/ua.stozhar.app.MainActivity"

# ---------------------------------------------------------------------------
# Activity-record parsing (pure; also exercised by --self-test)
# ---------------------------------------------------------------------------
# `dumpsys activity activities` is not only the live task tree: it embeds
# history blocks too. Once the app has been foreground during a rotation,
# DisplayRotation > RotationHistory keeps entries such as
#
#     12-24 22:25:32.841 ROTATION_0 to ROTATION_90
#       source=ActivityRecord{60811844 u0 ua.stozhar.app.dev/ua.stozhar.app.MainActivity t11} SCREEN_ORIENTATION_UNSPECIFIED
#
# Those historical `source=ActivityRecord{...}` lines survive `am force-stop`
# (the process is dead and the task is gone), so a raw grep over the whole dump
# makes the app look alive forever and the launch step fails with "did not exit
# within 10s after am force-stop" (APP-005: every deploy after a QA rotation
# failed until the emulator was rebooted). filter_live_activity_records
# therefore skips RotationHistory / RotationLockHistory blocks and bare
# `source=` history entries; live ActivityRecord/task lines still match.
filter_live_activity_records() {
    # Reads a `dumpsys activity activities` dump on stdin and prints only lines
    # that reference the app's main activity as a live record.
    awk -v target="${MAIN_ACTIVITY}" '
        function indent_of(s) {
            match(s, /[^[:space:]]/)
            return RSTART == 0 ? -1 : RSTART - 1
        }
        BEGIN { skip_indent = -1 }
        {
            line_indent = indent_of($0)
            if (skip_indent >= 0) {
                # Inside a history block: skip its body and leave the block as
                # soon as the indentation returns to the header level or less.
                if (line_indent < 0 || line_indent > skip_indent) next
                skip_indent = -1
            }
        }
        /^[[:space:]]*(RotationHistory|RotationLockHistory):?[[:space:]]*$/ {
            skip_indent = line_indent
            next
        }
        {
            trimmed = $0
            sub(/^[[:space:]]+/, "", trimmed)
            if (trimmed ~ /^source=/) next
            if (index($0, target) > 0) print $0
        }
    '
}

self_test_case() {
    local name="$1" input="$2" expected="$3" actual
    actual="$(printf '%s\n' "${input}" | filter_live_activity_records)"
    if [[ "${actual}" == "${expected}" ]]; then
        printf 'self-test: PASS  %s\n' "${name}"
        return 0
    fi
    printf 'self-test: FAIL  %s\n  expected: %q\n  actual:   %q\n' \
        "${name}" "${expected}" "${actual}" >&2
    return 1
}

run_self_test() {
    local failures=0
    local rotation_history_only live_task_tree mixed_dump bare_source

    # Regression fixture from the APP-503 QA capture: the app is force-stopped
    # and the only app references left are RotationHistory `source=` entries.
    rotation_history_only="$(cat <<'EOF'
ACTIVITY MANAGER ACTIVITIES (dumpsys activity activities)
Display #0 (activities from top to bottom):
  * Task{a944d1a #1 type=home U=0 visible=true visibleRequested=true mode=fullscreen translucent=false sz=1}
      mLastPausedActivity: ActivityRecord{96729128 u0 com.android.launcher3/.uioverrides.QuickstepLauncher t8}
  DisplayRotation
    RotationHistory
      12-24 22:25:32.841 ROTATION_0 to ROTATION_90
        source=ActivityRecord{60811844 u0 ua.stozhar.app.dev/ua.stozhar.app.MainActivity t11} SCREEN_ORIENTATION_UNSPECIFIED
        mode=USER_ROTATION_LOCKED user=ROTATION_90 sensor=ROTATION_0
        RotationLockHistory
          12-24 22:26:56.130: mode=USER_ROTATION_LOCKED, rotation=ROTATION_0, caller=UiAutomationConnection#restoreRotationStateLocked

  InputConsumers:
    name=recents_animation_input_consumer pid=1680
EOF
)"

    # Live task tree: these lines must still be reported so that a process or
    # activity which really survives force-stop fails the launch check.
    live_task_tree="$(cat <<'EOF'
ACTIVITY MANAGER ACTIVITIES (dumpsys activity activities)
Display #0 (activities from top to bottom):
  * Task{1234abc #11 type=standard A=ua.stozhar.app.dev U=0 visible=true sz=1}
    * Hist  #0: ActivityRecord{60811844 u0 ua.stozhar.app.dev/ua.stozhar.app.MainActivity t11}
      intent={act=android.intent.action.MAIN cat=[android.intent.category.LAUNCHER] cmp=ua.stozhar.app.dev/ua.stozhar.app.MainActivity}
  ResumedActivity: ActivityRecord{60811844 u0 ua.stozhar.app.dev/ua.stozhar.app.MainActivity t11}
EOF
)"

    mixed_dump="${live_task_tree}
  DisplayRotation
    RotationHistory
      12-24 22:25:32.841 ROTATION_0 to ROTATION_90
        source=ActivityRecord{60811844 u0 ua.stozhar.app.dev/ua.stozhar.app.MainActivity t11} SCREEN_ORIENTATION_UNSPECIFIED
        mode=USER_ROTATION_LOCKED user=ROTATION_90 sensor=ROTATION_0
        RotationLockHistory
          12-24 22:26:56.130: mode=USER_ROTATION_LOCKED, rotation=ROTATION_0
  LruProcesses:
    pid=4242 state=TOP"

    bare_source="  SomeSection
    source=ActivityRecord{60811844 u0 ua.stozhar.app.dev/ua.stozhar.app.MainActivity t11}"

    local live_expected="    * Hist  #0: ActivityRecord{60811844 u0 ua.stozhar.app.dev/ua.stozhar.app.MainActivity t11}
      intent={act=android.intent.action.MAIN cat=[android.intent.category.LAUNCHER] cmp=ua.stozhar.app.dev/ua.stozhar.app.MainActivity}
  ResumedActivity: ActivityRecord{60811844 u0 ua.stozhar.app.dev/ua.stozhar.app.MainActivity t11}"

    self_test_case 'rotation history only -> no live records' \
        "${rotation_history_only}" '' || failures=$((failures + 1))
    self_test_case 'live task tree -> records reported' \
        "${live_task_tree}" "${live_expected}" || failures=$((failures + 1))
    self_test_case 'live record + rotation history -> only live lines' \
        "${mixed_dump}" "${live_expected}" || failures=$((failures + 1))
    self_test_case 'bare source= history entry -> ignored' \
        "${bare_source}" '' || failures=$((failures + 1))

    if ((failures > 0)); then
        printf 'self-test: %d case(s) failed\n' "${failures}" >&2
        return 1
    fi
    printf 'self-test: all activity-filter cases passed\n'
    return 0
}

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "${SCRIPT_DIR}/.." && pwd)"

usage() {
    cat <<'EOF'
Usage: ./scripts/deploy-local.sh <serial>

Build, install, launch and smoke-test Stozhar on a connected Android device
or emulator.

  <serial>   adb device serial, for example emulator-5554

Steps:
  1. Build app/build/outputs/apk/debug/app-debug.apk (./gradlew assembleDebug)
  2. Install the APK with `adb -s <serial> install -r`
  3. Cold-launch ua.stozhar.app.dev/ua.stozhar.app.MainActivity
  4. Capture a screenshot
  5. Run the Maestro smoke flow (.maestro/smoke.yaml)
  6. Capture the app logcat and the crash buffer

A report is written to build/reports/smoke/ on success and on failure.

Options:
  -h, --help   show this help
  --self-test  run the offline activity-filter regression test and exit

Environment variables:
  STOZHAR_TOOLS_DIR         toolchain root (default: $HOME/.stozhar-dev)
  STOZHAR_SMOKE_REPORT_DIR  report directory (default: <repo>/build/reports/smoke)
  STOZHAR_SMOKE_FLOW        Maestro flow file (default: <repo>/.maestro/smoke.yaml)
  MAESTRO_BIN               path to the Maestro CLI (auto-detected, else installed)
  MAESTRO_VERSION           pinned Maestro CLI version to install (default: 2.14.0)
  MAESTRO_SHA256            expected SHA-256 of maestro.zip for that version
EOF
}

SERIAL=''
while [[ $# -gt 0 ]]; do
    case "$1" in
        -h|--help)
            usage
            exit 0
            ;;
        --self-test)
            run_self_test
            exit $?
            ;;
        --)
            shift
            while [[ $# -gt 0 ]]; do
                if [[ -n "${SERIAL}" ]]; then
                    echo "error: only one device serial may be given" >&2
                    usage >&2
                    exit 2
                fi
                SERIAL="$1"
                shift
            done
            ;;
        -*)
            echo "error: unknown option: $1" >&2
            usage >&2
            exit 2
            ;;
        *)
            if [[ -n "${SERIAL}" ]]; then
                echo "error: only one device serial may be given" >&2
                usage >&2
                exit 2
            fi
            SERIAL="$1"
            shift
            ;;
    esac
done

if [[ -z "${SERIAL}" ]]; then
    echo "error: missing device serial" >&2
    usage >&2
    exit 2
fi

cd "${REPO_ROOT}"

REPORT_DIR="${STOZHAR_SMOKE_REPORT_DIR:-${REPO_ROOT}/build/reports/smoke}"
MAESTRO_FLOW="${STOZHAR_SMOKE_FLOW:-${REPO_ROOT}/.maestro/smoke.yaml}"
APK_PATH="${REPO_ROOT}/app/build/outputs/apk/debug/app-debug.apk"

if [[ -z "${REPORT_DIR}" || "${REPORT_DIR}" == '/' ]]; then
    echo "error: refusing to use '${REPORT_DIR}' as the report directory" >&2
    exit 2
fi

mkdir -p -- "${REPORT_DIR}"
# Remove only artifacts this script owns, so a custom report directory can
# never wipe unrelated files.
rm -f -- \
    "${REPORT_DIR}/build.log" \
    "${REPORT_DIR}/install.log" \
    "${REPORT_DIR}/launch.log" \
    "${REPORT_DIR}/screenshot.png" \
    "${REPORT_DIR}/maestro.log" \
    "${REPORT_DIR}/maestro-install.log" \
    "${REPORT_DIR}/logcat.txt" \
    "${REPORT_DIR}/logcat-crash.txt" \
    "${REPORT_DIR}/report.md"
rm -rf -- "${REPORT_DIR}/maestro"

# ---------------------------------------------------------------------------
# Report state
# ---------------------------------------------------------------------------
START_EPOCH="$(date +%s)"
START_ISO="$(date -Iseconds)"
SECONDS=0
FAILED=0
FATAL=''

STEP_NAMES=()
STEP_STATUSES=()
STEP_TIMES=()
STEP_NOTES=()

DEVICE_MODEL='unknown'
DEVICE_RELEASE='unknown'
DEVICE_SDK='unknown'

record_step() {
    STEP_NAMES+=("$1")
    STEP_STATUSES+=("$2")
    STEP_TIMES+=("$3")
    STEP_NOTES+=("$4")
}

fail() {
    FATAL="$1"
    echo "error: $1" >&2
    exit 1
}

write_report() {
    local exit_code="$1"
    local result='PASS'
    if [[ "${exit_code}" -ne 0 || "${FAILED}" -ne 0 ]]; then
        result='FAIL'
    fi

    local end_epoch duration end_iso
    end_epoch="$(date +%s)"
    duration="$((end_epoch - START_EPOCH))s"
    end_iso="$(date -Iseconds)"

    local git_commit='unknown'
    local git_dirty='unknown'
    if command -v git >/dev/null 2>&1 && git -C "${REPO_ROOT}" rev-parse --git-dir >/dev/null 2>&1; then
        git_commit="$(git -C "${REPO_ROOT}" rev-parse --short HEAD 2>/dev/null || echo unknown)"
        if [[ -n "$(git -C "${REPO_ROOT}" status --porcelain 2>/dev/null)" ]]; then
            git_dirty='yes'
        else
            git_dirty='no'
        fi
    fi

    local apk_sha='not built'
    if [[ -f "${APK_PATH}" ]]; then
        apk_sha="$(sha256sum "${APK_PATH}" 2>/dev/null | cut -d' ' -f1 || echo unknown)"
    fi

    local display_report_dir="${REPORT_DIR}"
    if [[ "${REPORT_DIR}" == "${REPO_ROOT}/"* ]]; then
        display_report_dir="${REPORT_DIR#"${REPO_ROOT}/"}"
    fi

    local report_file="${REPORT_DIR}/report.md"
    {
        echo '# Stozhar local smoke report'
        echo
        echo "- **Result:** ${result}"
        echo "- **Device:** \`${SERIAL}\` (${DEVICE_MODEL}, Android ${DEVICE_RELEASE}, API ${DEVICE_SDK})"
        echo "- **Commit:** \`${git_commit}\` (dirty: ${git_dirty})"
        echo "- **APK:** \`${APK_PATH}\`"
        echo "- **APK SHA-256:** \`${apk_sha}\`"
        echo "- **Started:** ${START_ISO}"
        echo "- **Finished:** ${end_iso}"
        echo "- **Duration:** ${duration}"
        echo "- **Report directory:** \`${display_report_dir}\`"
        if [[ "${result}" == 'FAIL' ]]; then
            echo "- **Failure:** ${FATAL:-one or more steps failed (exit code ${exit_code})}"
        fi
        echo
        echo '## Steps'
        echo
        echo '| Step | Status | Time | Details |'
        echo '| --- | --- | --- | --- |'
        local i
        for i in "${!STEP_NAMES[@]}"; do
            local status="${STEP_STATUSES[$i]}"
            if [[ "${status}" == 'passed' ]]; then
                status='PASS'
            else
                status='FAIL'
            fi
            printf '| %s | %s | %s | %s |\n' \
                "${STEP_NAMES[$i]}" "${status}" "${STEP_TIMES[$i]}" "${STEP_NOTES[$i]}"
        done
        echo
        echo '## Artifacts'
        echo
        local artifact
        for artifact in \
            build.log \
            install.log \
            launch.log \
            screenshot.png \
            maestro.log \
            maestro-install.log \
            logcat.txt \
            logcat-crash.txt; do
            if [[ -f "${REPORT_DIR}/${artifact}" ]]; then
                echo "- \`${display_report_dir}/${artifact}\`"
            fi
        done
        if [[ -d "${REPORT_DIR}/maestro" ]]; then
            echo "- \`${display_report_dir}/maestro/\` (Maestro test output)"
        fi
    } > "${report_file}"
}

on_exit() {
    local rc=$?
    trap - EXIT
    write_report "${rc}" || true
    if [[ "${rc}" -eq 0 ]]; then
        printf 'Smoke test passed. Report: %s\n' "${REPORT_DIR}/report.md"
    else
        printf 'Smoke test failed (exit %s). Report: %s\n' "${rc}" "${REPORT_DIR}/report.md" >&2
    fi
    exit "${rc}"
}
trap on_exit EXIT
trap 'FATAL="${FATAL:-unexpected failure at line ${LINENO}}"' ERR

# ---------------------------------------------------------------------------
# Toolchain and prerequisites
# ---------------------------------------------------------------------------
echo "==> Checking toolchain"
if [[ -f "${REPO_ROOT}/scripts/env.sh" ]]; then
    set +e
    # shellcheck disable=SC1091
    source "${REPO_ROOT}/scripts/env.sh"
    env_rc=$?
    set -e
    if [[ "${env_rc}" -ne 0 ]]; then
        record_step 'Toolchain' 'failed' '0s' 'scripts/env.sh failed'
        fail "Stozhar dev toolchain is not installed. Run ./scripts/setup.sh first."
    fi
fi

command -v adb >/dev/null 2>&1 || {
    record_step 'Toolchain' 'failed' '0s' 'adb not found on PATH'
    fail "adb not found on PATH. Run ./scripts/setup.sh and source scripts/env.sh."
}
[[ -x "${REPO_ROOT}/gradlew" ]] || {
    record_step 'Toolchain' 'failed' '0s' 'gradlew is not executable'
    fail "Gradle wrapper not executable at ${REPO_ROOT}/gradlew"
}
[[ -f "${MAESTRO_FLOW}" ]] || {
    record_step 'Toolchain' 'failed' '0s' 'Maestro flow missing'
    fail "Maestro flow not found: ${MAESTRO_FLOW}"
}
record_step 'Toolchain' 'passed' '0s' 'adb and gradlew available'

# ---------------------------------------------------------------------------
# Device checks
# ---------------------------------------------------------------------------
echo "==> Checking device ${SERIAL}"
device_start=${SECONDS}
device_state="$(adb -s "${SERIAL}" get-state 2>/dev/null || true)"
if [[ "${device_state}" != 'device' ]]; then
    echo 'Connected devices (adb devices -l):' >&2
    adb devices -l >&2 || true
    record_step 'Device' 'failed' "$((SECONDS - device_start))s" "state: ${device_state:-missing}"
    fail "device '${SERIAL}' is not available (state: ${device_state:-missing})"
fi

adb -s "${SERIAL}" wait-for-device
boot_deadline=$((SECONDS + 120))
while [[ "$(adb -s "${SERIAL}" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" != '1' ]]; do
    if ((SECONDS >= boot_deadline)); then
        record_step 'Device' 'failed' "$((SECONDS - device_start))s" 'boot timeout'
        fail "device '${SERIAL}' did not finish booting within 120s"
    fi
    sleep 2
done

DEVICE_MODEL="$(adb -s "${SERIAL}" shell getprop ro.product.model 2>/dev/null | tr -d '\r' || true)"
DEVICE_RELEASE="$(adb -s "${SERIAL}" shell getprop ro.build.version.release 2>/dev/null | tr -d '\r' || true)"
DEVICE_SDK="$(adb -s "${SERIAL}" shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r' || true)"
DEVICE_MODEL="${DEVICE_MODEL:-unknown}"
DEVICE_RELEASE="${DEVICE_RELEASE:-unknown}"
DEVICE_SDK="${DEVICE_SDK:-unknown}"
record_step 'Device' 'passed' "$((SECONDS - device_start))s" "ready (${DEVICE_MODEL}, API ${DEVICE_SDK})"

# ---------------------------------------------------------------------------
# Build
# ---------------------------------------------------------------------------
echo "==> Building debug APK"
build_start=${SECONDS}
set +e
./gradlew --no-daemon --console=plain assembleDebug 2>&1 | tee "${REPORT_DIR}/build.log"
build_rc=${PIPESTATUS[0]}
set -e
build_time="$((SECONDS - build_start))s"
if [[ "${build_rc}" -ne 0 ]]; then
    record_step 'Build debug APK' 'failed' "${build_time}" 'see build.log'
    fail "Gradle assembleDebug failed (exit ${build_rc}), see build.log"
fi
if [[ ! -s "${APK_PATH}" ]]; then
    record_step 'Build debug APK' 'failed' "${build_time}" 'APK missing'
    fail "debug APK not found at ${APK_PATH}"
fi
record_step 'Build debug APK' 'passed' "${build_time}" 'assembleDebug'

# ---------------------------------------------------------------------------
# App lifecycle helpers
# ---------------------------------------------------------------------------
# `am force-stop` is asynchronous: the old process can still be alive and the
# old activity record can still be tearing down after the command returns,
# which makes an immediate `am start -W` report `LaunchState: UNKNOWN (0)` and
# `TotalTime: 0` (or omit TotalTime) before the first frame is drawn. Every
# launch therefore waits for the old process and activity record to disappear,
# validates the launch metadata and requires the main activity to be the
# focused, resumed window before the launch is treated as successful.
FORCE_STOP_TIMEOUT=10
FOCUS_TIMEOUT=15
LAUNCH_ATTEMPTS=3
DRAW_TIMEOUT=15
ACTIVITY_PATTERN="${APP_ID}/ua\.stozhar\.app\.MainActivity"

app_pids() {
    adb -s "${SERIAL}" shell pidof "${APP_ID}" 2>/dev/null | tr -d '\r' || true
}

app_activity_records() {
    # Only live activity records count: historical RotationHistory entries
    # carry the same component name after a rotation (see
    # filter_live_activity_records above), so a raw substring grep would keep
    # wait_for_process_exit() waiting until its timeout although the process
    # and task are already gone.
    adb -s "${SERIAL}" shell dumpsys activity activities 2>/dev/null | tr -d '\r' \
        | filter_live_activity_records || true
}

wait_for_process_exit() {
    local deadline=$((SECONDS + FORCE_STOP_TIMEOUT))
    while :; do
        if [[ -z "$(app_pids)" && -z "$(app_activity_records)" ]]; then
            return 0
        fi
        if ((SECONDS >= deadline)); then
            return 1
        fi
        sleep 0.25
    done
}

activity_is_focused() {
    local resumed focused
    resumed="$(adb -s "${SERIAL}" shell dumpsys activity activities 2>/dev/null | tr -d '\r' \
        | grep -E '^[[:space:]]*(ResumedActivity:|topResumedActivity=).*'"${ACTIVITY_PATTERN}"'([^A-Za-z0-9_.]|$)' || true)"
    focused="$(adb -s "${SERIAL}" shell dumpsys window 2>/dev/null | tr -d '\r' \
        | grep -E '^[[:space:]]*mCurrentFocus=.*'"${ACTIVITY_PATTERN}"'([^A-Za-z0-9_.]|$)' || true)"
    [[ -n "${resumed}" && -n "${focused}" ]]
}

wait_for_app_focus() {
    local deadline=$((SECONDS + FOCUS_TIMEOUT))
    while :; do
        if activity_is_focused; then
            return 0
        fi
        if ((SECONDS >= deadline)); then
            return 1
        fi
        sleep 0.5
    done
}

app_has_drawn() {
    # grep must consume all input (no -q) so pipefail never sees a SIGPIPE
    # from adb after the first match.
    local displayed
    displayed="$(adb -s "${SERIAL}" logcat -d 2>/dev/null | tr -d '\r' \
        | grep -F "Displayed ${APP_ID}/ua.stozhar.app.MainActivity" | tail -n 1 || true)"
    [[ -n "${displayed}" ]]
}

wait_for_app_drawn() {
    local deadline=$((SECONDS + DRAW_TIMEOUT))
    while :; do
        if activity_is_focused && app_has_drawn; then
            return 0
        fi
        if ((SECONDS >= deadline)); then
            return 1
        fi
        sleep 0.5
    done
}

parse_launch_field() {
    local field="$1"
    sed -n "s/^[[:space:]]*${field}:[[:space:]]*//p" "${REPORT_DIR}/launch.log" \
        | head -n 1 | tr -d '\r' || true
}

launch_metadata_ok() {
    case "${launch_state}" in
        COLD*|WARM*|HOT*) ;;
        *) return 1 ;;
    esac
    [[ "${launch_total}" =~ ^[0-9]+$ ]] && ((launch_total > 0))
}

# ---------------------------------------------------------------------------
# Install
# ---------------------------------------------------------------------------
echo "==> Installing APK on ${SERIAL}"
install_start=${SECONDS}
# Stop the app before installing: updating a running foreground app makes the
# system show its own "Updating..." screen (PackageUpdateActivity) and relaunch
# the app automatically, which can steal focus from the launch and screenshot.
adb -s "${SERIAL}" shell am force-stop "${APP_ID}" >/dev/null 2>&1 || true
wait_for_process_exit || true
set +e
adb -s "${SERIAL}" install -r "${APK_PATH}" > "${REPORT_DIR}/install.log" 2>&1
install_rc=$?
set -e
install_time="$((SECONDS - install_start))s"
if [[ "${install_rc}" -ne 0 ]] || ! grep -q '^Success' "${REPORT_DIR}/install.log"; then
    record_step 'Install APK' 'failed' "${install_time}" 'see install.log'
    fail "adb install failed (exit ${install_rc}), see install.log"
fi
record_step 'Install APK' 'passed' "${install_time}" 'adb install -r'

# ---------------------------------------------------------------------------
# Launch
# ---------------------------------------------------------------------------
echo "==> Launching ${MAIN_ACTIVITY} on ${SERIAL}"
launch_start=${SECONDS}
adb -s "${SERIAL}" shell am force-stop "${APP_ID}" >/dev/null 2>&1 || true
if ! wait_for_process_exit; then
    launch_time="$((SECONDS - launch_start))s"
    record_step 'Launch activity' 'failed' "${launch_time}" \
        "process or activity still present after force-stop (${FORCE_STOP_TIMEOUT}s)"
    fail "process or activity ${APP_ID} did not exit within ${FORCE_STOP_TIMEOUT}s after am force-stop"
fi

launch_confirmed=0
launch_state=''
launch_total=''
launch_note=''
launch_attempt=1
while ((launch_attempt <= LAUNCH_ATTEMPTS)); do
    if ((launch_attempt > 1)); then
        # Retry from a clean state: stop the app again and wait for it to die.
        adb -s "${SERIAL}" shell am force-stop "${APP_ID}" >/dev/null 2>&1 || true
        wait_for_process_exit || true
        sleep 0.5
    fi

    # Clear logcat right before each launch so "Displayed" always refers to the
    # current launch attempt.
    adb -s "${SERIAL}" logcat -c >/dev/null 2>&1 || true
    set +e
    adb -s "${SERIAL}" shell am start -W -n "${MAIN_ACTIVITY}" > "${REPORT_DIR}/launch.log" 2>&1
    launch_rc=$?
    set -e
    launch_state="$(parse_launch_field 'LaunchState')"
    launch_total="$(parse_launch_field 'TotalTime')"

    if [[ "${launch_rc}" -ne 0 ]] || ! grep -q 'Status: ok' "${REPORT_DIR}/launch.log"; then
        launch_note="am start failed (exit ${launch_rc}), see launch.log"
    elif ! launch_metadata_ok; then
        launch_note="invalid launch metadata: LaunchState '${launch_state:-missing}', TotalTime '${launch_total:-missing}'"
    elif ! wait_for_app_focus; then
        launch_note="activity ${MAIN_ACTIVITY} did not become the focused/resumed window within ${FOCUS_TIMEOUT}s"
    else
        launch_confirmed=1
        break
    fi
    launch_attempt=$((launch_attempt + 1))
done

launch_time="$((SECONDS - launch_start))s"
if ((launch_confirmed == 0)); then
    record_step 'Launch activity' 'failed' "${launch_time}" \
        "${launch_note} (attempts: ${LAUNCH_ATTEMPTS})"
    fail "could not confirm launch of ${MAIN_ACTIVITY}: ${launch_note}"
fi
launch_detail="LaunchState: ${launch_state}, TotalTime: ${launch_total}"
if ((launch_attempt > 1)); then
    launch_detail="${launch_detail} (attempt ${launch_attempt})"
fi
record_step 'Launch activity' 'passed' "${launch_time}" "${launch_detail}"

# ---------------------------------------------------------------------------
# Screenshot
# ---------------------------------------------------------------------------
echo "==> Capturing screenshot"
shot_start=${SECONDS}
# Gate the capture on the app being the focused, resumed window with a drawn
# frame, so a black screen or a system dialog can never be saved as the app.
if ! wait_for_app_drawn; then
    shot_time="$((SECONDS - shot_start))s"
    record_step 'Screenshot' 'failed' "${shot_time}" \
        "app not confirmed focused/resumed and drawn within ${DRAW_TIMEOUT}s"
    FAILED=1
    FATAL="${FATAL:-app screen was not ready for a screenshot}"
elif ! activity_is_focused; then
    shot_time="$((SECONDS - shot_start))s"
    record_step 'Screenshot' 'failed' "${shot_time}" 'app lost focus before capture'
    FAILED=1
    FATAL="${FATAL:-app lost focus before screenshot}"
else
    sleep 1
    if ! activity_is_focused; then
        shot_time="$((SECONDS - shot_start))s"
        record_step 'Screenshot' 'failed' "${shot_time}" 'app lost focus before capture'
        FAILED=1
        FATAL="${FATAL:-app lost focus before screenshot}"
    else
        set +e
        adb -s "${SERIAL}" exec-out screencap -p > "${REPORT_DIR}/screenshot.png" 2>/dev/null
        shot_rc=$?
        set -e
        shot_time="$((SECONDS - shot_start))s"
        if [[ "${shot_rc}" -ne 0 || ! -s "${REPORT_DIR}/screenshot.png" ]]; then
            record_step 'Screenshot' 'failed' "${shot_time}" 'screencap failed'
            FAILED=1
            FATAL="${FATAL:-screencap failed}"
        else
            record_step 'Screenshot' 'passed' "${shot_time}" 'screenshot.png'
        fi
    fi
fi

# ---------------------------------------------------------------------------
# Maestro smoke flow
# ---------------------------------------------------------------------------
install_maestro() {
    local tools_dir="${STOZHAR_TOOLS_DIR:-${HOME}/.stozhar-dev}"
    local dest="${tools_dir}/maestro"
    local version="${MAESTRO_VERSION:-${DEFAULT_MAESTRO_VERSION}}"
    local expected_sha="${MAESTRO_SHA256:-${DEFAULT_MAESTRO_SHA256}}"
    local install_log="${REPORT_DIR}/maestro-install.log"
    local url="https://github.com/mobile-dev-inc/Maestro/releases/download/cli-${version}/maestro.zip"

    local tool
    for tool in curl unzip sha256sum; do
        if ! command -v "${tool}" >/dev/null 2>&1; then
            echo "error: '${tool}' is required to install the Maestro CLI" >&2
            return 1
        fi
    done

    echo "Maestro CLI not found; installing ${version} into ${dest}" >&2
    mkdir -p -- "${tools_dir}"
    local tmp
    tmp="$(mktemp -d "${tools_dir}/.maestro-install.XXXXXX")"
    {
        echo "Installing Maestro CLI ${version}"
        echo "URL: ${url}"
    } > "${install_log}"

    if ! curl -fsSL --retry 3 -o "${tmp}/maestro.zip" "${url}" >> "${install_log}" 2>&1; then
        echo "error: failed to download Maestro CLI, see ${install_log}" >&2
        rm -rf -- "${tmp}"
        return 1
    fi
    if ! (cd "${tmp}" && printf '%s  %s\n' "${expected_sha}" 'maestro.zip' | sha256sum -c -) >> "${install_log}" 2>&1; then
        echo "error: Maestro CLI checksum mismatch (set MAESTRO_SHA256 for MAESTRO_VERSION ${version}), see ${install_log}" >&2
        rm -rf -- "${tmp}"
        return 1
    fi
    if ! unzip -q "${tmp}/maestro.zip" -d "${tmp}" >> "${install_log}" 2>&1; then
        echo "error: failed to unpack Maestro CLI, see ${install_log}" >&2
        rm -rf -- "${tmp}"
        return 1
    fi
    if [[ ! -x "${tmp}/maestro/bin/maestro" ]]; then
        echo "error: downloaded archive does not contain maestro/bin/maestro, see ${install_log}" >&2
        rm -rf -- "${tmp}"
        return 1
    fi
    if [[ "${dest}" != */maestro ]]; then
        echo "error: unexpected Maestro install directory: ${dest}" >&2
        rm -rf -- "${tmp}"
        return 1
    fi
    rm -rf -- "${dest}"
    mkdir -p -- "${dest}"
    cp -R -- "${tmp}/maestro/." "${dest}/"
    rm -rf -- "${tmp}"
    printf '%s\n' "${dest}/bin/maestro"
}

resolve_maestro() {
    if [[ -n "${MAESTRO_BIN:-}" ]]; then
        if [[ ! -x "${MAESTRO_BIN}" ]]; then
            echo "error: MAESTRO_BIN is not executable: ${MAESTRO_BIN}" >&2
            return 1
        fi
        printf '%s\n' "${MAESTRO_BIN}"
        return 0
    fi

    local candidate
    for candidate in \
        "$(command -v maestro 2>/dev/null || true)" \
        "${HOME}/.maestro/bin/maestro" \
        "${STOZHAR_TOOLS_DIR:-${HOME}/.stozhar-dev}/maestro/bin/maestro"; do
        if [[ -n "${candidate}" && -x "${candidate}" ]]; then
            printf '%s\n' "${candidate}"
            return 0
        fi
    done

    install_maestro
}

echo "==> Running Maestro smoke flow"
maestro_start=${SECONDS}
set +e
maestro_bin="$(resolve_maestro)"
resolve_rc=$?
set -e
if [[ "${resolve_rc}" -ne 0 || -z "${maestro_bin}" ]]; then
    record_step 'Maestro smoke' 'failed' "$((SECONDS - maestro_start))s" 'Maestro CLI unavailable'
    FAILED=1
    FATAL="${FATAL:-Maestro CLI is not available and could not be installed, see maestro-install.log}"
else
    mkdir -p -- "${REPORT_DIR}/maestro"
    set +e
    MAESTRO_CLI_NO_ANALYTICS=1 \
    MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true \
        "${maestro_bin}" test \
        --device "${SERIAL}" \
        --test-output-dir "${REPORT_DIR}/maestro" \
        "${MAESTRO_FLOW}" > "${REPORT_DIR}/maestro.log" 2>&1
    maestro_rc=$?
    set -e
    maestro_time="$((SECONDS - maestro_start))s"
    if [[ "${maestro_rc}" -ne 0 ]]; then
        record_step 'Maestro smoke' 'failed' "${maestro_time}" 'see maestro.log and maestro/'
        FAILED=1
        FATAL="${FATAL:-Maestro smoke flow failed (exit ${maestro_rc}), see maestro.log}"
    else
        record_step 'Maestro smoke' 'passed' "${maestro_time}" "$(basename "${MAESTRO_FLOW}")"
    fi
fi

# ---------------------------------------------------------------------------
# Logcat
# ---------------------------------------------------------------------------
echo "==> Capturing logcat"
logcat_start=${SECONDS}
app_pid="$(adb -s "${SERIAL}" shell pidof "${APP_ID}" 2>/dev/null | tr -d '\r' || true)"
set +e
if [[ -n "${app_pid}" ]]; then
    adb -s "${SERIAL}" logcat -d --pid="${app_pid}" > "${REPORT_DIR}/logcat.txt" 2>&1
else
    adb -s "${SERIAL}" logcat -d > "${REPORT_DIR}/logcat.txt" 2>&1
fi
logcat_rc=$?
adb -s "${SERIAL}" logcat -b crash -d > "${REPORT_DIR}/logcat-crash.txt" 2>&1
crash_rc=$?
set -e
if [[ "${logcat_rc}" -ne 0 || "${crash_rc}" -ne 0 ]]; then
    record_step 'Logcat' 'failed' "$((SECONDS - logcat_start))s" 'logcat dump failed'
    FAILED=1
    FATAL="${FATAL:-logcat dump failed}"
else
    pid_note="${app_pid:+pid ${app_pid}}"
    pid_note="${pid_note:-all processes}"
    record_step 'Logcat' 'passed' "$((SECONDS - logcat_start))s" "${pid_note}, crash buffer captured"
fi

if grep -q "Process: ${APP_ID}" "${REPORT_DIR}/logcat-crash.txt" 2>/dev/null; then
    record_step 'Crash check' 'failed' '0s' "crash detected for ${APP_ID}"
    FAILED=1
    FATAL="${FATAL:-app crash detected, see logcat-crash.txt}"
else
    record_step 'Crash check' 'passed' '0s' 'no crash entries'
fi

if [[ "${FAILED}" -ne 0 ]]; then
    exit 1
fi
