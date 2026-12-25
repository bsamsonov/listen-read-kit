package io.github.bsamsonov.listenreadkit.core;

import java.io.FileNotFoundException;
import java.io.IOException;

import static io.github.bsamsonov.listenreadkit.core.Assertions.eq;

final class SaveTroubleTest {
    public static void main(String[] args) {
        eq(true, SaveTrouble.noSpace(new IOException("write failed: ENOSPC (No space left on device)")));
        eq(true, SaveTrouble.noSpace(new FileNotFoundException("/a/words.tsv.tmp: open failed: ENOSPC (No space left on device)")));
        eq(true, SaveTrouble.noSpace(new IllegalStateException("x", new IOException("No space left on device"))));
        eq(false, SaveTrouble.noSpace(new FileNotFoundException("/a/words.tsv: open failed: EACCES (Permission denied)")));
        eq(false, SaveTrouble.noSpace(new IOException((String) null)));
        eq(false, SaveTrouble.noSpace(null));
        System.out.println("SaveTroubleTest: OK");
    }
}
