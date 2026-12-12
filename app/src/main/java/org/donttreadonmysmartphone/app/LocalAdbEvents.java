package org.donttreadonmysmartphone.app;

import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;
import java.text.SimpleDateFormat;

/** Bounded, process-local diagnostics. Only enumerated events and sanitized failure codes. */
final class LocalAdbEvents {
    enum Event {
        DISCOVERY_OK, DISCOVERY_FAILED, PAIR_STARTED, PAIR_OK, PAIR_FAILED, PAIR_REQUEST_INVALID,
        CONNECT_STARTED, CONNECT_UID_2000, CONNECT_FAILED, DISCONNECTED,
        APK_PREPARED, APK_PREPARATION_FAILED, APK_CANCELLED,
        INSTALL_STARTED, INSTALL_OK, INSTALL_REFUSED, INSTALL_UNCONFIRMED, INTERNAL_ERROR
    }
    private static final int LIMIT = 128;
    private static final ArrayDeque<String> log = new ArrayDeque<>();
    private LocalAdbEvents() {}
    static void add(Event event) { add(event, null); }
    static synchronized void add(Event event, String androidFailure) {
        String suffix = androidFailure != null && androidFailure.matches("INSTALL_(FAILED|PARSE_FAILED)_[A-Z0-9_]{1,100}")
                ? " [" + androidFailure + "]" : "";
        if (log.size() == LIMIT) log.removeFirst();
        log.addLast("[" + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.ROOT).format(new Date())
                + "] " + event.name() + suffix);
    }
    static synchronized String snapshot() {
        StringBuilder out = new StringBuilder();
        for (String line : log) out.append(line).append('\n');
        return out.toString();
    }
    static synchronized void clear() { log.clear(); }
}
