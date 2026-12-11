package org.donttreadonmysmartphone.app;

import android.content.Context;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import io.github.muntashirakon.adb.android.AdbMdns;

/** Discover the local adbd service, never connect to a discovered external address. */
final class LocalAdbDiscovery {
    private LocalAdbDiscovery() {}
    static int findPort(Context context, boolean pairing) throws Exception {
        if (android.os.Build.VERSION.SDK_INT < 30) throw new IOException("Requer Android 11+.");
        CountDownLatch found = new CountDownLatch(1);
        AtomicInteger port = new AtomicInteger(-1);
        AdbMdns mdns = new AdbMdns(context.getApplicationContext(),
                pairing ? AdbMdns.SERVICE_TYPE_TLS_PAIRING : AdbMdns.SERVICE_TYPE_TLS_CONNECT,
                (host, candidate) -> {
                    if (host == null || candidate < 1 || candidate > 65535) return;
                    try {
                        if (!host.isLoopbackAddress() && java.net.NetworkInterface.getByInetAddress(host) == null) return;
                        if (port.compareAndSet(-1, candidate)) found.countDown();
                    } catch (java.net.SocketException ignored) {}
                });
        try {
            mdns.start();
            if (!found.await(10, TimeUnit.SECONDS) || port.get() < 1) {
                LocalAdbEvents.add(LocalAdbEvents.Event.DISCOVERY_FAILED);
                throw new IOException("Serviço ADB local não encontrado. Confira a depuração sem fio ou use a porta manual.");
            }
            LocalAdbEvents.add(LocalAdbEvents.Event.DISCOVERY_OK);
            return port.get();
        } finally {
            try { mdns.stop(); } catch (RuntimeException ignored) {}
        }
    }
}
