# Integração unificada — 11/12/2026

Escopo autorizado: aplicativo único, Android 8+, módulos opcionais. O proprietário autoriza operações; zero telemetria, sem conta obrigatória, sem root obrigatório. A política de verificação de desenvolvedores e os relatos de repetição de espera de 24h em dois dispositivos motivam um instalador por ADB autorizado, sem notebook onde houver suporte. Relato não equivale a reprodução independente. Não desativar Play Protect nem outras proteções automaticamente. Sem bypass de pareamento, autenticação ou bloqueio do aparelho.

## Proveniência
- MEGA3: PR #5, base 709fd02795202a206e53b240c7b7cd2636d9b9c2, integração e testes de contrato.
- Shell: correção PR #4, f4a50da9121056f84f26f28b070ae668fca5c390.
- SOS: bobbygodias/SOS-de-Emergencia-Android@83a9537f6af0c1497d4ab6f9cfbdfcae2d6002df; licença MIT preservada em modules/sos/LICENSE; fontes, testes e validação preservados.
- Soberania: bobbygodias/Soberania@b9a4a7dc6a188552bd3c724f888e3a747b934153; licença e avisos preservados em modules/soberania; correção do resultado UDP de PR #2 em 0e58ca6ec309494e54f4bed8698781dc4b4f99c6. Código Go/JNI permanece no repositório de origem, não empacotado neste build.

## Decisões
- APK único com namespace original e bibliotecas Android separadas. As atividades internas são não exportadas. Não há separação de UID entre bibliotecas: não afirmar isolamento de segurança por módulos. O serviço SOS não depende de VPN ou Shizuku. Aplicativo contém INTERNET por causa de Soberania, não por SOS.
- SOS mantém notificação 1701; Soberania passa a 1702. O laboratório não instala rota default nem promete proteção. A autorização VPN do Android permanece explícita; avisar possível substituição de VPN ativa.
- SOS mantém treino obrigatório, contagem cancelável, contato escolhido e pedido de chamada. Não contar chamada como completada. Não exportar contatos em diagnóstico.
- Motor ADB próprio/instalador: ainda pendente. API 30+ permite pareamento sem fio quando OEM suporta; API 26–29 pode exigir autorização inicial externa ou suporte OEM. Não prometer acesso shell universal, root sem root ou compatibilidade antecipada.

## Critérios
CI + inspeção de manifesto + APK + teste real de coexistência, notificação, rede, SOS, permissões, orientação, acessibilidade, janelas e instalação. Não usar SOS ou VPN laboratório como única proteção. Main e repositórios originais preservados até validação. Nenhum teste físico nesta integração.


## Incremento: motor ADB local experimental
Código de integração LibADB Android 3.1.1 (Apache-2.0 ou GPL-3.0-or-later; revisar dependências transitivas), Conscrypt 2.5.3 e Bouncy Castle 1.81. O cliente aceita apenas loopback, pareamento explícito de seis dígitos e porta fornecida pelo usuário; UID 2000 deve ser comprovado. Identidade RSA em armazenamento privado sem backup, criptografada por AES-GCM com chave Android Keystore. Sem servidor próprio, root, rede externa, desativação automática de verificadores ou alteração de assinatura. Instalação de APK único via seleção SAF, cópia temporária privada, metadados e SHA-256, confirmação, envio com tamanho determinado ao comando padrão do Android; o sistema decide resultado. O motor é experimental: bibliotecas ainda não auditadas, timeout da biblioteca no pareamento, comportamento de reconexão e disponibilidade de loopback dependem de testes físicos. O fluxo manual de pareamento pode exigir multitarefa; precisamos validar notificação de pareamento em aparelhos sem split. Não declarar que a espera de 24h foi resolvida antes de teste. Android 8–10 não ganha pareamento nativo por este código. Não desativar o SOS, apps de segurança nem proteção de rede como efeito colateral.


Pareamento assistido pela notificação: RemoteInput envia uma vez porta/código local para serviço privado de primeiro plano, sem registro do código, com token efêmero e expiração de cinco minutos. Alternativa ao split-screen indisponível; validar em OEMs. O ADB local é a opção padrão em Android 11+, Shizuku permanece selecionável, sem fallback silencioso. Diagnóstico de Device Owner omite listagem de contas. Advertência de desativação/remoção do próprio aplicativo inclui SOS e Soberania.

LibADB now vendored as :modules:localadb (upstream 3.1.1). Transport lifecycle patches documented in modules/localadb/DTOMS-PATCHES.md. No crypto-protocol changes. Build and device verification required.


## Native WireGuard LAB and coexistence APK
Imported pinned Go/JNI build from Soberania, including source, go.sum and licensing notes. Dedicated CI stages arm64-v8a and x86_64 libraries in the unified integrationLab APK; the existing M0 UI checks native availability only. No real peer, default route, DNS enforcement, Tor, or traffic protection yet. Standard debug artifact and native lab are distinct. The integrationLab variant has applicationId suffix .lab so the owner's installed original can remain intact; do not run two SOS services or two VPNs simultaneously. Debug signing is ephemeral unless a private release key is configured. No uninstallation or data migration required for a separate test install.

## 11/12 — módulo universal de janelas
Nome MEGA3 removido da interface; preservado como proveniência. Estratégia explícita por SDK e capacidade, fallback manual quando necessário, sem alterar compat automaticamente na tentativa de split. Acessibilidade verifica ações disponíveis a partir de API 30; recentes como alternativa. Entrada principal de instalação passa a ser ADB, fluxo convencional rotulado como alternativa. Testes novos executam comandos com simuladores de am/getprop. Compatibilidade física ainda pendente.

## Interface e variante de teste
Aplicadas áreas seguras de barras, recortes e teclado em telas principal, ADB e Soberania (SOS já possuía tratamento próprio). Variante .lab identificada visualmente pelo nome LAB. Novos testes de execução do rollback das flags usam settings simulado; não alteram Android real. Não houve teste visual físico.

## Diagnósticos de teste do motor ADB
Correção de APIs Java dos testes de janelas (falha de compilação em 48720935580, build nativo 48720935552 aprovado). Novo log local em memória, limitado a 128 eventos enumerados; inclui códigos de erro padronizados do Package Manager, mas não porta/código de pareamento, chave ou texto arbitrário. Exportação TXT na própria tela ADB e no relatório principal. Reconexão recria identidade em memória após fechar o transporte; não remove a autorização do Android. Testes físicos continuam necessários. O log shell avançado preexistente pode conter dados sensíveis e deve ser revisado antes de compartilhar.

## Teste físico MEGA3 e correção de independência
Bobby confirmou que o aplicativo de depuração estava selecionado durante o teste e que desabilitar a espera não recuperou o LAB. Causa do crash inicial desconhecida. LAB não depurável a partir da revisão 0.3.1, ainda assinado com chave de desenvolvimento. Removidos SDK, permissão, provider e caminhos de execução Shizuku do aplicativo unificado; fontes legadas preservadas no histórico. Android 8–10 continua sem bootstrap local comprovado. Nenhuma alegação de correção física antes de novo teste.

## Pareamento por código com descoberta local
Notificação Wi-Fi própria (removido ícone Bluetooth incorreto). Descoberta mDNS do serviço local, filtrado pelas interfaces do próprio aparelho, prazo de 10s, conexão sempre por loopback. O proprietário informa só seis dígitos; alternativa manual mantida. Tentativa de conexão automática após pareamento autorizado, sem modificar autorização ou política do Android. Notificação secreta na tela bloqueada. Falhas de carregamento Java/nativo são capturadas na UI e serviço; isso não captura falhas nativas fatais. Teste físico pendente.

## Recuperação de falha
Application integra ciclo SOS e registrador da última exceção Java não tratada, em arquivo privado atômico sem backup. Registra classes, métodos e linhas (sem mensagem da exceção ou conteúdo de entrada), exportável pelo TXT. Delegação ao handler normal do Android; não tenta suprimir crash/reiniciar em loop. Falhas nativas fatais e ANR não são capturadas por este mecanismo. Não é prova de que o crash físico original foi resolvido.

## SOS — requisito não negociável
O acionamento deve funcionar bloqueado e com display apagado. Cinco toques em UI acesa não satisfazem. O gesto de despertar do firmware/controlador não implica disponibilização de eventos ao aplicativo. Sensor de proximidade desabilitado por intervenção de Bobby: teste não comprova ausência física. Investigar capacidade OEM de gesto de wake, mecanismo de entrada autorizado e alternativas de acionamento acessível; não declarar solução universal ou reativar sensores automaticamente. Soberania: biblioteca WireGuard embutida não exige aplicativo externo, mas não é obrigatória como escolha arquitetural; não implementar criptografia ad hoc. Roteamento/proteção real seguem pendentes.

## SOS — laboratório de cinco batidas físicas
Proposta discutida por Bobby com Melissa/Mel (não Codex), aproveitada como referência, implementação Java original. Preferência por TYPE_LINEAR_ACCELERATION, fallback TYPE_ACCELEROMETER com estimativa de gravidade, magnitude, timestamps de evento, histerese com retorno ao repouso, debounce 140ms, limiar 10/14/18 m/s² e janela 4/6s experimentais. Serviço foreground existente, wake lock limitado ao teste de 3min quando sensor não wake-up, watchdog de perda de amostras, teste exige tela apagada E bloqueada. Não há vibração intermediária (evitar autoacionamento), somente após quinta batida. Treino não liga, não altera qualificação do modo proximidade e não habilita chamadas por impacto. Calibração, falso positivo, bateria, latência, retomada, sensores desligados e entrega de Activity sobre bloqueio ainda requerem testes físicos. Não usar full-screen intent como garantia: restrições do Android e necessidade de teste. Nenhuma mudança nos modos reais existentes.

## Revisão de acessibilidade — discordância de Bobby
Bobby rejeitou um prazo rígido de 4/6s para completar cinco batidas em emergência e propôs incompatibilidade entre vibração e detecção de impactos. Removido o prazo de sequência no modo de treinamento; preservados debounce, histerese e reinício se o fluxo de amostras for interrompido. O treinamento permanece limitado a três minutos para diagnóstico e não realiza chamadas. Novo teste sintético completa cinco impactos em cerca de um minuto. Não habilitar contador ilimitado para chamadas reais: cinco impactos não relacionados podem acumular falsos positivos. Investigar classificação, calibração e teste de longa duração sem impor ritmo à pessoa. Vibração intermediária do SOS já suprimida; desativação global exige capacidade e autorização verificadas, preservação/restauração de estado e avaliação de interferência em alertas importantes; não foi implementada automaticamente. Nenhuma validação física ou garantia de proteção.

## Retomada após interrupção de transmissão — 11/12/2026
CI 48739168992 compilou o APK e verificou manifesto, mas falhou no teste puro Java `four impacts before expiration`. A causa identificada no fixture: passo de 50ms, primeiro impacto aos 100ms, apenas 50ms de repouso amostrado em vez dos 60ms exigidos. Corrigido para fluxo contínuo de 20ms, preservando o detector e acrescentando asserções de primeiro impacto e expiração. Teste de dois impactos separados por quase 100s explicita a retenção ilimitada em treinamento; isso é uma limitação, não uma validação de segurança para chamadas. Teste de NaN verifica reinício do contador. CI nativo anterior 48739169221 aprovado. Sem habilitar chamada real ou desativar vibração global automaticamente.

## Assinatura pública e continuidade de instalação
CI 48755850377 aprovado, 158 verificações SOS, CI nativo 48755850430 aprovado, HEAD anterior 02b03da6. Nova variante publicLab com package .preview (coexistente), sem assinatura Gradle; script com pin do certificado SHA-256, validação do pacote e recusa de re-assinatura; CI exercita chave efêmera e rejeições. Chave persistente do proprietário ainda não provisionada; nenhum APK de distribuição assinado por chave estável. A decisão de canal preview separado é para preservar instalações existentes, não uma terceira aplicação final. Mantidos cinco impactos, sem prazo obrigatório em treinamento, reset em amostra inválida aprovado por Bobby. Chamadas por batidas permanecem desabilitadas e desativação global da vibração pendente.

## Soberania — revisão BoringTun/Kill Switch
Após pedido de Bobby, fixado upstream BoringTun 0.7.1 em workflow isolado, testes Rust e cross-compile Android sem integração APK. Criado teste de bloqueio voluntário dual stack de 30s, sem encaminhamento ou peer; M0 permanece. Ainda não é kill switch de produção nem lockdown. Always-on permanece desabilitado até suporte real. Correção candidata do CI de assinatura anterior (mismatch em 48758052663, normalização da saída e DER explícito), ainda não comprovada. Ver docs/KILL-SWITCH.md e modules/soberania/native/boringtun/README.md.

## Revisão de BoringTun e saída geográfica (11/12/2026)
CI 48762316978 nativo Go aprovado; Android 48762316967 compilou e 158 verificações SOS passaram, PREVIEW compilou mas pin de certificado falhou novamente; nenhum APK de distribuição aceito. BoringTun 48762317257: 10 testes upstream aprovados, cross-build concluído, erro na cópia LICENSE (nome real LICENSE.md); correção e testes offline próprios enviados. Não chamar novo motor integrado. Adicionado ExitCatalog puro e testes JUnit de seleção explícita por país, sem servidores reais, sem credenciais ou conexão. Diagnóstico público de SHA-256 esperado/observado em mismatch, sem afrouxar pin. Próxima prioridade após esta avaliação: retomar SOS.
