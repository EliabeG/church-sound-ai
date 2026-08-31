# Passagem de contexto — Church Sound AI

Preparada em 2026-08-30 para permitir continuidade sem acesso à conversa original. Esta é a referência de estado atual; documentos de rodadas anteriores não a substituem.

## 1. Onde está o projeto

- Repositório: https://github.com/EliabeG/church-sound-ai
- Raiz de build: pasta que contém `settings.gradle.kts` e `gradlew`.
- Módulo Android: `app`; pacote: `com.churchsoundai.app`.
- Máquina anterior: Windows / PowerShell. Pasta histórica: `C:\Users\eliab\OneDrive\Documentos\ChatGPT\CurchSoundAI`.
- Dispositivo de testes anterior: Xiaomi `M2007J20CG`, entrada interna `UNPROCESSED`, 48 kHz. ADB sem fio foi usado; a conexão atual precisa ser redescoberta/autorizada. Não existe dependência desse IP para compilar.
- GitHub antes desta publicação continha somente o README do commit `9ef69ea`. O código local ainda não tinha commits; o snapshot foi preparado sobre esse histórico remoto, sem force-push.

## 2. O que o usuário quer

O escopo é **ajustar apenas o app**. Primeiro foram trabalhados Níveis de Entrada e histórico próprio. Depois o foco passou ao Equalizador Inteligente:

- Escutar pelo microfone do próprio celular.
- Analisar continuamente e mostrar curva esperada e curva realmente capturada.
- Dizer claramente qual frequência aumentar ou diminuir, sem esperar uma coleta fixa de oito segundos para mostrar tudo.
- Permitir som comum/tons em Ao vivo e usar ruído rosa externo no modo Rosa. O usuário toca a referência em outro aparelho; não exigir reprodução pelo telefone de medição.
- Instalar, abrir e testar diretamente no celular; não encerrar somente com testes sintéticos.

O usuário considerou o Ao vivo bom em determinado momento, mas rejeitou repetidamente o Rosa: não reconhecia a fonte, alternava recomendações e bloqueava mesmo com ruído alto. A última solicitação funcional foi deixar o ruído ligado para teste. **Não houve confirmação posterior de que o fluxo completo ficou bom.** A solicitação de 2026-08-30 é publicar o projeto/contexto no GitHub, não implementar mais uma solução acústica nesta rodada.

## 3. Estado do código atual

Entrada principal da UI: `EqualizerEditorScreen` em `app/src/main/java/com/churchsoundai/app/MainActivity.kt`. Matemática/estabilização: `runtime/LiveSmartEqAdvisor.kt` (`LiveSmartEqAdvisor`, `LiveSmartEqStabilizer`).

### Ao vivo

- Inicia captura sem baseline obrigatório de referência.
- Estima a tendência do material ouvido; não separa fonte, PA, sala e resposta do microfone.
- Tem identificação de tom e associação à banda do EQ.
- Janela de até 3,5 s / 80 quadros; mínimo nominal 1,5 s / 12 quadros para análise pronta.

### Rosa manual

- Fluxo atual: **Rosa → Medir ambiente com fonte desligada → Referência ligada após ligar a fonte externa**.
- Congela baseline real; exige nível capturado pelo menos 6 dB acima dele.
- Exige entrada sem processamento declarado ativo, dados recentes, continuidade, ausência de clipping e espectro utilizável.
- Usa ocupação de banda larga: pelo menos nove bandas úteis dentro de 36 dB do pico; rejeita tom estável com proeminência de pelo menos 24 dB. Esses critérios ainda precisam de validação física abrangente.
- **Não exige mais inclinação rosa na resposta capturada**. Essa checagem foi adicionada e depois removida por falsos negativos com PA/sala/microfone coloridos.
- Uma fonte branca declarada manualmente como rosa pode passar pelo critério broadband atual. O app não autentica a fonte; há teste explícito documentando essa limitação.
- Texto atual: `Fonte declarada como rosa; sinal de banda larga detectado.`
- Curva esperada implementada: `-3.01029995664 * log2(f / 1000)` no modelo usado pelo FFT. O gráfico é relativo/normalizado, não um SPL calibrado.
- Janela de até 15 s / 240 quadros; mínimo nominal 4 s / 40 quadros. A UI roda análise em background e depois espera 250 ms; portanto **250 ms não é cadência fim-a-fim garantida** (somam-se cálculo e escalonamento).
- Recomendações Rosa são **somente cortes**, limiar de desvio 4 dB e estabilidade por banda <= 2 dB. Ganho máximo de corte no modelo de referência: -4 dB. Faltas continuam no gráfico, sem boost automático.
- Dwell padrão de quatro confirmações, contadas apenas com timestamp de áudio avançando pelo menos 750 ms. As janelas continuam sobrepostas: isso não prova independência estatística de quatro medições.
- Veto imediato quando `temporallyStable=false`: limpa ganho/candidato/contagem/desvio publicado antes de histerese. Regressão específica impede que corte antigo sobreviva à instabilidade.
- `actionable=false` no resultado ao vivo: não autoriza copiar essa recomendação para o EQ persistido. Isso não impede que uma pessoa siga o texto, então a qualidade da orientação continua importante.

### Outros módulos presentes

Níveis de Entrada com RMS/pico/headroom/clipping/histórico próprio, cadastro de equipamentos com Room, gerador de sinais, gain staging, detecção/histórico de microfonia, suporte à voz e cobertura relativa. Há implementação e testes; não assumir que todas as telas foram homologadas no snapshot atual.

## 4. Histórico das tentativas — o que não repetir

1. A tela de Níveis de Entrada apontava seu histórico para Cobertura. Foi introduzido histórico próprio com armazenamento local.
2. O primeiro EQ não atendia à intenção de análise real do microfone. Foram acrescentados espectro esperado/capturado e orientação ao vivo.
3. No Rosa, recomendações instáveis e falsas detecções motivaram suavização, limiares e dwell.
4. Foi exigido slope rosa entre -5,5 e -1,5 dB/oitava e SNR obrigatório. Revisores aprovaram, mas o usuário continuou relatando rejeição de ruído rosa real. A aprovação não vale como aceite de produto.
5. O filtro de slope foi removido para a fonte manual; mantidos broadband, tom estreito, SNR, clipping e estabilidade. Não reintroduzir o mesmo filtro como solução automática para distinguir branco/rosa.
6. Um veto `temporallyStable=false` inicialmente era ignorado pela histerese. Foi corrigido com teste de `corte publicado → mesma média, banda instável → corte retirado imediatamente`.
7. O último diagnóstico com fonte ligada isolou a análise com baseline **fabricado**. A resposta anterior superestimou o resultado como funcionamento completo; a próxima IA deve corrigir essa interpretação, não repeti-la.

## 5. Evidências disponíveis e seus limites

### Testes automatizados históricos (2026-08-24)

- Suíte completa: 155 testes, 20 suítes, zero falhas/erros/skips nos relatórios locais examinados na preparação desta publicação.
- `lintDebug`, builds debug e de instrumentação passaram em rodadas anteriores. Esses resultados são dependentes da versão; a verificação da publicação fica em `docs/PUBLICATION_CHECK.md`.
- Testes FFT real: múltiplas sementes de rosa, branco declarado manualmente, rejeição de seno nas 15 bandas; há testes de baseline ausente, SNR, clipping, stale e estabilizador.
- Instrumentação física anterior: 2 testes aprovados; análise de 240 quadros p95 107,07427 ms; intervalos de captura p95 100,522656 ms; idade do último quadro 26,061459 ms.
- O orçamento do teste de análise foi alterado de 20 ms para 150 ms após a janela passar a 240 quadros. Isso foi mudança de critério, **não prova de otimização**. Medir também atualização percebida na UI.

### Último diagnóstico com o ruído externo ligado

Um teste temporário chamado `ExternalPinkLiveDiagnosticInstrumentedTest` capturou 64 quadros do microfone real e chamou o Advisor. Depois foi removido; não faz parte do código publicado. Ele atribuiu:

```kotlin
baselineRmsDbFs = averageRms - 12.0
```

**Esse baseline é artificial.** Ele força a margem SNR no avaliador para isolar os demais critérios. Não mede o ambiente, não verifica o fluxo da UI e não pode fundamentar recomendações acústicas ao usuário.

Valores retornados nessa execução, reproduzidos da conversa (não de um ensaio repetido em 2026-08-30):

| Dado | Resultado |
| --- | --- |
| Status do Advisor sob a hipótese artificial de SNR | READY |
| RMS | -45,493 dBFS |
| Pico | -22,579 dBFS |
| Clipped samples | 0 |
| Janela | 5,381 s |
| Prioridades brutas retornadas | Nenhuma |

Desvios normalizados por banda (Hz:dB): `25:-2.8, 40:-5.5, 63:-5.9, 100:-3.6, 160:-1.7, 250:-0.4, 400:0.0, 630:+0.7, 1000:+0.7, 1600:+0.1, 2500:+0.2, 4000:-0.5, 6300:-2.6, 10000:-5.9, 16000:-9.2`.

Isso demonstra captura física/espectro naquela janela e passagem dos demais critérios sob SNR presumido. **Não demonstra que a tela funciona, que o ruído foi autenticado ou que faltas/excessos são defeitos do PA.** O código não foi testado nesse ensaio via UI + baseline real + estabilização + múltiplos tempos.

## 6. Pendências e próximos passos

1. Reproduzir o sintoma pela tela real, sem baseline inventado. Registrar status, RMS/pico, baseline medido, diferença de nível, entrada, timestamp e quais gates bloqueiam. Evitar expor PCM/áudio privado desnecessariamente.
2. Validar ambiente realmente desligado e depois fonte ligada, com níveis moderados, sem pedir volume extremo para superar um bug. Se o usuário quer começar com a fonte já ligada, discutir/projetar um modo de diagnóstico explicitamente sem SNR verificado; não falsificar margem.
3. Observar gráficos e texto após 5, 15, 30 e 60 s, e após pequenas mudanças controladas de EQ. Não basta READY; a banda e o sentido da orientação devem fazer sentido em resposta a uma alteração conhecida.
4. Testar silêncio, fala/música, branco, tons, rosa colorido, clipping, interrupção, retorno ao app, troca de sessão e rotação. Validar que bandas instáveis perdem orientação e que o áudio permanece recente.
5. Rever UX: a mensagem `Nenhum corte confirmado acima de 4 dB` pode confundir limiar de **desvio** com quantidade de corte; a janela de 15 s pode contrariar a expectativa de resposta imediata. O limiar/latência precisam de avaliação, não somente mais filtros.
6. Resolver a diferença entre o pedido original de aumentar/diminuir e a política Rosa somente-cortes, sem prometer identificação de PA separada da sala/microfone.
7. Reexecutar testes e registrar hash do APK efetivamente instalado; pedir aceite do usuário com a experiência real.

## 7. Prompt Mágico e documentos antigos

Rodadas anteriores usaram uma habilidade local `prompt-magico` que carregava um kit multiagente. O kit não está neste repositório e não é necessário para build. Os vereditos foram de implementações intermediárias, algumas posteriormente rejeitadas pelo usuário. Nenhuma outra IA deve tomar `AAA_ACCEPTED`, `final` ou `approved` como garantia de qualidade atual.

Os arquivos em `docs/aaa/` são preservados como histórico. Alguns citam capturas/XMLs ausentes do disco; não inventar esses artefatos. Consulte `docs/EVIDENCE_INDEX.md`.

## 8. Como continuar a partir de outra IA

Pode usar este pedido inicial:

> Abra o repositório EliabeG/church-sound-ai. Leia AGENTS.md e docs/PROJECT_HANDOFF.md antes de agir. Continue apenas o app Android. O Equalizador Rosa ainda não tem aceite end-to-end: o último READY com ruído real foi obtido em diagnóstico com baseline artificial e não comprova o fluxo da tela. Reproduza o problema com entrada física e evidência real, preserve Ao vivo e os dados, e descreva exatamente o que foi e não foi validado.
