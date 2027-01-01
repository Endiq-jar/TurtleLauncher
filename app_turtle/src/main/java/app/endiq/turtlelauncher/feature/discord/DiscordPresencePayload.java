package app.endiq.turtlelauncher.feature.discord;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.net.URI;
import java.util.regex.Pattern;

/** SDK field limits, applied before JNI without splitting surrogate pairs. */
public final class DiscordPresencePayload {
    private static final int DEFAULT_MAX_LENGTH = 128;
    private static final int DEFAULT_MIN_LENGTH = 2;
    private static final Pattern SCHEME_PREFIX = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*://");

    private DiscordPresencePayload() {
    }

    @NonNull
    public static String text(@Nullable String value) {
        return text(value, DEFAULT_MAX_LENGTH, DEFAULT_MIN_LENGTH);
    }

    @NonNull
    public static String text(@Nullable String value, int maximum, int minimum) {
        if (value == null) return "";
        String trimmed = value.trim();
        int count = trimmed.codePointCount(0, trimmed.length());
        if (count < minimum) return "";
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, Math.min(count, maximum)));
    }

    /**
     * Normalizes and validates a Rich Presence button link. Users very commonly paste a
     * bare link (e.g. "discord.gg/invite") with no scheme - rather than silently dropping
     * the button (previous behavior: a scheme-less value failed URI's host check and this
     * returned null with no feedback anywhere), assume https:// for any value that doesn't
     * already declare its own scheme.
     */
    @Nullable
    public static String buttonUrl(@Nullable String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        if (trimmed.isEmpty()) return null;
        String candidate = SCHEME_PREFIX.matcher(trimmed).find() ? trimmed : "https://" + trimmed;
        if (candidate.length() > 512) return null; // truncating a URL can change its destination or invalidate it
        URI uri;
        try {
            uri = new URI(candidate);
        } catch (Exception e) {
            return null;
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme != null && (scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))
                && host != null && !host.isEmpty()) {
            return candidate;
        }
        return null;
    }
}
