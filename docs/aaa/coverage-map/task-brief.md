# Mapa de cobertura — task brief

## Objetivo

Substituir a tela ilustrativa por um fluxo real de sete medições acústicas relativas usando o microfone Android e um ruído rosa gerado pelo próprio app, sem apresentar dBFS como SPL calibrado.

## Contrato operacional

- Protocolo fixo de sete posições normalizadas, sem alegar uma planta física dimensionada.
- Dois segundos de baseline ambiental antes do estímulo.
- Ruído rosa fixo em -18 dBFS com modulação temporal determinística de baixa profundidade, reproduzido por uma saída externa ligada à mesa/PA.
- No mínimo 8 s e 70 frames úteis por posição.
- Rejeição de silêncio, clipping, instabilidade, estímulo insuficiente, espectro incompatível ou ausência de correlação com o código temporal emitido pelo app.
- Mesma sessão, microfone, pipeline de captura, saída, volume e calibração nos sete pontos.
- Resultado relativo à mediana em dBFS; captura processada pelo Android é bloqueada para o mapa quantitativo.
- Mapa contínuo somente após sete pontos válidos; interpolação limitada ao casco convexo das amostras.

## Fora do escopo físico

O telefone não mede SPL absoluto sem uma referência calibrada. A tela não deve informar dB SPL nem representar as posições normalizadas como uma planta real da igreja.
