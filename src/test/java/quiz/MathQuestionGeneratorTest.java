package quiz;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MathQuestionGeneratorTest {

    private final MathQuestionGenerator generator = new MathQuestionGenerator();

    @Test
    void testGenerateQuestionsCount() {
        assertEquals(5, generator.generateQuestions("easy", 5).length);
        assertEquals(1, generator.generateQuestions("medium", 1).length);
        assertEquals(20, generator.generateQuestions("hard", 20).length);
    }

    @Test
    void testAllDifficultiesProduceQuestions() {
        assertTrue(generator.generateQuestions("easy", 3).length > 0);
        assertTrue(generator.generateQuestions("medium", 3).length > 0);
        assertTrue(generator.generateQuestions("hard", 3).length > 0);
    }

    @Test
    void testQuestionFormat() {
        Question[] questions = generator.generateQuestions("easy", 10);
        for (Question q : questions) {
            String text = q.getQuestion();
            assertTrue(text.matches("what is \\d+ [+\\-*/] \\d+\\?"),
                    "Question format mismatch: " + text);
        }
    }

    @Test
    void testAnswerCorrectForAllOperators() {
        String[] difficulties = {"easy", "medium", "hard"};
        for (String diff : difficulties) {
            Question[] questions = generator.generateQuestions(diff, 50);
            for (Question q : questions) {
                String text = q.getQuestion();
                String[] parts = text.replace("?", "").split(" ");
                int a = Integer.parseInt(parts[2]);
                String op = parts[3];
                int b = Integer.parseInt(parts[4]);

                int expected = switch (op) {
                    case "+" -> a + b;
                    case "-" -> a - b;
                    case "*" -> a * b;
                    case "/" -> a / b;
                    default -> throw new IllegalStateException("Unexpected operator: " + op);
                };

                assertEquals(String.valueOf(expected), q.getCorrectAnswer(),
                        "Wrong answer for: " + text);
            }
        }
    }

    @Test
    void testEasyOnlyAddSubtract() {
        Question[] questions = generator.generateQuestions("easy", 20);
        for (Question q : questions) {
            String[] parts = q.getQuestion().replace("?", "").split(" ");
            String op = parts[3];
            assertTrue(op.equals("+") || op.equals("-"),
                    "Easy should only have + and -, got: " + op);
        }
    }

    @Test
    void testAnswersAreIntegers() {
        Question[] questions = generator.generateQuestions("hard", 30);
        for (Question q : questions) {
            assertDoesNotThrow(() -> Integer.parseInt(q.getCorrectAnswer()),
                    "Answer should be an integer: " + q.getCorrectAnswer());
        }
    }
}
