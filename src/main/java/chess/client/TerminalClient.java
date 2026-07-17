package chess.client;

import chess.engine.Board;
import chess.engine.Move;
import chess.engine.Piece;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class TerminalClient {
    private final String host;
    private final int port;
    private Board localBoard;

    public TerminalClient(String host, int port) {
        this.host = host;
        this.port = port;
        this.localBoard = new Board(); // Used for local rendering
    }

    public void start() {
        try (Socket socket = new Socket(host, port);
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             Scanner scanner = new Scanner(System.in)) {

            System.out.println("Connected to Chess Server.");
            
            Thread listener = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        handleServerMessage(line);
                    }
                } catch (IOException e) {
                    System.out.println("Connection to server lost.");
                }
            });
            listener.start();
            
            renderBoard();

            while (true) {
                String input = scanner.nextLine();
                if (input.equalsIgnoreCase("quit")) break;
                out.println(input);
            }

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void handleServerMessage(String msg) {
        if (msg.startsWith("MOVE_MADE ")) {
            String m = msg.substring(10).trim();
            System.out.println("Move received: " + m);
            applyMoveLocally(m);
            renderBoard();
        } else {
            System.out.println("[SERVER] " + msg);
        }
    }

    private void applyMoveLocally(String m) {
        if (m.length() < 4) return;
        int fromCol = m.charAt(0) - 'a';
        int fromRow = '8' - m.charAt(1);
        int toCol = m.charAt(2) - 'a';
        int toRow = '8' - m.charAt(3);
        Piece movingPiece = localBoard.getPiece(fromRow, fromCol);
        Move move = new Move(fromRow, fromCol, toRow, toCol, movingPiece, null);
        localBoard.applyMove(move);
    }

    private void renderBoard() {
        System.out.println();
        for (int r = 0; r < 8; r++) {
            System.out.print((8 - r) + " ");
            for (int c = 0; c < 8; c++) {
                Piece p = localBoard.getPiece(r, c);
                if (p == null) {
                    System.out.print(". ");
                } else {
                    System.out.print(p.toChar() + " ");
                }
            }
            System.out.println();
        }
        System.out.println("  a b c d e f g h");
        System.out.println();
    }

    public static void main(String[] args) {
        new TerminalClient("localhost", 8080).start();
    }
}
