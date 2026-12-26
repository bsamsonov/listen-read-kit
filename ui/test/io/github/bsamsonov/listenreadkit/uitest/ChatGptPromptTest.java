package io.github.bsamsonov.listenreadkit.uitest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

/** The question to ChatGPT: short, the explanation first, and after it the main translations alone in a block with a button to copy them. */
final class ChatGptPromptTest {
    public static void main(String[] args) throws Exception {
        String xml = Files.readString(Path.of("ui/res/values/strings.xml"));
        Matcher found = Pattern.compile("<string name=\"kit_chatgpt_prompt\"[^>]*>(.*?)</string>", Pattern.DOTALL).matcher(xml);
        eq(true, found.find());
        String format = found.group(1).replace("\\n", "\n").replace("\\\"", "\"");
        String prompt = String.format(format, "gave up", "She gave up 100% of it.", "Ukrainian");

        String explain = "Explain in Ukrainian what \"gave up\" means here and translate the sentence:\nShe gave up 100% of it.";
        eq(true, prompt.startsWith(explain + "\n\n"));   // the sentence ends where the next request begins
        String copy = prompt.substring(explain.length() + 2);
        eq(true, copy.contains("up to 4 main Ukrainian translations of \"gave up\""));
        eq(true, copy.contains("code block"));
        eq(true, copy.contains("base form"));
        eq(true, copy.contains("separated by commas"));
        eq(true, copy.contains("the one that fits here first"));
        eq(true, prompt.length() < 260);   // the reader looks it over before sending
        System.out.println("ChatGptPromptTest: OK");
    }
}
