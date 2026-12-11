# Dont-Tread-On-My-Smartphone

> **O aparelho é seu. O controle também deve ser.**

**Dont-Tread-On-My-Smartphone** é um aplicativo Android open source voltado à autonomia do proprietário do aparelho.

A versão integrada inclui um cliente ADB local embutido (LibADB 3.1.1 com adaptações), autorizado pelo proprietário por depuração sem fio no Android 11+. Opera com UID 2000 (shell), não root. O Shizuku externo continua como alternativa explicitamente selecionável.

## Estado atual — v0.3.0-integration-dev

**Experimental, em PR #6; não é uma release estável.** O código integrado compilou e os testes automatizados passaram no commit `cf038a9f`. Não houve validação física do novo instalador, SOS ou split-screen.

A versão inclui:

- motor ADB local embutido, pareamento manual ou assistido por notificação;
- instalador de APK único via ADB autorizado, com SHA-256, metadados e confirmação;
- módulos SOS Toque e Soberania M0 (laboratório, sem proteção efetiva de tráfego);

- autorização e reconexão com Shizuku;
- identificação do UID real do backend;
- lista ampla de pacotes instalados, incluindo desativados e sem launcher;
- `FORCE_RESIZE_APP` e `FORCE_NON_RESIZE_APP` por aplicativo;
- tentativa de split screen entre dois aplicativos;
- abertura explícita em tela cheia;
- overrides globais de `force_resizable_activities` e `enable_freeform_support`;
- AppOps de segundo plano e standby bucket;
- inclusão/remoção da whitelist de otimização de bateria;
- diagnóstico de AppOps, permissões e pacote;
- ativação e reativação de pacotes para o usuário 0;
- desinstalação pelo fluxo oficial do Android com confirmação;
- instalação de APK escolhido pelo proprietário através do Package Installer;
- acesso direto à configuração “Instalar apps desconhecidos”;
- suporte opcional a **Device Administrator**;
- diagnóstico de DPM / Device Owner;
- shell avançado limitado aos privilégios efetivos do backend selecionado;
- log local acumulado da sessão;
- relatório TXT exportável com dispositivo, Android, Shizuku, ações, comandos e resultados;
- aviso inicial obrigatório e aviso permanente na interface;
- identidade visual Gadsden em amarelo/preto e ícone próprio;
- frase **Fuck-You-Big-G!** no aviso e no rodapé.

## Identidade técnica

```text
applicationId: org.donttreadonmysmartphone.app
namespace:     org.donttreadonmysmartphone.app
module:        :app
version:       0.3.0-integration-dev
variant LAB:   org.donttreadonmysmartphone.app.lab
```

O Soberania e o SOS Toque foram incorporados como módulos internos opcionais nesta branch. Seus repositórios originais permanecem preservados.

## Gerenciamento avançado de janelas e multitarefa (em validação)

O módulo é destinado a Android 8+ de qualquer fabricante, conforme as capacidades disponíveis. Sua origem histórica é o projeto [MEGA3 Split Rescue](https://github.com/bobbygodias/MEGA3-Split-Rescue).

- **O defeito no aparelho de referência continua aberto**: o Blackview MEGA 3 dividia a tela antes, deixou de fazê-lo sem atualização conhecida, e a v0.3-debug do resgate separado não solucionou a falha.
- O diagnóstico é **somente leitura**; o reparo exige toque e confirmação e registra os resultados. Nenhum teste no tablet foi realizado por esta integração.
- O serviço de Acessibilidade não lê janelas e serve apenas para solicitar a ação global de alternar a divisão da tela, mediante acionamento explícito.
- A integração aproveita o `ShellUserService` do Dont-Tread; **não copia** o motor reflexivo/instável do protótipo separado.
- O motor ADB local é uma alternativa ao Shizuku externo para comandos administrativos em dispositivos compatíveis. A ação de Acessibilidade também pode ser utilizada sem Shizuku após ativação voluntária.
- CI aprovado; o APK LAB é destinado a testes controlados, não a uso como release estável.

Detalhes: [docs/MEGA3-INTEGRATION.md](docs/MEGA3-INTEGRATION.md). Os originais continuam preservados nos dois repositórios até validação; não existe migração/apagamento automático do app anterior.

## Aviso importante

Este software pode alterar configurações relevantes do Android. Algumas mudanças podem interferir no funcionamento de aplicativos ou do sistema.

O usuário deve saber o que está alterando e assumir responsabilidade pelas ações executadas. O aplicativo procura mostrar o comando e o resultado real do Android, em vez de esconder falhas ou prometer poderes inexistentes.

APKs de fontes desconhecidas podem conter código malicioso. O projeto não verifica nem endossa arquivos escolhidos pelo usuário.

## Device Administrator e Device Owner

A v0.2 já pode solicitar registro opcional como **Device Administrator** através do fluxo oficial do Android.

Isso **não transforma** o aplicativo automaticamente em Device Owner e não concede root.

O Android oferece provisionamento de Device Owner através de DPM, por exemplo:

```sh
adb shell dpm set-device-owner pacote/.DeviceAdminReceiver
```

Esse provisionamento possui pré-condições impostas pelo Android. A versão atual diagnostica DPM / Device Owner, mas não força provisionamento silencioso.

## Instalação de APK — dois caminhos

**Principal (experimental): ADB local autorizado.** Após parear e conectar o motor embutido ao próprio aparelho, o proprietário escolhe um APK, confere pacote, versão, tamanho e SHA-256, recebe uma advertência e confirma. O APK é enviado ao comando de instalação do Package Manager por ADB, sem abrir o Package Installer convencional nem exigir a permissão por fonte “Instalar apps desconhecidos” para esse caminho. Não desativa Play Protect automaticamente, não altera regras de assinatura e não garante que o sistema aceitará qualquer APK.

**Objetivo específico:** oferecer uma alternativa ao fluxo de verificação de desenvolvedores com espera de 24 horas relatado pelo proprietário em dois aparelhos. A eliminação efetiva da espera recorrente ainda precisa ser demonstrada em aparelho físico. Compilação bem-sucedida não comprova esse comportamento.

**Alternativo:** seletor de documentos e Package Installer convencional, sujeito às permissões e restrições do Android, incluindo “Instalar apps desconhecidos” quando exigido.

Compatibilidade nominal do APK: Android 8+ (API 26). O pareamento sem fio local implementado exige Android 11+ (API 30) e suporte do fabricante. Inicialização sem computador no Android 8–10 não está resolvida. Versões futuras exigem testes; não há garantia universal.

## Relatório TXT

O aplicativo mantém um log apenas em memória durante a sessão e permite exportá-lo manualmente como TXT.

O relatório inclui:

- timestamp;
- versão do app;
- versão / SDK do Android;
- fabricante e modelo;
- build fingerprint;
- estado de Device Admin;
- estado / UID / versão / contexto SELinux do Shizuku quando disponível;
- comandos executados;
- resultados e erros observados.

Nada é enviado automaticamente para servidores.

## Build

Na raiz do repositório:

```sh
gradle --no-daemon :app:assembleDebug
```

APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Princípios

- zero telemetria;
- nenhuma conta obrigatória;
- nenhuma coleta invisível;
- código aberto;
- privilégios exibidos com honestidade;
- autonomia do proprietário;
- avisos claros antes de ações de alto impacto;
- nenhuma ação privilegiada automática;
- compatibilidade ampla sempre que tecnicamente possível.

## Builds e continuidade

- [CI Android aprovado, APK debug e LAB](https://github.com/bobbygodias/Dont-Tread-On-My-Smartphone/actions/runs/48718883289).
- [CI WireGuard nativo LAB aprovado](https://github.com/bobbygodias/Dont-Tread-On-My-Smartphone/actions/runs/48718883308).
- [Integração unificada e limites](docs/UNIFIED-INTEGRATION.md).
- [Checkpoint](docs/PROJECT-CHECKPOINT.md).
- [Dependências ADB](docs/LOCAL-ADB-DEPENDENCIES.md).

A variante LAB pode coexistir com o app anterior; não executar dois SOS ou duas VPNs simultaneamente. Não usar módulos experimentais como única proteção.

## Licença

Consulte [LICENSE](LICENSE).

### Estratégias por capacidade
O botão de divisão consulta o suporte informado pelo sistema; em Android 9–11 tenta modos legados e em Android 12L+ tenta lançamento adjacente. Android 8/8.1 e 12.0, suporte negado ou indeterminado: usar recentes/diagnóstico. Nenhuma tentativa modifica automaticamente políticas de compatibilidade dos apps. Aceitação de lançamento não prova divisão de tela. Testes de shell simulam essas decisões, não o WindowManager real.

O APK de coexistência se identifica como **Dont-Tread-On-My-Smartphone LAB**. As telas roláveis consideram barras do sistema, recortes e teclado nos Android recentes. Não confundir o LAB com uma release validada.
