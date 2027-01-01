package app.endiq.turtlelauncher.event.single

/**
 * Broadcast when the version list is refreshed.
 * Version refreshes happen asynchronously, so event handling must move to the UI thread.
 * @see app.endiq.turtlelauncher.feature.version.VersionsManager
 */
class RefreshVersionsEvent(val mode: MODE) {
    enum class MODE {
        START, END
    }
}