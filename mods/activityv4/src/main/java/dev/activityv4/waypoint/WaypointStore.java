package dev.activityv4.waypoint;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class WaypointStore {
    private static final String FILE_HEADER = "# Activity v4 Waypoints 1";
    private static final int LIMIT = 2048;
    private final Path file;
    private List<Waypoint> points = List.of();
    private UUID trackedWaypointId;

    public WaypointStore(Path storageFile) throws IOException {
        this.file = storageFile;
        if (Files.notExists(storageFile)) {
            return;
        }
        try (BufferedReader reader = Files.newBufferedReader(storageFile);){
            String line;
            if (!FILE_HEADER.equals(reader.readLine())) {
                throw new IOException("Unrecognized waypoint file");
            }
            ArrayList<Waypoint> loadedPoints = new ArrayList<Waypoint>();
            HashSet<UUID> seenIds = new HashSet<UUID>();
            HashMap<UUID, String[]> metadataById = new HashMap<UUID, String[]>();
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("# meta\t")) {
                    String[] metaFields = line.split("\t", -1);
                    if (metaFields.length != 4) {
                        throw new IOException("Invalid waypoint metadata");
                    }
                    try {
                        metadataById.put(UUID.fromString(metaFields[1]), new String[]{WaypointStore.decodeBase64(metaFields[2]), WaypointStore.decodeBase64(metaFields[3])});
                        continue;
                    }
                    catch (IllegalArgumentException badMetaId) {
                        throw new IOException("Invalid waypoint metadata", badMetaId);
                    }
                }
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] columns = line.split("\t", -1);
                if (columns.length != 8 || loadedPoints.size() >= 2048) {
                    throw new IOException("Invalid waypoint row");
                }
                Waypoint waypoint = new Waypoint(UUID.fromString(columns[0]), columns[7], columns[1], Integer.parseInt(columns[2]), columns[3].equals("?") ? 0 : Integer.parseInt(columns[3]), Integer.parseInt(columns[4]), Integer.parseInt(columns[5]), !columns[3].equals("?"), Integer.parseInt(columns[5]) > 0 ? "Base Finder" : "Manual", "");
                if (!seenIds.add(waypoint.id())) {
                    throw new IOException("Duplicate waypoint ID");
                }
                if (columns[6].equals("yes")) {
                    this.trackedWaypointId = waypoint.id();
                }
                loadedPoints.add(waypoint);
            }
            this.points = loadedPoints.stream().map(point -> {
                String[] metadata = metadataById.get(point.id());
                return metadata == null ? point : new Waypoint(point.id(), point.name(), point.dimension(), point.x(), point.y(), point.z(), point.score(), point.yKnown(), metadata[0], metadata[1]);
            }).toList();
        }
        catch (IllegalArgumentException parseFailure) {
            throw new IOException("Invalid waypoint coordinates or ID", parseFailure);
        }
    }

    static Path scopedFile(Path directory, String scopeName) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(scopeName.getBytes(StandardCharsets.UTF_8));
            String hashName = HexFormat.of().formatHex(digest, 0, 16);
            return directory.resolve(hashName + ".txt");
        }
        catch (NoSuchAlgorithmException missingAlgorithm) {
            throw new IllegalStateException(missingAlgorithm);
        }
    }

    public List<Waypoint> points() {
        return this.points;
    }

    public UUID trackedId() {
        return this.trackedWaypointId;
    }

    public Waypoint tracked() {
        return this.points.stream().filter(point -> point.id().equals(this.trackedWaypointId)).findFirst().orElse(null);
    }

    public Waypoint add(String name, String dimension, int x, int y, int z) throws IOException {
        return this.insertPoint(new Waypoint(UUID.randomUUID(), name, dimension, x, y, z, 0), true);
    }

    public Waypoint addPartial(String name, String dimension, int x, Integer knownY, int z) throws IOException {
        return this.insertPoint(new Waypoint(UUID.randomUUID(), name, dimension, x, knownY == null ? 0 : knownY, z, 0, knownY != null, "Manual", ""), true);
    }

    public Waypoint addBase(String dimension, int x, int y, int z, int score, boolean shouldTrack) throws IOException {
        if (this.baseNear(dimension, x, y, z) != null) {
            return null;
        }
        int baseCount = 0;
        for (Waypoint existingPoint : this.points) {
            if (!existingPoint.isBase()) continue;
            ++baseCount;
        }
        if (score <= 0) {
            throw new IllegalArgumentException("A base needs a positive score");
        }
        int firstNumber = baseCount + 1;
        String baseName = "Base " + firstNumber;
        int nameNumber = baseCount + 1;
        while (this.hasPointNamed(baseName)) {
            int nextNumber = ++nameNumber;
            baseName = "Base " + nextNumber;
        }
        return this.insertPoint(new Waypoint(UUID.randomUUID(), baseName, dimension, x, y, z, score), shouldTrack);
    }

    Waypoint baseNear(String dimension, int x, int y, int z) {
        for (Waypoint point : this.points) {
            if (!point.isBase() || !point.dimension().equals(dimension) || Math.abs(point.y() - y) > 12 || !(Math.hypot((double)point.x() - (double)x, (double)point.z() - (double)z) <= 20.0)) continue;
            return point;
        }
        return null;
    }

    private boolean hasPointNamed(String name) {
        return this.points.stream().anyMatch(point -> point.name().equals(name));
    }

    private Waypoint insertPoint(Waypoint waypoint, boolean shouldTrack) throws IOException {
        if (this.points.size() >= 2048) {
            throw new IOException("Waypoint limit reached");
        }
        ArrayList<Waypoint> updatedPoints = new ArrayList<Waypoint>(this.points);
        updatedPoints.addFirst(waypoint);
        this.commit(updatedPoints, shouldTrack ? waypoint.id() : this.trackedWaypointId);
        return waypoint;
    }

    public void track(UUID waypointId) throws IOException {
        if (waypointId != null && this.points.stream().noneMatch(point -> point.id().equals(waypointId))) {
            return;
        }
        if (Objects.equals(waypointId, this.trackedWaypointId)) {
            return;
        }
        this.commit(this.points, waypointId);
    }

    public void remove(UUID waypointId) throws IOException {
        List<Waypoint> remainingPoints = this.points.stream().filter(point -> !point.id().equals(waypointId)).toList();
        if (remainingPoints.size() != this.points.size()) {
            this.commit(remainingPoints, waypointId.equals(this.trackedWaypointId) ? null : this.trackedWaypointId);
        }
    }

    public Waypoint addEvidence(String name, String dimension, int x, Integer y, int z, String source, String detail, boolean shouldTrack) throws IOException {
        List<Waypoint> addedPoints = this.addEvidenceBatch(List.of(new WaypointEvidence(name, dimension, x, y, z, source, detail)), shouldTrack);
        return addedPoints.isEmpty() ? null : addedPoints.getFirst();
    }

    public List<Waypoint> addEvidenceBatch(List<WaypointEvidence> evidenceList, boolean shouldTrack) throws IOException {
        ArrayList<Waypoint> updatedPoints = new ArrayList<Waypoint>(this.points);
        ArrayList<Waypoint> newPoints = new ArrayList<Waypoint>();
        HashSet<String> knownKeys = new HashSet<String>();
        for (Waypoint existingPoint : this.points) {
            knownKeys.add(WaypointStore.evidenceKey(existingPoint.source(), existingPoint.dimension(), existingPoint.x(), existingPoint.yKnown() ? Integer.valueOf(existingPoint.y()) : null, existingPoint.z()));
        }
        UUID newTrackedId = this.trackedWaypointId;
        for (WaypointEvidence evidence : evidenceList) {
            if (!knownKeys.add(WaypointStore.evidenceKey(evidence.source(), evidence.dimension(), evidence.x(), evidence.y(), evidence.z()))) continue;
            if (updatedPoints.size() >= 2048) {
                throw new IOException("Waypoint limit reached");
            }
            Waypoint waypoint = new Waypoint(UUID.randomUUID(), evidence.name(), evidence.dimension(), evidence.x(), evidence.y() == null ? 0 : evidence.y(), evidence.z(), 0, evidence.y() != null, evidence.source(), evidence.detail());
            updatedPoints.addFirst(waypoint);
            newPoints.add(waypoint);
            if (!shouldTrack) continue;
            newTrackedId = waypoint.id();
        }
        if (!newPoints.isEmpty()) {
            this.commit(updatedPoints, newTrackedId);
        }
        return List.copyOf(newPoints);
    }

    private static String evidenceKey(String source, String dimension, int x, Integer y, int z) {
        int zPart = z;
        String yPart = String.valueOf(y == null ? "?" : y);
        int xPart = x;
        String dimensionPart = dimension;
        String sourcePart = source;
        return sourcePart + "|" + dimensionPart + "|" + xPart + "|" + yPart + "|" + zPart;
    }

    public void update(UUID waypointId, String name, String dimension, int x, Integer y, int z) throws IOException {
        ArrayList<Waypoint> editedPoints = new ArrayList<Waypoint>(this.points);
        for (int index = 0; index < editedPoints.size(); ++index) {
            Waypoint previous = editedPoints.get(index);
            if (!previous.id().equals(waypointId)) continue;
            editedPoints.set(index, new Waypoint(waypointId, name, dimension, x, y == null ? 0 : y, z, previous.score(), y != null, previous.source(), previous.detail()));
            this.commit(editedPoints, this.trackedWaypointId);
            return;
        }
        throw new IOException("Waypoint no longer exists");
    }

    public void export(Path destination) throws IOException {
        WaypointStore.write(destination, WaypointStore.serialize(this.points, this.trackedWaypointId));
    }

    private void commit(List<Waypoint> newPoints, UUID newTrackedId) throws IOException {
        WaypointStore.write(this.file, WaypointStore.serialize(newPoints, newTrackedId));
        this.points = List.copyOf(newPoints);
        this.trackedWaypointId = newTrackedId;
    }

    private static String serialize(List<Waypoint> waypoints, UUID trackedId) {
        StringBuilder builder = new StringBuilder(FILE_HEADER).append("\n# ID\tDimension\tX\tY\tZ\tBase score\tTracked\tName\n");
        for (Waypoint point : waypoints) {
            if (!point.detail().isEmpty() || !point.source().equals(point.score() > 0 ? "Base Finder" : "Manual")) {
                builder.append("# meta\t").append(point.id()).append('\t').append(WaypointStore.encodeBase64(point.source())).append('\t').append(WaypointStore.encodeBase64(point.detail())).append('\n');
            }
            builder.append(point.id()).append('\t').append(point.dimension()).append('\t').append(point.x()).append('\t').append(point.yKnown() ? Integer.toString(point.y()) : "?").append('\t').append(point.z()).append('\t').append(point.score()).append('\t').append(point.id().equals(trackedId) ? "yes" : "no").append('\t').append(point.name()).append('\n');
        }
        return builder.toString();
    }

    private static String encodeBase64(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String decodeBase64(String encoded) {
        return new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
    }

    static void write(Path target, String contents) throws IOException {
        Path parentDirectory = target.toAbsolutePath().getParent();
        Files.createDirectories(parentDirectory);
        Path tempFile = Files.createTempFile(parentDirectory, ".activityv4-", ".tmp");
        try {
            Files.writeString(tempFile, (CharSequence)contents, StandardCharsets.UTF_8);
            try {
                Files.move(tempFile, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            catch (AtomicMoveNotSupportedException atomicUnsupported) {
                Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        finally {
            Files.deleteIfExists(tempFile);
        }
    }

    public record WaypointEvidence(String name, String dimension, int x, Integer y, int z, String source, String detail) {
    }
}
