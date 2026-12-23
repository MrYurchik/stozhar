package ua.stozhar.core.model

/**
 * Local lifecycle of a [DataPack].
 *
 * An installed pack can start a new download while the previous version stays
 * intact, so [PackState.DOWNLOADING], [PackState.PAUSED], [PackState.VERIFYING]
 * and [PackState.FAILED] may coexist with an installed version in [DataPack].
 * Availability of a newer version is derived by [DataPack.updateAvailable].
 */
enum class PackState {
    /** No usable version is on disk. */
    NOT_INSTALLED,

    /** Waiting for the downloader to pick the pack up. */
    QUEUED,

    /** Bytes are being transferred to the `.part` file. */
    DOWNLOADING,

    /** The user paused an in-progress download; it can be resumed. */
    PAUSED,

    /** The downloaded file is being checked for integrity before replacement. */
    VERIFYING,

    /** A verified version is installed and ready for offline use. */
    INSTALLED,

    /** The last operation failed; a previous installed version, if any, is kept. */
    FAILED,
}
