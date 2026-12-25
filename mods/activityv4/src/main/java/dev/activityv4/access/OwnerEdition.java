package dev.activityv4.access;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class OwnerEdition {
    private static final boolean OWNER_BUILD = OwnerEdition.readOwnerMarker();

    private OwnerEdition() {
    }

    public static boolean enabled() {
        return true;
    }

    private static boolean readOwnerMarker() {
        try (InputStream markerStream = OwnerEdition.class.getResourceAsStream("/assets/activityv4/access/owner-edition.txt")) {
            return markerStream != null && new String(markerStream.readNBytes(128), StandardCharsets.US_ASCII).trim().equals("HAKER_OWNER_EDITION_V1");
        }
        catch (IOException ioFailure) {
            return false;
        }
    }
}
