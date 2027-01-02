// SPDX-License-Identifier: GPL-3.0-or-later
package io.github.tbols2721.budslocal;

public final class ReleaseHistoryTest {
    public static void main(String[] args) {
        String current = ReleaseHistory.text("1.0.1023", 1023);
        assert current.startsWith("Installed version 1.0.1023 (build 1023)\n");
        assert current.contains("Current source changes\n" + ReleaseHistory.CURRENT);
        assert current.contains("Earlier published Android releases\nVersion 1.0.1009 (build 1009)");
        assert current.endsWith(ReleaseHistory.LIMIT);
        assert ReleaseHistory.text("1.0.1", 1).startsWith("Installed version 1.0.1 (build 1)\n");
        System.out.println("5 release history assertions passed");
    }
}
