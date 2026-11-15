package lanse.worldwarchess.shared.core.piece.ai;

//import lanse.bonkuniverse.shared.central.Main;
//import lanse.bonkuniverse.shared.central.QueuedTask;
//import lanse.bonkuniverse.shared.core.celestial.Celestial;
//import lanse.bonkuniverse.shared.core.celestial.world.chunk.Chunk;
//import lanse.bonkuniverse.shared.core.entity.living.npc.BigBrain;
//import lanse.bonkuniverse.shared.core.entity.living.npc.EntityNPC;
//import lanse.bonkuniverse.shared.core.entity.living.npc.controllers.TerrestrialController;
//import lanse.bonkuniverse.shared.core.entity.living.npc.humanoid.TerrestrialTrainerNPC;
//import lanse.bonkuniverse.shared.core.universe.position.LocalCoord;
//import lanse.bonkuniverse.shared.core.universe.position.Position;

//import java.util.*;

/** Written by Lanse, Brought from Bonk Universe as a temporary reference
 * <br><br>
 * This class is one of the Developer Tools, and helps train AI. The Entities are rewarded by who is closest to the player
 * by the end of each wave, and the data is sent to the AI Evolution Graph to showcase. With some random variance, 50% of
 * all entities will be killed each wave. The surviving entities, which are usually the ones closest to the player,
 * will be copied, and allowed to reproduce. One baby will be a copy, the other baby will be slightly mutated. **/
public class AiTrainingArenaManager {

//    public static boolean saveNextWave = false;
//    public static boolean aiTraining = false;
//    public static int aiWaveCount = 0;
//    public static int trainingBatchSize = 1000;
//
//    public static final int AI_WAVE_DURATION = 128;
//
//    private static LocalCoord spawnSpot(LocalCoord playerPos, Random random) {
//        Celestial celestial = playerPos.getCelestial();
//
//        List<Chunk> validChunks = celestial.getChunkStorage().getLoadedChunks().values().stream()
//                .filter(chunk -> chunk.face == playerPos.getFace()
//                        && Math.abs(chunk.chunkX - playerPos.getLocalX() / Chunk.SIZE) < 5
//                        && Math.abs(chunk.chunkY - playerPos.getLocalY() / Chunk.SIZE) < 4)
//                .toList();
//
//        for (int tries = 0; tries < 50; tries++) {
//            Chunk chunk;
//
//            if (!validChunks.isEmpty()) {
//                chunk = validChunks.get(random.nextInt(validChunks.size()));
//            } else {
//                chunk = celestial.getChunkStorage().getChunk(playerPos.getFace(), (int) (playerPos.getLocalX() / Chunk.SIZE),
//                        (int) (playerPos.getLocalY() / Chunk.SIZE),0, 0);
//            }
//
//            int x = random.nextInt(Chunk.SIZE);
//            int y = random.nextInt(Chunk.SIZE);
//
//            if (!chunk.get(x, y).isSolid()) {
//                return chunk.fromChunkCoord(x, y);
//            }
//        }
//
//        // Fallback if no solid block was found after 50 attempts
//        Chunk chunk = !validChunks.isEmpty() ? validChunks.get(random.nextInt(validChunks.size())) : celestial.getChunkStorage().getChunk(
//                playerPos.getFace(), (int) (playerPos.getLocalX() / Chunk.SIZE), (int) (playerPos.getLocalY() / Chunk.SIZE), 0, 0);
//
//        int x = random.nextInt(Chunk.SIZE);
//        int y = random.nextInt(Chunk.SIZE);
//
//        return chunk.fromChunkCoord(x, y);
//    }
//
//    public static void startInitialWave() {
//        QueuedTask.addTask(AiTrainingArenaManager::startNextWave, AiTrainingArenaManager.AI_WAVE_DURATION);
//        LocalCoord playerPos = Main.gamePanel.player.getPosition().getLocalCoord().orElseThrow();
//        Random random = new Random();
//        LocalCoord lc = spawnSpot(playerPos, random);
//        for (int i = 0; i < trainingBatchSize; i++) {
//            Position pos = new Position(lc.clone());
//            //TODO - dynamically add a way to select a entity class / type
//            new TerrestrialTrainerNPC(pos, null);
//        }
//        AiEvolutionGraph.currentInstance = new AiEvolutionGraph();
//
//        aiWaveCount++;
//        Main.gamePanel.chat.addMessage("SYSTEM", "First wave spawned!", 2);
//    }
//
//    private static void startNextWave() {
//        QueuedTask.addTask(AiTrainingArenaManager::startNextWave, AiTrainingArenaManager.AI_WAVE_DURATION);
//        if (aiWaveCount % 200 == 0 || saveNextWave) {
//            Position playerPos = Main.gamePanel.player.getPosition();
//            List<EntityNPC> npcs = new ArrayList<>();
//
//            for (Entity entity : EntityManager.getAllEntities()) {
//                if (entity instanceof EntityNPC npc) {
//                    npcs.add(npc);
//                }
//            }
//
//            npcs.sort(Comparator.comparingDouble(npc -> npc.getPosition().distance(playerPos)));
//            int limit = Math.min(20, npcs.size());
//
//            for (int i = 0; i < limit; i++) {
//                npcs.get(i).saveBrain();
//            }
//
//            saveNextWave = false;
//        }
//
//        List<BigBrain> survivingBrainList = new ArrayList<>();
//        Position playerPos = Main.gamePanel.player.getPosition();
//
//        PriorityQueue<EntityNPC> sorted = new PriorityQueue<>(Comparator.comparingDouble(npc -> npc.getPosition().distance(playerPos)));
//        Map<Integer, Integer> speciesCount = new HashMap<>();
//
//        for (Entity entity : List.copyOf(EntityManager.getAllEntities())) {
//            if (entity instanceof EntityNPC npc) {
//                int species = npc.getBrain().getHiddenSize();
//
//                speciesCount.put(species, speciesCount.getOrDefault(species, 0) + 1);
//                sorted.add(npc);
//                npc.despawn();
//            }
//        }
//
//        AiEvolutionGraph.currentInstance.updateHistory(speciesCount);
//        EntityNPC closest = sorted.peek();
//
//        if (closest != null) {
//            AiEvolutionGraph.bestBrains.add(new BigBrain(closest.getBrain()));
//        }
//
//        List<EntityNPC> survivors = new ArrayList<>();
//        List<EntityNPC> ranked = new ArrayList<>();
//
//        while (!sorted.isEmpty()) {
//            ranked.add(sorted.remove());
//        }
//
//        Random random = new Random();
//
//        for (int i = 0; i < ranked.size(); i++) {
//            EntityNPC npc = ranked.get(i);
//            double percentile = i / (double) ranked.size();
//            double survivalChance;
//
//            if (percentile < 0.30) {
//                survivalChance = 0.95;
//            } else if (percentile < 0.60) {
//                double t = (percentile - 0.30) / 0.30;
//                survivalChance = 0.95 - (t * 0.80);
//            } else {
//                survivalChance = 0.03;
//            }
//
//            if (random.nextDouble() < survivalChance) {
//                survivors.add(npc);
//            }
//        }
//
//        if (survivors.isEmpty() && !ranked.isEmpty()) {
//            survivors.add(ranked.getFirst());
//        }
//
//        for (EntityNPC npc : survivors) {
//            BigBrain brain = npc.getBrain();
//            survivingBrainList.add(brain);
//
//            BigBrain m1 = new BigBrain(brain);
//            m1.mutate();
//            survivingBrainList.add(m1);
//
//            BigBrain m2 = new BigBrain(brain);
//            m2.mutate();
//            survivingBrainList.add(m2);
//        }
//
//        if (!survivors.isEmpty()) {
//            EntityNPC lucky = survivors.get(random.nextInt(survivors.size()));
//
//            BigBrain extra = new BigBrain(lucky.getBrain());
//            extra.mutate();
//
//            survivingBrainList.add(extra);
//        }
//
//        while (survivingBrainList.size() > trainingBatchSize) {
//            survivingBrainList.removeLast();
//        }
//
//        while (survivingBrainList.size() < trainingBatchSize && !survivors.isEmpty()) {
//            EntityNPC parent = survivors.get(random.nextInt(survivors.size()));
//
//            BigBrain extra = new BigBrain(parent.getBrain());
//            extra.mutate();
//
//            survivingBrainList.add(extra);
//        }
//
//        LocalCoord lc = spawnSpot(playerPos.getLocalCoord().orElseThrow(), random);
//
//        for (BigBrain brain : survivingBrainList) {
//            Position entityPos = new Position(lc.clone());
//            //TODO - add a way to dynamically change the entity type / class
//            new TerrestrialTrainerNPC(Main.gamePanel.player.serverType,
//                    new TerrestrialController(brain), entityPos, Optional.empty());
//        }
//
//        aiWaveCount++;
//        Main.gamePanel.chat.addMessage("SYSTEM", "Wave " + aiWaveCount + " spawned!", 2);
//    }
}
