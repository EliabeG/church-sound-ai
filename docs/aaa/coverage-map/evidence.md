# Evidências de verificação

## Automatizadas

- `CoverageMapCalculatorTest`: conjunto parcial, mediana, valor exato, casco convexo, clipping, instabilidade, sessão mista, margem ambiental, assinatura do sinal, pipeline alterado, saída alterada, legado e captura processada.
- `CoverageRepositoryInstrumentedTest`: reabertura de sete pontos com proveniência completa e recuperação explícita de armazenamento corrompido.
- `testDebugUnitTest`, `assembleDebug` e `assembleDebugAndroidTest` são executados com compilação incremental desativada para eliminar interferência de cache.

## Dispositivo

- Alvo: Xiaomi M2007J20CG via ADB `192.168.0.100:38621`.
- APK debug instalado após os gates automatizados.
- A validação acústica final requer a saída do telefone conectada à mesa/PA e deslocamento físico do telefone pelos sete pontos; ela não pode ser simulada por ADB.

## Interpretação honesta

O resultado é uniformidade relativa em dBFS capturada pelo telefone. Não é laudo de SPL e não substitui microfone de medição calibrado.
