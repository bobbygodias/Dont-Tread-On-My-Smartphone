package org.soberania.app.vpn

/** A discard-only diagnostic, NOT a connected VPN or persistent lockdown. */
internal object BlockLabPolicy {
    const val IPV4_ADDRESS = "10.77.0.1"
    const val IPV6_ADDRESS = "fd00:736f:6265::1"
    const val IPV4_DEFAULT = "0.0.0.0"
    const val IPV6_DEFAULT = "::"
    const val DNS4 = "192.0.2.53"
    const val DNS6 = "2001:db8::53"
    const val DURATION_MS = 30_000L
}
