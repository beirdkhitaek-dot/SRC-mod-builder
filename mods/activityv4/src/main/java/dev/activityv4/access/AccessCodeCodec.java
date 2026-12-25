package dev.activityv4.access;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.SignatureException;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;

public final class AccessCodeCodec {
    private AccessCodeCodec() {
    }

    public static byte[] payload(RoleClaim claim) {
        if (claim.role() == AccessRole.NONE || claim.issuedAt() < 0L || claim.expiresAt() <= claim.issuedAt() || !claim.name().matches("[A-Za-z0-9_]{1,16}")) {
            throw new IllegalArgumentException("Invalid role claim");
        }
        String holderName = claim.name();
        String grantId = String.valueOf(claim.grant());
        long expiry = claim.expiresAt();
        long issued = claim.issuedAt();
        String roleName = claim.role().name();
        String subjectId = String.valueOf(claim.subject());
        return ("HAKER-ROLE-V1\n" + subjectId + "\n" + roleName + "\n" + issued + "\n" + expiry + "\n" + grantId + "\n" + holderName + "\n").getBytes(StandardCharsets.UTF_8);
    }

    public static String issue(RoleClaim claim, PrivateKey signingKey) throws GeneralSecurityException {
        byte[] payloadBytes = AccessCodeCodec.payload(claim);
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(signingKey);
        signer.update(payloadBytes);
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String encodedSignature = encoder.encodeToString(signer.sign());
        String encodedPayload = encoder.encodeToString(payloadBytes);
        return "haker1." + encodedPayload + "." + encodedSignature;
    }

    public static RoleClaim verify(String accessCode, PublicKey issuerKey, long nowSeconds) throws GeneralSecurityException {
        try {
            if (accessCode == null || accessCode.length() > 4096) {
                throw new IllegalArgumentException();
            }
            String[] parts = accessCode.trim().split("\\.", -1);
            if (parts.length != 3 || !parts[0].equals("haker1")) {
                throw new IllegalArgumentException();
            }
            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            byte[] signatureBytes = Base64.getUrlDecoder().decode(parts[2]);
            Signature verifier = Signature.getInstance("Ed25519");
            verifier.initVerify(issuerKey);
            verifier.update(payloadBytes);
            if (signatureBytes.length != 64 || !verifier.verify(signatureBytes)) {
                throw new SignatureException("Access signature is invalid");
            }
            String[] lines = new String(payloadBytes, StandardCharsets.UTF_8).split("\n", -1);
            if (lines.length != 8 || !lines[0].equals("HAKER-ROLE-V1") || !lines[7].isEmpty()) {
                throw new IllegalArgumentException();
            }
            RoleClaim claim = new RoleClaim(UUID.fromString(lines[1]), AccessRole.valueOf(lines[2]), Long.parseLong(lines[3]), Long.parseLong(lines[4]), UUID.fromString(lines[5]), lines[6]);
            if (!Arrays.equals(payloadBytes, AccessCodeCodec.payload(claim)) || !claim.active(nowSeconds)) {
                throw new SignatureException("Access has expired or is not active yet");
            }
            return claim;
        }
        catch (IllegalArgumentException parseFailure) {
            throw new SignatureException("Invalid access file", parseFailure);
        }
    }

    public static PublicKey publicKey(byte[] encodedKey) throws GeneralSecurityException {
        return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(encodedKey));
    }

    public record RoleClaim(UUID subject, AccessRole role, long issuedAt, long expiresAt, UUID grant, String name) {
        public boolean active(long nowSeconds) {
            return this.role != AccessRole.NONE && this.issuedAt <= nowSeconds + 60L && this.expiresAt > nowSeconds;
        }
    }

    public static enum AccessRole {
        NONE(0, "Member"),
        BETA(1, "Beta"),
        MEDIA(2, "Media"),
        OWNER(3, "Owner");

        public final int rank;
        public final String label;

        private AccessRole(int rankValue, String labelText) {
            this.rank = rankValue;
            this.label = labelText;
        }

        public boolean beta() {
            return this != NONE;
        }

        public boolean tester() {
            return this == OWNER;
        }
    }
}
