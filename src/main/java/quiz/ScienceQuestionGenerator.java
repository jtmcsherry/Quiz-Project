package quiz;

// TODO: Implement science question generation
// - Create question templates with randomized values (mass, velocity, etc.)
// - Categories: physics, chemistry, biology based on difficulty level
// - Return Question objects with text and correctAnswer

public class ScienceQuestionGenerator implements QuestionGenerator {
    @Override
    public Question[] generateQuestions(String difficulty, int count) {
        Question[] questions = new Question[count];
        for (int i = 0; i < count; i++) {
            questions[i] = new Question(
                "Placeholder science question (" + difficulty + ")",
                "7.5"
            );
        }
        return questions;
    }
}
