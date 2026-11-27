package lanse.worldwarchess.shared.core.piece.ai;
//
//import lanse.worldwarchess.shared.core.piece.move.MoveContext;
//import lanse.worldwarchess.shared.core.worldmap.WorldMap;
//import lanse.worldwarchess.shared.core.worldmap.board.Board;
//
//import java.io.BufferedReader;
//import java.io.IOException;
//import java.nio.file.Files;
//import java.nio.file.Path;
//
public class AiTrainingManager {
//
//    //It will NEVER run out of EPOCHS lol
//    private static final int EPOCHS = Integer.MAX_VALUE;
//    private static final double LEARNING_RATE = 0.001;
//    private static final double EVALUATION_SCALE = 1000.0;
//
//    public static void train() {
//        BigBrain brain = BigBrain.loadBrain();
//        WorldMap.board = new Board("Border", 0, 1, true);
//
//        Path path = Path.of("chessData.csv");
//
//        System.out.println("Training Larpfish...");
//
//        try {
//            for (int epoch = 0; epoch < EPOCHS; epoch++) {
//                long positions = 0;
//                double totalLoss = 0.0;
//
//                try (BufferedReader reader = Files.newBufferedReader(path)) {
//                    String line;
//
//                    // Skip CSV header
//                    reader.readLine();
//
//                    while ((line = reader.readLine()) != null) {
//                        int comma = line.lastIndexOf(',');
//                        if (comma == -1) continue;
//
//                        String fen = line.substring(0, comma);
//                        double evaluation;
//
//                        try {
//                            evaluation = Double.parseDouble(line.substring(comma + 1).replace("+", "").trim());
//                        } catch (NumberFormatException ignored) {
//                            continue;
//                        }
//
//                        MoveContext context = MoveContext.parseFEN(fen, WorldMap.board);
//                        double[] input = context.encode();
//
//                        double target = Math.tanh(evaluation / EVALUATION_SCALE);
//
//                        double prediction = brain.compute(input)[0];
//                        double error = prediction - target;
//                        totalLoss += error * error;
//
//                        // its midnight, and I am laughing more than I should at brain train rhyming
//                        brain.train(input, target, LEARNING_RATE);
//                        positions++;
//
//                        //An epoch is more like an eon so I copied it here too
//                        if (positions % 10000 == 0){
//                            double averageLoss = positions == 0 ? 0 : totalLoss / positions;
//                            System.out.printf("Epoch %d/%d \uD83D\uDC1F Positions: %,d \uD83D\uDC1F Loss: %.8f%n", epoch + 1, EPOCHS, positions, averageLoss);
//                            brain.saveBrain();
//                        }
//                    }
//                }
//
//                double averageLoss = positions == 0 ? 0 : totalLoss / positions;
//                System.out.printf("Epoch %d/%d \uD83D\uDC1F Positions: %,d \uD83D\uDC1F Loss: %.8f%n", epoch + 1, EPOCHS, positions, averageLoss);
//                brain.saveBrain();
//            }
//
//        } catch (IOException e) {
//            throw new RuntimeException("Failed to train Larpfish", e);
//        }
//
//        BigBrain.brain = brain;
//
//        System.out.println("Training complete!");
//    }
}