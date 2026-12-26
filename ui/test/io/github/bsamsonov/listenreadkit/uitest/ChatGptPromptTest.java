package io.github.bsamsonov.listenreadkit.uitest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

/** The question to ChatGPT: the explanation as before, and after it a short translation in a block with a button to copy it. */
final class ChatGptPromptTest {
    public static void main(String[] args) throws Exception {
        String xml = Files.readString(Path.of("ui/res/values/strings.xml"));
        Matcher found = Pattern.compile("<string name=\"kit_chatgpt_prompt\"[^>]*>(.*?)</string>", Pattern.DOTALL).matcher(xml);
        eq(true, found.find());
        String format = found.group(1).replace("\\n", "\n").replace("\\\"", "\"");
        String prompt = String.format(format, "gave up", "She gave up 100% of it.", "Ukrainian");

        String explain = "Explain in Ukrainian what \"gave up\" means in this sentence, give its Ukrainian translation"
                + " and translate the sentence: She gave up 100% of it.";
        eq(true, prompt.startsWith(explain + "\n\n"));   // the sentence ends where the next request begins
        String copy = prompt.substring(explain.length() + 2);
        eq(true, copy.contains("short Ukrainian translation of \"gave up\""));
        eq(true, copy.contains("separate code block"));
        eq(true, copy.contains("only the translation"));
        System.out.println("ChatGptPromptTest: OK");
    }
}
