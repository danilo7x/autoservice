package br.ufrn.imd.autoservice;

import br.ufrn.imd.autoservice.excecao.AcessoNegadoException;
import br.ufrn.imd.autoservice.excecao.AutenticacaoException;
import br.ufrn.imd.autoservice.excecao.ClienteInadimplenteException;
import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;
import br.ufrn.imd.autoservice.excecao.DescontoNaoAutorizadoException;
import br.ufrn.imd.autoservice.excecao.EstoqueInsuficienteException;
import br.ufrn.imd.autoservice.excecao.GarantiaExpiradaException;
import br.ufrn.imd.autoservice.excecao.MecanicoIndisponivelException;
import br.ufrn.imd.autoservice.excecao.OrcamentoExpiradoException;
import br.ufrn.imd.autoservice.excecao.PagamentoPendenteException;
import br.ufrn.imd.autoservice.excecao.RegistroVinculadoException;
import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.excecao.TransicaoInvalidaException;
import br.ufrn.imd.autoservice.excecao.VeiculoComOSAtivaException;
import br.ufrn.imd.autoservice.modelo.Cliente;
import br.ufrn.imd.autoservice.modelo.ItemOrcamento;
import br.ufrn.imd.autoservice.modelo.LembreteCliente;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Peca;
import br.ufrn.imd.autoservice.modelo.Servico;
import br.ufrn.imd.autoservice.modelo.SolicitacaoCompra;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.Veiculo;
import br.ufrn.imd.autoservice.modelo.enums.Perfil;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.modelo.enums.TipoVeiculo;
import br.ufrn.imd.autoservice.modelo.enums.NivelAlerta;
import br.ufrn.imd.autoservice.modelo.enums.StatusLembrete;
import br.ufrn.imd.autoservice.modelo.enums.StatusOS;
import br.ufrn.imd.autoservice.modelo.enums.StatusSolicitacao;
import br.ufrn.imd.autoservice.modelo.enums.TipoLembrete;
import br.ufrn.imd.autoservice.persistencia.ArquivoDados;
import br.ufrn.imd.autoservice.persistencia.BancoDeDados;
import br.ufrn.imd.autoservice.persistencia.DadosIniciais;
import br.ufrn.imd.autoservice.seguranca.ServicoAutenticacao;
import br.ufrn.imd.autoservice.seguranca.Sessao;
import br.ufrn.imd.autoservice.servico.Contexto;
import br.ufrn.imd.autoservice.servico.ServicoCliente;
import br.ufrn.imd.autoservice.servico.ServicoCompras;
import br.ufrn.imd.autoservice.servico.ServicoEstoque;
import br.ufrn.imd.autoservice.servico.ServicoOrdemServico;
import br.ufrn.imd.autoservice.servico.ServicoPagamento;
import br.ufrn.imd.autoservice.servico.ServicoRecomendacao;
import br.ufrn.imd.autoservice.servico.ServicoRecomendacao.Recomendacao;
import br.ufrn.imd.autoservice.servico.ServicoRecomendacao.TipoRecomendacao;
import br.ufrn.imd.autoservice.servico.ServicoRelacionamento;
import br.ufrn.imd.autoservice.servico.ServicoUsuario;
import br.ufrn.imd.autoservice.util.Relogio;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * Verificação automática das regras de negócio, sem dependências externas.
 * Roda sobre a base de demonstração em uma pasta temporária e confere cada regra.
 * Os registros são localizados pela placa, pelo código ou pelo login (nunca por ID fixo).
 */
public class VerificacaoRegras {

    private static int aprovadas;
    private static int reprovadas;
    private static BancoDeDados banco;

    private interface Acao {
        void executar() throws Exception;
    }

    public static void main(String[] args) throws Exception {
        Path pasta = Files.createTempDirectory("autoservice-verificacao");
        ArquivoDados arquivo = new ArquivoDados(pasta);
        banco = new BancoDeDados();
        DadosIniciais.popular(banco);
        arquivo.salvar(banco);

        Contexto ctx = new Contexto(banco, arquivo, new Sessao());
        ServicoAutenticacao auth = new ServicoAutenticacao(ctx);
        ServicoPagamento pagamentos = new ServicoPagamento(ctx);
        ServicoOrdemServico ordens = new ServicoOrdemServico(ctx, pagamentos);
        ServicoCliente clientes = new ServicoCliente(ctx);
        ServicoEstoque estoque = new ServicoEstoque(ctx);
        ServicoUsuario usuarios = new ServicoUsuario(ctx);
        ServicoCompras compras = new ServicoCompras(ctx);
        ServicoRelacionamento relacionamento = new ServicoRelacionamento(ctx);
        ServicoRecomendacao recomendacao = new ServicoRecomendacao(ctx);

        Usuario gerente = usuario("gerente");
        Usuario joao = usuario("joao");
        Usuario rita = usuario("rita");
        Veiculo argo = veiculo("RNA1B23");
        Veiculo xc40 = veiculo("SFZ2E41");
        Veiculo cg = veiculo("QGB4C56");
        Veiculo atego = veiculo("OJX7D89");
        Veiculo hb20 = veiculo("QXA3F12");
        Veiculo corolla = veiculo("RQT5G67");
        Veiculo gol = veiculo("OKH2J34");
        Veiculo delivery = veiculo("QPZ9L01");
        Cliente fernanda = xc40.getProprietario();
        Cliente carlos = argo.getProprietario();
        Peca parafuso = peca("PAR-RODA");
        Peca kitCorreia = peca("KIT-CORR");
        Peca lampada = peca("LAM-H4");
        Peca pastilha = peca("PAS-DIANT");
        long ali01 = servico("ALI01").getId();
        long ele01 = servico("ELE01").getId();
        long dia01 = servico("DIA01").getId();
        long fre01 = servico("FRE01").getId();
        long ole01 = servico("OLE01").getId();

        titulo("Autenticação e autorização");
        espera("Senha errada é recusada", AutenticacaoException.class, () -> auth.entrar("joao", "errada"));
        espera("Login inexistente é recusado", AutenticacaoException.class, () -> auth.entrar("ninguem", "mecanico123"));
        entrar(auth, "gerente", "gerente123");
        Usuario atendente = usuario("atendente");
        usuarios.desativar(atendente.getId());
        espera("Usuário desativado não entra", AutenticacaoException.class, () -> auth.entrar("atendente", "atendente123"));
        usuarios.reativar(atendente.getId());
        sucesso("Reativado, o usuário volta a entrar", () -> entrar(auth, "atendente", "atendente123"));
        entrar(auth, "joao", "mecanico123");
        verifica("Perfil define permissões e desconto (Atendente 5%, Mecânico 0%)",
                Perfil.ATENDENTE.getDescontoMaximo().intValue() == 5 && joao.getDescontoMaximo().signum() == 0
                        && !joao.possuiPermissao(Permissao.GERENCIAR_CLIENTES));
        espera("Mecânico não cadastra cliente (sem permissão)", AcessoNegadoException.class,
                () -> clientes.cadastrarCliente("Teste", "123.456.789-09", "84999998888", ""));
        espera("Mecânico não opera OS de outro mecânico (a do Atego é da Rita)", AcessoNegadoException.class,
                () -> ordens.iniciarExecucao(osAtiva(atego).getId()));

        titulo("Reposição automática de estoque (sugestão do professor)");
        entrar(auth, "atendente", "atendente123");
        long h = osAtiva(hb20).getId();
        ordens.emitirOrcamento(h);
        ordens.aprovarOrcamento(h);
        ordens.atribuirMecanico(h, joao.getId());
        verifica("Antes: parafuso de roda acima do mínimo (12 un, mínimo 10) e sem pedido",
                parafuso.getQuantidadeEstoque() == 12 && compras.pedidoEmAndamento(parafuso).isEmpty());
        entrar(auth, "joao", "mecanico123");
        ServicoOrdemServico.ResultadoExecucao execucao = ordens.iniciarOuRetomar(h);
        SolicitacaoCompra pedido = compras.pedidoEmAndamento(parafuso).orElse(null);
        verifica("Início da execução baixa 4 parafusos: estoque cai para 8, abaixo do mínimo", parafuso.getQuantidadeEstoque() == 8);
        verifica("Ao atingir o mínimo, o sistema cria o pedido de compra sozinho",
                pedido != null && pedido.isAutomatica() && execucao.pedidosGerados().contains(pedido));
        verifica("Quantidade sugerida repõe até o dobro do mínimo (2 × 10 − 8 = 12)", pedido != null && pedido.getQuantidade() == 12);
        verifica("Nova verificação não duplica o pedido", compras.verificarReposicao().isEmpty());
        espera("Mecânico não encomenda peças (sem permissão)", AcessoNegadoException.class, () -> compras.encomendar(pedido.getId()));
        entrar(auth, "gerente", "gerente123");
        espera("Pedido manual para peça que já tem pedido em andamento é recusado", RegraNegocioException.class,
                () -> compras.criarManual(parafuso.getId(), 5));
        espera("Pedido não é recebido antes de ser encomendado", RegraNegocioException.class, () -> compras.receber(pedido.getId()));
        compras.encomendar(pedido.getId());
        compras.receber(pedido.getId());
        verifica("Receber o pedido dá entrada no estoque (8 + 12 = 20)",
                parafuso.getQuantidadeEstoque() == 20 && pedido.getStatus() == StatusSolicitacao.RECEBIDA);

        titulo("Reconexão com o cliente (sugestão do professor)");
        LembreteCliente retornoAntigo = banco.getLembretes().buscar(l -> l.getVeiculo() == hb20
                && l.getTipo() == TipoLembrete.RETORNO_SERVICO && l.getStatus().isAberto()).stream().findFirst().orElse(null);
        verifica("HB20 tinha um contato de retorno do alinhamento anterior em aberto", retornoAntigo != null);
        entrar(auth, "joao", "mecanico123");
        ordens.concluir(h, "Alinhamento feito e parafusos de roda substituídos");
        entrar(auth, "atendente", "atendente123");
        pagamentos.pagarComPix(h);
        List<LembreteCliente> agendados = ordens.entregar(h);
        LocalDate hoje = Relogio.hoje();
        LembreteCliente posVenda = agendados.stream().filter(l -> l.getTipo() == TipoLembrete.POS_VENDA).findFirst().orElse(null);
        LembreteCliente retorno = agendados.stream().filter(l -> l.getTipo() == TipoLembrete.RETORNO_SERVICO).findFirst().orElse(null);
        verifica("Cliente voltou e fez o serviço: o contato de retorno anterior é encerrado sozinho",
                retornoAntigo != null && retornoAntigo.getStatus() == StatusLembrete.RETORNOU && retornoAntigo.getOsRetorno().getId() == h);
        verifica("Entrega agenda o pós-venda para 7 dias depois", posVenda != null && posVenda.getDataPrevista().equals(hoje.plusDays(7)));
        verifica("Entrega agenda o próximo alinhamento para 180 dias depois",
                retorno != null && retorno.getDataPrevista().equals(hoje.plusDays(180)));
        sucesso("Atendente registra o contato de pós-venda", () -> relacionamento.registrarContato(posVenda.getId(), "Cliente satisfeita"));
        verifica("Contato registrado fica como Contatado", posVenda != null && posVenda.getStatus() == StatusLembrete.CONTATADO);
        espera("Contato já registrado não é registrado de novo", RegraNegocioException.class,
                () -> relacionamento.registrarContato(posVenda.getId(), "De novo"));
        entrar(auth, "joao", "mecanico123");
        espera("Mecânico não registra contato com cliente (sem permissão)", AcessoNegadoException.class,
                () -> relacionamento.registrarContato(retorno.getId(), "Teste"));

        titulo("Aviso de troca de óleo (sugestão do professor)");
        verifica("Intervalos por tipo: carro 10.000 km/12 meses, moto 3.000 km/6 meses, caminhão 20.000 km/6 meses",
                argo.getTipo().getIntervaloTrocaOleoKm() == 10_000 && argo.getTipo().getIntervaloTrocaOleoMeses() == 12
                        && cg.getTipo().getIntervaloTrocaOleoKm() == 3_000 && cg.getTipo().getIntervaloTrocaOleoMeses() == 6
                        && atego.getTipo().getIntervaloTrocaOleoKm() == 20_000 && atego.getTipo().getIntervaloTrocaOleoMeses() == 6);
        verifica("Argo rodou mais de 10.000 km desde a troca: aviso Vencida",
                relacionamento.avaliarOleo(argo).nivel() == NivelAlerta.VENCIDA);
        verifica("Corolla passou de 80% do intervalo: aviso Próxima", relacionamento.avaliarOleo(corolla).nivel() == NivelAlerta.PROXIMA);
        verifica("Gol sem troca registrada: Sem registro", relacionamento.avaliarOleo(gol).nivel() == NivelAlerta.SEM_REGISTRO);
        verifica("Aviso que já tem contato aberto não gera contato duplicado", relacionamento.atualizarAlertasOleo().isEmpty());
        entrar(auth, "atendente", "atendente123");
        clientes.informarTrocaOleo(gol.getId(), gol.getQuilometragem(), hoje.minusDays(10));
        verifica("Troca informada no cadastro deixa o Gol em dia", relacionamento.avaliarOleo(gol).nivel() == NivelAlerta.EM_DIA);

        titulo("Recomendação de serviços pelo histórico (sugestão do professor)");
        OrdemServico osArgo = ordens.abrir(argo.getId(), argo.getQuilometragem() + 500, "Barulho ao frear");
        long a = osArgo.getId();
        verifica("Carro com óleo vencido recebe alerta de serviço que inclui a troca de óleo (revisão ou OLE01)",
                recomendacao.recomendarPara(osArgo).stream().anyMatch(r -> r.tipo() == TipoRecomendacao.ALERTA && r.servico().isTrocaOleo()));
        ordens.adicionarServico(a, fre01);
        List<Recomendacao> comFreio = recomendacao.recomendarPara(osArgo);
        verifica("Quem troca pastilha costuma trocar o fluido: FLU01 sugerido pelo histórico dos clientes",
                tem(comFreio, "FLU01", TipoRecomendacao.FEITO_JUNTO));
        verifica("Serviço que já está no orçamento não é recomendado de novo",
                comFreio.stream().noneMatch(r -> r.servico().getCodigo().equals("FRE01")));
        verifica("Combinações só contam pares que aconteceram 2 ou mais vezes",
                !recomendacao.combinacoesFrequentes(20).isEmpty()
                        && recomendacao.combinacoesFrequentes(20).stream().allMatch(c -> c.juntos() >= 2));
        ordens.adicionarServico(a, ole01);
        ordens.emitirOrcamento(a);
        ordens.aprovarOrcamento(a);
        ordens.atribuirMecanico(a, joao.getId());
        entrar(auth, "joao", "mecanico123");
        ordens.iniciarExecucao(a);
        ordens.concluir(a, "Pastilhas, óleo e filtro trocados");
        verifica("Concluir OS com troca de óleo registra a troca no veículo",
                hoje.equals(argo.getDataUltimaTrocaOleo()) && relacionamento.avaliarOleo(argo).nivel() == NivelAlerta.EM_DIA);
        entrar(auth, "atendente", "atendente123");
        pagamentos.pagarComPix(a);
        ordens.entregar(a);
        verifica("Entrega encerra o contato de troca de óleo que estava aberto",
                banco.getLembretes().buscar(l -> l.getVeiculo() == argo && l.getTipo() == TipoLembrete.TROCA_OLEO).stream()
                        .allMatch(l -> l.getStatus() == StatusLembrete.RETORNOU));

        titulo("Abertura da OS e orçamento");
        espera("Veículo com OS ativa não abre outra (CG 160 está Orçada)", VeiculoComOSAtivaException.class,
                () -> ordens.abrir(cg.getId(), cg.getQuilometragem() + 100, "Outro problema"));
        espera("Hodômetro não pode regredir", DadoInvalidoException.class, () -> ordens.abrir(xc40.getId(), 100, "Barulho"));
        OrdemServico os = ordens.abrir(xc40.getId(), xc40.getQuilometragem() + 500, "Luz da injeção acesa");
        long n = os.getId();
        ordens.adicionarServico(n, ele01);
        verifica("Carro: mão de obra × 1,00 (ELE01 R$ 220,00)",
                item(os, 0).getValorUnitario().compareTo(new BigDecimal("220.00")) == 0);
        verifica("Moto × 0,80 e caminhão × 1,50 sobre o mesmo preço base",
                cg.calcularMaoDeObra(new BigDecimal("100")).compareTo(new BigDecimal("80.00")) == 0
                        && atego.calcularMaoDeObra(new BigDecimal("100")).compareTo(new BigDecimal("150.00")) == 0);
        espera("Mesmo serviço duas vezes é recusado", RegraNegocioException.class, () -> ordens.adicionarServico(n, ele01));
        ordens.adicionarPeca(n, lampada.getId(), 1);
        ordens.adicionarPeca(n, lampada.getId(), 1);
        verifica("Mesma peça duas vezes soma a quantidade", os.getOrcamento().getItens().size() == 2 && item(os, 1).getQuantidade() == 2);
        espera("Atendente não concede 10% (limite 5%)", DescontoNaoAutorizadoException.class,
                () -> ordens.aplicarDesconto(n, new BigDecimal("10")));
        entrar(auth, "joao", "mecanico123");
        espera("Mecânico não concede desconto algum (limite 0%)", DescontoNaoAutorizadoException.class,
                () -> ordens.aplicarDesconto(n, new BigDecimal("1")));
        entrar(auth, "gerente", "gerente123");
        espera("Gerente não concede 20% (limite 15%)", DescontoNaoAutorizadoException.class,
                () -> ordens.aplicarDesconto(n, new BigDecimal("20")));
        entrar(auth, "atendente", "atendente123");
        sucesso("Atendente concede 5%", () -> ordens.aplicarDesconto(n, new BigDecimal("5")));
        espera("Não pula de Aberta para Aprovada", TransicaoInvalidaException.class, () -> ordens.aprovarOrcamento(n));
        ordens.emitirOrcamento(n);
        espera("Orçamento emitido não aceita novos itens", RegraNegocioException.class, () -> ordens.adicionarPeca(n, lampada.getId(), 1));
        entrar(auth, "gerente", "gerente123");
        estoque.atualizarPeca(lampada.getId(), "", new BigDecimal("99.00"), null);
        verifica("Preço da peça fica congelado no orçamento já lançado (R$ 32,00)",
                item(os, 1).getValorUnitario().compareTo(new BigDecimal("32.00")) == 0);

        titulo("Validade do orçamento (simulando 11 dias)");
        entrar(auth, "atendente", "atendente123");
        Relogio.avancarDias(11);
        espera("Orçamento com mais de 10 dias não é aprovado", OrcamentoExpiradoException.class, () -> ordens.aprovarOrcamento(n));
        ordens.revisarOrcamento(n, "Validade expirada");
        ordens.emitirOrcamento(n);
        sucesso("Revisado e reemitido, o orçamento é aprovado", () -> ordens.aprovarOrcamento(n));

        titulo("Mecânicos: qualificação, capacidade e falta de peça");
        long osAtego = osAtiva(atego).getId();
        espera("João não tem a especialidade Elétrica", MecanicoIndisponivelException.class, () -> ordens.atribuirMecanico(n, joao.getId()));
        sucesso("Rita (Elétrica) é atribuída", () -> ordens.atribuirMecanico(n, rita.getId()));
        espera("João não é habilitado para caminhão", MecanicoIndisponivelException.class, () -> ordens.atribuirMecanico(osAtego, joao.getId()));
        entrar(auth, "rita", "mecanico123");
        verifica("Atego sem kit de correia vai para Aguardando peça",
                !ordens.iniciarExecucao(osAtego) && ordens.obter(osAtego).getStatus() == StatusOS.AGUARDANDO_PECA);
        verifica("Falta de peça não duplica o pedido de reposição que já existe",
                compras.listar().stream().filter(p -> p.getPeca() == kitCorreia && p.isEmAndamento()).count() == 1);
        espera("Retomar sem reposição continua bloqueado", EstoqueInsuficienteException.class, () -> ordens.iniciarExecucao(osAtego));
        entrar(auth, "gerente", "gerente123");
        List<OrdemServico> liberadas = estoque.reporEstoque(kitCorreia.getId(), 1);
        verifica("Reposição avisa que a OS do Atego pode ser retomada", liberadas.contains(ordens.obter(osAtego)));
        entrar(auth, "rita", "mecanico123");
        sucesso("Rita retoma o Atego (2 de 2 OS em execução, com a Delivery)", () -> ordens.iniciarExecucao(osAtego));
        espera("Rita no limite de 2 OS simultâneas", MecanicoIndisponivelException.class, () -> ordens.iniciarExecucao(n));
        verifica("OS recusada por capacidade continua Aprovada", os.getStatus() == StatusOS.APROVADA);
        ordens.concluir(osAtiva(delivery).getId(), "Chicote elétrico reparado");
        int lampadasAntes = lampada.getQuantidadeEstoque();
        sucesso("Concluída a Delivery, Rita inicia a OS do XC40", () -> ordens.iniciarExecucao(n));
        verifica("Início da execução baixa o estoque (2 lâmpadas)", lampada.getQuantidadeEstoque() == lampadasAntes - 2);

        titulo("Cancelamento, pagamento e entrega");
        entrar(auth, "atendente", "atendente123");
        espera("OS em execução não pode ser cancelada", TransicaoInvalidaException.class, () -> ordens.cancelar(n, "Desistiu"));
        OrdemServico terceira = ordens.abrir(corolla.getId(), corolla.getQuilometragem() + 100, "Check-up");
        ordens.adicionarServico(terceira.getId(), dia01);
        ordens.emitirOrcamento(terceira.getId());
        ordens.aprovarOrcamento(terceira.getId());
        sucesso("OS aprovada pode ser cancelada", () -> ordens.cancelar(terceira.getId(), "Cliente desistiu"));
        entrar(auth, "rita", "mecanico123");
        ordens.concluir(n, "Sensor de oxigênio substituído");
        entrar(auth, "atendente", "atendente123");
        espera("Entrega sem pagamento é bloqueada", PagamentoPendenteException.class, () -> ordens.entregar(n));
        espera("Cartão em 12x fica abaixo da parcela mínima de R$ 50", RegraNegocioException.class,
                () -> pagamentos.pagarComCartao(n, 12, "Visa"));
        pagamentos.pagarComBoleto(n);
        espera("Boleto pendente não libera o veículo", PagamentoPendenteException.class, () -> ordens.entregar(n));
        Relogio.avancarDias(4);
        verifica("Boleto vencido deixa a cliente inadimplente", pagamentos.estaInadimplente(fernanda));
        ordens.cancelar(osAtiva(cg).getId(), "Cliente vai trocar a moto");
        espera("Cliente inadimplente não abre nova OS", ClienteInadimplenteException.class,
                () -> ordens.abrir(cg.getId(), cg.getQuilometragem() + 100, "Revisão"));
        pagamentos.confirmarCompensacao(n);
        verifica("Compensação regulariza a cliente", !pagamentos.estaInadimplente(fernanda));
        sucesso("Entrega após a compensação", () -> ordens.entregar(n));
        verifica("Entrega gera garantia (90 dias / +5.000 km para carro)",
                os.getGarantia() != null && os.getGarantia().getKmLimite() == os.getKmEntrada() + 5_000);

        titulo("Garantia");
        OrdemServico garantia = ordens.acionarGarantia(n, os.getKmEntrada() + 500, "Luz da injeção voltou");
        ordens.adicionarServico(garantia.getId(), ele01);
        ordens.adicionarServico(garantia.getId(), dia01);
        verifica("Serviço que constava na OS original sai com valor zero", item(garantia, 0).isCobertoPorGarantia()
                && item(garantia, 0).calcularSubtotal().signum() == 0);
        verifica("Serviço novo é cobrado (DIA01 R$ 90,00)",
                item(garantia, 1).calcularSubtotal().compareTo(new BigDecimal("90.00")) == 0);
        ordens.cancelar(garantia.getId(), "Teste");
        espera("Garantia expira por quilometragem", GarantiaExpiradaException.class,
                () -> ordens.acionarGarantia(n, os.getKmEntrada() + 8_000, "Ruído"));
        Relogio.avancarDias(100);
        espera("Garantia expira por prazo (90 dias)", GarantiaExpiradaException.class,
                () -> ordens.acionarGarantia(n, os.getKmEntrada() + 600, "Ruído"));
        Relogio.voltarParaDataReal();

        titulo("Cadastros e vínculos");
        OrdemServico moto = ordens.abrir(cg.getId(), cg.getQuilometragem() + 50, "Freio");
        ordens.adicionarPeca(moto.getId(), pastilha.getId(), 1);
        espera("CPF duplicado é recusado", RegraNegocioException.class,
                () -> clientes.cadastrarCliente("Outro", carlos.getCpfFormatado(), "84911112222", ""));
        espera("CPF inválido é recusado", DadoInvalidoException.class,
                () -> clientes.cadastrarCliente("Outro", "123.456.789-00", "84911112222", ""));
        espera("Placa duplicada é recusada", RegraNegocioException.class,
                () -> clientes.cadastrarVeiculo(carlos.getId(), TipoVeiculo.MOTO, "RNA1B23", "Honda", "Biz", 2020, 1000, 1000));
        espera("Cliente com veículos não é removido", RegistroVinculadoException.class, () -> clientes.removerCliente(carlos.getId()));
        espera("Veículo com OS ativa não é transferido", VeiculoComOSAtivaException.class,
                () -> clientes.transferirVeiculo(cg.getId(), carlos.getId()));
        entrar(auth, "gerente", "gerente123");
        espera("Peça em orçamento de OS ativa não é removida", RegistroVinculadoException.class, () -> estoque.removerPeca(pastilha.getId()));
        espera("Mecânico com histórico não é removido (só desativado)", RegistroVinculadoException.class, () -> usuarios.remover(joao.getId()));
        espera("Gerente não desativa a si mesmo", RegraNegocioException.class, () -> usuarios.desativar(gerente.getId()));
        espera("Login duplicado é recusado", RegraNegocioException.class, () -> usuarios.cadastrar("Outra", "rita", "senha123", Perfil.ATENDENTE));

        titulo("Persistência em arquivo");
        BancoDeDados recarregado = new ArquivoDados(pasta).carregar();
        verifica("Recarregar o arquivo traz todas as OS", recarregado.getOrdens().listarTodos().size() == banco.getOrdens().listarTodos().size());
        verifica("Pedidos de compra e contatos também são gravados",
                recarregado.getCompras().listarTodos().size() == banco.getCompras().listarTodos().size()
                        && recarregado.getLembretes().listarTodos().size() == banco.getLembretes().listarTodos().size());
        OrdemServico copia = recarregado.getOrdens().obter(n, "OS");
        verifica("Referências preservadas: a OS aponta para o mesmo Veículo do repositório",
                copia.getVeiculo() == recarregado.getVeiculos().obter(xc40.getId(), "Veículo"));
        verifica("Status e histórico preservados", copia.getStatus() == StatusOS.ENTREGUE && copia.getHistorico().size() == os.getHistorico().size());
        verifica("Cópia de segurança .bak criada", Files.exists(pasta.resolve("autoservice.dat.bak")));
        Files.writeString(pasta.resolve("autoservice.dat"), "arquivo corrompido", StandardCharsets.UTF_8);
        ArquivoDados aposFalha = new ArquivoDados(pasta);
        BancoDeDados recuperado = aposFalha.carregar();
        verifica("Arquivo corrompido: dados recuperados do backup", aposFalha.isRecuperadoDoBackup()
                && !recuperado.getOrdens().listarTodos().isEmpty());

        System.out.println();
        System.out.println("Resultado: " + aprovadas + " verificações aprovadas, " + reprovadas + " reprovadas.");
        System.exit(reprovadas == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------ localização na base de demonstração

    private static Veiculo veiculo(String placa) {
        return banco.getVeiculos().buscar(v -> v.getPlaca().equals(placa)).get(0);
    }

    private static Peca peca(String codigo) {
        return banco.getPecas().buscar(p -> p.getCodigo().equals(codigo)).get(0);
    }

    private static Servico servico(String codigo) {
        return banco.getServicos().buscar(s -> s.getCodigo().equals(codigo)).get(0);
    }

    private static Usuario usuario(String login) {
        return banco.getUsuarios().buscar(u -> u.getLogin().equals(login)).get(0);
    }

    private static OrdemServico osAtiva(Veiculo v) {
        return banco.getOrdens().buscar(o -> o.getVeiculo() == v && o.isAtiva()).get(0);
    }

    private static boolean tem(List<Recomendacao> lista, String codigo, TipoRecomendacao tipo) {
        return lista.stream().anyMatch(r -> r.servico().getCodigo().equals(codigo) && r.tipo() == tipo);
    }

    private static ItemOrcamento item(OrdemServico os, int indice) {
        return os.getOrcamento().getItens().get(indice);
    }

    // ------------------------------------------------------------ relatório

    private static void entrar(ServicoAutenticacao auth, String login, String senha) {
        auth.sair();
        auth.entrar(login, senha);
    }

    private static void titulo(String texto) {
        System.out.println();
        System.out.println("== " + texto);
    }

    private static void espera(String regra, Class<? extends Throwable> esperada, Acao acao) {
        try {
            acao.executar();
            reprovar(regra, "nenhuma exceção foi lançada");
        } catch (Throwable lancada) {
            if (esperada.isInstance(lancada)) {
                aprovar(regra + "  [" + lancada.getClass().getSimpleName() + "]");
            } else {
                reprovar(regra, "lançou " + lancada);
            }
        }
    }

    private static void sucesso(String regra, Acao acao) {
        try {
            acao.executar();
            aprovar(regra);
        } catch (Throwable t) {
            reprovar(regra, t.toString());
        }
    }

    private static void verifica(String regra, boolean condicao) {
        if (condicao) {
            aprovar(regra);
        } else {
            reprovar(regra, "condição falsa");
        }
    }

    private static void aprovar(String regra) {
        aprovadas++;
        System.out.println("  ok    " + regra);
    }

    private static void reprovar(String regra, String motivo) {
        reprovadas++;
        System.out.println("  FALHA " + regra + " -> " + motivo);
    }
}
