# Dependências ADB experimentais
- https://github.com/MuntashirAkon/libadb-android/tree/3.1.1 — LibADB Android 3.1.1, GPL-3.0-or-later OU Apache-2.0. O upstream informa que não passou por auditoria de segurança e possui uma dependência LGPL. Revisar árvore transitiva antes de distribuir; código do upstream não é uma implementação própria do protocolo.
- Conscrypt Android 2.5.3, Apache-2.0.
- Bouncy Castle 1.81, licença permissiva própria.
- JitPack limitado aos grupos necessários; fixar hashes/verificação de dependências antes de release estável.
- A biblioteca usa TLS com certificado de servidor não fixado por desenho upstream; não permitir destinos externos. Testar e auditar pareamento e reconexão antes de classificar como seguro.

Update: LibADB Java sources are now in-tree under modules/localadb, with upstream licenses and local patch record. JitPack restricted to SPAKE2 Android 2.2.1. This supersedes the previous direct LibADB JitPack dependency.
