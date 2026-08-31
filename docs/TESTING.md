# Executar e verificar

## Ambiente e comandos

Use JDK 17, SDK Android 36 e o Gradle Wrapper do repositório. Configure `ANDROID_HOME` ou um `local.properties` não versionado. Os comandos abaixo são PowerShell; em Linux/macOS troque `.\gradlew.bat` por `./gradlew`.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
```

Relatórios regeneráveis:

- JVM: `app/build/reports/tests/testDebugUnitTest/index.html` e `app/build/test-results/testDebugUnitTest/TEST-*.xml`.
- Lint: `app/build/reports/lint-results-debug.html`.
- APK: `app/build/outputs/apk/debug/app-debug.apk`.
- Test APK: `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`.

Teste focado:

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.churchsoundai.app.runtime.LiveSmartEqAdvisorTest" --tests "com.churchsoundai.app.audio.LiveSmartEqPinkPipelineTest"
```

Uma execução focada pode substituir os relatórios da suíte completa. Antes de citar contagem total, execute a suíte sem `--tests` e leia os XMLs. `--rerun-tasks` refaz também compilação e pode ser lento; não é sinônimo de validação física.

## Aparelho real

Descubra o serial atual com `adb devices -l`. Só use aparelhos autorizados. Testes de microfone precisam de dispositivo real compatível e permissão de áudio; testes numéricos podem executar sem aparelho.

```powershell
$device = "SERIAL_OU_IP:PORTA"
adb -s $device install -r -t app/build/outputs/apk/debug/app-debug.apk
adb -s $device install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s $device shell pm grant com.churchsoundai.app android.permission.RECORD_AUDIO
$classes = "com.churchsoundai.app.runtime.LiveSmartEqPerformanceInstrumentedTest,com.churchsoundai.app.audio.LiveSmartEqPhysicalCaptureInstrumentedTest"
adb -s $device shell am instrument -w -e class $classes com.churchsoundai.app.test/androidx.test.runner.AndroidJUnitRunner
adb -s $device shell am start -W -n com.churchsoundai.app/.MainActivity
```

Leia `OK (N tests)` e ausência de `FAILURES`/crash no runner. O processo ADB pode retornar exit code zero mesmo quando um teste instrumentado falha. A alternativa Gradle é `connectedDebugAndroidTest`; em PowerShell passe propriedades `-P...` como um argumento entre aspas.

`LiveSmartEqPhysicalCaptureInstrumentedTest` verifica quadros físicos, rota, continuidade e idade. **Não verifica a resposta acústica esperada do PA.** `LiveSmartEqPerformanceInstrumentedTest` usa quadros sintéticos no telefone para medir custo do avaliador; não mede o fluxo completo de UI.

O script histórico de equipamentos usa:

```powershell
.\scripts\photo02-ui-gate.ps1 -Device $device -Adb adb
```

Ele pressupõe equipamentos de referência e interage com formulários reais. Não é um teste genérico para qualquer banco do usuário; leia-o antes de executar.

## Ensaio de Rosa pela UI (ainda pendente de aceite)

1. Instale o APK atual preservando dados e registre SHA-256 (`Get-FileHash` no Windows).
2. Abra Ajustar → Recomendado → Rosa. Descubra a orientação/layout atuais pela hierarquia ou screenshot; nunca clique em coordenadas de uma sessão antiga às cegas.
3. Fonte externa desligada: medir ambiente. Confirme que o baseline concluiu com entrada real e foi congelado.
4. Ligue a referência externa em nível moderado e confirme `Referência ligada`. Não use volume extremo como método de debug.
5. Registre quadros/estado/gráfico/texto em vários tempos. Sem baseline real, não alegue SNR nem teste end-to-end aprovado.
6. Faça alterações conhecidas, pequenas e reversíveis na fonte/EQ somente com autorização do operador; confira direção, banda, magnitude e tempo de resposta. Não mude o PA automaticamente.
7. Pare a fonte, pause/retorne ao app, gire o telefone e reinicie. Verifique que não permanece recomendação baseada em áudio antigo.
8. Termine com captura parada, salvo pedido contrário, e reporte observações e limitações.

## Falhas já encontradas no desenvolvimento

- Gradle concorrente no mesmo checkout provocou lock de relatórios (`output.bin`). Execute verificações serialmente.
- Falha ao iniciar `Gradle Test Executor` é infraestrutura, não PASS. Inspecione a causa; encerrar daemon com `gradlew --stop` e repetir ajudou em uma ocasião, mas não é garantia.
- Aviso MIUI sobre `theme_compatibility.xml` pode acompanhar `uiautomator dump` mesmo com XML válido. Confira o resultado de fato.
- O app declara `configChanges` para orientação; não presumir reconstrução da Activity a cada giro.
- APK debug assinado por outra máquina pode não atualizar sobre a assinatura anterior. Não desinstalar/limpar dados automaticamente para contornar: preserve dados e peça uma estratégia ao usuário.
