# Guia rápido: executar e demonstrar o AutoService

## 1. Executar

1. JDK 17 ou superior (`java -version`).
2. Na pasta do projeto: `./executar-web.sh` (Linux/macOS) ou `executar-web.bat` (Windows).
3. Abra **http://localhost:8080** (abre sozinho na maioria dos casos). O terminal precisa ficar aberto: ele é o servidor.
4. Ensaiou e quer recomeçar? Entre como gerente › clique na **data no topo** › **Restaurar dados de demonstração**.

Se você já rodou a versão antiga, a base salva em `dados/` é de outro formato: o sistema guarda o arquivo antigo e cria uma base nova sozinho.

## 2. Demonstração guiada pelo próprio sistema

Clique em **Roteiro** no topo da tela (ou em *Roteiro da demonstração* na tela de login). Aparece um painel no canto inferior esquerdo com 15 passos. Em cada passo:

- **Preparar tela** troca para o usuário certo e abre a tela ou a OS do passo;
- a parte da tela que importa fica destacada em laranja;
- o painel mostra o que fazer, o que explicar e quem apresenta;
- **Próximo** / **Anterior** navegam; o seletor pula para qualquer passo; o traço minimiza.

| # | Passo | Usuário | Apresenta |
|---|---|---|---|
| 1 | Apresentação e arquitetura | — | Artur |
| 2 | Painel do gerente | Gerente | Artur |
| 3 | Perfis e permissões | Gerente | Artur |
| 4 | Nível de estoque (parafuso 12 un, mínimo 10) | Gerente | Eduardo |
| 5 | Recomendações pelo histórico (OS do HB20) | Atendente | Eduardo |
| 6 | Testar regra: aprovar antes de emitir | Atendente | Danilo |
| 7 | Emitir, aprovar e atribuir mecânico | Atendente | Danilo |
| 8 | Iniciar execução: pedido de compra automático | João | Eduardo |
| 9 | Concluir com laudo | João | Danilo |
| 10 | Pagamento Pix e entrega | Atendente | Davi |
| 11 | Tipo do veículo e medidor de óleo | Atendente | Davi |
| 12 | Relacionamento com o cliente | Atendente | Mailson |
| 13 | Pedido de reposição: encomendar e receber | Gerente | Eduardo |
| 14 | Passagem do tempo (+30 dias) | Gerente | Mailson |
| 15 | Diagrama de classes e `./verificar.sh` (92 verificações) | — | Artur |

A divisão de quem apresenta é uma sugestão; ajustem à vontade.

## 3. Diagrama e perguntas

- Diagrama clicável: menu **Diagrama de classes** (ou `docs/diagrama-interativo.html`). Clique num bloco para ver o que é, por que foi modelado assim e as perguntas prováveis; o botão *Perguntas gerais* reúne as mais comuns.
- O mesmo conteúdo em texto: [`docs/RELATORIO-DIAGRAMA.md`](docs/RELATORIO-DIAGRAMA.md).
