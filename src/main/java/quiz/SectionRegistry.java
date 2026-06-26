package quiz;

import java.util.LinkedHashMap;
import java.util.Map;

// TODO: Map section IDs to their generator classes
// Currently returns placeholder questions for all sections

public class SectionRegistry {
    private static final Map<String, String> SECTIONS = new LinkedHashMap<>();
    private static final Map<String, QuestionGenerator> GENERATORS = new LinkedHashMap<>();

    static {
        SECTIONS.put("math", "Mathematics");
        SECTIONS.put("science", "Science");
        GENERATORS.put("math", new MathQuestionGenerator());
        GENERATORS.put("science", new ScienceQuestionGenerator());
    }

    public static Map<String, String> getSections() {
        return SECTIONS;
    }

    public static QuestionGenerator getGenerator(String section) {
        return GENERATORS.get(section);
    }
}
