package io.github.bsamsonov.listenreadkit.ui;

import android.content.Context;
import android.content.Intent;
import android.os.LocaleList;
import android.util.Log;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import io.github.bsamsonov.listenreadkit.core.DictInfo;
import io.github.bsamsonov.listenreadkit.core.TargetLang;

/** The language of the translations for a screen of the app outside the settings. */
public final class TranslationLanguage {
    private TranslationLanguage() {}

    /** False in an app without the catalog of dictionaries: there is nothing to choose. */
    public static boolean canChoose(Context c) { return Dicts.available(c); }

    /** The name of the language in use, in that language. */
    public static String name(Context c) {
        DictInfo info = Dicts.currentInfo(c);
        return info == null ? TargetLang.BUILT_IN_NAME : info.name();
    }

    /**
     * The name of the language of the phone when its dictionary has to be downloaded first; null when there is nothing to offer.
     * A language chosen by the user is not questioned.
     */
    public static String offer(Context c) {
        if (!Dicts.available(c) || Dicts.settings(c).contains(TargetLang.PREF)) return null;
        List<String> phone = new ArrayList<>(), files = new ArrayList<>();
        // In the order of the phone: the resources of the app put a language the app itself has first
        LocaleList locales = LocaleList.getDefault();
        for (int i = 0; i < locales.size(); i++) phone.add(locales.get(i).getLanguage());
        try {
            List<DictInfo> catalog = Dicts.catalog(c);
            for (DictInfo info : catalog) files.add(info.lang());
            String lang = TargetLang.suggested(phone, files);
            for (DictInfo info : catalog) if (info.lang().equals(lang)) return info.name();
        } catch (IOException e) {
            Log.e("ListenReadKit", "list of dictionaries", e);
        }
        return null;
    }

    /** The screen where the language is chosen and its dictionary downloaded. */
    public static Intent screen(Context c) { return new Intent(c, LanguageActivity.class); }
}
