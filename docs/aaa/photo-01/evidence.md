# Evidências — Foto 01

Data: 2026-08-21

Dispositivo: Xiaomi M2007J20CG (`surya`), `192.168.0.100:38621`.

## Build e análise

- `testDebugUnitTest`: **PASS — 18 testes, 0 falhas, 0 erros**.
- `compileDebugAndroidTestKotlin`: **PASS**; suítes Room, migração, Compose, acessibilidade e 100 itens compiladas.
- `assembleDebug`: **PASS**.
- `lintDebug`: **PASS — 0 erros, 13 avisos e 1 sugestão**; nenhum aviso bloqueador deste gate.
- APK principal: instalação ADB **PASS**.
- Relatórios: `app/build/reports/tests/testDebugUnitTest/index.html` e `app/build/reports/lint-results-debug.html`.

## Suíte instrumentada executada no próprio APK debug

O MIUI recusou anteriormente apenas o segundo APK auxiliar de testes. Sem contornar essa proteção, o runner e o gate foram empacotados exclusivamente na variante `debug` do APK principal autorizado. Execução:

`adb shell am instrument -w -r -e class com.churchsoundai.app.debug.Photo01DeviceGateTest com.churchsoundai.app/androidx.test.runner.AndroidJUnitRunner`

Resultado final após correção de aliases legados: **OK (6 tests), 3,04 s, INSTRUMENTATION_CODE -1**.

Casos aprovados:

1. CRUD, arquivamento, restauração, fechamento e reabertura do banco.
2. Criação idempotente após recriação do repositório, conflito explícito para token/payload divergente e rejeição de duplicata visual normalizada.
3. Cem criações concorrentes, cem ordens únicas, mutação do último item e tempo menor que 15 s.
4. Migração encadeada 1→2→3 preservando IDs, especificações e três linhas legadas, inclusive identidade duplicada, acentos, espaços e Unicode de compatibilidade; fechamento e reabertura pelo Room. Após migrar, o alias duplicado aceita edição de notas sem perder a chave/ID, rejeita mudança para identidade ocupada e continua impedindo nova criação equivalente mesmo depois que a linha canônica muda.
5. Migração 2→3 reindexando identidade delimitada para codificação inequívoca, preservando colisões NFKD sem perda.
6. Duas edições da mesma revisão com relógio fixo: exatamente uma atualização e um conflito otimista.

## Suíte Compose executada no aparelho

Runner debug separado: `Photo01UiDeviceGateTest`.

Resultado: **OK (2 tests), 5,71 s, INSTRUMENTATION_CODE -1**.

Casos aprovados:

1. Rolagem da `LazyColumn` com 100 itens até `Equipamento 100`, visível e clicável.
2. Todos os alvos clicáveis visíveis expõem nome acessível.

A MIUI exigiu temporariamente a operação interna de início de atividade em segundo plano para abrir a Activity de teste Compose. O ajuste `MIUIOP(10021)` foi restaurado para `ignore` imediatamente após a execução.

## Prova manual no aparelho

- Dados existentes migraram e o app iniciou sem `FATAL EXCEPTION`.
- Item criado/editado anteriormente (`MesaTesteRealEditado`) foi restaurado, o processo foi encerrado, e o registro continuou ativo.
- O mesmo item foi arquivado novamente; após novo `am force-stop`, a lixeira reapareceu com 1 item.
- Tela inicial: 14 alvos clicáveis visíveis, **0 sem nome acessível**.
- Modo edição: 5 ações `Editar` + 5 ações `Remover`, **0 sem nome**.
- Diálogo: `Cancelar remoção` + `Confirmar remoção do equipamento`, **0 sem nome**, contraste corrigido.
- Lixeira: `Voltar` + `Restaurar MesaTesteRealEditado`, **0 sem nome**.
- Menu: todas as seis rotas e duas ações de fechar nomeadas, **0 sem nome**.
- Fonte do sistema em 150%: conteúdo permanece legível, rolável e acionável.
- Paisagem 2400×1080: cabeçalho, lista e barra inferior permanecem operáveis.
- Configurações do telefone restauradas ao final: `font_scale=1.0`, rotação automática ativa.
- Mapa informa `AMW M12`, status básico OK e usa a coleção ativa do mesmo ViewModel/Room.
- APK debug instalado: SHA-256 `088343A02882ACD33D39A0B1D710679D4450D3C8A5D312E6109129581617244C`.
- APK release: `assembleRelease` **PASS**, SHA-256 `8F33823CED426096859183300E84AEB9B2E3363A431D5FE99EB6E2786F5A3512`; Manifest release sem instrumentation, runner ou Activity de gate debug.

## Artefatos finais principais

- `artifacts/photo-01/photo01-final-home.png` / `.xml`
- `photo01-accessibility-after.png` / `.xml`
- `photo01-font150.png` / `.xml`
- `photo01-landscape.png` / `.xml`
- `photo01-edit-accessibility-final.xml`
- `photo01-dialog-final.png` / `photo01-dialog-accessibility-final.xml`
- `photo01-trash-persisted.png` / `.xml`
- `photo01-trash-after-process-death.xml`
- `photo01-trash-accessibility-final.xml`
- `photo01-menu-accessibility-final.xml`
- `photo01-routing-real-data.png` / `.xml`
