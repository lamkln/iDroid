// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroidcompleted.panel;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Host check that a 0-byte read is not encoded as the guest's EOF frame. */
public final class FolderStreamTest {
    private static int failures;

    private static void check(boolean ok, String what) {
        if (!ok) {
            System.err.println("FAIL: " + what);
            failures++;
        }
    }

    /** Returns 0 once, then the remaining payload, matching SAF streams that stall. */
    private static final class ZeroThenPayload extends InputStream {
        private final byte[] data;
        private int step;
        private int pos;

        ZeroThenPayload(byte[] data) {
            this.data = data;
        }

        @Override
        public int read() {
            byte[] one = new byte[1];
            int n = read(one, 0, 1);
            return n < 0 ? -1 : one[0] & 0xff;
        }

        @Override
        public int read(byte[] b, int off, int len) {
            if (step++ == 0) return 0;
            if (pos >= data.length) return -1;
            int n = Math.min(len, data.length - pos);
            System.arraycopy(data, pos, b, off, n);
            pos += n;
            return n;
        }
    }

    public static void main(String[] args) throws Exception {
        byte[] payload = new byte[] {'a', 'b', 'c'};
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        FolderStream.copy(new ZeroThenPayload(payload), new DataOutputStream(raw), null);

        DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw.toByteArray()));
        int first = in.readInt();
        check(first == 3, "first frame is payload length, not EOF, got " + first);
        byte[] got = new byte[3];
        in.readFully(got);
        check(got[0] == 'a' && got[1] == 'b' && got[2] == 'c', "payload bytes");
        check(in.readInt() == 0, "trailing 0-length frame is EOF");
        check(in.read() < 0, "no extra bytes after EOF");

        ByteArrayOutputStream empty = new ByteArrayOutputStream();
        FolderStream.copy(new ByteArrayInputStream(new byte[0]), new DataOutputStream(empty), null);
        DataInputStream emptyIn = new DataInputStream(new ByteArrayInputStream(empty.toByteArray()));
        check(emptyIn.readInt() == 0 && emptyIn.read() < 0, "empty file is a single EOF frame");

        try {
            FolderStream.copy(new ByteArrayInputStream(payload), new DataOutputStream(new ByteArrayOutputStream()),
                    () -> { throw new IOException("revoked"); });
            check(false, "revoked grant aborts the copy");
        } catch (IOException e) {
            check("revoked".equals(e.getMessage()), "revoked grant message");
        }

        if (failures != 0) {
            System.err.println(failures + " failure(s)");
            System.exit(1);
        }
        System.out.println("FolderStreamTest: ok");
    }
}
