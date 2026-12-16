package com.liquidisland;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

final class Shell {
    /** @return {exitCode, output}; exit -1 = could not run su. */
    static String[] su(String cmd) {
        try {
            Process p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String l;
                while ((l = r.readLine()) != null) sb.append(l).append('\n');
            }
            boolean done = p.waitFor(8, TimeUnit.SECONDS);
            return new String[]{done ? String.valueOf(p.exitValue()) : "-2", sb.toString().trim()};
        } catch (Throwable t) {
            return new String[]{"-1", String.valueOf(t.getMessage())};
        }
    }

    static String[] restartSystemUi() {
        return su("killall com.android.systemui || pkill -f com.android.systemui || kill $(pidof com.android.systemui)");
    }
}
