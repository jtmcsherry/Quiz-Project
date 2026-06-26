package quiz;

public interface QuestionGenerator {
    Question[] generateQuestions(String difficulty, int count);
}
