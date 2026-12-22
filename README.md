# Lilo Play para Android

> **Status: Em construção** — recorte de portfólio do mecanismo de continuidade de reprodução. Não representa uma versão comercial ou uma integração oficialmente homologada com serviços de streaming.

O Lilo Play é um aplicativo Android/Android TV que observa telas de reprodução autorizadas pelo usuário e identifica avisos conhecidos como “Você ainda está assistindo?” / “Continue watching?”. Quando reconhece um aviso e encontra um botão permitido, pode executar uma ação de continuação.

## O que este projeto demonstra

- Android Accessibility Service para observar a árvore de interface dos aplicativos permitidos.
- Normalização de texto em português e inglês, incluindo remoção de acentos.
- Motor de regras com pontuação, lista de ações permitidas e palavras proibidas.
- Fallback visual com OCR local quando o texto não está disponível na árvore de acessibilidade.
- Validação de estabilidade entre duas leituras visuais antes de agir.
- Execução por ação de acessibilidade, gesto ou tecla de mídia.
- Watchdog para avisos que permanecem na tela sem novos eventos de acessibilidade.
- Proteção contra ações repetidas por meio de intervalo mínimo e guarda de interação humana.

## Fluxo

~~~mermaid
flowchart TD
  A[Evento de acessibilidade ou watchdog] --> B[Verificar aplicativo permitido]
  B --> C[Capturar árvore de acessibilidade]
  C --> D[Normalizar texto e procurar gatilho]
  D --> E{Botão permitido encontrado?}
  E -- Sim --> F[Calcular pontuação e rejeitar ambiguidade]
  E -- Não --> G[Fallback OCR local]
  G --> H[Confirmar duas leituras estáveis]
  H --> I{Alvo validado?}
  I -- Não --> J[Não agir]
  I -- Sim --> K[Executar ação compatível]
  F --> K
~~~

## Requisitos

- Android 7.0 (API 24) ou superior.
- Android Studio com JDK compatível com o Gradle Wrapper.
- SDK Android 36.1.
- Google Play Services para o componente de reconhecimento de texto usado no fallback OCR.

## Executar no Windows

~~~powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
~~~

O APK de depuração será gerado em app/build/outputs/apk/debug/.

## Ativação

1. Instale a versão de depuração em um dispositivo Android ou Android TV compatível.
2. Abra o Lilo Play e leia as informações de privacidade.
3. Abra as configurações de Acessibilidade do Android.
4. Ative o serviço Lilo Play somente depois de entender as permissões solicitadas.
5. Ative o monitoramento dentro do aplicativo.

O usuário pode desligar o monitoramento no próprio Lilo Play ou revogar a permissão nas configurações do Android.

## Privacidade e limites

- O serviço é projetado para processar a árvore de interface no próprio dispositivo.
- O fallback OCR usa uma captura transitória em memória; o código recicla as imagens após a análise.
- Esta versão não envia imagens, vídeo, áudio, eventos ou credenciais para um servidor.
- O serviço limita a observação aos aplicativos de reprodução listados em StreamingApps.kt.
- Não grava nem copia o conteúdo audiovisual dos serviços.
- A permissão de acessibilidade é sensível: o Android pode permitir observar elementos de interface e executar ações em nome do usuário. Ative-a somente se confiar no aplicativo e revise o código antes de instalar.

A compatibilidade depende da versão do aplicativo de streaming, do sistema operacional, da árvore de acessibilidade que o app expõe e das políticas do dispositivo. DRM e algumas superfícies de vídeo podem ocultar elementos visuais ou de texto; nesses casos o Lilo Play pode não conseguir identificar o aviso. O caminho específico de Android TV usa estado de reprodução e uma única tentativa de tecla PLAY após as condições de segurança definidas no código.

## Estrutura

- app/src/main/java/.../core: regras, modelos e normalização.
- app/src/main/java/.../accessibility: serviço Android e orquestrador.
- app/src/main/java/.../accessibility/visual: OCR, estabilidade e correspondência de alvos.
- app/src/main/java/.../accessibility/execution: execução de ações validadas.
- app/src/test: testes unitários do motor de regras e do fallback visual.

## Escopo deste recorte

Esta cópia contém apenas o aplicativo e o mecanismo de continuidade. Componentes de outros produtos, controle remoto, integrações externas, credenciais, configurações de dispositivos e dados domésticos não fazem parte deste recorte. O projeto original não é alterado por esta cópia de portfólio.

## Licença

Ainda não definida. O código é publicado para demonstração e avaliação técnica; reutilização e redistribuição dependem de autorização do autor.
