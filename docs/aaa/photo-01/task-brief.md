# Foto 01 — Sistema Atual

## Objetivo fechado

Entregar a tela inicial de equipamentos como um fluxo Android real, local e offline-first: listar, cadastrar, editar, consultar, arquivar com confirmação, desfazer, abrir a lixeira persistente e restaurar. A configuração persistida é a fonte única usada também pelo mapa de roteamento e pelos pré-requisitos da calibração.

## Decisões canônicas da referência

- A imagem mais recente da tela inicial é a referência de layout e conteúdo.
- O PA principal é um cadastro agregado com quantidade 2 e amplificação `Ativa + Passiva`; o resolvedor expande a quantidade em dois slots físicos no mapa.
- Dois PAs cadastrados separadamente também mantêm IDs distintos no mapa.
- O microfone interno é uma fonte de medição e não um equipamento do sistema atual; portanto não aparece nesta lista.
- Valores técnicos desconhecidos aparecem como `Não informado`; nenhum modelo ou potência é inventado.
- As fotografias do sprite representam honestamente a categoria do equipamento.
- A calibração só pode começar quando há ao menos uma mesa e um PA ativos; o motivo da indisponibilidade é apresentado ao usuário.

## Garantias funcionais do gate

- Room v3 com cadeia de migração 1→2→3 e 2→3, seed idempotente e índice único de identidade de negócio.
- Identidade canônica NFKD com codificação inequívoca por tamanho; migração preserva colisões legadas sem perda silenciosa.
- IDs estáveis, criação idempotente após recriação do repositório, conflito explícito de token/payload, concorrência serializada e versão monotônica em edição.
- Arquivamento recuperável e lixeira persistente após encerramento do processo.
- Rotas de detalhe/edição preservadas em `SavedStateHandle` e observação direta pelo ID.
- Erros técnicos ficam no log; a interface recebe mensagens públicas sanitizadas.
- Entrada normalizada em NFKC, sanitização segura de controles Unicode invisíveis e validação tipada por categoria.
- Sem backup automático dos dados locais nesta fase.

## Fora deste gate

- Controle remoto de hardware.
- Medição acústica e DSP.
- Sincronização em nuvem.
- Importação/exportação, pertencente a etapa posterior.

## Critério de liberação

Build, testes unitários, lint, suíte instrumentada no aparelho, testes manuais de acessibilidade/fonte/rotação/persistência e aprovação independente dos três analistas do Prompt Mágico.
