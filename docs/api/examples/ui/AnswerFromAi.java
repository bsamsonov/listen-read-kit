package docs.ui;

import io.github.bsamsonov.listenreadkit.ui.AiQuestion;
import io.github.bsamsonov.listenreadkit.ui.WordCard;

final class AnswerFromAi {
    private AiQuestion asked;

    void follow(WordCard card) { card.setOnAiQuestion(question -> asked = question); }

    /** Later, on the main thread. */
    boolean give(String translation) { return asked != null && asked.answer(translation); }
}
