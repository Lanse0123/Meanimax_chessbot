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

    public final int inputSize;
    private final int outputSize = 5;

    private final Random random = new Random();

    private final List<Integer> hiddenLayers = new ArrayList<>();
    private final List<double[][]> layers = new ArrayList<>();

    public BigBrain(int inputSize) {
        this.inputSize = inputSize;

        int depth = random.nextInt(3) + 1;

        for (int i = 0; i < depth; i++) {
            hiddenLayers.add(random.nextInt(6) + 3);
        }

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

    public void mutate() {
        double strength = 0.05 + random.nextDouble() * 0.1;

        for (double[][] layer : layers) {
            mutateMatrix(layer, strength);
        }

        if (random.nextDouble() < 0.01) {
            mutateHiddenSize();
        }
    }

    private void mutateMatrix(double[][] m, double strength) {
        for (int i = 0; i < m.length; i++) {
            for (int j = 0; j < m[i].length; j++) {

                if (random.nextDouble() < 0.25) {
                    if (random.nextDouble() < 0.05) {
                        m[i][j] += random.nextGaussian() * strength * 5.0;
                    } else {
                        m[i][j] += random.nextGaussian() * strength;
                    }
                }
            }
        }
    }

    private void mutateHiddenSize() {
        if (random.nextBoolean()) {
            if (random.nextBoolean() && hiddenLayers.size() < 5) {
                hiddenLayers.add(random.nextInt(hiddenLayers.size() + 1), random.nextInt(10) + 3);
            } else if (hiddenLayers.size() > 1) {
                hiddenLayers.remove(random.nextInt(hiddenLayers.size()));
            }
        }

        int idx = random.nextInt(hiddenLayers.size());

        int size = hiddenLayers.get(idx);

        size += random.nextBoolean() ? 1 : -1;

        size = Math.clamp(size, 3, 64);

        hiddenLayers.set(idx, size);

        rebuildLayers();
    }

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

    public void saveBrain(String name) {
        try {
            Path dir = brainDir();

            Files.createDirectories(dir);

            Path file = dir.resolve(name + ".brain");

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

    public static BigBrain loadBrain(Path file) {
        try (BufferedReader r = Files.newBufferedReader(file)) {
            String[] header = r.readLine().split(" ");

            int inputSize = Integer.parseInt(header[0]);

            r.readLine();

            String[] hiddenParts = r.readLine().split(" ");

            List<Integer> hidden = new ArrayList<>();

            for (String s : hiddenParts) {
                if (!s.isBlank()) {
                    hidden.add(Integer.parseInt(s));
                }
            }

            int layerCount = Integer.parseInt(r.readLine());

            List<double[][]> layers = new ArrayList<>();

            for (int i = 0; i < layerCount; i++) {
                layers.add(readMatrix(r));
            }

            return new BigBrain(hidden, layers, inputSize);

        } catch (IOException e) {
            Logger.getGlobal().log(Level.INFO, "Error loading brain: using default", e);
            return new BigBrain(5);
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