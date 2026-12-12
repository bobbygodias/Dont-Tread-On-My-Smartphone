# LibADB local source fork

Upstream: https://github.com/MuntashirAkon/libadb-android/tree/3.1.1 (tree c849886ebc6d48e7b46d967e78a6bb65c90c3b74). Existing SPDX declarations and upstream licenses preserved in LICENSES/. Source imported to allow reproducible maintenance, not presented as original DTOMS protocol implementation.

Changes: bounded TCP connection, pairing socket read and handshake timeouts; null-safe socket and PAKE cleanup; separate SSLContext per identity rather than process-wide cached key; stream open ACK predicate/deadline; per-write ACK/deadline; EOF drain fix; max payload bounds; bounded connection close join and monotonic connection waits.

No modification of SPAKE2 or RSA authentication, TLS protocol, device authorization or Android package verification. The upstream trust model accepts server certificates; DTOMS accepts only loopback targets from the user. Security audit and physical tests remain required. Build still requires pinned SPAKE2 dependency and other libraries.
