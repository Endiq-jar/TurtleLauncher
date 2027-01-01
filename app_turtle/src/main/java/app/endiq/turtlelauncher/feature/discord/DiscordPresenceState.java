package app.endiq.turtlelauncher.feature.discord;

import androidx.annotation.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/** Pure state shared by the service and regression tests. Game clients take priority. */
public class DiscordPresenceState<K> {
    private final LinkedHashMap<K, String> clients = new LinkedHashMap<>();

    public boolean isActive() {
        return !clients.isEmpty();
    }

    @Nullable
    public K getOwner() {
        K owner = null;
        for (Map.Entry<K, String> entry : clients.entrySet()) {
            // Last lease wins; a lease carrying a version beats one without.
            if (owner == null || entry.getValue() != null && !entry.getValue().isEmpty()) {
                owner = entry.getKey();
            }
        }
        return owner;
    }

    @Nullable
    public String getVersion() {
        String version = null;
        for (String value : clients.values()) {
            if (value != null && !value.isEmpty()) version = value;
        }
        return version;
    }

    public void update(K client, @Nullable String version) {
        clients.put(client, version != null && !version.isEmpty() ? version : null);
    }

    public void remove(K client) {
        clients.remove(client);
    }
}
