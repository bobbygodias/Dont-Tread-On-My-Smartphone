# Assinatura e atualização do LAB

O APK 0.3.0 anterior foi assinado com chave de debug do runner. Runners efêmeros podem gerar certificados diferentes em cada build. O Android não permite atualização in-place de um pacote com certificado diferente. Não sugerir apagar dados ou desinstalar como rotina; não modificar verificação de assinatura.

Antes de distribuição regular, configurar uma chave de assinatura dedicada, protegida por quem administra o projeto, com backup seguro, e usar a mesma chave em todos os builds desse canal. Comparar o certificado do APK novo com o APK instalado. Se a chave do primeiro LAB não estiver disponível, a migração para um canal assinado estável poderá exigir instalação paralela ou uma transição consentida, preservando dados quando possível. Nunca publicar chave privada em repositório, checkpoint ou log.

A variante LAB 0.3.1 é não depurável, mas isso é distinto da identidade de assinatura. O CI ainda usa assinatura de desenvolvimento.

## Canais e assinatura permanente (11/12/2026)
- `org.donttreadonmysmartphone.app.lab`: laboratório efêmero anterior. Não promete atualização por certificado.
- `org.donttreadonmysmartphone.app.preview`: novo canal de validação pública, não depurável, instalável lado a lado sem desinstalar o LAB anterior. Não migra automaticamente dados/contatos; configurar e treinar explicitamente. Gradle produz APK sem assinatura. O proprietário do projeto precisa prover uma chave persistente antes de distribuir.
- `org.donttreadonmysmartphone.app`: futuro canal final; não liberar enquanto os módulos críticos não forem validados. Usar chave persistente dedicada ao canal.

O script `scripts/sign-apk.sh unsigned.apk output.apk preview|release` usa exclusivamente arquivo de chave sob controle do responsável, senha via ambiente, alias e SHA-256 do certificado esperado. Valida pacote, ausência de referências Shizuku e de debug, recusa APK já assinado, alinha, assina e verifica v2/v3 (v2 obrigatório) e identidade antes de criar saída. O CI testa com chave efêmera e descarta o APK assinado de teste; jamais a apresenta como chave definitiva. A chave real e sua cópia protegida NÃO estão criadas/configuradas. O conector GitHub não permite provisionar secrets. Não publicar arquivo de chave nem senhas em código, chat, checkpoint ou log. Obter o SHA-256 público do certificado com keytool -exportcert (DER) | sha256sum.

Os APKs anteriores não compartilham necessariamente o mesmo certificado. A nova identidade de pacote preview evita exigir remoção para o primeiro teste, mas gera nova configuração separada. Depois de estabelecida sua assinatura, versões novas do mesmo canal preservam os dados quando versionCode e assinatura são compatíveis.

## Artefato de validação nativo
O workflow nativo gera um PREVIEW não assinado (nome do artefato `dont-tread-native-preview-unsigned-NOT-INSTALLABLE`), com SHA256SUMS e SOURCE-COMMIT. Verificar integridade e origem antes de assinar via scripts/sign-apk.sh. Não entregar como instalável. O LAB debug-signed continua apenas para desenvolvimento. Chave persistente ainda depende de custódia segura pelo responsável; não criar chave em ambiente efêmero como se fosse permanente.

## Geração opcional da identidade pelo proprietário
`python3 scripts/create-owner-key.py preview /caminho/privado/dtoms-preview-key` em terminal interativo sob controle do proprietário, com Python 3 e JDK. No Windows, use `py -3 scripts/create-owner-key.py preview D:\\diretorio-privado\\dtoms-preview-key` (diretório pai existente). O script recusa diretório já existente, repositório Git, CI e senha menor que 16 caracteres; cria PKCS12 RSA 3072 com validade de 30 anos, certificado público DER, pin SHA-256 e alias. A senha é solicitada localmente sem eco, não incluída nos argumentos do processo nem gravada em arquivo. Proteja a pasta com permissões locais (ACL no Windows) e faça backup separado do keystore e recuperação da senha. Em caso de falha parcial, não apagar um keystore já criado: investigar e recuperar o certificado. Não criar nova chave se já existe uma identidade persistente válida. O script é opcional e não exige que usuários finais do APK tenham computador.

Para assinatura, usar a chave local com o script já testado pelo CI (Bash, JDK e Android build-tools). Não enviar senha/keystore ao chat. O certificado público e seu SHA-256 podem ser compartilhados para conferência. Nenhuma chave permanente foi gerada nesta sessão.
