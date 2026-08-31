# Mapa do código

## Estrutura

```text
app/
  src/main/java/com/churchsoundai/app/
    MainActivity.kt                 UI, navegação e várias telas Compose
    ChurchSoundApplication.kt       contêiner de aplicação
    audio/                          captura, FFT, geração e avaliadores
    runtime/                        estado, persistência e análise do app
    data/                           repositório de equipamentos e permissões
    data/local/                     Room, DAOs, entidades, migrações
    domain/                         modelos, validação, contratos
    feature/equipment/              UI/ViewModel do cadastro
  src/main/res/                     recursos usados pelo aplicativo
  src/test/                         testes JVM
  src/androidTest/                  instrumentação Android
  src/debug/                        telas/runners auxiliares de diagnóstico
  schemas/                         histórico de esquemas Room 1–4
docs/                              continuidade, verificação e relatórios antigos
scripts/                           automação auxiliar de UI via ADB
gradle/wrapper/                     Gradle reproduzível
artifacts/ e .codex-*                capturas históricas; não dados de produção
```

`MainActivity.kt` é um arquivo grande e concentra muita lógica de tela. Localize funções por nome antes de alterar; números de linha antigos não são estáveis.

## Caminho do áudio / EQ

1. `SoundRuntimeViewModel` coordena seleção de microfone e início/parada; `ChurchAudioEngine` agrega os componentes de áudio.
2. `RealtimeAudioAnalyzer` usa `AudioRecord`, identifica entrada e publica `AudioAnalyzerState.Running` com `AudioAnalysisFrame` e proveniência.
3. `FftProcessor` calcula nível, espectro e dados de frequência. `AudioModels.kt` define modelos/configuração. O backend presente é Android/Kotlin, não Oboe.
4. `EqualizerEditorScreen` mantém sessão, baseline, rolling frames e lifecycle. A coleta e a confirmação da fonte não são a mesma etapa.
5. `LiveSmartEqAdvisor` calcula `LiveSmartEqResponse` e orientações por banda, além de gates de validade.
6. `LiveSmartEqStabilizer` mantém candidatos, dwell, histerese e veto de instabilidade. UI usa `priorityAdvice`; não reintroduzir seleção direta de quedas cruas fora dele.
7. `EqualizerBandsGraph` desenha curvas/controles. Resultados ao vivo são não persistíveis no estado atual.

Há também `SmartEqAdvisor.kt`, distinto do analisador ao vivo, que calcula recomendações a partir de medições armazenadas. Não intercambiar ambos sem entender proveniência e validação.

## Persistência

- Equipamentos: `ChurchSoundDatabase` (`church_sound.db`, versão 4), entidades/DAO/repositório, migrações explícitas 1→2→3→4, exportação de esquemas.
- Estado acústico: `ChurchSoundRuntimeRepository` serializa JSON em SharedPreferences e valida dados antes de publicar o estado. Abrange medições/calibração, histórico, gains e operações runtime.
- Banco do usuário, preferências reais e permissões de imagens não estão no Git. Não extrair/destruir esses dados como etapa de build.

## Outros pontos de entrada

| Área | Arquivos principais |
| --- | --- |
| Níveis de entrada | `audio/InputLevelMonitor.kt`, telas/estado na MainActivity/runtime |
| Microfonia | `audio/FeedbackDetector.kt`, `runtime/FeedbackIncidentPolicy.kt` |
| Voz | `audio/VoiceSupportEvaluator.kt` |
| Ganho | `audio/GainStagingEvaluator.kt` |
| Cobertura | `runtime/CoverageMapCalculator.kt` e medições no runtime |
| Sinais | `audio/RealtimeSignalGenerator.kt` |
| Equipamentos | `feature/equipment/*`, `data/*`, `domain/*` |

O manifesto principal requer `RECORD_AUDIO` e desativa backup. O manifesto debug inclui instrumentação/tela de teste; não confundir um APK debug com release de produção.
