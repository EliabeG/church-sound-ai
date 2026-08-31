# Rastreabilidade — Foto 01

| Requisito | Implementação | Evidência |
|---|---|---|
| REQ-001 fonte persistente única | Room `ChurchSoundDatabase`, DAO e `EquipmentRepositoryImpl` | instrumento no aparelho `realCrudArchiveRestoreAndReopenPersist` |
| REQ-002 catálogo inicial aceito | seed transacional versionado, uma única vez; microfone interno separado por decisão canônica | testes de repositório + tela final instalada |
| REQ-003 IDs estáveis | `creationToken` persistente, payload idempotente verificado, IDs do seed e chave de lista por ID | teste de idempotência/conflito e rotas por ID |
| REQ-004 detalhes reais | observação direta `repository.observe(id)` | `EquipmentDetailScreen` e teste de rota do ViewModel |
| REQ-005 adicionar | formulário tipado, validação e transação Room | teste Compose do formulário + instrumento CRUD |
| REQ-006 editar | versão monotônica esperada e atualização otimista | runner com relógio fixo: uma gravação e um conflito; edição real preservada após reabertura |
| REQ-007 remover/restaurar | confirmação escura acessível, soft delete, pilha de desfazer, lixeira persistente e retry | XML final do diálogo, lixeira e reabertura do processo |
| REQ-008 sem placeholders | ausência é explícita; dados derivam do banco | domínio, detalhes e mapa real |
| REQ-009 imagens honestas | sprite fotográfico por categoria | captura final instalada |
| REQ-010 validação robusta | limites, frequência, vírgula decimal, NFKC e sanitização de controles Unicode | `EquipmentValidatorTest` + `EquipmentIdentityTest` |
| REQ-011 falhas e concorrência | guardas de operação, `CancellationException`, conflito, mensagens sanitizadas | `EquipmentViewModelTest` e instrumento com 100 criações concorrentes |
| REQ-012 integração | home, detalhe e mapa compartilham o mesmo repositório e IDs | `RoutingEquipmentResolver` + captura `photo01-routing-real-data` |
| REQ-013 callbacks reais | todas as ações do gate têm destino e mutação concreta | auditoria estática + prova no aparelho |
| REQ-014 offline/privacidade | banco local e `allowBackup=false` | Manifest e ausência de dependência de rede |
| REQ-015 acessibilidade/layout | alvos ≥48 dp, rótulo no próprio nó, ações separadas editar/remover | XMLs finais: 0 alvos clicáveis sem nome; fonte 150% e paisagem |
| REQ-016 desempenho | DAO ordenado, `LazyColumn`, IDs estáveis | runner no Xiaomi: 100 criações <15 s + rolagem Compose ao item 100 visível/clicável |
| REQ-017 migração | `MIGRATION_1_2` + `MIGRATION_2_3` preservam dados/especificações/colisões; aliases técnicos permanecem editáveis e participam da política de duplicatas | runner no aparelho 1→3/2→3, edição/reabertura do alias e rejeição de nova identidade equivalente |
| REQ-018 evidência | artefatos finais e relatórios preservados | `docs/aaa/photo-01`, `artifacts/photo-01`, `app/build/reports` |
