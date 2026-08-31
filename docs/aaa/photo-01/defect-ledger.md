# Registro de defeitos — Foto 01

| ID | Severidade | Estado | Resolução |
|---|---:|---|---|
| F1-001 | bloqueador | resolvido | lista estática substituída por Room + Flow |
| F1-002 | bloqueador | resolvido | adicionar/editar/arquivar/restaurar tornaram-se transações reais |
| F1-003 | alta | resolvido | navegação por índice substituída por rota e ID estável |
| F1-004 | alta | resolvido | validação tipada, NFKC e sanitização segura de controles Unicode invisíveis; entrada vazia resultante é rejeitada |
| F1-005 | alta | resolvido | remoção virou arquivamento confirmado, desfazer em pilha e lixeira persistente |
| F1-006 | alta | resolvido | formulário e rota sobrevivem à recriação; conclusão de save é estado lifecycle-aware |
| F1-007 | alta | resolvido | seed seguro e criação idempotente; token repetido com payload divergente gera conflito público explícito |
| F1-008 | alta | resolvido | sort order alocado na transação e validado com 100 criações concorrentes |
| F1-009 | alta | resolvido | edição otimista detecta concorrência; arquivado não é editado silenciosamente |
| F1-010 | alta | resolvido | mapa deixou de usar títulos hardcoded e passou a resolver slots por IDs persistidos |
| F1-011 | média | resolvido | estados vazio, carregando, erro, retry e pré-requisitos de calibração implementados |
| F1-012 | média | resolvido | backup automático desativado para não exportar dados locais incompletos |
| F1-013 | média | resolvido | mensagens públicas sanitizadas; detalhes técnicos restritos ao log |
| F1-014 | alta | resolvido | nó clicável da home/barra/menu recebeu rótulo no próprio alvo |
| F1-015 | alta | resolvido | cartão em edição passou a expor ações separadas `Editar` e `Remover` |
| F1-016 | média | resolvido | botão `Restaurar` e ações do diálogo receberam semântica própria |
| F1-017 | média | resolvido | diálogo claro com título invisível recebeu container escuro e contraste correto |
| F1-018 | alta | resolvido | bloqueador de toque do menu deixou de apagar a árvore semântica; consumo via ponteiro |
| F1-019 | bloqueador | resolvido | migrações 1→3 e 2→3 preservam duplicatas/especificações, reabrem no Room e compartilham a normalização do runtime |
| F1-020 | alta | resolvido | timestamp de versão agora é monotônico mesmo com relógio repetido; stale draft perde atomicamente |
| F1-021 | alta | resolvido | identidade passou a usar NFKD + componentes com prefixo de tamanho, sem colisão por delimitador |
| F1-022 | média | resolvido | dismiss/salvamento descartam undo antigo; restauração em pilha mantém mensagem associada ao undo restante |
| F1-023 | média | resolvido | rolagem Compose até o item 100 clicável foi executada no Xiaomi, não apenas compilada |
| F1-024 | alta | resolvido | aliases de colisões migradas continuam editáveis sem mudar identidade e seguem bloqueando criações/mudanças logicamente duplicadas |
| ENV-001 | ambiental | contornado com segurança | MIUI recusou o APK auxiliar; runners foram incluídos somente no APK debug e executaram 6 testes de dados + 2 Compose; operação temporária de background foi restaurada |

Não há defeito aberto conhecido neste gate antes da revisão final independente.
