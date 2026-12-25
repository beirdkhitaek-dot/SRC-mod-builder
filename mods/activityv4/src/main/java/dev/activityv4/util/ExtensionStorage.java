package dev.activityv4.util;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class ExtensionStorage {
    private ExtensionStorage() {
    }

    public static Path getStorageDirectory() {
        Path directory = FabricLoader.getInstance().getConfigDir().resolve("activityv4").resolve("extensions");
        try {
            Files.createDirectories(directory);
        }
        catch (Exception creationError) {
            ActivityLog.LOGGER.warn("Couldn't create {}", (Object)directory, (Object)creationError);
        }
        return directory;
    }

    public static Path resolveStorageFile(String fileName) {
        return ExtensionStorage.getStorageDirectory().resolve(fileName);
    }
}
