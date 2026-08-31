# Rastreabilidade

| Requisito | Implementação | Evidência |
|---|---|---|
| Captura real | `SoundRuntimeViewModel` e engine de áudio | frame, RMS, pico, espectro e rota persistidos |
| Estímulo conhecido | `beginCoverageStimulus` + `CoverageStimulusPattern` | baseline e correlação de código temporal sobre ruído rosa em -18 dBFS |
| Sete posições | `MeasurementPosition` | índice, nome e coordenadas normalizadas |
| Qualidade por ponto | `CoverageMapCalculator` e validação do repositório | duração, frames, clipping, estabilidade, SNR e pink score |
| Consistência entre pontos | `ChurchSoundRuntimeRepository.saveMeasurement` | fingerprints completos de entrada/saída e sessão |
| Sem mapa falso | `CoverageMapCalculator.assess/estimate` | bloqueio parcial/legado e máscara fora do casco convexo |
| Sem processamento | repositório + calculadora | AGC/NS/AEC ou fonte não-UNPROCESSED bloqueiam mapa e percentuais |
| Rotação | estado `rememberSaveable` | ponto, checklist, medição e salvamento preservados |
| Persistência | codec JSON + reabertura do repositório | teste instrumentado no dispositivo |
| Recuperação | diálogo no mapa + `recoverLocalStorage` | confirmação destrutiva e teste corrupção→recuperação |
| Idempotência | latch `savePending` | botão/conclusão e cancelamento bloqueados durante commit |
