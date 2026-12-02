# AutoService · Sistema de Gestão de Oficina Mecânica

| | |
|---|---|
| **Disciplina** | IMD0040 · Linguagem de Programação II · Turma T02 (2026.2) |
| **Professor** | Jerffeson Gomes Dutra |
| **Atividade** | Unidade 03 · Aplicação orientada a objetos com CRUD |
| **Repositório** | *https://github.com/danilo7x/autoservice* |

| Integrante | Matrícula |
|---|---|
| Danilo Souza Almeida | 20250033123
| Davi Alves do Nascimento | 20240025549
| Nicolas David | 20250036054
| Artur Medeiros Cunha Maciel Dantas | 20250041312
| Eduardo Queiroz Cavalcanti Gomes | 20250033947
| Mailson Pessoa de Oliveira Filho | 20230051492

---

## 1. Como executar

**Requisito:** JDK 17 ou superior (`java -version`). Não há dependências externas: o servidor web é o `HttpServer` que já vem no JDK.

### Interface web (recomendada)

```bash
# Windows: dois cliques em executar-web.bat (ou rode no terminal)
executar-web.bat

# Linux / macOS
./executar-web.sh
```

O script compila, sobe o servidor e abre o navegador em **http://localhost:8080**. Se o navegador não abrir sozinho, digite o endereço. Para encerrar, feche a janela do terminal ou pressione `Ctrl+C`. Se a porta 8080 estiver ocupada, o sistema tenta 8081, 8082… e mostra o endereço certo no terminal. Opções: `--porta=9000`, `--dados=outra-pasta`, `--sem-navegador`.

Sem os scripts, a partir da pasta do projeto:

```bash
javac -encoding UTF-8 -d out -sourcepath src/main/java src/main/java/br/ufrn/imd/autoservice/AppWeb.java
cp -R src/main/resources/. out/          # Windows: xcopy /e /i /y src\main\resources out
java -cp out br.ufrn.imd.autoservice.AppWeb
```

**IntelliJ / VS Code:** abra a pasta do projeto (o `pom.xml` é reconhecido) e execute `br.ufrn.imd.autoservice.AppWeb`. Se a página abrir sem estilo, marque `src/main/resources` como pasta de recursos; o servidor também procura os arquivos em `src/main/resources/web` quando roda a partir da pasta do projeto.
**Maven (opcional):** `mvn package` e depois `java -jar target/autoservice-1.0.0.jar` (abre a versão web).

### Usuários de demonstração

Na primeira execução o sistema cria a pasta `dados/` com uma base de exemplo: 15 clientes, 16 veículos (carros, motos e caminhões), 13 peças, 11 serviços, **23 atendimentos já entregues** (o histórico que alimenta as recomendações), 5 OS em andamento em etapas diferentes, pedidos de reposição e contatos com clientes já agendados. Na tela de login há um botão para cada perfil.

| Perfil | Login | Senha | O que pode fazer |
|---|---|---|---|
| Gerente (Marina Duarte) | `gerente` | `gerente123` | Tudo, incluindo usuários, estoque e pedidos de compra, catálogo, faturamento e simulação de data |
| Atendente (Lucas Ferreira) | `atendente` | `atendente123` | Clientes, abertura de OS, orçamento, aprovação, pagamento, entrega, garantia e contatos com clientes |
| Mecânico (João Batista) | `joao` | `mecanico123` | Motor, suspensão e freios · sem habilitação para pesados · até 3 OS simultâneas |
| Mecânico (Rita Moura) | `rita` | `mecanico123` | Motor e elétrica · habilitada para pesados · até 2 OS simultâneas |

- Para recomeçar do zero: na web, gerente › data no topo › **Restaurar dados de demonstração**; ou apague a pasta `dados/`.
- **Simular passagem do tempo** (gerente; na web, clique na data no topo da tela): avança a data do sistema para mostrar trocas de óleo vencendo, contatos chegando, orçamento vencido, boleto em atraso e garantia expirada. A simulação não é gravada: ao reiniciar, a data volta ao normal.
- **Roteiro da demonstração dentro do sistema:** botão **Roteiro** no topo (ou o link na tela de login). Ele mostra cada passo, o que explicar e quem apresenta, e o botão *Preparar tela* troca de usuário e abre a tela certa. Resumo em [`GUIA-DEMONSTRACAO.md`](GUIA-DEMONSTRACAO.md).
- **Diagrama interativo:** menu *Diagrama de classes* (ou `docs/diagrama-interativo.html`). Clique num bloco para ver o que ele é, por que foi modelado assim e as perguntas prováveis.

### Verificação automática das regras

```bash
verificar.bat        # Windows
./verificar.sh       # Linux / macOS
```

A classe `VerificacaoRegras` executa **92 verificações** (regras, exceções, transições de estado, reposição automática, troca de óleo, recomendações, contatos com clientes e persistência) sobre uma cópia temporária da base, sem mexer nos seus dados, e mostra o resultado de cada uma. Sem o script: `javac -encoding UTF-8 -d out-teste -sourcepath src/main/java:src/test/java src/test/java/br/ufrn/imd/autoservice/VerificacaoRegras.java` e `java -cp out-teste br.ufrn.imd.autoservice.VerificacaoRegras` (no Windows, troque `:` por `;`).

---

## 2. Visão geral

Uma oficina mecânica recebe carros, motos e caminhões. O cliente relata um problema, a oficina monta um orçamento com mão de obra e peças, o cliente aprova, um mecânico qualificado executa o serviço, o cliente paga e retira o veículo com garantia. O AutoService controla esse ciclo inteiro e as regras que o cercam: validade do orçamento, qualificação e capacidade dos mecânicos, estoque, formas de pagamento, inadimplência e garantia. Depois da entrega, a oficina continua cuidando do cliente: repõe as peças que acabam, sugere serviços pelo histórico, avisa a troca de óleo e lembra de chamar o cliente de volta.

**Interface:** web (navegador, com quadro de OS, painéis, diálogos e roteiro de demonstração). Mostra só o que o perfil logado pode fazer, mas quem garante as permissões é o servidor.
**Arquitetura em camadas:** `web` → `servico` → `modelo` ← `repositorio` / `persistencia`. As regras ficam no modelo; os serviços verificam permissão, buscam os objetos e delegam. A camada `web` só traduz HTTP/JSON para chamadas de serviço: nenhuma regra fica no navegador, e uma ação proibida volta como a exceção do domínio (por exemplo, `TransicaoInvalidaException`).

```
src/main/java/br/ufrn/imd/autoservice
├── AppWeb.java              ponto de entrada (carrega os dados e sobe o servidor web)
├── modelo/                  21 classes de domínio (OS, orçamento, pagamento, garantia, pedido de compra, contato, alerta de óleo)
│   └── enums/               StatusOS, StatusSolicitacao, StatusLembrete (máquinas de estados), Perfil, TipoVeiculo, Permissao...
├── excecao/                 17 exceções personalizadas
├── servico/                 casos de uso: OS, pagamento, clientes, estoque, compras, recomendação, relacionamento, usuários, relatórios
├── web/                     ServidorWeb (HttpServer do JDK), ApiAutoService (rotas JSON), Mapeador, Json, Corpo
├── seguranca/               Sessao (autorização) e ServicoAutenticacao (login)
├── repositorio/             Repositorio<T> (interface) e RepositorioMemoria<T>
├── persistencia/            BancoDeDados, ArquivoDados (gravação em arquivo) e DadosIniciais
└── util/                    Moeda, Datas, Formato, Relogio, Validacao
src/main/resources/web/      index.html, app.css, app.js, diagrama.html e fontes (sem bibliotecas externas)
src/test/java/.../VerificacaoRegras.java
docs/uml/                    diagramas (.mmd fonte, .svg e .png)
docs/diagrama-interativo.html  diagrama clicável com a explicação de cada classe
docs/RELATORIO-DIAGRAMA.md   explicação bloco a bloco e perguntas prováveis
```

---

## 3. Funcionalidades

### CRUD básico: 5 cadastros completos (20 operações)

| # | Funcionalidade | Perfil |
|---|---|---|
| 1 | Cadastrar, listar, pesquisar, alterar e remover **clientes** | Atendente, Gerente |
| 2 | Cadastrar (carro, moto ou caminhão), listar, alterar e remover **veículos** | Atendente, Gerente |
| 3 | Cadastrar, listar, alterar e remover **peças** | Gerente |
| 4 | Cadastrar, listar, alterar e remover **serviços do catálogo** | Gerente |
| 5 | Cadastrar (3 perfis), listar, alterar e remover **usuários** | Gerente |

### Além do CRUD: regras de negócio e interação entre classes (21 funcionalidades)

| # | Funcionalidade | Classes envolvidas |
|---|---|---|
| 6 | Abrir OS (bloqueia veículo com OS ativa e cliente inadimplente) | OrdemServico, Veiculo, Cliente, PagamentoBoleto |
| 7 | Montar orçamento com preço calculado pelo tipo de veículo | OrdemServico, Orcamento, ItemServico, ItemPeca, Veiculo |
| 8 | Aplicar desconto limitado pelo perfil | Orcamento, Usuario, Perfil |
| 9 | Emitir, revisar, aprovar e recusar orçamento (validade de 10 dias) | OrdemServico, Orcamento, StatusOS |
| 10 | Atribuir mecânico (especialidade e habilitação para pesados) | OrdemServico, Mecanico, Veiculo, ItemServico |
| 11 | Iniciar execução com baixa de estoque tudo-ou-nada | OrdemServico, ItemPeca, Peca, Mecanico |
| 12 | Retomar OS que aguardava peça | OrdemServico, Peca |
| 13 | Concluir serviço com laudo (registra revisão no veículo) | OrdemServico, Veiculo, Mecanico |
| 14 | Simular formas de pagamento e registrar Pix, cartão ou boleto | Pagamento e subclasses, OrdemServico |
| 15 | Confirmar compensação de boleto | PagamentoBoleto, OrdemServico |
| 16 | Entregar veículo (exige pagamento confirmado e gera garantia) | OrdemServico, Pagamento, Garantia |
| 17 | Cancelar OS (só antes da execução) | OrdemServico, StatusOS |
| 18 | Acionar garantia (cobertura por prazo e km, itens cobertos a custo zero) | Garantia, OrdemServico, ItemOrcamento |
| 19 | Repor estoque e avisar quais OS podem ser retomadas | Peca, OrdemServico, ServicoEstoque |
| 20 | Transferir veículo para outro cliente | Veiculo, Cliente |
| 21 | Login, troca e redefinição de senha; perfil define o que cada usuário vê e faz | Usuario, Perfil, Sessao, ServicoAutenticacao |
| 22 | Desativar e reativar usuário (preserva histórico) | Usuario, OrdemServico |
| 23 | Relatório de faturamento por período, forma de pagamento e mecânico, com ticket médio | Pagamento, OrdemServico, Mecanico |
| 24 | Relatórios de OS por status, peças para repor, revisões vencidas e inadimplentes | Peca, Veiculo, Cliente, PagamentoBoleto |
| 25 | Histórico do veículo e histórico de eventos da OS | OrdemServico, EventoOS |
| 26 | Simular passagem de dias (demonstração) | Relogio |

### Sugestões do professor (implementadas)

| # | Funcionalidade | Classes envolvidas |
|---|---|---|
| 27 | **Reposição automática:** peça que chega ao estoque mínimo (ex.: parafuso de roda com menos de 10 unidades) vira pedido de compra sozinha, sem duplicar; também quando uma OS precisa de mais do que há em estoque | Peca, SolicitacaoCompra, StatusSolicitacao, ServicoCompras |
| 28 | Pedidos de compra: encomendar, ajustar quantidade, registrar chegada (dá entrada no estoque e libera OS em Aguardando peça) e cancelar | SolicitacaoCompra, Peca, OrdemServico |
| 29 | **Recomendação de serviços pelo histórico de outros clientes** ("quem fez X também fez Y"), mais alertas do veículo e retornos previstos, com botão para adicionar ao orçamento | ServicoRecomendacao, OrdemServico, Orcamento, Servico |
| 30 | **Aviso de troca de óleo** por km rodado ou por tempo, o que vencer primeiro, com intervalo por tipo de veículo e km estimada pela média de uso | Veiculo, TipoVeiculo, AlertaOleo, NivelAlerta, ServicoRelacionamento |
| 31 | **Reconexão com o cliente:** na entrega, agenda pós-venda em 7 dias e o retorno de cada serviço depois de X dias (alinhamento 180, freios 365…); mensagem pronta e link do WhatsApp; o contato se encerra sozinho quando o cliente volta | LembreteCliente, StatusLembrete, TipoLembrete, Servico, ServicoRelacionamento |
| 32 | Ajuste de inventário (contagem física) que reavalia a reposição | Peca, ServicoEstoque, ServicoCompras |

---

## 4. Perfis e permissões (autenticação e autorização)

Cada usuário tem um `Perfil` (enum) com o conjunto de permissões e o desconto máximo. O login confere se o usuário está ativo e se a senha confere; por decisão de escopo a senha não é criptografada (em produção usaríamos hash com sal, como BCrypt). Depois do login, cada método de serviço chama `Sessao.exigir(Permissao)`, e a interface esconde as opções que o perfil não pode usar.

| Permissão | Gerente | Atendente | Mecânico |
|---|:---:|:---:|:---:|
| Gerenciar usuários, estoque e catálogo | ✔ | | |
| Cadastrar clientes e veículos | ✔ | ✔ | |
| Abrir OS, aprovar orçamento, atribuir mecânico | ✔ | ✔ | |
| Elaborar orçamento (lançar itens) | ✔ | ✔ | ✔ |
| Iniciar e concluir execução | ✔ | | ✔ (só as próprias OS) |
| Registrar pagamento, entregar, cancelar, acionar garantia | ✔ | ✔ | |
| Relatórios operacionais | ✔ | ✔ | |
| Contatos com clientes (pós-venda, retorno, óleo) | ✔ | ✔ | |
| Pedidos de compra de peças | ✔ | | |
| Faturamento e simulação de data | ✔ | | |
| **Desconto máximo** | **15%** | **5%** | **0%** |

Além da permissão por perfil, há **autorização em nível de objeto**: `Usuario.podeOperar(os)` é sobrescrito em `Mecanico` para que ele só inicie ou conclua as OS atribuídas a ele.

---

## 5. Conceitos de POO aplicados

| Conceito | Onde |
|---|---|
| **Encapsulamento** | Todos os atributos são `private`. Coleções saem como `unmodifiableList`. Métodos que alteram estado sensível são de pacote (`Orcamento.emitir`, `Mecanico.assumirExecucao`, `Veiculo.registrarRevisao`): só a `OrdemServico`, que controla o status, consegue chamá-los. Setters validam os dados. |
| **Herança** | `Usuario` → Mecanico · `Pagamento` → Pix, Cartao, Boleto · `ItemOrcamento` → ItemServico, ItemPeca · `Entidade` → entidades persistidas · hierarquia de exceções. Só há subclasse onde há atributos ou comportamento próprios. |
| **Enum com atributos em vez de herança** | `TipoVeiculo` (fator de mão de obra, intervalos de revisão e óleo, garantia, pesado) e `Perfil` (permissões e desconto). Carro, moto e caminhão, e gerente e atendente, só diferem em valores, então não justificam subclasses. |
| **Polimorfismo 1 · Pagamento** | `calcularValorFinal()` (Pix −5%, cartão com juros a partir de 4x, boleto + taxa), `confirmaNoAto()`, `registrarCompensacao()`, `estaEmAtraso()`. Decide se o veículo pode ser liberado e se o cliente fica inadimplente. |
| **Polimorfismo 2 · Usuario/Mecanico** | `podeOperar(os)` devolve true em `Usuario` e é sobrescrito em `Mecanico`, que só opera as OS atribuídas a ele. |
| **Polimorfismo 3 · ItemOrcamento** | `recursoDisponivel()`, `consumirRecurso()`, `combinarCom()`. A peça baixa estoque e soma quantidade; o serviço não consome estoque e não pode ser duplicado. |
| **Classe abstrata e interface** | `Pagamento`, `ItemOrcamento`, `Entidade` · `Repositorio<T>` (genérica) |
| **Composição** | `OrdemServico` contém `Orcamento`, `EventoOS`, `Pagamento` e `Garantia`, que não existem fora dela. |
| **Estado dinâmico** | `OrdemServico` + `StatusOS` (seção 6), `SolicitacaoCompra` + `StatusSolicitacao` (aberta → encomendada → recebida) e `LembreteCliente` + `StatusLembrete` (pendente → contatado → cliente retornou) |
| **Exceções personalizadas** | 17 classes em `excecao/` (seção 9) |
| **Persistência** | `ArquivoDados` grava o `BancoDeDados` em arquivo a cada operação e o carrega ao iniciar (seção 10). |

---

## 6. Estado dinâmico: ciclo de vida da Ordem de Serviço

```mermaid
stateDiagram-v2
direction LR
[*] --> ABERTA : abrir OS
ABERTA --> ORCADA : emitir orçamento
ORCADA --> ABERTA : revisar orçamento
ORCADA --> APROVADA : cliente aprova (até 10 dias)
APROVADA --> EM_EXECUCAO : iniciar (com estoque)
APROVADA --> AGUARDANDO_PECA : iniciar (sem estoque)
AGUARDANDO_PECA --> EM_EXECUCAO : retomar após reposição
EM_EXECUCAO --> CONCLUIDA : concluir com laudo
CONCLUIDA --> ENTREGUE : pagamento confirmado
ABERTA --> CANCELADA
ORCADA --> CANCELADA : cliente recusa
APROVADA --> CANCELADA
AGUARDANDO_PECA --> CANCELADA
ENTREGUE --> [*]
CANCELADA --> [*]
```

As transições permitidas ficam em `StatusOS.getProximos()`. Toda mudança passa por `OrdemServico.validarTransicao()`, que lança `TransicaoInvalidaException` informando os próximos estados válidos. Exemplos: uma OS aberta não pode ir direto para aprovada (o orçamento precisa ser emitido), e uma OS em execução não pode ser cancelada. Cada transição gera um `EventoOS` com data, usuário e descrição.

---

## 7. Regras de negócio implementadas (31)

| # | Regra | Onde |
|---|---|---|
| RN01 | O orçamento vale **10 dias** a partir da emissão (CDC, art. 40, §1º); vencido, não pode ser aprovado e precisa ser revisado e reemitido. | `Orcamento.aprovar` → `OrcamentoExpiradoException` |
| RN02 | Orçamento emitido não aceita alterações; para mudar, é preciso revisá-lo (a OS volta para Aberta). | `Orcamento.verificarEditavel`, `OrdemServico.revisarOrcamento` |
| RN03 | O preço de cada item é congelado no lançamento: reajustes de peça ou serviço não alteram orçamentos já lançados. | `ItemOrcamento.valorUnitario`, `ItemPeca` |
| RN04 | Desconto limitado pelo perfil: Atendente até 5%, Gerente até 15%, Mecânico 0%. | `Orcamento.aplicarDesconto`, `Usuario.getDescontoMaximo` → `DescontoNaoAutorizadoException` |
| RN05 | Mão de obra = preço base × fator do tipo de veículo: carro 1,00, moto 0,80, caminhão 1,50. | `Veiculo.calcularMaoDeObra`, `TipoVeiculo` |
| RN06 | Toda mudança de status segue a máquina de estados; cancelamento só antes de a execução começar. | `StatusOS`, `OrdemServico.validarTransicao` → `TransicaoInvalidaException` |
| RN07 | Um veículo só pode ter uma OS ativa por vez. | `ServicoOrdemServico.verificarSemOSAtiva` → `VeiculoComOSAtivaException` |
| RN08 | Caminhão só pode ser atendido por mecânico habilitado para pesados, e cada serviço exige a especialidade correspondente. | `Mecanico.verificarQualificacao` → `MecanicoIndisponivelException` |
| RN09 | Cada mecânico tem um limite de OS em execução simultânea. | `Mecanico.assumirExecucao` → `MecanicoIndisponivelException` |
| RN10 | A execução só começa com mecânico atribuído. As peças são baixadas no modo tudo ou nada: se faltar alguma, nada é baixado e a OS vai para Aguardando peça. | `OrdemServico.iniciarExecucao` |
| RN11 | Ao repor estoque, o sistema lista as OS em Aguardando peça que já podem ser retomadas. | `ServicoEstoque.reporEstoque` |
| RN12 | Mecânico só inicia e conclui as OS atribuídas a ele. | `Mecanico.podeOperar` → `AcessoNegadoException` |
| RN13 | Pix tem 5% de desconto e é confirmado na hora. Cartão: até 3x sem juros, de 4x a 12x com 2,49% a.m., parcela mínima de R$ 50,00. Boleto: taxa de R$ 3,50, vencimento em 3 dias, confirmado só após a compensação. | `PagamentoPix`, `PagamentoCartao`, `PagamentoBoleto` |
| RN14 | O veículo só é entregue com pagamento confirmado (OS de garantia sem valor dispensa pagamento). | `OrdemServico.entregar` → `PagamentoPendenteException` |
| RN15 | Boleto vencido e não compensado torna o cliente inadimplente, e ele não pode abrir nova OS. | `PagamentoBoleto.estaEmAtraso`, `ServicoPagamento.verificarAdimplencia` → `ClienteInadimplenteException` |
| RN16 | A entrega gera garantia de 90 dias (CDC, art. 26, II) ou de uma quilometragem que depende do tipo (carro 5.000, moto 3.000, caminhão 10.000 km), o que ocorrer primeiro. | `Garantia`, `Veiculo.getKmCoberturaGarantia` → `GarantiaExpiradaException` |
| RN17 | Na OS de garantia, itens que constavam na OS original saem a custo zero; itens novos são cobrados. | `OrdemServico.aplicarCoberturaDeGarantia` |
| RN18 | O hodômetro nunca regride: a km informada na abertura não pode ser menor que a registrada. | `Veiculo.atualizarQuilometragem` |
| RN19 | Concluir uma OS com serviço de revisão zera o contador. Veículos que passaram do intervalo (carro 10.000, moto 6.000, caminhão 20.000 km) entram no relatório de revisão vencida e geram aviso na abertura da OS. | `Veiculo.isRevisaoVencida`, `OrdemServico.concluir` |
| RN20 | Peça no estoque mínimo ou abaixo entra no relatório de reposição, com sugestão de compra. | `Peca.atingiuEstoqueMinimo`, `Peca.getSugestaoCompra` |
| RN21 | Só entra quem está ativo e informa a senha correta; usuário desativado não acessa nem mantém sessão aberta. | `Usuario.autenticar`, `ServicoAutenticacao.assumir` → `AutenticacaoException` |
| RN22 | Integridade nas remoções: cliente com veículos ou histórico, veículo com histórico, peça ou serviço em OS ativa e mecânico com histórico não são apagados (o usuário pode ser desativado). Ninguém remove a si mesmo nem o último gerente ativo. | Serviços → `RegistroVinculadoException` |
| RN23 | Veículo com OS ativa não pode ser transferido para outro cliente. | `ServicoCliente.transferirVeiculo` |
| RN24 | A mesma peça lançada de novo soma a quantidade; o mesmo serviço duplicado é recusado. | `ItemOrcamento.combinarCom` |
| RN25 | **Reposição automática:** quando o estoque chega ao mínimo, ou quando as OS em Aguardando peça precisam de mais do que há, o sistema cria um pedido de compra. A quantidade repõe até o dobro do mínimo mais a demanda: `máx(mínimo, 2 × mínimo − estoque + demanda)`. | `Peca.calcularQuantidadeAEncomendar`, `ServicoCompras.verificarReposicao` |
| RN26 | Uma peça tem no máximo um pedido em andamento (sem duplicar, nem manual). Pedido cancelado não é recriado enquanto o estoque não cair abaixo do nível em que foi criado. Pedido só é recebido depois de encomendado; ao receber, o estoque sobe e as OS que aguardavam a peça são listadas. | `SolicitacaoCompra`, `StatusSolicitacao`, `ServicoCompras` |
| RN27 | **Troca de óleo** vence pelo que ocorrer primeiro: km rodada ou tempo desde a última troca (carro 10.000 km/12 meses, moto 3.000 km/6 meses, caminhão 20.000 km/6 meses). A partir de 80% do intervalo o aviso fica *Próxima*; a 100%, *Vencida*. A km de hoje é estimada pela média diária entre as visitas do veículo. | `Veiculo.avaliarTrocaOleo`, `AlertaOleo`, `ServicoRelacionamento.estimarKmAtual` |
| RN28 | Concluir uma OS com serviço de troca de óleo registra a troca no veículo (data e km); trocas feitas fora podem ser informadas no cadastro. | `OrdemServico.concluir`, `Veiculo.registrarTrocaOleo`, `ServicoCliente.informarTrocaOleo` |
| RN29 | **Recomendação por histórico:** um serviço Y é sugerido para quem tem X no orçamento quando X e Y apareceram juntos em pelo menos 2 atendimentos (suporte) e em pelo menos 30% dos atendimentos com X (confiança). Antes vêm os alertas do próprio veículo (revisão e óleo) e os retornos previstos para os próximos 30 dias. O que já está no orçamento nunca é sugerido. | `ServicoRecomendacao` |
| RN30 | **Reconexão com o cliente:** a entrega agenda um contato de pós-venda para 7 dias depois e um contato de retorno para cada prazo definido no serviço (ex.: alinhamento em 180 dias). OS de garantia gera só o pós-venda. O aviso de óleo próximo ou vencido gera um contato de troca de óleo, sem duplicar. | `LembreteCliente.gerarAposEntrega`, `LembreteCliente.trocaDeOleo`, `Servico.definirRetorno` |
| RN31 | O contato segue estados (pendente → contatado → cliente retornou, ou descartado). Quando o cliente volta e faz o serviço lembrado, o contato é encerrado sozinho e entra na taxa de retorno. Só atendente e gerente registram contatos. | `StatusLembrete`, `LembreteCliente.eAtendidoPor`, `ServicoRelacionamento.registrarEntrega` |

Validações de formato (CPF com dígitos verificadores, placa antiga ou Mercosul, telefone, e-mail) existem em `util/Validacao`, mas **não** são contadas como regras de negócio.

---

## 8. Regras identificadas e não implementadas

1. **Taxa de permanência no pátio:** cobrar diária quando o veículo concluído não é retirado em até 5 dias.
2. **Orçamento complementar:** um defeito descoberto durante a execução gera um adicional que exige nova aprovação do cliente, sem perder o que já foi feito.
3. **Agendamento com capacidade de boxes:** limitar as entradas do dia ao número de elevadores e boxes livres.
4. **Comissão do mecânico:** percentual da mão de obra das OS entregues, calculado no fechamento do mês.
5. **Sinal para orçamentos altos:** exigir 30% de entrada antes de iniciar orçamentos acima de R$ 2.000.
6. **Troca da forma de pagamento:** cancelar um boleto pendente e pagar via Pix ou cartão.
7. **Multa e juros por atraso de boleto:** 2% de multa e 1% ao mês pro rata.
8. **Peça trazida pelo cliente:** cobrar só a mão de obra e excluir a peça da garantia.
9. **Recall:** avisar os clientes cujos veículos sejam de modelo e ano afetados.
10. **Horas reais × estimadas:** medir a produtividade comparando o tempo gasto com o padrão do catálogo.
11. **Envio do pedido ao fornecedor** por e-mail ou integração (hoje o pedido é gerado e acompanhado dentro do sistema, e a encomenda é registrada manualmente).
13. **Envio automático das mensagens** ao cliente (hoje o sistema monta o texto e abre o WhatsApp; quem envia é o atendente).
12. **Desconto de fidelidade** para clientes com mais de 5 OS no ano.

---

## 9. Exceções personalizadas

Todas herdam de `AutoServiceException`, que estende `RuntimeException`. O tratamento fica concentrado na camada web (`ApiAutoService`): cada grupo de exceção vira um código HTTP (400, 401, 403, 404, 422, 500) e a interface mostra a mensagem com o nome da exceção.

```
AutoServiceException
├── DadoInvalidoException            formato ou valor inválido (CPF, placa, quantidade, km menor que a atual)
├── AcessoNegadoException            perfil sem permissão / OS de outro mecânico
├── AutenticacaoException            senha incorreta ou usuário desativado
├── RegistroNaoEncontradoException   ID inexistente
├── PersistenciaException            falha ao ler ou gravar o arquivo
└── RegraNegocioException
    ├── TransicaoInvalidaException       mudança de status proibida pela máquina de estados
    ├── OrcamentoExpiradoException       aprovação após 10 dias
    ├── EstoqueInsuficienteException     peça sem estoque ao retomar a execução
    ├── MecanicoIndisponivelException    sem especialidade, sem habilitação ou no limite de OS
    ├── DescontoNaoAutorizadoException   desconto acima do limite do perfil
    ├── PagamentoPendenteException       entrega sem pagamento confirmado
    ├── GarantiaExpiradaException        prazo ou km da garantia ultrapassados
    ├── ClienteInadimplenteException     boleto vencido em aberto
    ├── VeiculoComOSAtivaException       segunda OS ativa para o mesmo veículo
    └── RegistroVinculadoException       remoção que quebraria vínculos
```

**Por que exceções não verificadas?** Uma regra violada é sempre tratada do mesmo jeito (mostrar a mensagem e voltar ao menu). Exceções verificadas obrigariam cada método do domínio e dos serviços a declarar `throws` sem ganho real. A hierarquia ainda permite tratar casos específicos quando necessário.

---

## 10. Persistência em arquivo

- Todos os repositórios ficam dentro de um único `BancoDeDados` serializável, gravado em `dados/autoservice.dat` ao fim de **toda** operação que altera dados e carregado quando o sistema inicia.
- Gravar tudo em um só objeto preserva as **referências**: depois de recarregar, a OS aponta para o mesmo objeto `Veiculo` que está no repositório, e não para uma cópia.
- **Gravação segura:** escreve em `autoservice.dat.tmp`, copia a versão anterior para `.bak` e só então substitui o arquivo principal com `ATOMIC_MOVE`. Se o arquivo principal estiver ilegível, o sistema recupera o `.bak` e avisa.

---

## 11. Situações que podem impactar a aplicação

Cada situação segue a lógica **situação → problema → impacto → mitigação** e está ligada a classes do código.

### 1. Dois mecânicos disputam a última unidade de uma peça

- **Situação:** Rita e João iniciam, quase ao mesmo tempo, duas OS que usam o último Kit de correia dentada em estoque.
- **Problema:** `OrdemServico.iniciarExecucao()` primeiro consulta `ItemPeca.recursoDisponivel()` (que chama `Peca.temDisponivel`) e só depois chama `consumirRecurso()` (`Peca.baixarEstoque`). Entre a verificação e a baixa, a segunda execução também passa na verificação.
- **Impacto:** uma das OS começa sem a peça. O veículo fica desmontado no elevador, ocupando a vaga, e o prazo prometido ao cliente estoura.
- **Mitigação:** tornar verificação e baixa atômicas com um método `Peca.reservar(qtd)` sincronizado ou com controle de versão (lock otimista), que lança `EstoqueInsuficienteException` na segunda chamada; essa OS vai para `AGUARDANDO_PECA`. Hoje a interface web atende uma requisição por vez (o `ServidorWeb` usa um executor de uma única thread), então o risco não se materializa; é o primeiro ponto a tratar se o servidor passar a atender requisições em paralelo.
- **Classes:** `OrdemServico`, `ItemPeca`, `Peca`.

### 2. O preço da peça muda depois que o orçamento foi emitido

- **Situação:** o fornecedor reajusta o kit de correia de R$ 349 para R$ 420 entre a emissão do orçamento (dia 1) e a aprovação do cliente (dia 5).
- **Problema:** se `ItemPeca` calculasse o subtotal lendo `Peca.getPrecoUnitario()` na hora, o total aprovado mudaria sem o cliente saber.
- **Impacto:** cobrança acima do orçado, contrariando o CDC (o orçamento obriga a oficina durante a validade), e reclamação do cliente.
- **Mitigação (implementada):** `ItemOrcamento` congela `valorUnitario` no lançamento, o `Orcamento` emitido não aceita alterações e, passados 10 dias, `OrcamentoExpiradoException` obriga a revisar e reemitir já com o preço novo.
- **Classes:** `ItemOrcamento`, `ItemPeca`, `Orcamento`, `Peca`.

### 3. Boleto nunca pago e veículo parado no pátio

- **Situação:** o cliente escolhe boleto, o serviço é concluído e o boleto vence sem pagamento.
- **Problema:** o `PagamentoBoleto` fica `PENDENTE` indefinidamente. A `OrdemServico` permanece `CONCLUIDA` e `entregar()` lança `PagamentoPendenteException`, então o veículo não sai.
- **Impacto:** pátio ocupado, responsabilidade pela guarda do veículo e receita não realizada.
- **Mitigação:** (implementada) `estaEmAtraso()` marca a inadimplência, `ServicoPagamento.verificarAdimplencia` bloqueia novas OS do cliente e o relatório de inadimplentes apoia a cobrança; (não implementada) taxa de permanência diária e troca da forma de pagamento (regras 1 e 6 da seção 8).
- **Classes:** `PagamentoBoleto`, `OrdemServico`, `ServicoPagamento`, `Cliente`.

### 4. Quilometragem digitada errada na abertura da OS

- **Situação:** o atendente digita 1.824.000 km em vez de 182.400 km ao abrir a OS do caminhão.
- **Problema:** como `Veiculo.atualizarQuilometragem()` impede que o hodômetro regrida, o erro fica permanente: a próxima OS com a km correta é recusada (`DadoInvalidoException`), `Garantia.kmLimite` é calculado a partir do valor errado e `isRevisaoVencida()` passa a apontar revisão vencida.
- **Impacto:** garantia com limite incorreto, alertas falsos de revisão e OS bloqueadas até alguém corrigir a base.
- **Mitigação (não implementada):** pedir confirmação quando o salto desde a última OS for muito maior que o esperado (por exemplo, mais de 50.000 km) e permitir que o gerente corrija a km com registro no histórico (`EventoOS`).
- **Classes:** `Veiculo`, `OrdemServico`, `Garantia`.

### 5. Queda de energia durante a gravação do arquivo

- **Situação:** a luz cai enquanto `ArquivoDados.salvar()` grava a base logo após a entrega de um veículo.
- **Problema:** se a gravação fosse feita direto no arquivo principal, ele ficaria pela metade, e no próximo início o `ObjectInputStream` lançaria exceção ao carregar.
- **Impacto:** perda de toda a base (clientes, OS, garantias e histórico) e oficina parada.
- **Mitigação (implementada):** a gravação vai para `autoservice.dat.tmp`, a versão anterior é copiada para `.bak` e só então o arquivo principal é substituído com `Files.move(..., ATOMIC_MOVE)`. Se o principal estiver ilegível, `carregar()` recupera o `.bak` e avisa; se os dois falharem, `App` oferece mover o arquivo danificado e começar uma base nova.
- **Classes:** `ArquivoDados`, `BancoDeDados`, `App`.

---

## 12. Diagramas de classes (UML)

Fontes em `docs/uml/*.mmd`, com versões em `.svg` e `.png` na mesma pasta. A versão **interativa** (`docs/diagrama-interativo.html`, ou o menu *Diagrama de classes* com o sistema rodando) explica cada bloco ao clicar. O relatório [`docs/RELATORIO-DIAGRAMA.md`](docs/RELATORIO-DIAGRAMA.md) traz as mesmas explicações e as perguntas prováveis.

### 12.0 Visão geral das relações e multiplicidades

![Relações do domínio](docs/uml/relacoes.png)

### 12.1 Domínio completo (todas as classes de modelo, com atributos, métodos, relações e multiplicidades)

![Diagrama de domínio](docs/uml/dominio.png)

<details>
<summary>Código Mermaid do diagrama de domínio</summary>

Ver [`docs/uml/dominio.mmd`](docs/uml/dominio.mmd).

</details>

### 12.2 Arquitetura (interface, serviços, segurança, repositórios e persistência)

![Diagrama de arquitetura](docs/uml/arquitetura.png)

### 12.3 Hierarquia de exceções

![Diagrama de exceções](docs/uml/excecoes.png)

---

## 13. Decisões de projeto

| Decisão | Justificativa |
|---|---|
| Regras no **modelo**, não nos serviços | A `OrdemServico` protege as próprias invariantes: nenhum serviço consegue, por exemplo, emitir um orçamento sem passar pela validação de status. |
| Máquina de estados em `enum` (`StatusOS.getProximos`) | As transições ficam em um só lugar, legíveis e fáceis de testar. Como os estados não têm comportamento próprio além das transições, o padrão State (uma classe por estado) seria peso extra. |
| `BigDecimal` para dinheiro | Evita erros de arredondamento de `double` (0,1 + 0,2 ≠ 0,3). |
| Itens com **dados congelados** (`ItemServico` copia código, descrição e especialidade) | O histórico da OS continua correto mesmo que o catálogo mude ou um serviço seja removido. |
| `Repositorio<T>` genérico com interface | Os serviços dependem da interface. Trocar para banco de dados exige só uma nova implementação. |
| Serialização em vez de CSV | Preserva o grafo de objetos e as referências entre eles sem escrever conversores para cada uma das classes. |
| `Relogio` como fonte única de data | Permite demonstrar regras de prazo (orçamento, boleto, garantia) sem mudar o relógio do computador. |
| Exceções não verificadas | Ver seção 9. |
| Interface web com o `HttpServer` do JDK e JavaScript puro | Nenhuma dependência para instalar: basta o JDK. A API só converte HTTP/JSON em chamadas de serviço; nenhuma regra fica no navegador. |
| `TipoVeiculo` e `Perfil` como enums com atributos | Quando as variações são só de valores, uma tabela em enum é mais simples e segura que subclasses vazias. Herança ficou onde o comportamento muda (Pagamento, ItemOrcamento, Mecanico). |
| Recomendação por regras de associação (suporte e confiança) | É explicável na tela ("6 de 7 atendimentos com troca de pastilha também trocaram o fluido") e funciona com pouco histórico. |
| Contato com o cliente como entidade com estado | Permite saber quem já foi avisado, quem voltou e medir a taxa de retorno, em vez de só listar datas. |

---

## 14. Organização do grupo

Divisão sugerida (ajustem conforme o que cada um fez):

| Integrante | Responsabilidades |
|---|---|
| Danilo Souza Almeida | Ordem de serviço, orçamento, máquina de estados e mecânicos |
| Davi Alves do Nascimento | Pagamentos, garantia, relatórios e faturamento |
| Artur Medeiros Cunha Maciel Dantas | Usuários, autenticação, permissões, persistência e verificações automáticas |
| Eduardo Queiroz Cavalcanti Gomes | Estoque, reposição automática (pedidos de compra) e recomendação por histórico |
| Mailson Pessoa de Oliveira Filho | Troca de óleo, reconexão com o cliente e interface web |

**Fluxo Git sugerido:** branch `main` protegida; uma branch por funcionalidade (`feature/pagamentos`, `feature/garantia`...); pull request revisado por outro integrante antes do merge; commits pequenos e descritivos.
