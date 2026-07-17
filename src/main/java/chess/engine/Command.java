package chess.engine;

public interface Command {
    void execute();
    void undo();
}
