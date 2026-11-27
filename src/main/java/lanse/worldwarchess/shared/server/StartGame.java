package lanse.worldwarchess.shared.server;

import lanse.worldwarchess.shared.central.CentralTick;
import lanse.worldwarchess.shared.central.Main;
import lanse.worldwarchess.shared.core.Timer;
import lanse.worldwarchess.shared.core.piece.ai.NPC;
import lanse.worldwarchess.shared.core.screens.ingame.GamePanel;

import javax.swing.*;

public class StartGame {

    //This class is simply responsible for starting a game.

    public static void startGame(JFrame frame) {
        SwingUtilities.invokeLater(() -> {
            frame.getContentPane().removeAll();
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

//            if (NPC.selectedEvaluator == NPC.SELECTED_EVALUATOR.LARPFISH){
//                BigBrain.brain = BigBrain.loadBrain();
//            }

            Main.gamePanel = new GamePanel();

            frame.add(Main.gamePanel);
            frame.revalidate();
            frame.repaint();
            frame.setVisible(true);

            CentralTick.gameOver = false;
            Timer.gameStarted = false;
            Timer.turnCounter = 0;
            Timer.preGameCountdown = 3.0;

            Timer.currentTime = Timer.maxTimePerTurn;
            Timer.playerIDMovedList.clear();

            CentralTick.isGameActive = true;
        });
    }

    public static void initializeSinglePlayer(JFrame frame) {
        //TODO - make prettier?
        String[] searchAlgorithmOptions = {"Minimax", "Meanimax", "Maximin", "Bogomax"};
        String searchAlgorithm = (String) JOptionPane.showInputDialog(frame, "Choose the AI enemy:",
                "Hello I hope this is a good final project", JOptionPane.QUESTION_MESSAGE, null, searchAlgorithmOptions, "Meanimax");

        if (searchAlgorithm == null) {
            return;
        }

        NPC.selectedAI = switch (searchAlgorithm.toLowerCase()) {
            case "minimax" -> NPC.SELECTED_AI.MINIMAX;
            case "meanimax" -> NPC.SELECTED_AI.MEANIMAX;
            case "maximin" -> NPC.SELECTED_AI.MAXIMIN;
            case "bogomax" -> NPC.SELECTED_AI.BOGOMAX;
            default -> throw new IllegalStateException("Unexpected value: " + searchAlgorithm);
        };

//        String[] evaluatorOptions = {"Larpfish", "Hardcoded"};
//        String evaluator = (String) JOptionPane.showInputDialog(frame, "Choose the evaluator:",
//                "Hello I hope this is a good final project", JOptionPane.QUESTION_MESSAGE, null, evaluatorOptions, "Larpfish");
//
//        NPC.selectedEvaluator = switch (evaluator.toLowerCase()) {
//            case "larpfish" -> NPC.SELECTED_EVALUATOR.LARPFISH;
//            case "hardcoded" -> NPC.SELECTED_EVALUATOR.HARDCODED;
//            default -> throw new IllegalStateException("Unexpected value: " + evaluator);
//        };

        String evaluator = "hardcoded";

        System.out.println("Starting Single Player Mode with " + searchAlgorithm + " search and " + evaluator + " evaluation.");

        StartGame.startGame(frame);
    }
}