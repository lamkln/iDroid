// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroidcompleted.panel;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Length-prefixed frames for a shared-folder file. The guest treats a 0-length
 * frame as EOF ({@code guest/share/FolderLink.m}), so a 0-byte {@code read} is
 * skipped rather than written.
 */
final class FolderStream {
    interface Guard {
        void check() throws IOException;
    }

    private FolderStream() {}

    static void copy(InputStream source, DataOutputStream out, Guard guard) throws IOException {
        byte[] buffer = new byte[65536];
        for (int n; (n = source.read(buffer)) != -1; ) {
            if (guard != null) guard.check();
            if (n == 0) continue;
            out.writeInt(n);
            out.write(buffer, 0, n);
        }
        out.writeInt(0);
    }
}
