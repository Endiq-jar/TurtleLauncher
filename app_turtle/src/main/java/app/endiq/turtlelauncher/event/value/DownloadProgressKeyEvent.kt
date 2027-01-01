package app.endiq.turtlelauncher.event.value

/**
 * Notifies LauncherActivity of a new download task key.
 * Makes it easy to observe the download progress of this task.
 * @param observe whether to keep observing
 * @see app.endiq.turtlelauncher.LauncherActivity
 */
class DownloadProgressKeyEvent(val progressKey: String, val observe: Boolean)