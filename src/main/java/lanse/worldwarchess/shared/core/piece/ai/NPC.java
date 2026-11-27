package lanse.worldwarchess.shared.core.piece.ai;

import lanse.worldwarchess.shared.client.storage.Settings;
import lanse.worldwarchess.shared.core.Timer;
import lanse.worldwarchess.shared.core.piece.Piece;
import lanse.worldwarchess.shared.core.piece.PieceType;
import lanse.worldwarchess.shared.core.piece.move.LegalMoveDetector;
import lanse.worldwarchess.shared.core.piece.move.MoveContext;
import lanse.worldwarchess.shared.core.piece.move.MoveExecutor;
import lanse.worldwarchess.shared.core.thread.ThreadNames;
import lanse.worldwarchess.shared.core.worldmap.WorldMap;
import lanse.worldwarchess.shared.core.worldmap.board.Board;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Written by Lanse
 * <br><br>
 * This was inspired by Sebastian Lague YT. I watched his chess bot videos for ideas with Alpha Beta pruning, Iterative Deepening,
 * and I saw a lot of other ideas but I want this to be my own creation, not a tutorial or something else. **/
public class NPC {

    public enum SELECTED_AI {
        MINIMAX,
        MEANIMAX,
        MAXIMIN,
        BOGOMAX
    }

//    public enum SELECTED_EVALUATOR {
//        LARPFISH,
//        HARDCODED
//    }

    public static SELECTED_AI selectedAI = SELECTED_AI.MEANIMAX;
//    public static SELECTED_EVALUATOR selectedEvaluator = SELECTED_EVALUATOR.LARPFISH;

    public record SearchResult(Piece piece, LegalMoveDetector.Coordinate move, double score, int depth) {}
    private record RootMove(Piece livePiece, int pieceIndex, LegalMoveDetector.Coordinate move) {}
    private record BogoMove(MoveContext context, int pieceIndex, LegalMoveDetector.Coordinate move, boolean teamToMove, RootMove rootMove, int depth) {}

    //James likes custom exceptions so I wanted to mess around with one to break out when we hit the bot time limit
    private static final class SearchTimeout extends RuntimeException {
        private SearchTimeout() {
            super(null, null, false, false);
        }
    }

    //For the time limit that the NPC has
    private static long jobDeadline;
    private static long time;

    public static void doAllNpcLogic(boolean team, boolean ignoredTeam, boolean skipTurn) {
        //moved NPC logic on a different thread because it can be laggy
        new Thread(() -> {
            performMove(team);

            if (skipTurn) {
                Timer.currentTime = 0;
            }

        }, ThreadNames.NPC_MOVER).start();
    }

    public static void performMove(boolean team) {
        SearchResult result = findBestMove(WorldMap.getBoard(), team, selectedAI, Settings.getMaxTimeMillisecondsForBot());

        if (result != null) {
            Piece piece = result.piece();
            LegalMoveDetector.Coordinate move = result.move();

            MoveExecutor.executeMove(piece, move.x(), move.y(), piece.getPosX(),
                    piece.getPosY(), true, "move", false);
        }
    }

    public static SearchResult findBestMove(Board board, boolean team, SELECTED_AI ai, long timeLimitMillis) {
        MoveContext liveContext = MoveContext.contextify(board);
        MoveContext root = copyContext(liveContext);

        List<RootMove> rootMoves = new ArrayList<>();

        for (int i = 0; i < root.pieces().size(); i++) {
            Piece piece = root.pieces().get(i);

            if (piece.getTeam() != team) {
                continue;
            }

            for (LegalMoveDetector.Coordinate move : LegalMoveDetector.getLegalMoves(piece, root)) {
                rootMoves.add(new RootMove(liveContext.pieces().get(i), i, move));
            }
        }

        if (rootMoves.isEmpty()) {
            return null;
        }

        // Try good looking captures first to improve alpha-beta pruning, since alpha beta pruning seems to be fastest when
        // we start with good moves. This also lets iterative deepening work, since each level we find the best of that depth,
        // which speeds up further depths, etc
        orderCapturesFirst(root, rootMoves);

        long limitNanos = Math.max(1L, timeLimitMillis) * 1_000_000L;
        jobDeadline = System.nanoTime() + limitNanos;
        time = 0;

        RootMove fallback = rootMoves.getFirst();
        SearchResult best = new SearchResult(fallback.livePiece(), fallback.move(), evaluate(root, team, !team, ai), 0);

        //spacing
        System.out.println();

        if (selectedAI == SELECTED_AI.BOGOMAX){
            return findBestMoveWithBogoMax(root, rootMoves, best);
        }

        // Iterative deepening. Start at depth 1, find the best, then search depth 2. Since it keeps in mind the best
        // Of each depth, it can guess the alpha beta pruning quickly, making it more efficient somehow
        for (int depth = 1; ; depth++) {
            try {
                checkTime();
                System.out.println(depth + ": " + time);

                SearchResult iterationBest = null;
                double alpha = Double.NEGATIVE_INFINITY;
                double beta = Double.POSITIVE_INFINITY;

                for (RootMove rootMove : rootMoves) {
                    checkTime();

                    Piece movingPiece = root.pieces().get(rootMove.pieceIndex());

                    MoveContext.TemporaryMove undo = root.makeMove(movingPiece, rootMove.move().x(), rootMove.move().y());

                    double score;
                    try {
                        score = search(root, !team, team, !team, depth - 1, alpha, beta, ai);
                    } finally {
                        root.undoMove(undo);
                    }

                    if (iterationBest == null || isBetter(score, iterationBest.score(), ai)) {
                        iterationBest = new SearchResult(rootMove.livePiece(), rootMove.move(), score, depth);
                    }

                    if (ai != SELECTED_AI.MAXIMIN) {
                        alpha = Math.max(alpha, score);
                    } else {
                        beta = Math.min(beta, score);
                    }
                }

                if (iterationBest != null) {
                    best = iterationBest;
                }

            } catch (SearchTimeout ignored) {
                //tbh it looks kinda nice making custom exceptions that aren't like CONCURRENTMODIFICATIONEXCEPTION E which give you a heart attack, but only you not me, my heart wouldnt be foolish enough to attack me, I am too powerful, and I already won last time it tried doing that when I was born, and although it did have the upper hand for a while to the point I only had a 5% chance of living, I still won, so there is really no hope that it can win vs me. To anyone actually reading this, hello. Idk why am I typing this much for just a simple silly exception.
                break;
            }
        }

        return best;
    }

    private static double search(MoveContext context, boolean teamToMove, boolean rootTeam, boolean opponentTeam, int depth,
            double alpha, double beta, SELECTED_AI ai) {

        checkTime();

        if (depth <= 0) {
            return captureChainSearch(context, teamToMove, rootTeam, opponentTeam, alpha, beta, ai, 0);
        }

//        if (depth <= 0) {
//            double score = evaluate(context, rootTeam, opponentTeam, ai);
//            storePosition(transpositionTable, hash, depth, score, TranspositionTable.Bound.EXACT);
//            return score;
//        }

        List<Piece> pieces = context.pieces();
        List<RootMove> moves = new ArrayList<>();

        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);

            if (piece.getTeam() != teamToMove) {
                continue;
            }

            for (LegalMoveDetector.Coordinate move : LegalMoveDetector.getLegalMoves(piece, context)) {
                moves.add(new RootMove(null, i, move));
            }
        }

        if (moves.isEmpty()) {
            return evaluate(context, rootTeam, opponentTeam, ai);
        }

        orderCapturesFirst(context, moves);

        boolean rootTurn = teamToMove == rootTeam;
        boolean maximizing = (ai == SELECTED_AI.MAXIMIN) != rootTurn;
        boolean nextTeam = teamToMove == rootTeam ? opponentTeam : rootTeam;

        double bestScore = maximizing ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
        for (RootMove move : moves) {
            checkTime();

            Piece movingPiece = pieces.get(move.pieceIndex());

            MoveContext.TemporaryMove undo = context.makeMove(movingPiece, move.move().x(), move.move().y());

            double score;
            try {
                score = search(context, nextTeam, rootTeam, opponentTeam, depth - 1, alpha, beta, ai);
            } finally {
                context.undoMove(undo);
            }

            //TODO - add moves length to score depending on what team is going to prefer mobility

            if (maximizing) {
                bestScore = Math.max(bestScore, score);
                alpha = Math.max(alpha, bestScore);
            } else {
                bestScore = Math.min(bestScore, score);
                beta = Math.min(beta, bestScore);
            }

            if (beta <= alpha) {
                break;
            }
        }

        return bestScore;
    }

    private static double captureChainSearch(MoveContext context, boolean teamToMove, boolean rootTeam,
                                             boolean opponentTeam, double alpha, double beta, SELECTED_AI ai, int qDepth) {

        checkTime();

        double standPat = evaluate(context, rootTeam, opponentTeam, ai);

        boolean maximizing = (ai == SELECTED_AI.MAXIMIN) != (teamToMove == rootTeam);

        if (maximizing) {
            if (standPat >= beta) {
                return standPat;
            }
            alpha = Math.max(alpha, standPat);
        } else {
            if (standPat <= alpha) {
                return standPat;
            }
            beta = Math.min(beta, standPat);
        }

        double bestScore = standPat;
        List<Piece> pieces = context.pieces();

        //THIS CANT BE AN ENHANCED FOR LOOP BECAUSE CONCURRENTMODIFICATIONEXCEPTION, IGNORE AUTO SUGGESTER
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            if (piece.getTeam() != teamToMove) {
                continue;
            }

            for (LegalMoveDetector.Coordinate move : LegalMoveDetector.getLegalMoves(piece, context)) {
                Piece target = context.getPieceAt(move.x(), move.y(), piece);
                if (target == null || target.getTeam() == teamToMove) {
                    continue;
                }

                MoveContext.TemporaryMove undo = context.makeMove(piece, move.x(), move.y());

                double score;
                try {
                    boolean nextTeam = teamToMove == rootTeam ? opponentTeam : rootTeam;
                    score = captureChainSearch(context, nextTeam, rootTeam, opponentTeam, alpha, beta, ai, qDepth + 1);
                } finally {
                    context.undoMove(undo);
                }

                if (maximizing) {
                    bestScore = Math.max(bestScore, score);
                    alpha = Math.max(alpha, bestScore);
                } else {
                    bestScore = Math.min(bestScore, score);
                    beta = Math.min(beta, bestScore);
                }

                if (alpha >= beta) {
                    return bestScore;
                }
            }
        }

        return bestScore;
    }

    //I did not spend much time on bogomax because it is a joke, and it is bad at chess. It has tunnel vision.
    private static SearchResult findBestMoveWithBogoMax(MoveContext root, List<RootMove> moves, SearchResult best) {
        Random random = new Random();
        long movesChecked = 0;

        boolean rootTeam = moves.getFirst().livePiece().getTeam();
        boolean opponentTeam = !rootTeam;

        List<BogoMove> availableMoves = new ArrayList<>();

        //We convert the original rootmoves into bogomoves because the bogomoves need to remember their past crimes against humanity
        for (RootMove move : moves) {
            availableMoves.add(new BogoMove(root, move.pieceIndex(), move.move(), rootTeam, move, 1));
        }

        while (!availableMoves.isEmpty()) {
            try {
                checkTime();

                // Pick a random unexplored move and evaluate that one
                int index = random.nextInt(availableMoves.size());
                BogoMove selected = availableMoves.remove(index);

                MoveContext context = copyContext(selected.context());
                Piece piece = context.pieces().get(selected.pieceIndex());

                context.makeMove(piece, selected.move().x(), selected.move().y());
                movesChecked++;
                double score = evaluate(context, rootTeam, opponentTeam, SELECTED_AI.BOGOMAX);

                if (best.depth() == 0 || score > best.score()) {
                    RootMove rootMove = selected.rootMove();
                    best = new SearchResult(rootMove.livePiece(), rootMove.move(), score, selected.depth());
                }

                // Add all legal moves from the new position
                boolean nextTeam = !selected.teamToMove();
                List<Piece> pieces = context.pieces();

                for (int i = 0; i < pieces.size(); i++) {
                    checkTime();

                    Piece nextPiece = pieces.get(i);

                    if (nextPiece.getTeam() != nextTeam) {
                        continue;
                    }

                    for (LegalMoveDetector.Coordinate move : LegalMoveDetector.getLegalMoves(nextPiece, context)) {
                        availableMoves.add(new BogoMove(context, i, move, nextTeam, selected.rootMove(), selected.depth() + 1));
                    }
                }
            } catch (SearchTimeout ignored) {
                break;
            }
        }

        System.out.println("Moves checked with BogoMax: " + movesChecked);

        return best;
    }

    private static MoveContext copyContext(MoveContext source) {
        List<Piece> copies = new ArrayList<>(source.pieces().size());

        for (Piece piece : source.pieces()) {
            copies.add(piece.clonePiece());
        }

        return new MoveContext(source.board(), copies);
    }

    private static void orderCapturesFirst(MoveContext context, List<RootMove> moves) {
        List<RootMove> captures = new ArrayList<>(moves.size());
        List<RootMove> quietMoves = new ArrayList<>(moves.size());

        for (RootMove move : moves) {
            Piece piece = context.pieces().get(move.pieceIndex());
            Piece target = context.getPieceAt(move.move().x(), move.move().y(), piece);

            if (target != null && target.getTeam() != piece.getTeam()) {
                captures.add(move);
            } else {
                quietMoves.add(move);
            }
        }

        moves.clear();
        moves.addAll(captures);
        moves.addAll(quietMoves);
    }

//    public static double evaluateUsingLarpfish(MoveContext context, boolean rootTeam, boolean opponentTeam, SELECTED_AI ai) {
//        double[] inputs = context.encode();
//
//        double evaluation = toCentipawns(BigBrain.brain.compute(inputs)[0]);
//
//        double score = rootTeam ? evaluation : -evaluation;
//
//        return switch (ai) {
//            case MINIMAX, MAXIMIN -> score;
//            case MEANIMAX -> {
//                double balancedScore = -Math.abs(score);
//
//                if (score < 0.0) {
//                    balancedScore += score * 10.0;
//                }
//
//                yield balancedScore;
//            }
//        };
//    }

    public static double evaluate(MoveContext context, boolean rootTeam, boolean opponentTeam, SELECTED_AI ai) {
//        return switch (selectedEvaluator){
//            case LARPFISH -> evaluateUsingLarpfish(context, rootTeam, opponentTeam, ai);
//            case HARDCODED -> evaluateUsingHardcoded(context, rootTeam, opponentTeam, ai);
//        };

        return evaluateUsingHardcoded(context, rootTeam, opponentTeam, ai);
    }

    //Positive scores favor the root team, negative scores favor its opponent.
    public static double evaluateUsingHardcoded(MoveContext context, boolean rootTeam, boolean opponentTeam, SELECTED_AI ai) {
        List<Piece> pieces = context.pieces();

        double material = 0.0;
        double rootPosition = 0.0;
        double enemyPosition = 0.0;

        int[] rootPawnFiles = new int[8];
        int[] enemyPawnFiles = new int[8];

        int rootHomeRank = rootTeam ? 7 : 0;
        int rootEnemyBackRank = rootTeam ? 0 : 7;
        int enemyHomeRank = opponentTeam ? 7 : 0;
        int enemyEnemyBackRank = opponentTeam ? 0 : 7;

        // Count pawns before the switch so its not O(n^2)
        for (Piece piece : pieces) {
            boolean isRoot = piece.getTeam() == rootTeam;
            double value = piece.getValue();

            material += isRoot ? value : -value;

            if (piece.getType() == PieceType.PAWN) {
                int x = piece.getPosX();
                if (x >= 0 && x < 8) {
                    (isRoot ? rootPawnFiles : enemyPawnFiles)[x]++;
                }
            }
        }

        for (Piece piece : pieces) {
            boolean isRoot = piece.getTeam() == rootTeam;
            int x = piece.getPosX();
            int y = piece.getPosY();

            int homeRank = isRoot ? rootHomeRank : enemyHomeRank;
            int enemyBackRank = isRoot ? rootEnemyBackRank : enemyEnemyBackRank;
            int[] pawnFiles = isRoot ? rootPawnFiles : enemyPawnFiles;

            int center = centerScore(x, y);
            double score = 0.0;

            switch (piece.getType()) {
                case PAWN -> {
                    int advancement = piece.getTeam() ? 6 - y : y - 1;

                    if (advancement > 0) {
                        score += advancement * 0.08;
                    }

                    // Central pawns help control the board
                    if (x == 3 || x == 4) {
                        score += 0.15;
                    }

                    // Doubled pawns are bad
                    int filePawns = pawnFiles[x];
                    if (filePawns > 1) {
                        score -= 0.25 * (filePawns - 1) / filePawns;
                    }

                    boolean noLeftPawn = x == 0 || pawnFiles[x - 1] == 0;
                    boolean noRightPawn = x == 7 || pawnFiles[x + 1] == 0;

                    if (noLeftPawn && noRightPawn) {
                        score -= 0.20;
                    }
                }

                case KNIGHT -> {
                    score += center * 0.22;
                    if (piece.hasMovedEver && !(y == homeRank && (x == 1 || x == 6))) {
                        score += 0.45;
                    }
                }

                case BISHOP -> {
                    score += center * 0.12;
                    if (piece.hasMovedEver && !(y == homeRank && (x == 2 || x == 5))) {
                        score += 0.45;
                    }
                }

                case ROOK -> {
                    if (y == enemyBackRank) {
                        score += 0.25;
                    }
                }

                case QUEEN -> score += center * 0.06;

                case KING -> {
                    // Reward the king's usual castled squares.
                    if (y == homeRank && (x == 2 || x == 6) && piece.hasMovedEver) {
                        score += 0.60;
                    }
                }
            }

            if (isRoot) {
                rootPosition += score;
            } else {
                enemyPosition += score;
            }
        }

        double score = material + rootPosition - enemyPosition;

        return switch (ai) {
            case MINIMAX, MAXIMIN, BOGOMAX -> score;
            case MEANIMAX -> {
                //Thou shall not lose, only merely draw.
                double balancedScore = -Math.abs(score);
                if (score < 0.0) {
                    balancedScore += score * 10.0;
                }
                yield balancedScore;
            }
        };
    }

    private static int centerScore(int x, int y) {
        return Math.min(x, 7 - x) + Math.min(y, 7 - y);
    }

    private static boolean isBetter(double candidate, double current, SELECTED_AI ai) {
        return ai == SELECTED_AI.MAXIMIN ? candidate < current : candidate > current;
    }

    private static void checkTime() {
        time++;

        //You know, recently I have liked super overcomplicated bit operations because it makes me feel like a hackerman,
        //but when I look back at it a few minutes later, I feel stupid. What am I even doing????
        //Also it throws an exception to escape wherever it is in the code instantly. Its weird but it works, and although
        //Using exceptions in code is inefficient, its only for after the time limit is reached so it doesnt matter
        if ((time & 255) == 0 && System.nanoTime() >= jobDeadline) {
            throw new SearchTimeout();
        }
    }

    // idk why standard is centipawns, they are so weird tbh
    public static double toCentipawns(double evaluation) {
        evaluation = Math.clamp(evaluation, -0.999999, 0.999999);
        return 400.0 * 0.5 * Math.log((1.0 + evaluation) / (1.0 - evaluation));
    }
}