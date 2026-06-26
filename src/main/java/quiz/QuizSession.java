package quiz;

import java.util.List;
import java.util.ArrayList;

public class QuizSession {
    private final String quizId;
    private final int userId;
    private final String section;
    private final String difficulty;
    private final List<Question> questions;
    private final List<AnswerState> answers;
    private final long startTime;
    private boolean submitted;

    public static class AnswerState {
        private final byte maxAttempts = 2;
        private byte attemptsUsed = 0;
        private boolean correct = false;

        public byte getAttemptsUsed() { return attemptsUsed; }
        public boolean isCorrect() { return correct; }
        public boolean isLocked() { return correct || attemptsUsed >= maxAttempts; }

        public CheckResult checkAnswer(String userAnswer, String correctAnswer) {
            attemptsUsed++;
            if (userAnswer != null && userAnswer.trim().equalsIgnoreCase(correctAnswer.trim())) {
                correct = true;
            }
            return new CheckResult(correct, correctAnswer, attemptsUsed, isLocked());
        }
    }

    public static class CheckResult {
        public final boolean correct;
        public final String correctAnswer;
        public final byte attemptsUsed;
        public final boolean locked;

        public CheckResult(boolean correct, String correctAnswer, byte attemptsUsed, boolean locked) {
            this.correct = correct;
            this.correctAnswer = correctAnswer;
            this.attemptsUsed = attemptsUsed;
            this.locked = locked;
        }
    }

    public QuizSession(String quizId, int userId, String section, String difficulty,
                       List<Question> questions) {
        this.quizId = quizId;
        this.userId = userId;
        this.section = section;
        this.difficulty = difficulty;
        this.questions = questions;
        this.answers = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            answers.add(new AnswerState());
        }
        this.startTime = System.currentTimeMillis();
        this.submitted = false;
    }

    public String getQuizId() { return quizId; }
    public int getUserId() { return userId; }
    public String getSection() { return section; }
    public String getDifficulty() { return difficulty; }
    public List<Question> getQuestions() { return questions; }
    public long getStartTime() { return startTime; }
    public boolean isSubmitted() { return submitted; }

    public CheckResult checkAnswer(int questionId, String userAnswer) {
        if (questionId < 0 || questionId >= questions.size()) return null;
        AnswerState state = answers.get(questionId);
        if (state.isLocked()) {
            return new CheckResult(state.correct, questions.get(questionId).getCorrectAnswer(),
                    state.attemptsUsed, true);
        }
        return state.checkAnswer(userAnswer, questions.get(questionId).getCorrectAnswer());
    }

    public QuizResult submit() {
        if (submitted) return null;
        submitted = true;
        int score = 0;
        int total = questions.size();
        for (AnswerState state : answers) {
            if (state.isCorrect()) score++;
        }
        long durationMs = System.currentTimeMillis() - startTime;
        int durationSeconds = (int) (durationMs / 1000);
        return new QuizResult(score, total, durationSeconds, section, difficulty);
    }

    public static class QuizResult {
        public final int score;
        public final int total;
        public final int durationSeconds;
        public final String section;
        public final String difficulty;

        public QuizResult(int score, int total, int durationSeconds, String section, String difficulty) {
            this.score = score;
            this.total = total;
            this.durationSeconds = durationSeconds;
            this.section = section;
            this.difficulty = difficulty;
        }
    }
}
