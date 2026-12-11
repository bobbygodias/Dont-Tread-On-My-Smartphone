# Assinatura e atualização do LAB

O APK 0.3.0 anterior foi assinado com chave de debug do runner. Runners efêmeros podem gerar certificados diferentes em cada build. O Android não permite atualização in-place de um pacote com certificado diferente. Não sugerir apagar dados ou desinstalar como rotina; não modificar verificação de assinatura.

Antes de distribuição regular, configurar uma chave de assinatura dedicada, protegida por quem administra o projeto, com backup seguro, e usar a mesma chave em todos os builds desse canal. Comparar o certificado do APK novo com o APK instalado. Se a chave do primeiro LAB não estiver disponível, a migração para um canal assinado estável poderá exigir instalação paralela ou uma transição consentida, preservando dados quando possível. Nunca publicar chave privada em repositório, checkpoint ou log.

A variante LAB 0.3.1 é não depurável, mas isso é distinto da identidade de assinatura. O CI ainda usa assinatura de desenvolvimento.