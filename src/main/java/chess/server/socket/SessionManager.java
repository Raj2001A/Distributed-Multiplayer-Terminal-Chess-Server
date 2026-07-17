package chess.server.socket;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public class SessionManager {
    private final Map<String, GameSession> sessions = new ConcurrentHashMap<>();

    public GameSession createSession() {
        GameSession session = new GameSession();
        sessions.put(session.getSessionId(), session);
        return session;
    }

    public GameSession getSession(String sessionId) {
        return sessions.get(sessionId);
    }
}
