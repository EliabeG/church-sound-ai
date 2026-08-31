# Verificação do snapshot para GitHub

Data: 2026-08-30. Escopo: publicar o projeto existente e contexto suficiente para continuidade por outra IA. Não houve alteração da lógica acústica nem novo ensaio no celular nesta rodada.

## Conteúdo e revisão

- Histórico remoto inicial preservado: commit `9ef69ea` (README inicial). Publicação preparada em `codex/project-handoff`, para atualização fast-forward da `main`, sem force-push.
- Código Kotlin/Compose, recursos do app, testes JVM/Android, Gradle Wrapper, quatro esquemas Room, script ADB, documentação e artefatos históricos incluídos.
- Documentos de continuidade: `AGENTS.md`, `PROJECT_HANDOFF.md`, `ARCHITECTURE.md`, `TESTING.md` e `EVIDENCE_INDEX.md`. Os links Markdown novos foram verificados localmente.
- Revisão visual das 62 capturas históricas: 61 pertencentes ao app incluídas (20 em `artifacts`, 41 na raiz); uma captura de aplicativo alheio excluída do Git e preservada localmente. Os 51 XMLs históricos do app foram preservados.
- Esquemas Room 1–4 puderam ser lidos como JSON. Script PowerShell validado pelo parser; não executado contra dados do usuário. Seus parâmetros de ADB foram tornados portáveis, sem caminho pessoal nem serial fixo.
- `.gitignore` exclui caches, builds, APKs, configurações locais, arquivos de credenciais/assinatura e bancos pessoais. `.gitattributes` define finais de linha e binários; `gradlew` foi marcado executável no Git.
- Varredura por padrões comuns de tokens GitHub/OpenAI/AWS e chaves privadas no conteúdo textual preparado não encontrou correspondências. Isso é uma checagem limitada, não certificação de ausência de todo segredo possível.
- Pequenos ajustes de whitespace em quatro documentos históricos; conteúdo dos vereditos preservado e identificado como histórico.

## Verificação de build

Comando executado no checkout Windows/PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
```

Gradle 8.13; daemon desta execução em Eclipse Adoptium JDK 21.0.10; alvos Java/Kotlin do app permanecem em JVM 17. Build incremental, com reutilização de tarefas `UP-TO-DATE`; não foi clone limpo nem build sem cache.

- `testDebugUnitTest` executado novamente: **155 testes em 20 suítes; zero falhas, erros ou skips**, relatórios de 2026-08-30.
- Comando concluído com **BUILD SUCCESSFUL em 10 min 2 s**, exit code 0: 85 tarefas acionáveis, 14 executadas e 71 `UP-TO-DATE`.
- `lintDebug` concluído sem erros. O relatório incremental reutilizado contém 31 warnings e 8 hints; não é um lint sem avisos. `assembleDebug` verificou o APK existente e `assembleDebugAndroidTest` recompilou a instrumentação.
- APKs não são publicados no Git. Relatórios completos podem ser regenerados com o comando acima.

SHA-256 dos APKs locais conferidos nesta preparação (não instalados novamente):

| Artefato | SHA-256 |
| --- | --- |
| `app-debug.apk` (incremental, reutilizado) | `F9BE9D172D091301EAE279762CE15A3EAA436CB5E6FDB043C3ACDC80509DCFC6` |
| `app-debug-androidTest.apk` (recompilado) | `3177418EA960D6827D73CF1FC7AE7B9045BB09DBE0EEBC5B9EEEDF9E9063C1F9` |

## Limites

Instrumentação foi compilada, não executada no aparelho nesta publicação. Não houve instalação, novo baseline físico nem teste fim-a-fim da experiência Rosa. O último resultado acústico histórico com baseline artificial não é aceite do produto; consulte `PROJECT_HANDOFF.md`.

Não foram incluídos o SDK, chaves de assinatura, dados pessoais do telefone, a conversa integral nem o kit local Prompt Mágico. Outra IA deve começar pelo README e pelo handoff, sem presumir acesso à máquina anterior.
