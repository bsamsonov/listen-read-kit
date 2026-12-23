package io.github.bsamsonov.listenreadkit.ui;

import android.content.SharedPreferences;

import java.lang.reflect.Proxy;

/** The saved theme goes to the system once per process, and only if there is one. */
final class ThemeRestoreTest {
    public static void main(String[] args) throws Exception {
        check(ThemedActivity.toRestore(saved(true)) == Boolean.TRUE, "a saved choice");
        check(ThemedActivity.toRestore(saved(true)) == null, "once");
        forget();
        check(ThemedActivity.toRestore(saved(false)) == Boolean.FALSE, "day");
        forget();
        check(ThemedActivity.toRestore(saved(null)) == null, "no choice");
        System.out.println("ThemeRestoreTest: ok");
    }

    /** As a new process would. */
    private static void forget() throws ReflectiveOperationException {
        var field = ThemedActivity.class.getDeclaredField("restored");
        field.setAccessible(true);
        field.setBoolean(null, false);
    }

    private static SharedPreferences saved(Boolean night) {
        return (SharedPreferences) Proxy.newProxyInstance(SharedPreferences.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.class},
                (proxy, method, args) -> method.getName().equals("contains") ? night != null : night);
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
