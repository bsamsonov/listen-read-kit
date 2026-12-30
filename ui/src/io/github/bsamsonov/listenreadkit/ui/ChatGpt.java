package io.github.bsamsonov.listenreadkit.ui;

import io.github.bsamsonov.listenreadkit.core.TargetLang;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;

/** Takes a word and its sentence to the app of ChatGPT, or to its site if there is no app. */
final class ChatGpt {
    private static final String APP = "com.openai.chatgpt";

    private ChatGpt() {}

    /** False if there is neither the app nor a browser. */
    static boolean ask(Activity activity, String word, String sentence, String lang) {
        String prompt = activity.getString(R.string.kit_chatgpt_prompt, word, sentence, TargetLang.english(lang));
        return opened(activity, new Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(APP).putExtra(Intent.EXTRA_TEXT, prompt))
                || opened(activity, new Intent(Intent.ACTION_VIEW, site(prompt)));
    }

    private static boolean opened(Activity activity, Intent intent) {
        try {
            activity.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }

    private static Uri site(String prompt) {
        return Uri.parse("https://chatgpt.com/").buildUpon().appendQueryParameter("q", prompt).build();
    }
}
