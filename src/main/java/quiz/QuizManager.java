package quiz;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class QuizManager {
    private static final QuizManager INSTANCE = new QuizManager();
    private final Map<String, QuizSession> sessions = new ConcurrentHashMap<>();

    private QuizManager() {}

    public static QuizManager getInstance() {
        return INSTANCE;
    }

    public QuizSession createSession(int userId, String section, String difficulty,
                                      List<Question> questions) {
        String quizId = UUID.randomUUID().toString();
        QuizSession session = new QuizSession(quizId, userId, section, difficulty, questions);
        sessions.put(quizId, session);
        return session;
    }

    public QuizSession getSession(String quizId) {
        return sessions.get(quizId);
    }

    public void removeSession(String quizId) {
        sessions.remove(quizId);
    }
}
