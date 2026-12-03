package dadic.common;

import java.util.Locale;

public final class NamePolicy {

    private NamePolicy() {
    }

    public static String normalize(String raw) {
        return raw == null ? "" : raw.strip().toUpperCase(Locale.ROOT);
    }
}
