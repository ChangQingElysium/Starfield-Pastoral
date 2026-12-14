package com.stardew.craft.dimension;

import com.stardew.craft.StardewCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.stream.Stream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 新存档启动时安装预烘焙的星露谷区块文件（.mca）。
 *
 * 资源约定：
 * - pregen/stardew_valley/region_manifest.txt
 * - pregen/stardew_valley/region/<filename>.mca
 */
@SuppressWarnings("null")
public final class StardewValleyPrebuiltRegionInstaller {
    private StardewValleyPrebuiltRegionInstaller() {}

    private static final String MANIFEST_RESOURCE = "pregen/stardew_valley/region_manifest.txt";
    private static final String REGION_RESOURCE_PREFIX = "pregen/stardew_valley/region/";
    private static final String MARKER_FILE = "stardew_valley_pregen_installed.marker";
    private static final String RELOCATION_MARKER_FILE = "stardew_valley_pregen_relocation.marker";
    private static final String STAGING_DIRECTORY = ".stardew_valley_pregen_stage";
    private static final Pattern REGION_FILE_PATTERN = Pattern.compile("^r\\.(-?\\d+)\\.(-?\\d+)\\.mca$", Pattern.CASE_INSENSITIVE);
    private static final Pattern SHA256_PATTERN = Pattern.compile("^[0-9a-f]{64}$");
    private static final Pattern MANIFEST_VERSION_PATTERN = Pattern.compile(
            "^#\\s*pregen-version\\s+(\\d+)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final int REGION_BLOCK_SIZE = 512;
    private static final int PROTECTED_PLAYER_REGION_MIN = 36;

    /**
     * 预置地图版本号。改动 jar 里的 .mca 文件后把这个数 +1，
     * 老存档下次启动会检测到 marker 里 version 过期 → 覆盖安装 → 镇子更新到最新版。
     *
     * 注意：覆盖会抹掉玩家在 pregen 区域内放的方块（比如摆了椅子、铺了地板之类）。
     * 所以每次 +1 都是"强制小镇重置"的操作，要和版本发布节奏绑定。
     */
    public static final int CURRENT_PREGEN_VERSION = 19;

    private static final String MARKER_VERSION_PREFIX = "version=";
    private static final String MARKER_MANIFEST_PREFIX = "manifest=";

    public enum InstallResult {
        INSTALLED,
        UPGRADED,
        REPAIRED,
        ALREADY_PRESENT,
        NO_PREBUILT,
        FAILED;

        public boolean changedWorldFiles() {
            return this == INSTALLED || this == UPGRADED || this == REPAIRED;
        }
    }

    public static InstallResult installIfAvailable(MinecraftServer server) {
        try {
            Path worldRoot = server.getWorldPath(LevelResource.ROOT);
            Path marker = worldRoot.resolve(MARKER_FILE);
            Path targetDimensionDir = getTargetDimensionDir(worldRoot);
            Path targetRegionDir = targetDimensionDir.resolve("region");
            Path targetEntitiesDir = targetDimensionDir.resolve("entities");
            Path targetPoiDir = targetDimensionDir.resolve("poi");

            List<ManifestEntry> entries = readManifest();
            if (entries.isEmpty()) {
                return InstallResult.NO_PREBUILT;
            }
            String manifestHash = manifestFingerprint(entries);

            boolean hasRegions = hasAnyRegionFiles(targetRegionDir);
            boolean hasMarker = Files.exists(marker);
            MarkerState markerState = hasMarker ? readMarker(marker) : new MarkerState(0, "");
            int installedVersion = markerState.version();

            if (installedVersion > CURRENT_PREGEN_VERSION) {
                StardewCraft.LOGGER.error(
                    "[VALLEY_PREGEN] Refusing map downgrade: installed version {} is newer than bundled version {}",
                    installedVersion, CURRENT_PREGEN_VERSION);
                return InstallResult.FAILED;
            }

            boolean manifestMatches = compatibleInstalledManifest(manifestHash, markerState.manifestHash());
            if (hasMarker
                    && installedVersion >= CURRENT_PREGEN_VERSION
                    && manifestMatches
                    && installedCopyFilesPresent(targetRegionDir, entries)) {
                return InstallResult.ALREADY_PRESENT;
            }

            // 到这里意味着需要（重新）安装 — 全新存档、老 marker 缺 version、或显式版本过期。
            // 无 marker 但有 region 文件 = 老存档第一次跑带版本管理的 installer，installedVersion=0 < CURRENT → 升级。
            boolean upgrading = installedVersion < CURRENT_PREGEN_VERSION && (hasMarker || hasRegions);
            boolean repairing = !upgrading && (hasMarker || hasRegions);
            boolean replaceAllManagedFiles = !hasRegions || upgrading || !manifestMatches;
            if (upgrading) {
                StardewCraft.LOGGER.warn(
                    "[VALLEY_PREGEN] Upgrading pregen regions: {} -> {}. Player changes inside pregen area will be overwritten.",
                    installedVersion, CURRENT_PREGEN_VERSION);
            } else if (repairing) {
                StardewCraft.LOGGER.warn(
                    "[VALLEY_PREGEN] Repairing incomplete pregen installation at version {} (fullReplacement={}).",
                    installedVersion, replaceAllManagedFiles);
            }

            Path stagingDir = worldRoot.resolve(STAGING_DIRECTORY);
            deleteRecursively(stagingDir);
            Files.createDirectories(stagingDir);

            List<ManifestEntry> entriesToCopy = copyEntriesRequired(
                targetRegionDir, entries, replaceAllManagedFiles);
            try {
                stageManifestEntries(stagingDir, entriesToCopy);
                Path stagedTown = stagingDir.resolve("r.0.0.mca");
                if (Files.isRegularFile(stagedTown)) {
                    stageVerifiedChunk(stagedTown, 2, 0, "town_kennel.chunk",
                            "c29014e3bb3b928a52c8b97ae8277b668c3d0dfd03d558712afce3fa29169ff9",
                            "e485cce59f265cffebd55e27a07e771ec17b4b0e61ba69a9454f6890948743e0");
                    stageVerifiedChunk(stagedTown, 0, 2, "sisters_sewing_room.chunk",
                            "aeb951875f79c3689aacc8b85bca101d4b84af5c47fe9f4503899ee613e6656b",
                            "c8ac53ce875acec857619877f666ac9af8956cf5fd7af79f7ab147d480a41b18");
                    stageVerifiedChunk(stagedTown, 3, 1, "mayor_pickup_3_1.chunk",
                            "000f477190d8a09da3db51fc8c7fc62affe064d10e2a79de22bc36c35683e3e8",
                            "658598819dd6deb3814813142b599880c978e1dfdaeeed9f4ab3218e7e28c064");
                    stageVerifiedChunk(stagedTown, 4, 1, "mayor_pickup_4_1.chunk",
                            "112a6103dd825905f5b002aedb5551de4a0fb535bd97139eb6e4437a4552adc7",
                            "14a24cff9b8bf507b9f9e12190901d0c38a27d9fa1fb436da395d0c2eb6d55f7");
                    stageVerifiedChunk(stagedTown, 3, 2, "mayor_pickup_3_2.chunk",
                            "16351925bcaddbf1f5630191d257006928d61ee409dc0c1fc6e5c7523ba0804d",
                            "3281d1a1c8a52e98e22c72741c22886e8402937ab6016296cb6503840510c13e");
                    stageVerifiedChunk(stagedTown, 4, 2, "mayor_pickup_4_2.chunk",
                            "aca10098bbeca94a5945a079d9396205bd6ecdf25a1a5e944476b7a5d772684d",
                            "0aca78a118ce385552eb400320841e60b38e3d965b8fc536a4e1a26169c3eae3");
                }
                Path stagedStops = stagingDir.resolve("r.-1.-1.mca");
                if (Files.isRegularFile(stagedStops)) {
                    stageVerifiedChunk(stagedStops, -15, -12, "bus_stop_-15_-12.chunk",
                            "568f961092fdb9de299805361e299250ebf6ebcdf23e39847a9303773dca8de8",
                            "712faea4b37536fd11a29fb21aa3ad867d812ad39322be841a24464be506337f");
                    stageVerifiedChunk(stagedStops, -14, -12, "bus_stop_-14_-12.chunk",
                            "7efb069bf22efc90c4eeb5338f7650b152ff4c5b16e46fd26d7d81ae83251a1f",
                            "7d7a71f7bf04dfb1a9878914a0e927bcb9c52d898969d8fa2f64df2de76b55de");
                    stageVerifiedChunk(stagedStops, -5, -5, "bus_stop_-5_-5.chunk",
                            "4e6d80a496ce51a413156fd2be85c331504b184346308b9086f7460d96e4c22b",
                            "3adec67fd92858bf7754c45dfcd7f33b39e46d701663be8daacd5919a874e8dd");
                    stageVerifiedChunk(stagedStops, -4, -5, "bus_stop_-4_-5.chunk",
                            "fec26dc29e1aed2ab347c11cc7ee2e55255b04f9092e3c66d63c35911a4e9dd4",
                            "ec8a021b218b860ad2d69cdf56ac977bb4067c43fcd57259d68fa12d27fe2bda");
                    stageVerifiedChunk(stagedStops, -5, -4, "bus_stop_-5_-4.chunk",
                            "7838cb936c919e944248782787d81430bc476de51108c7ae5ddbd43751b150b3",
                            "5be419137742db054b7acf81f570c5c251bacd2b59169d0ed4641ba312ba6bac");
                    stageVerifiedChunk(stagedStops, -4, -4, "bus_stop_-4_-4.chunk",
                            "77b28ea5ae6813112784917bbe755648e777b13db4d67df0e8896e5136e3311a",
                            "425b7924bb3669fa36c78981253890cbdbae72d1c5e351e107df15a03348e490");
                }
                Path stagedStore = stagingDir.resolve("r.0.-1.mca");
                if (Files.isRegularFile(stagedStore)) {
                    stageVerifiedChunk(stagedStore, 1, -2, "pierre_checkout.chunk",
                            "2c871bc46b2fd2646edd9666007a2bda9d247c37319974fcec55706a436b7a4b",
                            "8a23882c9a63afb2e3a9f8c3fa294df265af2364dfc09e6cc4323775d1d60609");
                }
                Path stagedIsland = stagingDir.resolve("r.0.3.mca");
                if (Files.isRegularFile(stagedIsland)) {
                    stageInitialIsland(stagedIsland);
                }
            } catch (Exception e) {
                cleanupStagingDirectory(stagingDir);
                StardewCraft.LOGGER.error("[VALLEY_PREGEN] Failed staging prebuilt regions: {}", e.getMessage(), e);
                return InstallResult.FAILED;
            }

            try {
                Files.createDirectories(targetRegionDir);

                // 先完整 staging，再进入破坏性替换阶段。COPY 文件留到 atomic replace；
                // DELETE tombstone 以及新 manifest 已移除的旧公共 region 会被删除。
                Set<String> copyFileNames = new HashSet<>();
                for (ManifestEntry entry : entries) {
                    if (entry.action() == ManifestAction.COPY) {
                        copyFileNames.add(entry.fileName().toLowerCase());
                    }
                }
                int deleted = 0;
                if (replaceAllManagedFiles) {
                    deleted += cleanManagedMcaFiles(targetRegionDir, copyFileNames, true);
                    deleted += cleanManagedMcaFiles(targetEntitiesDir, Set.of(), false);
                    deleted += cleanManagedMcaFiles(targetPoiDir, Set.of(), false);
                }
                if (deleted > 0) {
                    StardewCraft.LOGGER.info("[VALLEY_PREGEN] Removed {} old pregen/interior .mca files", deleted);
                }

                Set<String> stagedCopyNames = new HashSet<>();
                for (ManifestEntry entry : entriesToCopy) {
                    stagedCopyNames.add(entry.fileName().toLowerCase());
                }
                int copied = 0;
                for (ManifestEntry entry : entries) {
                    Path target = targetRegionDir.resolve(entry.fileName());
                    if (entry.action() == ManifestAction.DELETE && replaceAllManagedFiles) {
                        Files.deleteIfExists(target);
                    } else if (entry.action() == ManifestAction.COPY
                            && stagedCopyNames.contains(entry.fileName().toLowerCase())) {
                        moveReplacing(stagingDir.resolve(entry.fileName()), target);
                        copied++;
                    }
                }

                writeMarker(marker, copyFileNames.size(), CURRENT_PREGEN_VERSION, manifestHash);
                if (upgrading || repairing) {
                    writeRelocationMarker(worldRoot.resolve(RELOCATION_MARKER_FILE), CURRENT_PREGEN_VERSION);
                }

                String operation = upgrading ? "Upgraded" : repairing ? "Repaired" : "Installed";
                StardewCraft.LOGGER.info("[VALLEY_PREGEN] {} prebuilt regions (version {}): {} copied, {} managed",
                    operation, CURRENT_PREGEN_VERSION, copied, copyFileNames.size());
                return upgrading ? InstallResult.UPGRADED : repairing ? InstallResult.REPAIRED : InstallResult.INSTALLED;
            } finally {
                cleanupStagingDirectory(stagingDir);
            }
        } catch (Exception e) {
            StardewCraft.LOGGER.error("[VALLEY_PREGEN] Failed installing prebuilt regions: {}", e.getMessage(), e);
            return InstallResult.FAILED;
        }
    }

    private static void writeMarker(Path marker, int fileCount, int version, String manifestHash) throws IOException {
        Path temporary = marker.resolveSibling(marker.getFileName() + ".tmp");
        Files.writeString(temporary,
            "installed=" + fileCount + "\n"
                + MARKER_VERSION_PREFIX + version + "\n"
                + MARKER_MANIFEST_PREFIX + manifestHash + "\n",
            StandardCharsets.UTF_8);
        moveReplacing(temporary, marker);
    }

    private static void writeRelocationMarker(Path marker, int version) throws IOException {
        Path temporary = marker.resolveSibling(marker.getFileName() + ".tmp");
        Files.writeString(temporary, MARKER_VERSION_PREFIX + version + "\n", StandardCharsets.UTF_8);
        moveReplacing(temporary, marker);
    }

    public static int getRequiredRelocationVersion(MinecraftServer server) {
        try {
            Path marker = server.getWorldPath(LevelResource.ROOT).resolve(RELOCATION_MARKER_FILE);
            if (!Files.exists(marker)) {
                return 0;
            }
            return readMarker(marker).version();
        } catch (Exception e) {
            StardewCraft.LOGGER.warn("[VALLEY_PREGEN] Failed reading relocation marker: {}", e.getMessage());
            return 0;
        }
    }

    private static MarkerState readMarker(Path marker) {
        int version = 1;
        String manifestHash = "";
        try (BufferedReader r = Files.newBufferedReader(marker, StandardCharsets.UTF_8)) {
            String line;
            while ((line = r.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.startsWith(MARKER_VERSION_PREFIX)) {
                    try {
                        version = Integer.parseInt(trimmed.substring(MARKER_VERSION_PREFIX.length()).trim());
                    } catch (NumberFormatException ignored) {
                        version = 1;
                    }
                } else if (trimmed.startsWith(MARKER_MANIFEST_PREFIX)) {
                    manifestHash = trimmed.substring(MARKER_MANIFEST_PREFIX.length()).trim().toLowerCase();
                }
            }
        } catch (IOException ignored) {}
        return new MarkerState(version, manifestHash);
    }

    public static boolean hasInstalledPrebuilt(MinecraftServer server) {
        try {
            Path worldRoot = server.getWorldPath(LevelResource.ROOT);
            Path marker = worldRoot.resolve(MARKER_FILE);
            if (!Files.exists(marker)) {
                return false;
            }
            Path targetRegionDir = getTargetRegionDir(worldRoot);
            List<ManifestEntry> entries = readManifest();
            MarkerState state = readMarker(marker);
            return !entries.isEmpty()
                && state.version() >= CURRENT_PREGEN_VERSION
                && compatibleInstalledManifest(manifestFingerprint(entries), state.manifestHash())
                && installedCopyFilesPresent(targetRegionDir, entries);
        } catch (Exception e) {
            StardewCraft.LOGGER.warn("[VALLEY_PREGEN] Failed checking prebuilt state: {}", e.getMessage());
            return false;
        }
    }

    public static BlockPos getInstalledRegionCenter(MinecraftServer server) {
        try {
            Path worldRoot = server.getWorldPath(LevelResource.ROOT);
            Path targetRegionDir = getTargetRegionDir(worldRoot);
            if (!Files.isDirectory(targetRegionDir)) {
                return new BlockPos(0, 66, 0);
            }

            Integer minRx = null;
            Integer maxRx = null;
            Integer minRz = null;
            Integer maxRz = null;

            try (Stream<Path> stream = Files.list(targetRegionDir)) {
                List<Path> files = stream.toList();
                for (Path file : files) {
                    String name = file.getFileName().toString();
                    Matcher matcher = REGION_FILE_PATTERN.matcher(name);
                    if (!matcher.matches()) {
                        continue;
                    }
                    int rx = Integer.parseInt(matcher.group(1));
                    int rz = Integer.parseInt(matcher.group(2));

                    minRx = (minRx == null) ? rx : Math.min(minRx, rx);
                    maxRx = (maxRx == null) ? rx : Math.max(maxRx, rx);
                    minRz = (minRz == null) ? rz : Math.min(minRz, rz);
                    maxRz = (maxRz == null) ? rz : Math.max(maxRz, rz);
                }
            }

            if (minRx == null || maxRx == null || minRz == null || maxRz == null) {
                return new BlockPos(0, 66, 0);
            }

            int minBlockX = minRx * 512;
            int maxBlockX = (maxRx + 1) * 512 - 1;
            int minBlockZ = minRz * 512;
            int maxBlockZ = (maxRz + 1) * 512 - 1;
            int centerX = (minBlockX + maxBlockX) / 2;
            int centerZ = (minBlockZ + maxBlockZ) / 2;
            return new BlockPos(centerX, 66, centerZ);
        } catch (Exception e) {
            StardewCraft.LOGGER.warn("[VALLEY_PREGEN] Failed getting installed region center: {}", e.getMessage());
            return new BlockPos(0, 66, 0);
        }
    }

    public static List<BlockPos> getInstalledRegionSampleCenters(MinecraftServer server) {
        List<BlockPos> result = new ArrayList<>();
        try {
            Path worldRoot = server.getWorldPath(LevelResource.ROOT);
            Path targetRegionDir = getTargetRegionDir(worldRoot);
            if (!Files.isDirectory(targetRegionDir)) {
                return result;
            }

            try (Stream<Path> stream = Files.list(targetRegionDir)) {
                for (Path file : stream.toList()) {
                    String name = file.getFileName().toString();
                    Matcher matcher = REGION_FILE_PATTERN.matcher(name);
                    if (!matcher.matches()) {
                        continue;
                    }
                    int rx = Integer.parseInt(matcher.group(1));
                    int rz = Integer.parseInt(matcher.group(2));
                    int centerX = rx * 512 + 256;
                    int centerZ = rz * 512 + 256;
                    result.add(new BlockPos(centerX, 66, centerZ));
                }
            }
        } catch (Exception e) {
            StardewCraft.LOGGER.warn("[VALLEY_PREGEN] Failed collecting region sample centers: {}", e.getMessage());
        }
        return result;
    }

    private static Path getTargetDimensionDir(Path worldRoot) {
        return worldRoot
            .resolve("dimensions")
            .resolve("stardewcraft")
            .resolve("stardew_valley");
    }

    private static Path getTargetRegionDir(Path worldRoot) {
        return getTargetDimensionDir(worldRoot).resolve("region");
    }

    private static boolean hasAnyRegionFiles(Path targetRegionDir) throws IOException {
        if (!Files.isDirectory(targetRegionDir)) {
            return false;
        }
        try (Stream<Path> stream = Files.list(targetRegionDir)) {
            return stream.anyMatch(path -> {
                String name = path.getFileName().toString().toLowerCase();
                return name.endsWith(".mca") && Files.isRegularFile(path);
            });
        }
    }

    private static int cleanManagedMcaFiles(Path dir, Set<String> manifestLowerCase, boolean keepManifestFiles) throws IOException {
        int deleted = 0;
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        try (Stream<Path> stream = Files.list(dir)) {
            for (Path file : stream.toList()) {
                String name = file.getFileName().toString();
                if (!name.toLowerCase().endsWith(".mca") || !Files.isRegularFile(file)) {
                    continue;
                }
                String lowerName = name.toLowerCase();
                if (isProtectedPlayerRegionFile(name)) {
                    continue;
                }
                if (keepManifestFiles && manifestLowerCase.contains(lowerName)) {
                    continue;
                }
                Files.delete(file);
                deleted++;
            }
        }
        return deleted;
    }

    private static boolean isProtectedPlayerRegionFile(String name) {
        Matcher matcher = REGION_FILE_PATTERN.matcher(name);
        if (!matcher.matches()) {
            return false;
        }
        int rx = Integer.parseInt(matcher.group(1));
        int rz = Integer.parseInt(matcher.group(2));
        int maxBlockX = (rx + 1) * REGION_BLOCK_SIZE - 1;
        int maxBlockZ = (rz + 1) * REGION_BLOCK_SIZE - 1;
        boolean farmRegion = maxBlockX >= com.stardew.craft.farm.FarmInstanceAllocator.FARM_REGION_START
            && maxBlockZ >= com.stardew.craft.farm.FarmInstanceAllocator.FARM_REGION_START;
        boolean dynamicInteriorRegion = rx >= PROTECTED_PLAYER_REGION_MIN && rz >= PROTECTED_PLAYER_REGION_MIN;
        return farmRegion || dynamicInteriorRegion;
    }

    private static List<ManifestEntry> readManifest() throws IOException {
        try (InputStream in = StardewValleyPrebuiltRegionInstaller.class.getClassLoader().getResourceAsStream(MANIFEST_RESOURCE)) {
            if (in == null) {
                return List.of();
            }
            return readManifest(in);
        }
    }

    static List<ManifestEntry> readManifest(InputStream in) throws IOException {
        List<ManifestEntry> entries = new ArrayList<>();
        Set<String> fileNames = new HashSet<>();
        Integer manifestVersion = null;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            boolean firstLine = true;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (firstLine) {
                    firstLine = false;
                    if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                        line = line.substring(1);
                    }
                }

                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if (trimmed.startsWith("#")) {
                    Matcher versionMatcher = MANIFEST_VERSION_PATTERN.matcher(trimmed);
                    if (versionMatcher.matches()) {
                        if (manifestVersion != null) {
                            throw new IOException("Duplicate pregen version at manifest line " + lineNumber);
                        }
                        try {
                            manifestVersion = Integer.parseInt(versionMatcher.group(1));
                        } catch (NumberFormatException e) {
                            throw new IOException("Invalid pregen version at manifest line " + lineNumber, e);
                        }
                    }
                    continue;
                }

                String[] parts = trimmed.split("\\s+");
                ManifestEntry entry;
                if (parts.length == 2 && parts[0].equalsIgnoreCase("delete")) {
                    entry = new ManifestEntry(ManifestAction.DELETE, parts[1], 0L, "");
                } else if (parts.length == 4 && parts[0].equalsIgnoreCase("copy")) {
                    long size;
                    try {
                        size = Long.parseLong(parts[2]);
                    } catch (NumberFormatException e) {
                        throw new IOException("Invalid region size at manifest line " + lineNumber, e);
                    }
                    entry = new ManifestEntry(ManifestAction.COPY, parts[1], size, parts[3].toLowerCase());
                } else {
                    throw new IOException("Invalid pregen manifest entry at line " + lineNumber + ": " + trimmed);
                }

                validateManifestEntry(entry, lineNumber);
                String lowerName = entry.fileName().toLowerCase();
                if (!fileNames.add(lowerName)) {
                    throw new IOException("Duplicate pregen manifest entry at line " + lineNumber + ": " + entry.fileName());
                }
                entries.add(entry);
            }
        }
        if (manifestVersion != null && manifestVersion != CURRENT_PREGEN_VERSION) {
            throw new IOException("Pregen manifest version " + manifestVersion
                    + " does not match installer version " + CURRENT_PREGEN_VERSION);
        }
        return List.copyOf(entries);
    }

    private static void validateManifestEntry(ManifestEntry entry, int lineNumber) throws IOException {
        if (!REGION_FILE_PATTERN.matcher(entry.fileName()).matches()) {
            throw new IOException("Invalid region filename at manifest line " + lineNumber + ": " + entry.fileName());
        }
        if (isProtectedPlayerRegionFile(entry.fileName())) {
            throw new IOException("Manifest may not modify protected player region: " + entry.fileName());
        }
        if (entry.action() == ManifestAction.COPY
                && (entry.size() <= 0L || !SHA256_PATTERN.matcher(entry.sha256()).matches())) {
            throw new IOException("COPY entry requires positive size and SHA-256 at manifest line " + lineNumber);
        }
    }

    // These two v19 manifests differ only in the starting town facades. Existing farms
    // already receive their own facade view, so leave their saved town edits in place.
    private static boolean compatibleInstalledManifest(String bundled, String installed) {
        return bundled.equals(installed)
                || (bundled.equals("424fd2b7fae6355b1a7f9fafebc5580e9c431c87592a68af6ec9d9339f1bf03a")
                    && installed.equals("3a1ae8556f7cf340f8f2b47f06a354ed25dfcbc6887e5e95eb67337d36b99a27"));
    }

    static String manifestFingerprint(List<ManifestEntry> entries) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (ManifestEntry entry : entries) {
            String canonical = entry.action().name() + " " + entry.fileName().toLowerCase()
                + " " + entry.size() + " " + entry.sha256() + "\n";
            digest.update(canonical.getBytes(StandardCharsets.UTF_8));
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /**
     * Marker 写入后，MCA 会随着正常区块保存而改变大小和内容，因此这里只检查必需文件是否仍存在。
     * 地图内容是否需要整体重置只由 pregen 版本和 manifest 指纹决定。
     */
    static boolean installedCopyFilesPresent(Path targetRegionDir, List<ManifestEntry> entries) {
        for (ManifestEntry entry : entries) {
            if (entry.action() == ManifestAction.COPY
                    && !Files.isRegularFile(targetRegionDir.resolve(entry.fileName()))) {
                return false;
            }
        }
        return true;
    }

    static List<ManifestEntry> copyEntriesRequired(
            Path targetRegionDir, List<ManifestEntry> entries, boolean replaceAllManagedFiles) {
        List<ManifestEntry> required = new ArrayList<>();
        for (ManifestEntry entry : entries) {
            if (entry.action() == ManifestAction.COPY
                    && (replaceAllManagedFiles
                        || !Files.isRegularFile(targetRegionDir.resolve(entry.fileName())))) {
                required.add(entry);
            }
        }
        return List.copyOf(required);
    }

    private static void stageManifestEntries(Path stagingDir, List<ManifestEntry> entries) throws Exception {
        for (ManifestEntry entry : entries) {
            if (entry.action() != ManifestAction.COPY) {
                continue;
            }
            String resourcePath = REGION_RESOURCE_PREFIX + entry.fileName();
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            Path staged = stagingDir.resolve(entry.fileName());
            try (InputStream resource = StardewValleyPrebuiltRegionInstaller.class.getClassLoader().getResourceAsStream(resourcePath)) {
                if (resource == null) {
                    throw new IOException("Missing resource: " + resourcePath);
                }
                try (DigestInputStream in = new DigestInputStream(resource, digest)) {
                    Files.copy(in, staged, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            long actualSize = Files.size(staged);
            String actualHash = HexFormat.of().formatHex(digest.digest());
            if (actualSize != entry.size() || !actualHash.equals(entry.sha256())) {
                throw new IOException("Region verification failed: " + entry.fileName());
            }
        }
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Prepare a verified chunk in the installation copy, before the region is exposed to the world. */
    private static void stageVerifiedChunk(Path staged, int x, int z, String name, String before, String after) throws Exception {
        try (var region = new java.io.RandomAccessFile(staged.toFile(), "rw");
             var patch = StardewValleyPrebuiltRegionInstaller.class.getResourceAsStream(
                     "/pregen/stardew_valley/" + name)) {
            if (patch == null) throw new IOException("Missing map chunk " + name);
            region.seek(((z & 31) * 32 + (x & 31)) * Integer.BYTES);
            int location = region.readInt();
            long offset = (location >>> 8) * 4096L;
            byte[] replacement = patch.readAllBytes();
            if (offset < 8192 || offset + replacement.length > region.length()
                    || replacement.length != (location & 255) * 4096) {
                throw new IOException("Invalid allocation for " + name);
            }
            byte[] original = new byte[replacement.length];
            region.seek(offset);
            region.readFully(original);
            var sha = MessageDigest.getInstance("SHA-256");
            if (!HexFormat.of().formatHex(sha.digest(original)).equals(before)
                    || !HexFormat.of().formatHex(sha.digest(replacement)).equals(after)) {
                throw new IOException("Unexpected contents for " + name);
            }
            region.seek(offset);
            region.write(replacement);
        }
    }

    private static void stageInitialIsland(Path staged) throws Exception {
        Files.write(staged, initialIsland(Files.readAllBytes(staged)));
    }

    static byte[] initialIsland(byte[] region) throws Exception {
        if (!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(region))
                .equals("7f30ae1348d44f38eafda09e22bb757d3ab0423c242f1f2cbb401518c9379d72"))
            throw new IOException("Unexpected Ginger Island base region");
        try (var stream = StardewValleyPrebuiltRegionInstaller.class.getResourceAsStream("/pregen/stardew_valley/ginger_initial_island.patch.gz")) {
            if (stream == null) throw new IOException("Missing initial island buildings");
            try (var input = new java.io.DataInputStream(new java.util.zip.GZIPInputStream(stream))) {
                int length = input.readInt(), count = input.readInt();
                if (length != 4296704 || count != 125) throw new IOException("Invalid island region patch");
                region = java.util.Arrays.copyOf(region,length);
                var header = java.nio.ByteBuffer.wrap(region);
                for (int i = 0; i < count; i++) {
                    int index = input.readInt(), entry = input.readInt();
                    int offset = (entry >>> 8) * 4096, size = (entry & 255) * 4096;
                    if (index < 0 || index >= 4096 || index % 4 != 0 || offset < 8192 || size == 0 || offset > length-size)
                        throw new IOException("Invalid island chunk record");
                    header.putInt(index,entry);
                    input.readFully(region,offset,size);
                }
                if (input.read() != -1) throw new IOException("Trailing island buildings");
            }
        }
        if (!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(region))
                .equals("87824174da85c1f1102ac2ff23e370b7aee007a120702eba242ace26e92603a9"))
            throw new IOException("Initial Ginger Island failed verification");
        return region;
    }

    static void applyFreshJungle(byte[] region) throws IOException, java.security.NoSuchAlgorithmException {
        var digest = MessageDigest.getInstance("SHA-256");
        if (!HexFormat.of().formatHex(digest.digest(region)).equals("7f30ae1348d44f38eafda09e22bb757d3ab0423c242f1f2cbb401518c9379d72"))
            throw new IOException("Unreviewed east jungle region baseline");
        try (var resource = StardewValleyPrebuiltRegionInstaller.class.getResourceAsStream("/pregen/stardew_valley/east_jungle_fresh.patch.gz")) {
            if (resource == null) throw new IOException("Missing east jungle patch");
            try (var patch = new java.io.DataInputStream(new java.util.zip.GZIPInputStream(resource))) {
                if (patch.readInt() != 2) throw new IOException("Invalid east jungle patch count");
                for (int record = 0; record < 2; record++) {
                    int offset = patch.readInt(), size = patch.readInt();
                    if (offset < 8192 || offset % 4096 != 0 || size != 4096 || offset > region.length - size)
                        throw new IOException("Invalid east jungle chunk bounds");
                    patch.readFully(region, offset, size);
                }
                if (patch.read() != -1) throw new IOException("Trailing east jungle patch data");
            }
        }
        if (!HexFormat.of().formatHex(digest.digest(region)).equals("cb6c8f5a7d1f83d521161219a808b58bdcc4b2b9edbbd661efb0ad4e60db6597"))
            throw new IOException("Invalid east jungle patch result");
        try (var resource = StardewValleyPrebuiltRegionInstaller.class.getResourceAsStream("/pregen/stardew_valley/leo_treehouse_fresh.patch.gz")) {
            if (resource == null) throw new IOException("Missing Leo treehouse patch");
            var header = java.nio.ByteBuffer.wrap(region);
            try (var patch = new java.io.DataInputStream(new java.util.zip.GZIPInputStream(resource))) {
                if (patch.readInt() != 8) throw new IOException("Invalid treehouse chunk count");
                for (int record = 0; record < 8; record++) {
                    int slot = patch.readUnsignedShort(), sectors = patch.readUnsignedShort();
                    if (slot >= 4096 || slot % 4 != 0 || sectors != 1) throw new IOException("Invalid treehouse chunk header");
                    int entry = header.getInt(slot), offset = (entry >>> 8) * 4096;
                    if ((entry & 255) < sectors || offset < 8192 || offset > region.length - 4096)
                        throw new IOException("Invalid treehouse sector allocation");
                    header.putInt(slot, (entry & ~255) | sectors);
                    patch.readFully(region, offset, 4096);
                }
                if (patch.read() != -1) throw new IOException("Trailing treehouse patch data");
            }
        }
        if (!HexFormat.of().formatHex(digest.digest(region)).equals("3328e775141b487ce1aae60817ef42ac2cdfc1c7780a589461e6dbc1d955fbea"))
            throw new IOException("Invalid treehouse patch result");
    }

    static void applyFreshVolcanoExterior(byte[] region) throws IOException, java.security.NoSuchAlgorithmException {
        // Called only after the treehouse baseline passes its SHA-256 check, in a new world's staging area.
        String path = "/pregen/stardew_valley/volcano_exterior_fresh.patch.gz";
        try (var source = StardewValleyPrebuiltRegionInstaller.class.getResourceAsStream(path)) {
            if (source == null) throw new IOException("Missing volcano exterior patch");
            try (var patch = new java.io.DataInputStream(new java.util.zip.GZIPInputStream(source))) {
                int length = patch.readInt();
                int count = patch.readInt();
                if (length != region.length || count != 7) throw new IOException("Invalid volcano patch header");
                int previous = -1;
                for (int i = 0; i < count; i++) {
                    int offset = patch.readInt();
                    if (offset <= previous || offset % 4096 != 0 || offset > length - 4096)
                        throw new IOException("Invalid volcano patch sector");
                    patch.readFully(region, offset, 4096);
                    previous = offset;
                }
                if (patch.read() != -1) throw new IOException("Trailing volcano patch data");
            }
        }
        var digest = MessageDigest.getInstance("SHA-256");
        if (!HexFormat.of().formatHex(digest.digest(region)).equals("1dc40b8e13fa61ec21ab7e5548717f0802655f1ab19b67b4372b49a3d6a1b02f"))
            throw new IOException("Invalid volcano exterior patch result");
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(root)) {
            for (Path path : stream.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static void cleanupStagingDirectory(Path stagingDir) {
        try {
            deleteRecursively(stagingDir);
        } catch (IOException e) {
            StardewCraft.LOGGER.warn("[VALLEY_PREGEN] Failed cleaning staging directory {}: {}", stagingDir, e.getMessage());
        }
    }

    enum ManifestAction { COPY, DELETE }

    record ManifestEntry(ManifestAction action, String fileName, long size, String sha256) {}

    private record MarkerState(int version, String manifestHash) {}
}
