package chess.engine;

public class MoveCommand implements Command {
    private final Board board;
    private final Move move;
    private BoardState previousState;

    public MoveCommand(Board board, Move move) {
        this.board = board;
        this.move = move;
    }

    @Override
    public void execute() {
        this.previousState = board.getState();
        board.applyMove(move);
    }

    @Override
    public void undo() {
        if (this.previousState != null) {
            board.restoreState(this.previousState);
        }
    }

    public Move getMove() {
        return move;
    }
}
