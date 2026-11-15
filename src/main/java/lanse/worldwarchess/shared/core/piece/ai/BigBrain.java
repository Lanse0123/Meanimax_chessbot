package lanse.worldwarchess.shared.core.piece.ai;

import lanse.worldwarchess.shared.core.Storage;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Written by Lanse, Brought from Bonk Universe
 * <br><br>
 * This class represents a neural network. It has a bunch of nodes / weights, and it can take inputs to produce an output.
 * In Bonk Universe, 1000 brains compete at once and evolve through artificial selection to see which one is the best,
 * given a fitness function to grade them. This will be responsible for training, storing, loading, and running Larpfish. **/
public class BigBrain {

    public static BigBrain brain;

    public final int inputSize;
    private final int outputSize = 1;

    private static final String currentBrainName = "larpfish.brain";

    private final Random random = new Random();

    private final List<Integer> hiddenLayers = new ArrayList<>();
    private final List<double[][]> layers = new ArrayList<>();

    public BigBrain() {
        this.inputSize = 768; //TODO - make better

        hiddenLayers.add(256);
        hiddenLayers.add(128);
        hiddenLayers.add(64);
        hiddenLayers.add(32);

        rebuildLayers();
    }

    public BigBrain(List<Integer> hiddenLayers, List<double[][]> layers, int inputSize) {
        this.inputSize = inputSize;
        this.hiddenLayers.addAll(hiddenLayers);

        for (double[][] m : layers) {
            double[][] copy = new double[m.length][];

            for (int i = 0; i < m.length; i++) {
                copy[i] = m[i].clone();
            }

            this.layers.add(copy);
        }
    }

    public BigBrain(BigBrain brain) {
        this(brain.hiddenLayers, brain.layers, brain.inputSize);
    }

    private void rebuildLayers() {
        layers.clear();

        int prev = inputSize;

        for (int hidden : hiddenLayers) {
            double[][] m = new double[prev][hidden];
            randomize(m);

            layers.add(m);

            prev = hidden;
        }

        double[][] out = new double[prev][outputSize];
        randomize(out);

        layers.add(out);
    }

    private void randomize(double[][] m) {
        for (int i = 0; i < m.length; i++) {
            for (int j = 0; j < m[i].length; j++) {
                m[i][j] = random.nextGaussian() * 0.5;
            }
        }
    }

    //TODO - document this and like everything else. I apparently dont leave enough comments when coding at midnight
    public void train(double[] input, double target, double learningRate) {
        int depth = layers.size();

        double[][] activations = new double[depth + 1][];
        activations[0] = input;

        // Forward pass
        for (int l = 0; l < depth; l++) {
            double[][] weights = layers.get(l);
            double[] previous = activations[l];
            double[] next = new double[weights[0].length];

            for (int j = 0; j < next.length; j++) {
                double sum = 0.0;

                for (int i = 0; i < previous.length; i++) {
                    sum += previous[i] * weights[i][j];
                }

                next[j] = Math.tanh(sum);
            }

            activations[l + 1] = next;
        }

        // Output delta
        double output = activations[depth][0];
        double[] delta = {(output - target) * (1.0 - output * output)};

        // Backpropagate
        for (int l = depth - 1; l >= 0; l--) {
            double[][] weights = layers.get(l);
            double[] previous = activations[l];

            double[] nextDelta = new double[weights.length];

            for (int i = 0; i < weights.length; i++) {
                double propagated = 0.0;

                for (int j = 0; j < delta.length; j++) {
                    propagated += weights[i][j] * delta[j];
                }

                nextDelta[i] = propagated * (1.0 - previous[i] * previous[i]);
            }

            // Update weights
            for (int i = 0; i < weights.length; i++) {
                for (int j = 0; j < weights[i].length; j++) {
                    weights[i][j] -= learningRate * previous[i] * delta[j];
                }
            }

            delta = nextDelta;
        }
    }

//    public void mutate() {
//        double strength = 0.05 + random.nextDouble() * 0.1;
//
//        for (double[][] layer : layers) {
//            mutateMatrix(layer, strength);
//        }
//
//        if (random.nextDouble() < 0.01) {
//            mutateHiddenSize();
//        }
//    }
//
//    private void mutateMatrix(double[][] m, double strength) {
//        for (int i = 0; i < m.length; i++) {
//            for (int j = 0; j < m[i].length; j++) {
//
//                if (random.nextDouble() < 0.25) {
//                    if (random.nextDouble() < 0.05) {
//                        m[i][j] += random.nextGaussian() * strength * 5.0;
//                    } else {
//                        m[i][j] += random.nextGaussian() * strength;
//                    }
//                }
//            }
//        }
//    }
//
//    private void mutateHiddenSize() {
//        if (random.nextBoolean()) {
//            if (random.nextBoolean() && hiddenLayers.size() < 5) {
//                hiddenLayers.add(random.nextInt(hiddenLayers.size() + 1), random.nextInt(10) + 3);
//            } else if (hiddenLayers.size() > 1) {
//                hiddenLayers.remove(random.nextInt(hiddenLayers.size()));
//            }
//        }
//
//        int idx = random.nextInt(hiddenLayers.size());
//
//        int size = hiddenLayers.get(idx);
//
//        size += random.nextBoolean() ? 1 : -1;
//
//        size = Math.clamp(size, 3, 64);
//
//        hiddenLayers.set(idx, size);
//
//        rebuildLayers();
//    }

    public double[] compute(double[] input) {
        double[] activations = input;

        for (double[][] weights : layers) {

            int nextSize = weights[0].length;

            double[] next = new double[nextSize];

            for (int j = 0; j < nextSize; j++) {

                double sum = 0;

                for (int i = 0; i < activations.length; i++) {
                    //out of bounds exception here
                    sum += activations[i] * weights[i][j];
                }

                next[j] = Math.tanh(sum);
            }

            activations = next;
        }

        return activations;
    }

    public static BigBrain loadBrain() {
        Path file = brainDir().resolve(currentBrainName);

        try (BufferedReader reader = Files.newBufferedReader(file)) {
            String[] header = reader.readLine().trim().split("\\s+");
            int inputSize = Integer.parseInt(header[0]);

            reader.readLine(); // Hidden layer count

            String[] hiddenParts = reader.readLine().trim().split("\\s+");
            List<Integer> hidden = new ArrayList<>();

            for (String s : hiddenParts) {
                if (!s.isBlank()) {
                    hidden.add(Integer.parseInt(s));
                }
            }

            int layerCount = Integer.parseInt(reader.readLine().trim());

            List<double[][]> layers = new ArrayList<>();

            for (int i = 0; i < layerCount; i++) {
                layers.add(readMatrix(reader));
            }

            return new BigBrain(hidden, layers, inputSize);

        } catch (Exception e) {
            Logger.getGlobal().log(Level.INFO, "Error loading brain, using default", e);
            BigBrain brain = new BigBrain();
            brain.saveBrain();
            return brain;
        }
    }

    public void saveBrain() {
        try {
            Path dir = brainDir();

            Files.createDirectories(dir);

            Path file = dir.resolve(currentBrainName);

            try (BufferedWriter w = Files.newBufferedWriter(file)) {
                w.write(inputSize + " " + outputSize);
                w.newLine();

                w.write("" + hiddenLayers.size());
                w.newLine();

                for (int h : hiddenLayers) {
                    w.write(h + " ");
                }

                w.newLine();

                w.write("" + layers.size());
                w.newLine();

                for (double[][] m : layers) {
                    writeMatrix(w, m);
                }
            }

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static double[][] readMatrix(BufferedReader r) throws IOException {
        String[] dims = r.readLine().split(" ");

        int rows = Integer.parseInt(dims[0]);
        int cols = Integer.parseInt(dims[1]);

        double[][] m = new double[rows][cols];

        for (int i = 0; i < rows; i++) {

            String[] parts = r.readLine().split(" ");

            for (int j = 0; j < cols; j++) {
                m[i][j] = Double.parseDouble(parts[j]);
            }
        }

        return m;
    }

    private void writeMatrix(BufferedWriter writer, double[][] m) throws IOException {
        writer.write(m.length + " " + m[0].length);
        writer.newLine();

        for (double[] row : m) {
            for (double v : row) {
                writer.write(v + " ");
            }
            writer.newLine();
        }
    }

    public static Path brainDir() {
        return Path.of(Storage.dataDir, "brains");
    }

    public List<double[][]> getLayers() {
        return layers;
    }

    public int getDepth() {
        return hiddenLayers.size();
    }

    public int getHiddenSize() {
        int total = 0;

        for (int h : hiddenLayers) {
            total += h;
        }

        return total;
    }
}