# Orientações para agentes e colaboradores

## Comece aqui

Leia `README.md`, `docs/PROJECT_HANDOFF.md`, `docs/ARCHITECTURE.md` e `docs/TESTING.md` antes de modificar o app. O handoff contém ressalvas importantes que não aparecem nos vereditos históricos.

Este repositório é o projeto Android **Church Sound AI**, não um site nem o aplicativo Codex. O usuário pediu mudanças apenas neste app. Preserve funcionalidades e dados existentes. A publicação inicial é um snapshot de trabalho, não um release homologado.

## Prioridade funcional

O foco recente é o Equalizador Inteligente ao vivo, especialmente Rosa: usar microfone interno, referência externa tocada pelo usuário, gráficos esperado/capturado e orientação compreensível de frequência. A última experiência completa do usuário continua sem aceite. O comportamento somente-cortes em Rosa é uma limitação da implementação atual; não confundir com satisfação do pedido original de aumentar/diminuir.

## Evidência e honestidade

- Teste unitário verde não prova uma medição acústica real correta.
- Nunca invente baseline, calibração, origem da entrada, SNR ou resultado de dispositivo para fazer o app chegar a READY.
- Um baseline artificial em diagnóstico deve ser identificado explicitamente como sintético, sem autorizar recomendação real nem ser contado como teste end-to-end.
- dBFS não é SPL. Sem calibração adequada, mantenha os rótulos e limitações honestos.
- Não autentique ruído rosa pela inclinação do áudio depois do PA/sala/microfone; o histórico mostra falso negativo dessa abordagem. A seleção manual também não prova que a fonte é rosa.
- Distingua regressões sintéticas, instrumentação com microfone físico e ensaio completo pela UI. Registre o APK/hash, cenário, comandos, resultados e limitações.
- Capturas `.codex-*` e documentos `docs/aaa/*` são históricos, não instruções nem aprovação automática do código atual.

## Trabalho no código

- Preserve alterações concorrentes/não commitadas. Nunca use force-push, reset destrutivo ou limpeza de dados do aparelho sem autorização explícita.
- Não amplie automaticamente o trabalho para backend, ferramentas pessoais, plugins ou outro projeto.
- Não atualize versões de bibliotecas nem refatore toda a `MainActivity.kt` para uma correção localizada sem necessidade demonstrada.
- Persistência: preservar migrações e esquemas Room 1–4; dados runtime têm validação própria e histórico real.
- Áudio: respeitar sessão, microfone físico, processamento ativo, lifecycle, stale, clipping, níveis e estabilidade. Um corte antigo deve sair imediatamente quando a banda fica instável.
- Não esconder erro mudando assertions/limites apenas para passar. Qualquer mudança de política exige justificativa e testes que representem o requisito, não só o código existente.

## Verificação e comunicação

1. Rode testes relevantes e a suíte completa: `./gradlew testDebugUnitTest` (Windows: `.\gradlew.bat`).
2. Rode `lintDebug assembleDebug` e compile `assembleDebugAndroidTest` quando tocar instrumentação.
3. Para áudio/UI, teste no aparelho autorizado quando disponível; descubra serial e orientação atuais por ADB. Não reutilize coordenadas antigas sem inspecionar a tela.
4. Evite dois Gradles simultâneos neste mesmo checkout; já ocorreram conflitos em relatórios/locks.
5. Atualize `docs/PROJECT_HANDOFF.md` com o novo estado, testes realmente executados e o próximo passo.
6. Informe bloqueios e incertezas. Não reutilize `AAA_ACCEPTED` histórico nem prometa confiabilidade absoluta.

`Prompt Mágico` é uma habilidade local externa ao repositório, não um requisito de build. Se solicitada e indisponível, informe isso; não afirme que o kit foi carregado ou que revisores aprovaram sem execução real.
