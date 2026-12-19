package net.cronosac.paper;

import java.util.Locale;
import java.util.Optional;

public enum CheckType {
    SPEED("speed", "Speed"),
    FLIGHT("flight", "Flight"),
    REACH("reach", "Reach"),
    KILLAURA("killaura", "KillAura"),
    BLOCKREACH("blockreach", "BlockReach"),
    TIMER("timer", "Timer");

    private final String key;
    private final String displayName;

    CheckType(String key, String displayName) {
        this.key = key;
        this.displayName = displayName;
    }

    public String key() {
        return key;
    }

    public String displayName() {
        return displayName;
    }

    public static Optional<CheckType> fromKey(String value) {
        String normalized = value.toLowerCase(Locale.ROOT);
        for (CheckType check : values()) {
            if (check.key.equals(normalized)) {
                return Optional.of(check);
            }
        }
        return Optional.empty();
    }
}
