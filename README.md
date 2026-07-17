# Distributed Multiplayer Terminal Chess Server

A production-quality, terminal-based chess server and client in Java, demonstrating proficiency in **algorithms**, **networking**, **design patterns**, **data structures**, and **gRPC/Protobuf** integration.

## Tech Stack

| Layer | Technology |
|---|---|
| Build Tool | Maven 3.8+ |
| Language | Java 17 |
| Networking v1 | `java.net.ServerSocket` / `Socket` (raw TCP) |
| Networking v2 | gRPC with bidirectional streaming |
| Serialization | Protocol Buffers 3 |
| Testing | JUnit 5 (22 test cases) |
| Game Export | PGN (Portable Game Notation) |

## Architecture

```
chess/
├── engine/              Core domain models & game rules
│   ├── Board.java       8×8 grid, full move generation (castling, en passant, promotion)
│   ├── Piece.java       Immutable piece (Color + PieceType)
│   ├── Move.java        Move data: from/to, capture, promotion, en passant flag, castling flag
│   ├── BoardState.java  Immutable board snapshot (Java record) — used for undo/AI search
│   ├── Command.java     Command pattern interface (execute/undo)
│   ├── MoveCommand.java Concrete Command — snapshots state for undo/redo
│   └── PgnLogger.java   Exports completed games to PGN format
│
├── ai/
│   └── MinimaxPlayer.java  Minimax + Alpha-Beta pruning + MVV-LVA move ordering
│
├── server/
│   ├── socket/           Network Server v1 (Raw Sockets / TCP)
│   │   ├── ChessServer.java      Multi-threaded ServerSocket (one thread per client)
│   │   ├── ClientHandler.java    Per-client Runnable + GameObserver (Observer pattern)
│   │   ├── GameSession.java      Manages an active match + spectator broadcasts
│   │   ├── SessionManager.java   ConcurrentHashMap<String, GameSession> for O(1) lookup
│   │   └── GameObserver.java     Observer pattern interface
│   │
│   └── grpc/             Network Server v2 (gRPC — replaces raw sockets)
│       ├── ChessGrpcServer.java    gRPC server bootstrap (port 50051)
│       ├── ChessServiceImpl.java   Bidirectional stream handler
│       └── GrpcClientAdapter.java  Bridges GameObserver → gRPC response stream
│
└── client/
    ├── TerminalClient.java       Socket-based terminal client (ASCII board)
    └── GrpcTerminalClient.java   gRPC-based terminal client (bidirectional streaming)
```

## Key Interview Talking Points

### 1. Tree Traversals & Algorithms
`MinimaxPlayer` uses **depth-first recursive search** over the game tree. **Alpha-Beta pruning** eliminates branches where `beta <= alpha`, cutting the effective branching factor from ~35 to ~6. **MVV-LVA move ordering** (captures evaluated before quiet moves) further increases pruning efficiency.

### 2. Networking & Concurrency
The socket server spawns a new `Thread` per client (`ClientHandler implements Runnable`). Shared state in `GameSession` is protected with `synchronized` methods to prevent race conditions. `ConcurrentHashMap` in `SessionManager` provides thread-safe O(1) session lookup.

### 3. Collections & Design Patterns
- **`ConcurrentHashMap`** in `SessionManager` — O(1) session lookup by ID
- **`LinkedList<Command>`** — dual stacks (history + redo) in `Board` for O(1) push/pop
- **Command Pattern** — `MoveCommand` snapshots full `BoardState` on `execute()`, restores on `undo()`
- **Observer Pattern** — `GameSession` pushes move/game-over events to all registered `GameObserver` instances (players and spectators)

### 4. gRPC & Protobuf
`chess.proto` defines a `StreamGame` RPC with **bidirectional streaming**. `GrpcClientAdapter` bridges the existing Observer callbacks into the gRPC response stream — demonstrating how the architecture was **scaled** from raw TCP sockets to a structured, type-safe RPC framework without rewriting game logic.

### 5. Complete Chess Rules
Full implementation includes: legal move generation with king-safety filtering, checkmate, stalemate, **castling** (king-side and queen-side with path/check validation), **en passant**, and **pawn promotion** to all four piece types.

## How to Run

### Prerequisites
- Java 17+
- Maven 3.8+

### Build (compiles Protobuf stubs automatically)
```bash
mvn clean install
```

### Start the Socket Server (port 8080)
```bash
java -cp target/chess-server-1.0-SNAPSHOT.jar chess.server.socket.ChessServer
```

### Start the gRPC Server (port 50051)
```bash
java -cp target/chess-server-1.0-SNAPSHOT.jar chess.server.grpc.ChessGrpcServer
```

### Connect a Socket Client
```bash
java -cp target/chess-server-1.0-SNAPSHOT.jar chess.client.TerminalClient
```

### Connect a gRPC Client
```bash
java -cp target/chess-server-1.0-SNAPSHOT.jar chess.client.GrpcTerminalClient
```

### Client Commands
| Command | Description |
|---|---|
| `CREATE` | Create a new game session |
| `JOIN <id>` | Join an existing session as the second player |
| `SPECTATE <id>` | Watch a game in real-time (Observer pattern) |
| `MOVE e2e4` | Make a move using algebraic notation |
| `AI <depth>` | Let the Minimax AI play the current turn |

### Run Tests (22 test cases)
```bash
mvn test
```

## PGN Output
Completed games are automatically exported to `games.pgn` in the working directory in standard PGN format, importable by any chess GUI (Lichess, Chess.com, Stockfish).

## License
MIT
