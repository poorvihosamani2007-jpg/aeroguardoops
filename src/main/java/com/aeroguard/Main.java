package com.aeroguard;

/**
 * Non-Application main launcher class so IntelliJ IDEA, `mvn exec:java`, and shaded fat JARs
 * launch JavaFX cleanly without requiring manual `--module-path` flags.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        AeroGuardApp.main(args);
    }
}
