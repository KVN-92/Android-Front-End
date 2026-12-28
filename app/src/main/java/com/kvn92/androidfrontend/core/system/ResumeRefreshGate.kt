package com.kvn92.androidfrontend.core.system

/**
 * Pure-Kotlin cooldown gate preventing redundant heavy background scans/queries during rapid
 * `MainActivity.onResume()` transitions (returning from emulators, dialogs, or system panels).
 * Zero Android dependencies for direct JVM unit testing.
 */
class ResumeRefreshGate(
    private val storageScanCooldownMs: Long = DEFAULT_STORAGE_SCAN_COOLDOWN_MS,
    private val packageQueryCooldownMs: Long = DEFAULT_PACKAGE_QUERY_COOLDOWN_MS,
    private val clockMs: () -> Long = System::currentTimeMillis
) {
    private val lock = Any()
    private var lastStorageScanMs: Long = NEVER_RUN
    private var lastPackageQueryMs: Long = NEVER_RUN

    fun shouldRunStorageRefresh(force: Boolean = false): Boolean = synchronized(lock) {
        val now = clockMs()
        val elapsed = now - lastStorageScanMs
        if (force || lastStorageScanMs == NEVER_RUN || elapsed < 0L || elapsed >= storageScanCooldownMs) {
            lastStorageScanMs = now
            true
        } else {
            false
        }
    }

    fun shouldRunPackageRefresh(force: Boolean = false): Boolean = synchronized(lock) {
        val now = clockMs()
        val elapsed = now - lastPackageQueryMs
        if (force || lastPackageQueryMs == NEVER_RUN || elapsed < 0L || elapsed >= packageQueryCooldownMs) {
            lastPackageQueryMs = now
            true
        } else {
            false
        }
    }

    fun invalidateStorageRefresh() = synchronized(lock) {
        lastStorageScanMs = NEVER_RUN
    }

    fun invalidatePackageRefresh() = synchronized(lock) {
        lastPackageQueryMs = NEVER_RUN
    }

    companion object {
        const val DEFAULT_STORAGE_SCAN_COOLDOWN_MS = 5L * 60_000L
        const val DEFAULT_PACKAGE_QUERY_COOLDOWN_MS = 2L * 60_000L
        private const val NEVER_RUN = Long.MIN_VALUE
    }
}
