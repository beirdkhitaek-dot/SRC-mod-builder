package dev.activityv4.access;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

public final class AccessManager {
    private static final Set<String> BETA = Set.of("schematicbuilder", "areaminer", "areadigout", "avacadoareaminer", "spawnerprotect");
    private static final Set<String> TESTER = Set.of("testerdiagnostics", "wtap", "jumpreset", "cooldownguard", "combatcoach");
    private static final Path ROLES_DIRECTORY = FabricLoader.getInstance().getConfigDir().resolve("haker/roles");
    private static Map<UUID, AccessCodeCodec.RoleClaim> claims = Map.of();
    private static long lastReloadMillis;
    private static int revision;
    private static String status;
    private static PublicKey key;

    private AccessManager() {
    }

    public static String canonical(String moduleName) {
        int cleanPrefixLength;
        if (moduleName == null) {
            return "";
        }
        String lowerCased = moduleName.toLowerCase(Locale.ROOT);
        for (cleanPrefixLength = 0; cleanPrefixLength < lowerCased.length() && AccessManager.isAsciiAlphanumeric(lowerCased.charAt(cleanPrefixLength)); ++cleanPrefixLength) {
        }
        if (cleanPrefixLength == lowerCased.length()) {
            return lowerCased;
        }
        StringBuilder canonicalName = new StringBuilder(lowerCased.length()).append(lowerCased, 0, cleanPrefixLength);
        for (int index = cleanPrefixLength + 1; index < lowerCased.length(); ++index) {
            if (!AccessManager.isAsciiAlphanumeric(lowerCased.charAt(index))) continue;
            canonicalName.append(lowerCased.charAt(index));
        }
        return canonicalName.toString();
    }

    private static boolean isAsciiAlphanumeric(char character) {
        return character >= 'a' && character <= 'z' || character >= '0' && character <= '9';
    }

    public static boolean betaModule(String moduleName) {
        if (BetaModuleNames.betaName(moduleName)) {
            return true;
        }
        return BETA.contains(AccessManager.canonical(moduleName));
    }

    public static boolean testerModule(String moduleName) {
        return TESTER.contains(AccessManager.canonical(moduleName));
    }

    public static boolean permitted(String moduleName, AccessCodeCodec.AccessRole role) {
        return AccessManager.testerModule(moduleName) ? role.tester() : !AccessManager.betaModule(moduleName) || role.beta();
    }

    public static boolean allowed(String moduleName) {
        return AccessManager.permitted(moduleName, AccessManager.current());
    }

    public static boolean locked(String moduleName) {
        return !AccessManager.allowed(moduleName);
    }

    public static UUID identity() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return null;
        }
        return client.player != null ? client.player.getUuid() : client.getSession().getUuidOrNull();
    }

    public static AccessCodeCodec.AccessRole current() {
        return OwnerEdition.enabled() ? AccessCodeCodec.AccessRole.OWNER : AccessManager.role(AccessManager.identity());
    }

    public static AccessCodeCodec.AccessRole role(UUID playerId) {
        if (playerId == null) {
            return AccessCodeCodec.AccessRole.NONE;
        }
        if (OwnerEdition.enabled() && playerId.equals(AccessManager.identity())) {
            return AccessCodeCodec.AccessRole.OWNER;
        }
        AccessCodeCodec.RoleClaim claim = claims.get(playerId);
        return claim != null && claim.active(Instant.now().getEpochSecond()) ? claim.role() : AccessCodeCodec.AccessRole.NONE;
    }

    public static int revision() {
        return revision;
    }

    public static String status() {
        return OwnerEdition.enabled() ? "Owner edition \u00b7 Beta and Tester unlocked; no access code required." : status;
    }

    public static Path directory() {
        return ROLES_DIRECTORY;
    }

    private static PublicKey key() throws Exception {
        if (key == null) {
            try (InputStream keyStream = AccessManager.class.getResourceAsStream("/assets/activityv4/access/issuer-public.key");){
                if (keyStream == null) {
                    throw new GeneralSecurityException("Issuer public key is missing");
                }
                key = AccessCodeCodec.publicKey(Base64.getDecoder().decode(new String(keyStream.readAllBytes(), StandardCharsets.US_ASCII).trim()));
            }
        }
        return key;
    }

    public static void tick() {
        if (System.currentTimeMillis() - lastReloadMillis > 2000L) {
            AccessManager.reload();
        }
    }

    public static void reload() {
        lastReloadMillis = System.currentTimeMillis();
        HashMap<UUID, AccessCodeCodec.RoleClaim> loadedClaims = new HashMap<UUID, AccessCodeCodec.RoleClaim>();
        int rejectedCount = 0;
        try {
            Files.createDirectories(ROLES_DIRECTORY);
            try (Stream<Path> roleFiles = Files.list(ROLES_DIRECTORY);){
                for (Path roleFile : roleFiles.filter(candidate -> candidate.getFileName().toString().endsWith(".haker-role")).limit(256L).toList()) {
                    if (!Files.isRegularFile(roleFile, LinkOption.NOFOLLOW_LINKS) || Files.size(roleFile) > 4096L) {
                        ++rejectedCount;
                        continue;
                    }
                    try {
                        AccessCodeCodec.RoleClaim claim = AccessCodeCodec.verify(Files.readString(roleFile), AccessManager.key(), Instant.now().getEpochSecond());
                        AccessCodeCodec.RoleClaim existingClaim = loadedClaims.get(claim.subject());
                        if (existingClaim != null && claim.role().rank <= existingClaim.role().rank && (claim.role() != existingClaim.role() || claim.expiresAt() <= existingClaim.expiresAt())) continue;
                        loadedClaims.put(claim.subject(), claim);
                    }
                    catch (Exception invalidFile) {
                        ++rejectedCount;
                    }
                }
            }
            if (rejectedCount > 0) {
                int ignoredCount = rejectedCount;
                status = ignoredCount + " invalid or expired access file(s) ignored.";
            }
        }
        catch (Exception readFailure) {
            String failureType = readFailure.getClass().getSimpleName();
            status = "Could not read access files: " + failureType;
        }
        if (!loadedClaims.equals(claims)) {
            claims = Map.copyOf(loadedClaims);
            ++revision;
        }
    }

    public static String importCode(String accessCode) {
        try {
            String computedStatus;
            AccessCodeCodec.RoleClaim claim = AccessCodeCodec.verify(accessCode, AccessManager.key(), Instant.now().getEpochSecond());
            Files.createDirectories(ROLES_DIRECTORY);
            String grantId = String.valueOf(claim.grant());
            Path destination = ROLES_DIRECTORY.resolve(grantId + ".haker-role");
            Path tempFile = Files.createTempFile(ROLES_DIRECTORY, "import-", ".tmp");
            try {
                String trimmedCode = accessCode.trim();
                Files.writeString(tempFile, (CharSequence)(trimmedCode + "\n"), StandardCharsets.UTF_8);
                try {
                    Files.move(tempFile, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                }
                catch (AtomicMoveNotSupportedException atomicUnsupported) {
                    Files.move(tempFile, destination, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            finally {
                Files.deleteIfExists(tempFile);
            }
            AccessManager.reload();
            if (claim.subject().equals(AccessManager.identity())) {
                String ownLabel = claim.role().label;
                computedStatus = ownLabel + " access activated.";
            } else {
                String holderName = claim.name();
                String badgeLabel = claim.role().label;
                computedStatus = "Imported signed " + badgeLabel + " badge for " + holderName + "; your own access is unchanged.";
            }
            status = computedStatus;
        }
        catch (Exception failure) {
            String reason = failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage();
            status = "Access code rejected: " + reason;
        }
        return status;
    }

    static {
        status = "Paste a signed access code or place .haker-role files in config/haker/roles.";
    }
}
