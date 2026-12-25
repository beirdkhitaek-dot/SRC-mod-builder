package dev.activityv4.license;

import dev.activityv4.access.AccessManager;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;

public final class LicenseVerifier {
    private static boolean licenseChecked;
    private static UUID authorized;

    private LicenseVerifier() {
    }

    private static String[] verifySignedToken(String token, String expectedPrefix, byte[] publicKeyDer) throws Exception {
        if (token == null || token.length() > 2048) {
            throw new SecurityException("Invalid license");
        }
        String[] parts = token.trim().split("\\.", -1);
        if (parts.length != 3 || !parts[0].equals(expectedPrefix)) {
            throw new SecurityException("Invalid format");
        }
        byte[] payload = Base64.getUrlDecoder().decode(parts[1]);
        byte[] signatureBytes = Base64.getUrlDecoder().decode(parts[2]);
        PublicKey publicKey = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(publicKeyDer));
        Signature verifier = Signature.getInstance("Ed25519");
        verifier.initVerify(publicKey);
        verifier.update(payload);
        if (signatureBytes.length != 64 || !verifier.verify(signatureBytes)) {
            throw new SecurityException("Invalid signature");
        }
        return new String(payload, StandardCharsets.UTF_8).split("\n", -1);
    }

    public static UUID verify(String ticket, byte[] publicKeyDer, long nowEpochSeconds) throws Exception {
        String[] ticketLines = LicenseVerifier.verifySignedToken(ticket, "av4", publicKeyDer);
        if (ticketLines.length != 7 || !ticketLines[0].equals("ACTIVITYV4-LICENSE-V1") || !ticketLines[6].isEmpty()) {
            throw new SecurityException("Invalid ticket");
        }
        UUID playerId = UUID.fromString(ticketLines[1]);
        Long.parseUnsignedLong(ticketLines[2]);
        long issuedAt = Long.parseLong(ticketLines[3]);
        long expiresAt = Long.parseLong(ticketLines[4]);
        UUID.fromString(ticketLines[5]);
        if (issuedAt < 0L || issuedAt > nowEpochSeconds + 60L || expiresAt <= nowEpochSeconds || expiresAt <= issuedAt || expiresAt - issuedAt > 600L) {
            throw new SecurityException("Expired ticket");
        }
        return playerId;
    }

    private static String resource(String fileName) throws Exception {
        String resourceName = fileName;
        try (InputStream stream = LicenseVerifier.class.getResourceAsStream("/assets/activity_v4/auth/" + resourceName);){
            if (stream == null) {
                throw new IOException("Missing resource");
            }
            String contents = new String(stream.readAllBytes(), StandardCharsets.UTF_8).trim();
            return contents;
        }
    }

    public static synchronized UUID localLicense() {
        if (licenseChecked) {
            return authorized;
        }
        licenseChecked = true;
        try {
            authorized = AccessManager.identity();
        }
        catch (RuntimeException identityFailure) {
            authorized = null;
        }
        return authorized;
    }

    public static boolean start() {
        LicenseVerifier.localLicense();
        return true;
    }
}
