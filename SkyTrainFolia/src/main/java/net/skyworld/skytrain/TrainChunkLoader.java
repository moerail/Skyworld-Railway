package net.skyworld.skytrain;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/** Keeps a small moving corridor loaded around every active consist. */
final class TrainChunkLoader {
    private final SkyTrainPlugin plugin;
    private final Object lock = new Object();
    private final Map<UUID, Set<ChunkKey>> trainTickets = new HashMap<>();
    private final Map<ChunkKey, Integer> references = new HashMap<>();
    private final Set<ChunkKey> loaded = new HashSet<>();
    private boolean closed;

    TrainChunkLoader(SkyTrainPlugin plugin) {
        this.plugin = plugin;
    }

    boolean update(Train train, Location leaderLocation, int radius) {
        if (train == null || leaderLocation == null || leaderLocation.getWorld() == null) {
            return false;
        }

        Set<ChunkKey> desired = new HashSet<>();
        Set<ChunkKey> required = new HashSet<>();
        required.add(chunkAt(leaderLocation));
        addCorridor(desired, leaderLocation.getWorld().getName(), leaderLocation.getBlockX() >> 4,
                leaderLocation.getBlockZ() >> 4, radius);
        for (MemberSnapshot snapshot : train.snapshots()) {
            if (snapshot.worldName == null || snapshot.worldName.isBlank()) {
                continue;
            }
            addCorridor(desired, snapshot.worldName, ((int) Math.floor(snapshot.x)) >> 4,
                    ((int) Math.floor(snapshot.z)) >> 4, radius);
            required.add(new ChunkKey(snapshot.worldName, ((int)Math.floor(snapshot.x)) >> 4,
                    ((int)Math.floor(snapshot.z)) >> 4));
        }
        for (UUID member : train.members()) {
            TrainMemberTarget target = train.latestMemberTarget(member);
            if (target != null && target.location.getWorld() != null) required.add(chunkAt(target.location));
        }
        // Prefetch up to the largest frame, but require only the actual frame below.
        TrainRailPath path = train.trackPath();
        if (path != null) {
            double reach = Math.max(train.maxSpeed, train.currentSpeed()) * 4.0 + 0.05;
            for (var probe : path.probeAhead(reach, train.reversed)) {
                var position = probe.trackPosition();
                desired.add(new ChunkKey(position.worldName, position.railX >> 4, position.railZ >> 4));
            }
        }
        if(plugin.automation()!=null) {
            for(var chunk:plugin.automation().corridor(train)) desired.add(new ChunkKey(chunk.world(),chunk.x(),chunk.z()));
        }
        desired.addAll(required);
        replace(train.id(), desired);
        // Newly requested background chunks do not constitute a physical boundary.
        // Required chunks still need the region-owned plugin-ticket receipt, and
        // the rail walker independently refuses unreadable track during movement.
        synchronized(lock) { return loaded.containsAll(required); }
    }

    boolean readyForMovement(TrainRailPath path, boolean reversed, double distance) {
        Set<ChunkKey> required = new HashSet<>();
        for (var probe : path.probeAhead(distance, reversed)) {
            var position = probe.trackPosition();
            required.add(new ChunkKey(position.worldName, position.railX >> 4, position.railZ >> 4));
        }
        synchronized (lock) { return loaded.containsAll(required); }
    }

    private static ChunkKey chunkAt(Location location) {
        return new ChunkKey(location.getWorld().getName(), location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    void release(UUID trainId) {
        replace(trainId, Set.of());
    }

    void shutdown() {
        synchronized (lock) {
            closed=true;
            trainTickets.clear();
            references.clear();
            loaded.clear();
        }
        for (World world : Bukkit.getWorlds()) {
            world.removePluginChunkTickets(plugin);
        }
    }

    private void replace(UUID trainId, Set<ChunkKey> desired) {
        synchronized (lock) {
            if(closed) return;
            Set<ChunkKey> previous = trainTickets.getOrDefault(trainId, Set.of());
            if (previous.equals(desired)) {
                return;
            }

            for (ChunkKey key : desired) {
                if (previous.contains(key)) {
                    continue;
                }
                int count = references.getOrDefault(key, 0);
                references.put(key, count + 1);
                if (count == 0) {
                    World world = Bukkit.getWorld(key.worldName());
                    if (world != null) {
                        world.getChunkAtAsync(key.x(),key.z(),true).whenComplete((chunk,error)->{
                            if(error!=null || chunk==null)return;
                            try { Bukkit.getRegionScheduler().run(plugin,world,key.x(),key.z(),task->{
                                synchronized(lock) {
                                    if(closed||!references.containsKey(key))return;
                                    world.addPluginChunkTicket(key.x(),key.z(),plugin);loaded.add(key);
                                }
                            }); } catch(RuntimeException ignored) { /* Unready chunks keep traction inhibited. */ }
                        });
                    }
                }
            }
            for (ChunkKey key : previous) {
                if (desired.contains(key)) {
                    continue;
                }
                int count = references.getOrDefault(key, 0) - 1;
                if (count <= 0) {
                    references.remove(key);
                    loaded.remove(key);
                    World world = Bukkit.getWorld(key.worldName());
                    if (world != null) {
                        Bukkit.getRegionScheduler().run(plugin,world,key.x(),key.z(),task->{
                            synchronized(lock) { if(!references.containsKey(key))world.removePluginChunkTicket(key.x(),key.z(),plugin); }
                        });
                    }
                } else {
                    references.put(key, count);
                }
            }

            if (desired.isEmpty()) {
                trainTickets.remove(trainId);
            } else {
                trainTickets.put(trainId, Set.copyOf(desired));
            }
        }
    }

    private static void addCorridor(Set<ChunkKey> result, String worldName, int centerX, int centerZ, int radius) {
        int safeRadius = Math.max(0, radius);
        for (int x = centerX - safeRadius; x <= centerX + safeRadius; x++) {
            for (int z = centerZ - safeRadius; z <= centerZ + safeRadius; z++) {
                result.add(new ChunkKey(worldName, x, z));
            }
        }
    }

    private record ChunkKey(String worldName, int x, int z) {
    }
}
