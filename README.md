# Church Sound AI — Android

Aplicativo Android de assistência à sonorização de igrejas: equipamentos, captura pelo microfone, espectro, equalizador de 15 bandas, níveis de entrada, gerador de sinais, microfonia, suporte à voz e cobertura relativa.

**Projeto em desenvolvimento. O fluxo Rosa do Equalizador Inteligente ainda exige validação completa no aparelho do usuário.** Testes automatizados aprovados não significam que essa experiência esteja resolvida. Leia o [estado atual e passagem de contexto](docs/PROJECT_HANDOFF.md) antes de continuar.

## Para outra IA começar aqui

1. Leia [AGENTS.md](AGENTS.md): escopo, regras de segurança e verificação.
2. Leia [docs/PROJECT_HANDOFF.md](docs/PROJECT_HANDOFF.md): pedido do usuário, problemas relatados, decisões e próximos passos.
3. Consulte [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) e [docs/TESTING.md](docs/TESTING.md).
4. Use o código atual como fonte de verdade. Capturas e relatórios antigos podem descrever versões que já foram substituídas.

Repositório de continuidade: [EliabeG/church-sound-ai](https://github.com/EliabeG/church-sound-ai). O desenvolvimento anterior ocorreu em Windows, na pasta local `C:\Users\eliab\OneDrive\Documentos\ChatGPT\CurchSoundAI`. Essa localização é apenas histórica; o clone funciona em outra pasta e máquina.

## Stack efetivamente presente

| Componente | Configuração do projeto |
| --- | --- |
| Linguagem / UI | Kotlin 2.3.21 / Jetpack Compose |
| Áudio | Android `AudioRecord` / `AudioTrack`, FFT em Kotlin |
| Persistência | Room 2.8.4 (equipamentos), JSON em SharedPreferences (runtime) |
| Android | minSdk 26, compileSdk / targetSdk 36 |
| Build | Gradle Wrapper 8.13, Android Gradle Plugin 8.13.2, Java 17 |
| Aplicativo | `com.churchsoundai.app`, versão `0.1.0` |

O README inicial mencionava C++/NDK/Oboe. **Não há implementação C++/Oboe neste snapshot**; não é requisito instalar NDK para o código atual. Não há serviço remoto de IA nem chave de API exigida pelo app atual.

## Executar

Pré-requisitos: Git, JDK 17, Android SDK Platform 36 e Platform Tools. Instale as dependências solicitadas pelo Gradle e aceite as licenças do SDK no ambiente de desenvolvimento. Configure `ANDROID_HOME` ou crie `local.properties` com `sdk.dir` apontando para o SDK da sua máquina (esse arquivo não é versionado).

```powershell
git clone https://github.com/EliabeG/church-sound-ai.git
cd church-sound-ai
java -version
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

Em Linux/macOS, use `./gradlew testDebugUnitTest lintDebug assembleDebug`. Alternativamente, abra a raiz do repositório no Android Studio, configure JDK 17, sincronize e execute o módulo `app`.

APK debug gerado: `app/build/outputs/apk/debug/app-debug.apk`. Não é um release assinado para distribuição e não está incluído no Git.

## Instalar no Android

Ative depuração USB ou sem fio e autorize o computador no aparelho. Descubra o serial atual; endereços/portas de ADB sem fio mudam e não devem ser presumidos.

```powershell
adb devices -l
$device = "SERIAL_OU_IP:PORTA"
adb -s $device install -r -t app/build/outputs/apk/debug/app-debug.apk
adb -s $device shell am start -W -n com.churchsoundai.app/.MainActivity
```

Autorize o microfone na interface. Prefira `install -r` para preservar dados. Não use `pm clear` nem desinstale o app do usuário para resolver problemas de teste sem autorização: isso remove medições e configurações.

## Fluxo do Equalizador Inteligente

Acesse **Ajustar → Recomendado** e selecione **Ao vivo**, **Rosa** ou **Branco**.

- **Ao vivo:** tendência estimada do áudio atual, com indicação tonal e detecção de tons; não é medição da resposta isolada do PA.
- **Rosa:** atualmente exige ambiente medido com a fonte desligada, seguido de fonte externa ligada e confirmação. O microfone é o do celular. A seleção é uma declaração manual da fonte, não autenticação do ruído. O código atual só sugere cortes nessa modalidade.
- **Branco:** comparação com referência branca; veja os critérios reais em `LiveSmartEqAdvisor.kt`.

O gerador interno existe, mas o usuário quer tocar a referência em **outro aparelho**. Não alterar esse requisito sem conversar com ele. A curva esperada e a capturada devem atualizar continuamente; o texto de recomendação tem critérios adicionais de estabilidade.

## Estado de validação

- Há testes unitários, instrumentados e históricos de testes em aparelho físico.
- Na preparação da publicação (2026-08-30), foram executados 155 testes unitários, sem falhas, erros ou skips. Veja [docs/PUBLICATION_CHECK.md](docs/PUBLICATION_CHECK.md) e execute novamente no seu clone.
- O usuário continuou relatando problemas no Rosa após aprovações anteriores. Essas aprovações não equivalem a aceite da versão atual.
- O diagnóstico acústico mais recente usou **baseline artificial** para isolar a análise espectral. Não provou o SNR nem o fluxo da tela. O detalhamento e as limitações estão no [handoff](docs/PROJECT_HANDOFF.md).
- Leituras digitais são dBFS; não apresentar SPL calibrado nem recomendações de PA como certeza metrológica.

## Conteúdo versionado

Código, recursos visuais usados pelo app, Gradle Wrapper, esquemas Room, testes, scripts, documentação e capturas históricas do app. Consulte [docs/EVIDENCE_INDEX.md](docs/EVIDENCE_INDEX.md) antes de interpretar arquivos com nomes como `final`, `ready` ou `approved`.

Caches, builds/APKs, SDK, credenciais, chaves de assinatura, bancos pessoais e uma captura de aplicativo alheio ficam fora do Git. A habilidade local “Prompt Mágico” usada em rodadas anteriores não está incorporada; as orientações de continuidade deste repositório não dependem dela.

Nenhuma licença geral de redistribuição foi escolhida nesta publicação. Avisos de licença próprios das ferramentas e dependências permanecem válidos.
