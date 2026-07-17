package chess.server.socket;

import chess.engine.Color;
import chess.engine.Move;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

/**
 * Handles a single client TCP connection.
 * Implements Runnable for multi-threaded processing and GameObserver
 * so that GameSession can push move/game-over notifications back.
 */
public class ClientHandler implements Runnable, GameObserver {
    private final Socket socket;
    private final SessionManager sessionManager;
    private PrintWriter out;
    private BufferedReader in;
    private Color color;
    private GameSession currentSession;

    public ClientHandler(Socket socket, SessionManager sessionManager) {
        this.socket = socket;
        this.sessionManager = sessionManager;
    }

    public void setColor(Color color) {
        this.color = color;
    }

    public Color getColor() {
        return color;
    }

    @Override
    public void run() {
        try {
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            out.println("Welcome to the Terminal Chess Server!");
            out.println("Commands: CREATE | JOIN <id> | SPECTATE <id> | MOVE <e2e4> | AI <depth>");

            String line;
            while ((line = in.readLine()) != null) {
                handleCommand(line.trim());
            }
        } catch (IOException e) {
            System.out.println("Client disconnected: " + socket.getInetAddress());
        } finally {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    private void handleCommand(String input) {
        if (input.isEmpty()) return;
        String[] parts = input.split("\\s+");
        String cmd = parts[0].toUpperCase();

        switch (cmd) {
            case "CREATE" -> {
                currentSession = sessionManager.createSession();
                currentSession.join(this);
                out.println("Session created. ID: " + currentSession.getSessionId());
                out.println("You are playing as WHITE. Waiting for opponent...");
            }
            case "JOIN" -> {
                if (parts.length < 2) {
                    out.println("Usage: JOIN <session-id>");
                    return;
                }
                currentSession = sessionManager.getSession(parts[1]);
                if (currentSession != null && currentSession.join(this)) {
                    out.println("Joined session as " + color);
                } else {
                    out.println("Failed to join session. Session not found or full.");
                }
            }
            case "SPECTATE" -> {
                if (parts.length < 2) {
                    out.println("Usage: SPECTATE <session-id>");
                    return;
                }
                currentSession = sessionManager.getSession(parts[1]);
                if (currentSession != null) {
                    currentSession.addSpectator(this);
                    out.println("Spectating session " + parts[1]);
                } else {
                    out.println("Session not found.");
                }
            }
            case "MOVE" -> {
                if (parts.length < 2 || currentSession == null) {
                    out.println("Usage: MOVE <e2e4>. You must be in a session first.");
                    return;
                }
                Move parsed = parseMove(parts[1]);
                if (parsed != null) {
                    if (!currentSession.makeMove(this, parsed)) {
                        out.println("Invalid move or not your turn.");
                    }
                } else {
                    out.println("Invalid move format. Use format like 'e2e4'");
                }
            }
            case "AI" -> {
                if (currentSession == null) {
                    out.println("You must be in a session first.");
                    return;
                }
                int depth = 3;
                if (parts.length > 1) {
                    try { depth = Integer.parseInt(parts[1]); } catch (NumberFormatException ignored) {}
                }
                currentSession.playAIMove(depth);
            }
            default -> out.println("Unknown command. Use: CREATE | JOIN <id> | SPECTATE <id> | MOVE <e2e4> | AI <depth>");
        }
    }

    private Move parseMove(String m) {
        if (m.length() < 4) return null;
        int fromCol = m.charAt(0) - 'a';
        int fromRow = '8' - m.charAt(1);
        int toCol = m.charAt(2) - 'a';
        int toRow = '8' - m.charAt(3);

        if (fromRow < 0 || fromRow > 7 || fromCol < 0 || fromCol > 7 ||
            toRow < 0 || toRow > 7 || toCol < 0 || toCol > 7) {
            return null;
        }
        return new Move(fromRow, fromCol, toRow, toCol, null, null);
    }

    @Override
    public void onMoveMade(Move move) {
        out.println("MOVE_MADE " + move.toAlgebraic());
    }

    @Override
    public void onGameOver(String reason) {
        out.println("GAME_OVER " + reason);
    }

    @Override
    public void onMessage(String message) {
        out.println("MSG " + message);
    }
}
