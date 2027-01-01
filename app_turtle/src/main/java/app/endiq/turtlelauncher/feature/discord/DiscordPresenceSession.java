package app.endiq.turtlelauncher.feature.discord;

import androidx.annotation.Nullable;

/** Logical activity timing is independent of native SDK/Activity recreation. Actor-thread only. */
public class DiscordPresenceSession {
    @Nullable
    private String version;
    private long startedAt;

    @Nullable
    public String getVersion() {
        return version;
    }

    public long getStartedAt() {
        return startedAt;
    }

    public void start(@Nullable String version, long now) {
        boolean sameVersion = this.version == null ? version == null : this.version.equals(version);
        if (!sameVersion || startedAt == 0L) startedAt = now;
        this.version = version;
    }

    public void reset() {
        version = null;
        startedAt = 0L;
    }
}
