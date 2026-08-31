# Registro de defeitos

| Severidade | Defeito | Correção | Estado |
|---|---|---|---|
| High | Mapa poderia nascer de dados parciais ou incompatíveis | gates coletivos e bloqueio do estimador | Resolvido |
| High | Proveniência de entrada/saída não era persistida | fingerprint completo em modelo, codec e repositório | Resolvido |
| High | Estímulo não era comprovado acima do ambiente | baseline, SNR mínimo e compatibilidade espectral | Resolvido |
| High | Duplo toque podia salvar/incrementar duas vezes | latch `savePending` e retorno explícito de sucesso/falha | Resolvido |
| High | Corrupção local deixava CTA sem saída | recuperação explícita com confirmação | Resolvido |
| High | Persistência/reabertura sem evidência | teste instrumentado dedicado | Resolvido |
| High | Ruído broadband independente podia passar pelo gate espectral | modulação determinística e correlação temporal com delta mínimo | Resolvido |
| High | Captura Android processada ainda gerava percentuais | fail-closed para qualquer captura não-UNPROCESSED | Resolvido |
| High | Estado `savePending` podia sobreviver à coroutine | estado deliberadamente não persistível após morte do processo | Resolvido |
| High | Recuperação não avisava sobre incidentes em RAM | contagem pendente incluída na confirmação | Resolvido |
