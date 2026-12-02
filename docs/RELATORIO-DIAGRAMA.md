# Diagrama de classes: explicações e perguntas prováveis

Material de estudo para a apresentação. Para cada bloco do diagrama: o que é, por que foi modelado assim, as regras que ele implementa e as perguntas que o professor pode fazer.

A versão interativa está em `docs/diagrama-interativo.html` e, com o sistema rodando, em **http://localhost:8080/diagrama.html**. Clique num bloco para ver a explicação.

## 1. O que mudou na modelagem

| Antes | Agora | Por quê |
|---|---|---|
| `Veiculo` abstrata com `Carro`, `Moto` e `Caminhao` | `Veiculo` concreta + enum `TipoVeiculo` | As subclasses só tinham números diferentes (fator, intervalos, garantia). Herança para guardar constantes não se justifica. |
| `Usuario` abstrata com `Gerente`, `Atendente` e `Mecanico` | `Usuario` concreta + enum `Perfil`; só `Mecanico` é subclasse | Gerente e atendente só diferiam em permissões e desconto. O mecânico tem dados e regras próprios. |
| Senha com hash SHA-256 + sal, bloqueio após 3 erros | Senha simples e usuário ativo/desativado | Simplificação pedida para o escopo da disciplina. |
| `Gerente.metaMensal` | removido | Atributo isolado, sem regra de negócio relevante. |
| Interface de terminal (`ui/`) | removida | A demonstração é feita pela interface web, que usa os mesmos serviços. |

O polimorfismo continua onde o comportamento muda de verdade: **Pagamento** (Pix, Cartão, Boleto), **ItemOrcamento** (ItemServico, ItemPeca) e **Usuario/Mecanico** (`podeOperar`).

## 2. Perguntas gerais

**1. Por que vocês tiraram as subclasses Carro, Moto e Caminhao?**

Porque elas só guardavam números diferentes (fator, intervalos, garantia) e um ou dois atributos sem uso nas regras. Trocamos por um enum TipoVeiculo com esses parâmetros. O comportamento (calcular mão de obra, avaliar óleo) fica escrito uma vez em Veiculo.

**2. E por que Usuario deixou de ser abstrata?**

Gerente e atendente não tinham nada próprio: só permissões e desconto. Isso foi para o enum Perfil. Mantivemos só Mecanico como subclasse, porque ele tem dados e regras exclusivas.

**3. Onde está o polimorfismo do sistema?**

Em três lugares: Pagamento (Pix, Cartão e Boleto calculam o valor final e confirmam de formas diferentes), ItemOrcamento (peça consulta e baixa estoque e soma quantidades; serviço não consome nada e recusa duplicata) e Usuario/Mecanico (podeOperar restringe o mecânico às próprias OS).

**4. Qual a diferença entre usar herança e usar enum com atributos?**

Herança é para quando o comportamento muda. Quando só os valores mudam, um enum com atributos é mais simples, não cria classes vazias e mantém todos os parâmetros numa tabela.

**5. Qual classe tem estado dinâmico?**

OrdemServico, com o enum StatusOS. SolicitacaoCompra e LembreteCliente também têm estados próprios. Toda mudança valida a transição e lança TransicaoInvalidaException se for proibida.

**6. O que significam o losango cheio e a seta vazada?**

Losango cheio é composição: a parte só existe dentro do todo (Orcamento, Pagamento, Garantia e EventoOS dentro da OS). Triângulo vazado é herança. Seta simples é associação navegável, e tracejada é dependência (usa ou cria).

**7. Como funcionam as multiplicidades principais?**

Um Cliente tem 0..* Veiculos; uma OS atende 1 Veiculo; uma OS tem 0..1 Mecanico (antes de atribuir não tem); um Orcamento tem 0..* itens; uma OS tem 1..* eventos de histórico.

**8. Como é feita a autenticação e a autorização?**

Login confere usuário ativo e senha. Depois, cada serviço chama Sessao.exigir(Permissao), que consulta as permissões do Perfil do usuário. A interface também esconde o que o perfil não pode fazer, mas quem garante é o servidor.

**9. Por que a senha não é criptografada?**

Simplificamos por orientação do professor, já que o foco é modelagem. Em produção guardaríamos só o hash com sal, com BCrypt ou Argon2.

**10. Como os dados são salvos?**

O BancoDeDados inteiro é serializado num arquivo. A gravação é atômica: escreve num .tmp, guarda o anterior em .bak e só então troca. Na inicialização o arquivo é carregado.

**11. Por que exceções personalizadas?**

Cada regra violada tem um nome que explica o problema (ex.: DescontoNaoAutorizadoException). Elas herdam de AutoServiceException, e a camada web converte cada grupo num código HTTP.

**12. Por que um Repositorio genérico com interface?**

Os serviços dependem da interface Repositorio<T>. Para trocar arquivo por banco de dados, basta outra implementação, sem mexer nas regras.

**13. Como funciona a recomendação de serviços?**

Olha os atendimentos anteriores e conta quantas vezes dois serviços aparecem juntos. Recomenda Y para quem tem X se isso aconteceu em pelo menos 2 atendimentos e em pelo menos 30% dos que têm X.

**14. Como funciona a reposição automática?**

Quando a execução baixa peças e uma chega ao estoque mínimo, o sistema cria um pedido de compra com a quantidade calculada pela Peca, sem duplicar pedidos abertos.

**15. Como funciona o aviso de troca de óleo?**

Compara km estimada e tempo desde a última troca com os intervalos do tipo do veículo. Usa o que vencer primeiro: 80% vira Próxima e 100% vira Vencida, e isso gera um contato com o cliente.

**16. Por que Orcamento, Pagamento e Garantia não herdam de Entidade?**

Porque não têm repositório nem vida própria: são partes da OrdemServico (composição) e são salvos junto com ela.

## 3. Bloco a bloco (domínio)

### Base

#### Entidade  ·  _Classe abstrata_

**O que é.** Base de tudo o que é guardado em repositório: Usuario, Cliente, Veiculo, Peca, Servico, OrdemServico, SolicitacaoCompra e LembreteCliente. Tem só o id e os métodos para lê-lo e atribuí-lo.

**Por que assim.** Evita repetir o id em oito classes e permite um repositório genérico (Repositorio<T extends Entidade>) que gera o id sequencial sem conhecer o tipo concreto. É abstrata porque não existe uma 'entidade' solta no negócio.

**Regras:** O id só é atribuído uma vez, pelo repositório, no primeiro salvamento.

- **P:** Por que Entidade é abstrata se não tem método abstrato?
  **R:** Porque ela não representa nada do negócio sozinha. Abstrata impede instanciar 'uma entidade' e deixa claro que é só a base comum de identidade.
- **P:** Por que nem todas as classes herdam de Entidade?
  **R:** Só herda quem tem repositório próprio. Orcamento, EventoOS, Pagamento e Garantia vivem dentro da OrdemServico (composição) e não precisam de id próprio.

### Acesso

#### Usuario  ·  _Classe_

**O que é.** Pessoa que usa o sistema: nome, login, senha, perfil e se está ativa. Autentica, diz se tem uma permissão e qual desconto pode conceder.

**Por que assim.** Gerente e atendente só diferem no conjunto de permissões e no desconto máximo. Isso é dado, não comportamento, então fica no enum Perfil e Usuario é uma classe concreta. Antes havia subclasses Gerente e Atendente quase vazias, o que não se justificava.

**Regras:** Só entra quem está ativo e informa a senha correta (AutenticacaoException). · Login único, de 3 a 20 caracteres; senha com no mínimo 6. · Usuário com histórico em OS é desativado, não apagado. · Ninguém desativa a si mesmo nem o último gerente ativo.

- **P:** Por que Usuario não é mais abstrata?
  **R:** Porque gerente e atendente não têm atributo nem regra própria: mudam só permissões e desconto, que estão no enum Perfil. Criar subclasses vazias seria herança sem motivo.
- **P:** Como funciona a autorização?
  **R:** Cada método de serviço chama Sessao.exigir(Permissao). A sessão pergunta ao usuário logado possuiPermissao(p), que consulta o conjunto de permissões do Perfil. Sem permissão, lança AcessoNegadoException.
- **P:** Por que a senha não tem hash?
  **R:** Simplificamos para o escopo da disciplina, conforme orientação. Em produção, guardaríamos só o hash com sal (ex.: BCrypt) e nunca a senha em texto.

#### Mecanico  ·  _Classe (subclasse de Usuario)_

**O que é.** Usuário com perfil Mecânico e dados próprios: especialidades, habilitação para veículos pesados, quantas OS pode executar ao mesmo tempo e quantas está executando.

**Por que assim.** É a única especialização que se justifica: tem atributos e regras que os outros perfis não têm. Também sobrescreve podeOperar(os), que é polimorfismo real: o mecânico só opera as OS atribuídas a ele.

**Regras:** Caminhão exige mecânico habilitado para pesados (RN08). · Cada serviço exige a especialidade correspondente (RN08). · Limite de OS em execução simultânea (RN09). · Só inicia e conclui OS atribuídas a ele (RN12).

- **P:** Por que Mecanico continua sendo subclasse?
  **R:** Porque tem estado e comportamento próprios: especialidades, habilitação, capacidade e a regra de só operar as próprias OS. Isso não cabe num enum.
- **P:** Onde está o polimorfismo aqui?
  **R:** podeOperar(OrdemServico) devolve true em Usuario e é sobrescrito em Mecanico. O serviço chama usuario.podeOperar(os) sem saber qual é o tipo.

#### Perfil  ·  _Enum_

**O que é.** Gerente, Atendente e Mecânico. Cada constante guarda o conjunto de permissões e o desconto máximo do perfil.

**Por que assim.** É controle de acesso baseado em papéis (RBAC). Os perfis só diferem em dados, então um enum com atributos é mais simples e seguro que uma hierarquia de classes. Para mudar o que um perfil pode fazer, altera-se uma linha.

**Regras:** Desconto máximo: Gerente 15%, Atendente 5%, Mecânico 0% (RN04).

- **P:** Por que enum e não classe?
  **R:** O conjunto de perfis é fixo e cada um é só uma combinação de permissões e desconto. Enum garante que só existem esses três e deixa tudo num lugar.

#### Permissao  ·  _Enum_

**O que é.** Lista do que pode ser feito no sistema: gerenciar usuários, clientes, estoque, catálogo, abrir OS, aprovar, executar, registrar pagamento, ver relatórios etc.

**Por que assim.** Os serviços pedem permissões, não perfis. Assim o código não tem 'if (perfil == GERENTE)': trocar o que um perfil faz não mexe nos serviços.

**Regras:** Cada operação de serviço exige uma permissão (Sessao.exigir).

- **P:** Por que separar Permissao de Perfil?
  **R:** Porque o serviço pergunta 'pode fazer X?', e não 'é gerente?'. Isso desacopla as regras de acesso das regras de negócio.

#### Especialidade  ·  _Enum_

**O que é.** Áreas técnicas: geral, motor, elétrica, suspensão e freios, funilaria e pintura.

**Por que assim.** Liga o catálogo de serviços aos mecânicos: cada Servico exige uma especialidade e cada Mecanico tem um conjunto delas.

**Regras:** O mecânico atribuído precisa ter todas as especialidades exigidas pelos serviços da OS (RN08).

### Clientes e veículos

#### Cliente  ·  _Classe_

**O que é.** Dono dos veículos: nome, CPF, telefone, e-mail e a lista de veículos.

**Por que assim.** O cliente agrega os veículos (1 para 0..*). O CPF é validado com dígitos verificadores e é único.

**Regras:** CPF único e válido. · Cliente com veículos ou com histórico de OS não é removido (RN22). · Boleto vencido torna o cliente inadimplente e bloqueia nova OS (RN15).

- **P:** Por que a OS guarda o cliente se o veículo já tem dono?
  **R:** Porque o veículo pode ser transferido. A OS registra quem era o cliente na abertura, para o histórico não mudar.

#### Veiculo  ·  _Classe_

**O que é.** Veículo atendido: placa, marca, modelo, ano, quilometragem, última revisão e última troca de óleo. Calcula mão de obra, avalia a troca de óleo e diz se a revisão venceu.

**Por que assim.** Carro, moto e caminhão tinham subclasses com quase nada dentro (portas, cilindradas, eixos). Como só os parâmetros mudam, eles foram para o enum TipoVeiculo e Veiculo virou uma classe concreta. O algoritmo (alerta de óleo, mão de obra) fica escrito uma vez só.

**Regras:** Mão de obra = preço base × fator do tipo (RN05). · O hodômetro nunca regride (RN18). · Troca de óleo vence por km ou por tempo, o que vier primeiro; 80% = próxima, 100% = vencida (RN27). · Placa única (antiga ou Mercosul).

- **P:** Por que tiraram Carro, Moto e Caminhao?
  **R:** Porque as subclasses não tinham comportamento próprio, só números diferentes. Herança para guardar constantes é exagero; um enum com atributos resolve com menos código e sem perder nada.
- **P:** Se precisarmos de um atributo só de caminhão, o que fazer?
  **R:** Se surgir comportamento realmente específico (ex.: tacógrafo com inspeção própria), aí uma subclasse volta a fazer sentido. Hoje não há.

#### TipoVeiculo  ·  _Enum_

**O que é.** Carro, Moto e Caminhão, cada um com: fator de mão de obra, intervalo de revisão, km de garantia, intervalo de troca de óleo (km e meses) e se exige mecânico de pesados.

**Por que assim.** Concentra numa tabela tudo o que diferencia os tipos. Carro: fator 1,00, revisão 10.000 km, óleo 10.000 km/12 meses. Moto: 0,80, 6.000 km, 3.000 km/6 meses. Caminhão: 1,50, 20.000 km, 20.000 km/6 meses e exige mecânico de pesados.

**Regras:** Garantia por km: carro 5.000, moto 3.000, caminhão 10.000 (RN16).

- **P:** Isso ainda é polimorfismo?
  **R:** Não é polimorfismo por herança: é parametrização. O polimorfismo do sistema está em Pagamento, ItemOrcamento e Mecanico, onde o comportamento muda de fato.

#### AlertaOleo  ·  _Record_

**O que é.** Resultado da avaliação da troca de óleo: nível, km e dias desde a troca, percentuais de km e de tempo, vencimento e motivo.

**Por que assim.** É um valor calculado e imutável, sem identidade: record do Java é o tipo certo (gera construtor, getters, equals e hashCode).

**Regras:** Usa o maior percentual entre km e tempo para definir o nível.

- **P:** Por que record?
  **R:** Porque é só um retrato do momento, que não muda nem é salvo. Record deixa isso explícito e evita código repetitivo.

#### NivelAlerta  ·  _Enum_

**O que é.** Em dia, Próxima, Vencida ou Sem registro.

**Por que assim.** Nomeia os níveis do aviso de óleo para a interface e para gerar contatos.

### Ordem de serviço

#### OrdemServico  ·  _Classe_

**O que é.** Centro do sistema: o atendimento de um veículo, do relato do problema à entrega. Guarda status, quilometragem de entrada, datas, mecânico, orçamento, histórico, pagamento e garantia.

**Por que assim.** Concentra as transições de estado. Cada ação (emitir, aprovar, iniciar, concluir, pagar, entregar, cancelar) valida a transição antes de mudar o status e registra um EventoOS. Orcamento, EventoOS, Pagamento e Garantia são composições: só existem dentro da OS.

**Regras:** Segue a máquina de estados; não pula etapas (RN06). · Um veículo tem no máximo uma OS ativa (RN07). · Execução só com mecânico atribuído; peças baixadas no modo tudo ou nada (RN10). · Só entrega com pagamento confirmado (RN14). · Entrega gera garantia de 90 dias ou km do tipo (RN16).

- **P:** Qual é o estado dinâmico do sistema?
  **R:** O status da OrdemServico. O enum StatusOS diz para onde cada status pode ir e validarTransicao lança TransicaoInvalidaException se a mudança não for permitida.
- **P:** Por que composição com Orcamento e Pagamento?
  **R:** Porque eles não existem sem a OS: são criados por ela e somem com ela. Por isso o losango cheio.
- **P:** O que é a auto-associação 'origem da garantia'?
  **R:** Uma OS de garantia aponta para a OS original. Assim o sistema sabe quais itens já foram pagos e saem a custo zero (RN17).

#### StatusOS  ·  _Enum_

**O que é.** Aberta, Orçada, Aprovada, Aguardando peça, Em execução, Concluída, Entregue e Cancelada.

**Por que assim.** Cada constante conhece os próximos estados permitidos (getProximos, podeIrPara). A regra de transição fica num só lugar.

**Regras:** Aberta não vai direto para Aprovada; cancelamento só antes da execução (RN06).

- **P:** Por que a regra de transição fica no enum?
  **R:** Porque é a definição do próprio estado. A OS só pergunta status.podeIrPara(destino) e não precisa de um switch gigante.

#### Orcamento  ·  _Classe_

**O que é.** Itens (serviços e peças), desconto, data de emissão e de aprovação. Calcula subtotal e total.

**Por que assim.** Separar o orçamento da OS deixa a OS cuidar do fluxo e o orçamento cuidar de valores e validade.

**Regras:** Validade de 10 dias após a emissão (RN01). · Emitido não aceita alteração sem revisão (RN02). · Desconto limitado pelo perfil (RN04). · Mesma peça soma quantidade; mesmo serviço é recusado (RN24).

- **P:** Por que o desconto recebe o Usuario?
  **R:** Porque o limite depende de quem autoriza. O orçamento compara com usuario.getDescontoMaximo() e lança DescontoNaoAutorizadoException.

#### ItemOrcamento  ·  _Classe abstrata_

**O que é.** Linha do orçamento: quantidade, valor unitário congelado e se está coberta por garantia. Calcula o subtotal.

**Por que assim.** Serviço e peça compartilham quantidade, preço e subtotal, mas diferem em disponibilidade, consumo e em como se combinam. Por isso são subclasses com métodos abstratos: polimorfismo de verdade.

**Regras:** Preço congelado no lançamento (RN03). · Coberto por garantia sai com valor zero (RN17).

- **P:** Onde está o polimorfismo nos itens?
  **R:** recursoDisponivel(), consumirRecurso() e combinarCom(). ItemPeca consulta e baixa o estoque e soma quantidades; ItemServico está sempre disponível, não consome nada e recusa duplicata.

#### ItemServico  ·  _Classe (subclasse de ItemOrcamento)_

**O que é.** Serviço lançado no orçamento, com código, descrição, especialidade e se conta como revisão. O valor é o preço base × fator do tipo do veículo.

**Por que assim.** Copia os dados do Servico no lançamento, para o orçamento não mudar se o catálogo for reajustado (dependência tracejada 'copia os dados').

**Regras:** Mesmo serviço duas vezes é recusado (RN24).

#### ItemPeca  ·  _Classe (subclasse de ItemOrcamento)_

**O que é.** Peça lançada no orçamento, ligada à Peca do estoque.

**Por que assim.** Precisa da referência à Peca para verificar e baixar o estoque quando a execução começa.

**Regras:** Mesma peça soma a quantidade (RN24). · Baixa do estoque só ao iniciar a execução (RN10).

#### EventoOS  ·  _Classe_

**O que é.** Linha do histórico da OS: data, usuário, status anterior, status novo e descrição.

**Por que assim.** Auditoria: toda mudança fica registrada com quem fez e quando. Por isso usuário com histórico não é apagado.

**Regras:** Toda transição de status gera um evento.

#### Garantia  ·  _Classe_

**O que é.** Prazo (90 dias), km limite e quantas vezes foi acionada.

**Por que assim.** Criada na entrega. Verifica vigência por data e por km, o que vencer primeiro.

**Regras:** 90 dias (CDC, art. 26, II) ou km do tipo de veículo (RN16). · Expirada lança GarantiaExpiradaException.

#### Pagamento  ·  _Classe abstrata_

**O que é.** Valor base, status, data de registro e de confirmação. Define o contrato: forma, valor final, detalhe e se confirma na hora.

**Por que assim.** As três formas compartilham o registro e a confirmação, mas calculam o valor final e confirmam de jeitos diferentes. É o caso mais claro de polimorfismo do sistema.

**Regras:** Pix: 5% de desconto, confirmado na hora. Cartão: até 3x sem juros, depois 2,49% a.m., parcela mínima R$ 50. Boleto: taxa R$ 3,50, vence em 3 dias, confirmado após compensação (RN13).

- **P:** Por que Pagamento é abstrata?
  **R:** Porque não existe 'pagamento genérico'. O cálculo do valor final e a confirmação dependem da forma, e cada subclasse implementa os métodos abstratos.
- **P:** Como o sistema usa o polimorfismo no pagamento?
  **R:** A OS chama pagamento.processar(agora), que usa confirmaNoAto(), e o faturamento usa calcularValorFinal(), sem saber se é Pix, Cartão ou Boleto. Cada um responde com sua regra.

#### PagamentoPix  ·  _Classe (subclasse de Pagamento)_

**O que é.** Pix com código de transação.

**Por que assim.** Valor final com 5% de desconto e confirmação no ato.

**Regras:** RN13

#### PagamentoCartao  ·  _Classe (subclasse de Pagamento)_

**O que é.** Cartão com parcelas e bandeira.

**Por que assim.** Calcula juros a partir de 4x e o valor da parcela; valida a parcela mínima.

**Regras:** RN13

#### PagamentoBoleto  ·  _Classe (subclasse de Pagamento)_

**O que é.** Boleto com vencimento e linha digitável.

**Por que assim.** Soma a taxa de emissão, não confirma no ato e sabe dizer se está em atraso.

**Regras:** RN13 · Boleto vencido e não compensado torna o cliente inadimplente (RN15).

#### StatusPagamento  ·  _Enum_

**O que é.** Pendente ou Confirmado.

**Por que assim.** Pix e cartão nascem confirmados; boleto fica pendente até a compensação.

### Estoque e catálogo

#### Peca  ·  _Classe_

**O que é.** Item de estoque: código, descrição, preço, quantidade, estoque mínimo, categoria e fornecedor.

**Por que assim.** Cuida das próprias regras de estoque: disponibilidade, baixa, reposição, ajuste de inventário e quanto encomendar.

**Regras:** Estoque mínimo entra no relatório de reposição (RN20). · Quantidade a encomendar = máx(mínimo, 2×mínimo − estoque + demanda) (RN25).

- **P:** Como funciona a reposição automática?
  **R:** Quando uma OS baixa peças e o estoque chega ao mínimo, ServicoCompras cria uma SolicitacaoCompra automática com a quantidade calculada pela Peca. Nunca há dois pedidos abertos para a mesma peça.

#### Servico  ·  _Classe_

**O que é.** Serviço do catálogo: código, descrição, preço base, especialidade, se é revisão ou troca de óleo e em quantos dias o cliente deve voltar.

**Por que assim.** O preço base é o mesmo para todos; o tipo do veículo aplica o fator. O prazo de retorno alimenta a reconexão com o cliente.

**Regras:** Retorno agendado conforme o serviço (ex.: alinhamento em 180 dias) (RN30).

#### SolicitacaoCompra  ·  _Classe_

**O que é.** Pedido de reposição de uma peça: quantidade, se foi automático, motivo, status e datas.

**Por que assim.** Tem estados próprios (Aberta, Encomendada, Recebida, Cancelada). Ao receber, o estoque sobe e as OS que aguardavam a peça são listadas.

**Regras:** Um pedido em andamento por peça, sem duplicar (RN26). · Só é recebido depois de encomendado (RN26).

#### StatusSolicitacao  ·  _Enum_

**O que é.** Aberta, Encomendada, Recebida, Cancelada.

**Por que assim.** Segundo fluxo de estados do sistema, mais simples que o da OS.

### Relacionamento

#### LembreteCliente  ·  _Classe_

**O que é.** Contato agendado com o cliente: tipo, título, data prevista, status e observação. Liga cliente, veículo e as OS de origem e de retorno.

**Por que assim.** Implementa a reconexão com o cliente. É criado sozinho na entrega (pós-venda em 7 dias e retorno do serviço) ou pelo aviso de óleo. Quando o cliente volta e faz o serviço, o lembrete fecha sozinho.

**Regras:** Pós-venda em 7 dias e retorno por serviço (RN30). · Pendente → contatado → retornou ou descartado (RN31).

- **P:** Por que duas associações com OrdemServico?
  **R:** Uma é a OS que gerou o lembrete (origem) e a outra é a OS em que o cliente voltou (retorno). É isso que permite medir a taxa de retorno.

#### TipoLembrete  ·  _Enum_

**O que é.** Pós-venda, Retorno de serviço, Troca de óleo.

**Por que assim.** Define a mensagem e a regra de encerramento de cada contato.

#### StatusLembrete  ·  _Enum_

**O que é.** Pendente, Contatado, Retornou, Descartado.

**Por que assim.** Terceiro fluxo de estados, usado na tela de relacionamento.

## 4. Arquitetura

| Classe | Camada | Papel |
|---|---|---|
| `AppWeb` | Ponto de entrada | Carrega os dados do arquivo (ou cria a base de demonstração), monta o Contexto e sobe o servidor web. |
| `ServidorWeb` | Servidor HTTP | Usa o HttpServer do próprio JDK, sem bibliotecas. Atende uma requisição por vez, o que evita condições de corrida no estoque. |
| `ApiAutoService` | Camada web | Traduz cada rota HTTP numa chamada de serviço e converte exceções em códigos HTTP (401, 403, 404, 400, 422). Não contém regra de negócio. |
| `Mapeador` | Camada web | Converte objetos do domínio em mapas para o JSON da interface. |
| `Json` | Utilitário | Leitor e escritor de JSON simples, feito à mão para não depender de bibliotecas. |
| `Contexto` | Serviços | Junta o banco, a sessão e o arquivo. Todo serviço recebe o Contexto e chama salvar() após alterar dados. |
| `Sessao` | Segurança | Guarda o usuário logado. exigir(Permissao) lança AcessoNegadoException se ele não tiver a permissão. |
| `ServicoAutenticacao` | Serviços | Login, logout e troca da própria senha. |
| `ServicoUsuario` | Serviços | Cadastro de usuários e regras de afastamento (não remover a si mesmo, nem o último gerente). |
| `ServicoCliente` | Serviços | Clientes e veículos: cadastro, transferência e troca de óleo informada. |
| `ServicoEstoque` | Serviços | Peças e catálogo de serviços, reposição e inventário. |
| `ServicoOrdemServico` | Serviços | Casos de uso da OS: abrir, orçar, aprovar, atribuir, executar, concluir, pagar, entregar, garantia. |
| `ServicoPagamento` | Serviços | Opções de pagamento e verificação de inadimplência. |
| `ServicoRelatorio` | Serviços | Faturamento, peças para repor, revisão vencida e inadimplentes. |
| `ServicoCompras` | Serviços | Reposição automática e o ciclo do pedido de compra. |
| `ServicoRecomendacao` | Serviços | Recomendação de serviços pelo histórico (suporte ≥ 2 e confiança ≥ 30%). |
| `ServicoRelacionamento` | Serviços | Contatos com clientes, alertas de óleo e estimativa de km atual. |
| `Repositorio` | Repositório | Interface genérica (salvar, buscar, listar, remover). Os serviços dependem dela, não da implementação. |
| `RepositorioMemoria` | Repositório | Implementação em memória com mapa e sequência de ids. |
| `BancoDeDados` | Persistência | Agrupa os oito repositórios. É o objeto serializado no arquivo. |
| `ArquivoDados` | Persistência | Salva e carrega o BancoDeDados por serialização, com gravação atômica (.tmp → .bak → arquivo final). |
| `DadosIniciais` | Persistência | Cria a base de demonstração na primeira execução. |

## 5. Exceções

| Exceção | Quando ocorre |
|---|---|
| `RuntimeException` | Exceção não verificada do Java. Usamos como base para não obrigar try/catch em toda chamada. |
| `AutoServiceException` | Raiz de todas as exceções do sistema. A camada web captura essa classe e devolve a mensagem. |
| `DadoInvalidoException` | Validação de entrada: CPF, placa, valores negativos, campos obrigatórios (HTTP 400). |
| `RegraNegocioException` | Regra violada (HTTP 422). Base das exceções de negócio específicas. |
| `AcessoNegadoException` | Usuário sem a permissão exigida (HTTP 403). |
| `AutenticacaoException` | Login inválido ou usuário desativado (HTTP 401). |
| `RegistroNaoEncontradoException` | Id inexistente (HTTP 404). |
| `PersistenciaException` | Falha ao ler ou gravar o arquivo de dados (HTTP 500). |
| `TransicaoInvalidaException` | Mudança de status não permitida pela máquina de estados (RN06). |
| `OrcamentoExpiradoException` | Orçamento com mais de 10 dias (RN01). |
| `EstoqueInsuficienteException` | Peça sem quantidade suficiente. |
| `MecanicoIndisponivelException` | Mecânico sem especialidade, sem habilitação ou no limite de OS (RN08, RN09). |
| `DescontoNaoAutorizadoException` | Desconto acima do limite do perfil (RN04). |
| `PagamentoPendenteException` | Tentativa de entregar sem pagamento confirmado (RN14). |
| `GarantiaExpiradaException` | Garantia fora do prazo ou da km (RN16). |
| `ClienteInadimplenteException` | Cliente com boleto vencido tentando abrir OS (RN15). |
| `VeiculoComOSAtivaException` | Veículo já tem OS ativa (RN07, RN23). |
| `RegistroVinculadoException` | Remoção de registro que tem vínculos (RN22). |

## 6. Estados da OS

| Estado | Significado |
|---|---|
| ABERTA | OS criada com o relato do cliente. O orçamento pode ser montado. |
| ORCADA | Orçamento emitido, válido por 10 dias. Não aceita mudança sem revisão. |
| APROVADA | Cliente aprovou. Falta atribuir o mecânico e iniciar. |
| AGUARDANDO_PECA | Faltou peça ao iniciar. Nada foi baixado; um pedido de compra é gerado. |
| EM_EXECUCAO | Peças baixadas, mecânico trabalhando. Não pode mais ser cancelada. |
| CONCLUIDA | Serviço feito, com laudo. Aguarda pagamento. |
| ENTREGUE | Pagamento confirmado e veículo entregue. Gera garantia e contatos. |
| CANCELADA | Encerrada antes da execução, com motivo. |
