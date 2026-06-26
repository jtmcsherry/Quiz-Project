package quiz;

// TODO: Implement math question generation
// - Generate arithmetic problems with random numbers based on difficulty
// - Return Question objects with text and correctAnswer
// - Easy: basic +- with small numbers, Medium: +-*/ with larger numbers, Hard: multi-step problems
//
// For now this returns placeholder questions. Replace the body of generateQuestions
// with real generation logic, e.g.:
//   int a = ThreadLocalRandom.current().nextInt(1, 21);
//   int b = ThreadLocalRandom.current().nextInt(1, 21);
//   String question = "What is " + a + " + " + b + "?";
//   String answer = String.valueOf(a + b);
//   questions[i] = new Question(question, answer);

public class MathQuestionGenerator implements QuestionGenerator {
    @Override
    public Question[] generateQuestions(String difficulty, int count) {
        Question[] questions = new Question[count];

        for (int i = 0; i < count; i++) {
            char operand = pickOperator(difficulty);
            int[] numbers = generateNumbers(difficulty, operand);

            String question = "what is " + numbers[0] + " " + operand + " " + numbers[1] + "?";
            questions[i] = new Question(question, String.valueOf(numbers[2]));

        }
        return questions;
    }

    private int[] generateNumbers(String difficulty, char operand /*Mabye count?*/){
        int min = 0;
        int max = 0;

        if (difficulty.equals("easy")) {
            min = 1;
            max = 20;
        } else if (difficulty.equals("medium")) {
            min = 20;
            max = 100;
        } else if (difficulty.equals("hard")) {
            min = 100;
            max = 500;
        }

        int rand1 = (int) (Math.random() * ((max - min) + 1)) + min;
        int rand2;
        do {
            rand2 = (int) (Math.random() * ((max - min) + 1)) + min;
        } while (rand1 == rand2);

        int answer = 0;

        if (operand == '+') {
            answer = rand1 + rand2;
        } else if (operand == '-') {
            answer = rand1 - rand2;
        } else if (operand == '*') {
            answer = rand1 * rand2;
        } else if (operand == '/') {
            //May need to do some extra checks so that it is not confusing
            answer = rand1 / rand2;
        }

        return new int[] { rand1, rand2, answer};
    }

    private char pickOperator(String difficulty) {
        char[] ops;
        if (difficulty.equals("easy")) {
            ops = new char[]{'+', '-'};
        } else if (difficulty.equals("medium")) {
            ops = new char[]{'+', '-', '*'};
        } else {
            ops = new char[]{'+', '-', '*', '/'};
        }
        return ops[(int)(Math.random() * ops.length)];
    }
}
