# Índice e limites dos artefatos históricos

## O que foi preservado

- `artifacts/*.png`: 20 capturas históricas de níveis, cobertura, microfonia e ferramentas.
- `.codex-*.xml` na raiz: 51 dumps de acessibilidade das iterações de UI; os pacotes encontrados na revisão de publicação pertenciam a `com.churchsoundai.app`.
- `.codex-*.png` na raiz: 41 capturas do app preservadas após revisão visual. Nomes e posições foram mantidos para não romper referências antigas.
- `docs/aaa/{photo-01,signal-generator,coverage-map,voice-support}/`: briefs, defeitos, rastreabilidade e relatos de rodadas anteriores.

Esses artefatos **não são testes regenerados nesta publicação**. Há capturas de inicialização, erro, tela errada ou leitura parada mesmo em arquivos chamados `final`, `ok`, `approved` ou `ready`. Alguns documentos antigos apontam para arquivos que já não estavam disponíveis; sua ausência não deve ser preenchida com resultado inventado.

## Exclusões intencionais

- `.codex-pink-final-ready.png` mostrava uma tela do Facebook, não Church Sound AI. Foi excluída do Git por falta de relação com o projeto; o arquivo original continua localmente.
- Builds/APKs, caches Gradle/Kotlin, relatórios regeneráveis, capturas da revisão de publicação, SDK, credenciais, chaves e bancos de dados pessoais ficam fora do Git.
- O teste acústico temporário `ExternalPinkLiveDiagnosticInstrumentedTest.kt` foi removido numa rodada anterior. O problema de baseline artificial usado por ele está documentado em `PROJECT_HANDOFF.md`.
- O histórico inteiro da conversa e o kit pessoal de skills não são dependências do projeto; o contexto relevante foi sintetizado neste repositório.

## Como produzir evidências novas

Registre cenário, comando, versão/hash do APK, tipo de sinal, condições do ambiente, entrada física, timestamp e resultado. Diferencie claramente:

1. Teste sintético de matemática/estado.
2. Teste instrumentado do Android.
3. Captura de áudio físico.
4. Validação fim-a-fim pela interface com baseline real e alterações conhecidas.

Somente o item 4 responde à principal pendência do usuário. Nenhum screenshot isolado nem veredito de agente substitui essa validação.
