package chess.engine;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Utility to log completed games in standard PGN (Portable Game Notation) format.
 * Appends results to a local `games.pgn` file.
 */
public class PgnLogger {
    public static void logGame(Board board, String whitePlayer, String blackPlayer, String result) {
        StringBuilder pgn = new StringBuilder();
        pgn.append("[Event \"Multiplayer Terminal Chess Match\"]\n");
        pgn.append("[Site \"Localhost\"]\n");
        pgn.append("[Date \"").append(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy.MM.dd"))).append("\"]\n");
        pgn.append("[Round \"1\"]\n");
        pgn.append("[White \"").append(whitePlayer).append("\"]\n");
        pgn.append("[Black \"").append(blackPlayer).append("\"]\n");
        pgn.append("[Result \"").append(result).append("\"]\n\n");

        List<Command> history = board.getHistory();
        int moveNum = 1;
        for (int i = 0; i < history.size(); i++) {
            Command cmd = history.get(i);
            if (cmd instanceof MoveCommand moveCmd) {
                Move move = moveCmd.getMove();
                if (i % 2 == 0) {
                    pgn.append(moveNum).append(". ").append(move.toAlgebraic()).append(" ");
                } else {
                    pgn.append(move.toAlgebraic()).append(" ");
                    moveNum++;
                }
            }
        }
        pgn.append(result).append("\n\n");

        try (FileWriter fw = new FileWriter("games.pgn", true);
             PrintWriter pw = new PrintWriter(fw)) {
            pw.print(pgn.toString());
            System.out.println("Game logged to games.pgn");
        } catch (IOException e) {
            System.err.println("Failed to log game to PGN: " + e.getMessage());
        }
    }
}
