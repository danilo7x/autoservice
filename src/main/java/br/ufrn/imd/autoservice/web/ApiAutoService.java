package br.ufrn.imd.autoservice.web;

import br.ufrn.imd.autoservice.excecao.AutenticacaoException;
import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;
import br.ufrn.imd.autoservice.modelo.Cliente;
import br.ufrn.imd.autoservice.modelo.LembreteCliente;
import br.ufrn.imd.autoservice.modelo.Mecanico;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Pagamento;
import br.ufrn.imd.autoservice.modelo.Peca;
import br.ufrn.imd.autoservice.modelo.SolicitacaoCompra;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.Veiculo;
import br.ufrn.imd.autoservice.modelo.enums.Perfil;
import br.ufrn.imd.autoservice.modelo.enums.TipoVeiculo;
import br.ufrn.imd.autoservice.modelo.enums.Especialidade;
import br.ufrn.imd.autoservice.modelo.enums.NivelAlerta;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.modelo.enums.StatusLembrete;
import br.ufrn.imd.autoservice.modelo.enums.StatusOS;
import br.ufrn.imd.autoservice.modelo.enums.StatusSolicitacao;
import br.ufrn.imd.autoservice.modelo.enums.TipoLembrete;
import br.ufrn.imd.autoservice.persistencia.BancoDeDados;
import br.ufrn.imd.autoservice.persistencia.DadosIniciais;
import br.ufrn.imd.autoservice.seguranca.ServicoAutenticacao;
import br.ufrn.imd.autoservice.servico.Contexto;
import br.ufrn.imd.autoservice.servico.ServicoCliente;
import br.ufrn.imd.autoservice.servico.ServicoCompras;
import br.ufrn.imd.autoservice.servico.ServicoEstoque;
import br.ufrn.imd.autoservice.servico.ServicoOrdemServico;
import br.ufrn.imd.autoservice.servico.ServicoPagamento;
import br.ufrn.imd.autoservice.servico.ServicoRecomendacao;
import br.ufrn.imd.autoservice.servico.ServicoRelacionamento;
import br.ufrn.imd.autoservice.servico.ServicoRelatorio;
import br.ufrn.imd.autoservice.servico.ServicoUsuario;
import br.ufrn.imd.autoservice.util.Relogio;
import br.ufrn.imd.autoservice.web.ServidorWeb.Requisicao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static br.ufrn.imd.autoservice.web.Mapeador.m;

/**
 * API JSON da interface web. Cada rota só traduz HTTP para chamadas dos serviços que o terminal
 * também usa: permissões, regras e gravação em arquivo são exatamente as mesmas.
 */
public class ApiAutoService {

    private final Contexto ctx;
    private final ServicoAutenticacao autenticacao;
    private final ServicoCliente clientes;
    private final ServicoEstoque estoque;
    private final ServicoUsuario usuarios;
    private final ServicoPagamento pagamentos;
    private final ServicoOrdemServico ordens;
    private final ServicoRelatorio relatorios;
    private final ServicoCompras compras;
    private final ServicoRelacionamento relacionamento;
    private final ServicoRecomendacao recomendacao;
    private final Mapeador map;
    /** token da sessão → login do usuário */
    private final Map<String, String> sessoes = new HashMap<>();

    public ApiAutoService(Contexto ctx) {
        this.ctx = ctx;
        this.autenticacao = new ServicoAutenticacao(ctx);
        this.clientes = new ServicoCliente(ctx);
        this.estoque = new ServicoEstoque(ctx);
        this.usuarios = new ServicoUsuario(ctx);
        this.pagamentos = new ServicoPagamento(ctx);
        this.ordens = new ServicoOrdemServico(ctx, pagamentos);
        this.relatorios = new ServicoRelatorio(ctx, pagamentos);
        this.compras = new ServicoCompras(ctx);
        this.relacionamento = new ServicoRelacionamento(ctx);
        this.recomendacao = new ServicoRecomendacao(ctx);
        this.map = new Mapeador(ctx);
    }

    public void registrar(ServidorWeb s) {
        s.rota("GET", "/api/status", r -> status());
        s.rota("POST", "/api/login", this::login);
        privada(s, "POST", "/api/logout", r -> {
            sessoes.remove(r.token());
            return null;
        });
        privada(s, "GET", "/api/sessao", r -> m("usuario", map.usuario(usuario()), "hoje", Relogio.hoje(),
                "diasSimulados", Relogio.getDiasSimulados()));
        privada(s, "GET", "/api/painel", r -> painel());

        // clientes e veículos
        privada(s, "GET", "/api/clientes", r -> clientes.listarClientes().stream().map(map::clienteResumo).toList());
        privada(s, "GET", "/api/clientes/{id}", r -> map.cliente(clientes.obterCliente(r.id(0))));
        privada(s, "POST", "/api/clientes", r -> map.clienteResumo(clientes.cadastrarCliente(r.corpo().texto("nome"),
                r.corpo().texto("cpf"), r.corpo().texto("telefone"), r.corpo().textoOpcional("email"))));
        privada(s, "PUT", "/api/clientes/{id}", r -> {
            clientes.atualizarCliente(r.id(0), r.corpo().textoOpcional("nome"), r.corpo().textoOpcional("telefone"),
                    r.corpo().textoOpcional("email"));
            return map.cliente(clientes.obterCliente(r.id(0)));
        });
        privada(s, "DELETE", "/api/clientes/{id}", r -> {
            clientes.removerCliente(r.id(0));
            return null;
        });
        privada(s, "GET", "/api/veiculos", r -> clientes.listarVeiculos().stream().map(map::veiculo).toList());
        privada(s, "POST", "/api/veiculos", this::cadastrarVeiculo);
        privada(s, "PUT", "/api/veiculos/{id}", r -> {
            clientes.atualizarVeiculo(r.id(0), r.corpo().textoOpcional("marca"), r.corpo().textoOpcional("modelo"));
            return map.veiculo(clientes.obterVeiculo(r.id(0)));
        });
        privada(s, "DELETE", "/api/veiculos/{id}", r -> {
            clientes.removerVeiculo(r.id(0));
            return null;
        });
        privada(s, "POST", "/api/veiculos/{id}/transferir", r -> {
            clientes.transferirVeiculo(r.id(0), r.corpo().id("clienteId"));
            return map.veiculo(clientes.obterVeiculo(r.id(0)));
        });
        privada(s, "POST", "/api/veiculos/{id}/oleo", r -> {
            clientes.informarTrocaOleo(r.id(0), r.corpo().inteiro("km"), data(r.corpo().texto("data")));
            return map.veiculo(clientes.obterVeiculo(r.id(0)));
        });

        // estoque, catálogo e reposição
        privada(s, "GET", "/api/pecas", r -> estoque.listarPecas().stream().map(map::peca).toList());
        privada(s, "POST", "/api/pecas", r -> map.peca(estoque.cadastrarPeca(r.corpo().texto("codigo"), r.corpo().texto("descricao"),
                r.corpo().decimal("preco"), r.corpo().inteiro("quantidade"), r.corpo().inteiro("minimo"),
                r.corpo().textoOpcional("categoria"), r.corpo().textoOpcional("fornecedor"))));
        privada(s, "PUT", "/api/pecas/{id}", r -> {
            estoque.atualizarPeca(r.id(0), r.corpo().textoOpcional("descricao"), r.corpo().decimalOpcional("preco"),
                    r.corpo().inteiroOpcional("minimo"));
            estoque.atualizarClassificacao(r.id(0), r.corpo().textoOpcional("categoria"), r.corpo().textoOpcional("fornecedor"));
            return map.peca(estoque.obterPeca(r.id(0)));
        });
        privada(s, "DELETE", "/api/pecas/{id}", r -> {
            estoque.removerPeca(r.id(0));
            return null;
        });
        privada(s, "POST", "/api/pecas/{id}/repor", r -> m("liberadas",
                numeros(estoque.reporEstoque(r.id(0), r.corpo().inteiro("quantidade")))));
        privada(s, "POST", "/api/pecas/{id}/inventario", r -> {
            estoque.ajustarInventario(r.id(0), r.corpo().inteiro("quantidade"));
            return map.peca(estoque.obterPeca(r.id(0)));
        });
        privada(s, "GET", "/api/servicos", r -> estoque.listarServicos().stream().map(map::servico).toList());
        privada(s, "POST", "/api/servicos", r -> map.servico(estoque.cadastrarServico(r.corpo().texto("codigo"),
                r.corpo().texto("descricao"), r.corpo().decimal("precoBase"), Especialidade.valueOf(r.corpo().texto("especialidade")),
                r.corpo().logico("revisao"), r.corpo().logico("trocaOleo"),
                r.corpo().tem("diasRetorno") ? r.corpo().inteiro("diasRetorno") : 0, r.corpo().textoOpcional("motivoRetorno"))));
        privada(s, "PUT", "/api/servicos/{id}", r -> {
            estoque.atualizarServico(r.id(0), r.corpo().textoOpcional("descricao"), r.corpo().decimalOpcional("precoBase"));
            if (r.corpo().tem("diasRetorno")) {
                estoque.definirRetorno(r.id(0), r.corpo().inteiro("diasRetorno"), r.corpo().textoOpcional("motivoRetorno"));
            }
            return map.servico(estoque.obterServico(r.id(0)));
        });
        privada(s, "DELETE", "/api/servicos/{id}", r -> {
            estoque.removerServico(r.id(0));
            return null;
        });
        privada(s, "GET", "/api/compras", r -> compras.listar().stream().map(map::solicitacao).toList());
        privada(s, "POST", "/api/compras", r -> map.solicitacao(compras.criarManual(r.corpo().id("pecaId"), r.corpo().inteiro("quantidade"))));
        privada(s, "PUT", "/api/compras/{id}", r -> {
            compras.ajustarQuantidade(r.id(0), r.corpo().inteiro("quantidade"));
            return map.solicitacao(compras.obter(r.id(0)));
        });
        privada(s, "POST", "/api/compras/{id}/encomendar", r -> {
            compras.encomendar(r.id(0));
            return map.solicitacao(compras.obter(r.id(0)));
        });
        privada(s, "POST", "/api/compras/{id}/receber", r -> m("liberadas", numeros(compras.receber(r.id(0))),
                "pedido", map.solicitacao(compras.obter(r.id(0)))));
        privada(s, "POST", "/api/compras/{id}/cancelar", r -> {
            compras.cancelar(r.id(0), r.corpo().texto("motivo"));
            return map.solicitacao(compras.obter(r.id(0)));
        });

        // usuários
        privada(s, "GET", "/api/usuarios", r -> {
            ctx.sessao().exigir(Permissao.GERENCIAR_USUARIOS);
            return usuarios.listar().stream().map(map::usuario).toList();
        });
        privada(s, "GET", "/api/mecanicos", r -> usuarios.listarMecanicosAtivos().stream().map(map::usuario).toList());
        privada(s, "POST", "/api/usuarios", this::cadastrarUsuario);
        privada(s, "POST", "/api/usuarios/{id}/desativar", r -> {
            usuarios.desativar(r.id(0));
            return map.usuario(usuarios.obter(r.id(0)));
        });
        privada(s, "POST", "/api/usuarios/{id}/reativar", r -> {
            usuarios.reativar(r.id(0));
            return map.usuario(usuarios.obter(r.id(0)));
        });
        privada(s, "POST", "/api/usuarios/{id}/senha", r -> {
            usuarios.redefinirSenha(r.id(0), r.corpo().texto("senha"));
            return map.usuario(usuarios.obter(r.id(0)));
        });
        privada(s, "DELETE", "/api/usuarios/{id}", r -> {
            usuarios.remover(r.id(0));
            return null;
        });

        // ordens de serviço
        privada(s, "GET", "/api/ordens", r -> ordens.listar(r.consulta("todas", "0").equals("1")).stream()
                .sorted(Comparator.comparing(OrdemServico::getDataAbertura).reversed()).map(map::osResumo).toList());
        privada(s, "GET", "/api/ordens/{id}", r -> detalhe(r.id(0)));
        privada(s, "POST", "/api/ordens", r -> detalhe(ordens.abrir(r.corpo().id("veiculoId"), r.corpo().inteiro("km"),
                r.corpo().texto("problema")).getId()));
        privada(s, "POST", "/api/ordens/{id}/servicos", r -> {
            ordens.adicionarServico(r.id(0), r.corpo().id("servicoId"));
            return detalhe(r.id(0));
        });
        privada(s, "POST", "/api/ordens/{id}/pecas", r -> {
            ordens.adicionarPeca(r.id(0), r.corpo().id("pecaId"), r.corpo().inteiro("quantidade"));
            return detalhe(r.id(0));
        });
        privada(s, "DELETE", "/api/ordens/{id}/itens/{indice}", r -> {
            ordens.removerItem(r.id(0), (int) r.id(1));
            return detalhe(r.id(0));
        });
        privada(s, "POST", "/api/ordens/{id}/desconto", r -> {
            ordens.aplicarDesconto(r.id(0), r.corpo().decimal("percentual"));
            return detalhe(r.id(0));
        });
        privada(s, "POST", "/api/ordens/{id}/emitir", r -> {
            ordens.emitirOrcamento(r.id(0));
            return detalhe(r.id(0));
        });
        privada(s, "POST", "/api/ordens/{id}/revisar", r -> {
            ordens.revisarOrcamento(r.id(0), r.corpo().texto("motivo"));
            return detalhe(r.id(0));
        });
        privada(s, "POST", "/api/ordens/{id}/aprovar", r -> {
            ordens.aprovarOrcamento(r.id(0));
            return detalhe(r.id(0));
        });
        privada(s, "POST", "/api/ordens/{id}/recusar", r -> {
            ordens.recusarOrcamento(r.id(0), r.corpo().texto("motivo"));
            return detalhe(r.id(0));
        });
        privada(s, "POST", "/api/ordens/{id}/mecanico", r -> {
            ordens.atribuirMecanico(r.id(0), r.corpo().id("mecanicoId"));
            return detalhe(r.id(0));
        });
        privada(s, "POST", "/api/ordens/{id}/iniciar", r -> {
            ServicoOrdemServico.ResultadoExecucao resultado = ordens.iniciarOuRetomar(r.id(0));
            return m("iniciou", resultado.iniciou(), "pedidos", resultado.pedidosGerados().stream().map(map::solicitacao).toList(),
                    "os", detalhe(r.id(0)));
        });
        privada(s, "POST", "/api/ordens/{id}/concluir", r -> {
            ordens.concluir(r.id(0), r.corpo().texto("laudo"));
            return detalhe(r.id(0));
        });
        privada(s, "GET", "/api/ordens/{id}/pagamento", r -> pagamentos.simular(r.id(0)).stream().map(map::pagamentoOpcao).toList());
        privada(s, "POST", "/api/ordens/{id}/pagamento", r -> {
            String forma = r.corpo().texto("forma").toUpperCase();
            Pagamento pagamento = switch (forma) {
                case "PIX" -> pagamentos.pagarComPix(r.id(0));
                case "CARTAO" -> pagamentos.pagarComCartao(r.id(0), r.corpo().inteiro("parcelas"), r.corpo().texto("bandeira"));
                case "BOLETO" -> pagamentos.pagarComBoleto(r.id(0));
                default -> throw new DadoInvalidoException("Forma de pagamento desconhecida: " + forma);
            };
            return m("forma", pagamento.getForma(), "os", detalhe(r.id(0)));
        });
        privada(s, "POST", "/api/ordens/{id}/compensar", r -> {
            pagamentos.confirmarCompensacao(r.id(0));
            return detalhe(r.id(0));
        });
        privada(s, "POST", "/api/ordens/{id}/entregar", r -> {
            List<LembreteCliente> agendados = ordens.entregar(r.id(0));
            return m("contatos", agendados.stream().map(map::lembrete).toList(), "os", detalhe(r.id(0)));
        });
        privada(s, "POST", "/api/ordens/{id}/cancelar", r -> {
            ordens.cancelar(r.id(0), r.corpo().texto("motivo"));
            return detalhe(r.id(0));
        });
        privada(s, "POST", "/api/ordens/{id}/garantia", r -> detalhe(ordens.acionarGarantia(r.id(0), r.corpo().inteiro("km"),
                r.corpo().texto("problema")).getId()));

        // relacionamento com o cliente
        privada(s, "GET", "/api/relacionamento", r -> relacionamento());
        privada(s, "POST", "/api/lembretes/{id}/contato", r -> {
            relacionamento.registrarContato(r.id(0), r.corpo().texto("anotacao"));
            return map.lembrete(ctx.banco().getLembretes().obter(r.id(0), "Contato"));
        });
        privada(s, "POST", "/api/lembretes/{id}/descartar", r -> {
            relacionamento.descartar(r.id(0), r.corpo().texto("motivo"));
            return map.lembrete(ctx.banco().getLembretes().obter(r.id(0), "Contato"));
        });

        // relatórios e sistema
        privada(s, "GET", "/api/relatorios", this::relatorios);
        privada(s, "POST", "/api/sistema/simular", r -> {
            ctx.sessao().exigir(Permissao.SIMULAR_DATA);
            Relogio.avancarDias(r.corpo().inteiro("dias"));
            aplicarRegrasAutomaticas();
            return status();
        });
        privada(s, "POST", "/api/sistema/data-real", r -> {
            ctx.sessao().exigir(Permissao.SIMULAR_DATA);
            Relogio.voltarParaDataReal();
            return status();
        });
        privada(s, "POST", "/api/sistema/restaurar", r -> {
            ctx.sessao().exigir(Permissao.SIMULAR_DATA);
            Relogio.voltarParaDataReal();
            BancoDeDados novo = new BancoDeDados();
            DadosIniciais.popular(novo);
            ctx.substituirBanco(novo);
            ctx.salvar();
            return status();
        });
    }

    /** Rota que exige token: associa o usuário do token à sessão só durante a requisição. */
    private void privada(ServidorWeb servidor, String metodo, String caminho, ServidorWeb.Acao acao) {
        servidor.rota(metodo, caminho, r -> {
            String login = r.token() == null ? null : sessoes.get(r.token());
            if (login == null) {
                throw new AutenticacaoException("Sessão expirada. Entre novamente.");
            }
            Usuario usuario = ctx.banco().getUsuarios().buscar(u -> u.getLogin().equals(login)).stream().findFirst()
                    .orElseThrow(() -> new AutenticacaoException("Sessão expirada. Entre novamente."));
            autenticacao.assumir(usuario);
            try {
                return acao.executar(r);
            } finally {
                autenticacao.sair();
            }
        });
    }

    private Usuario usuario() {
        return ctx.sessao().getUsuario();
    }

    /** Pedidos automáticos e contatos de troca de óleo que surgem com a passagem do tempo. */
    public void aplicarRegrasAutomaticas() {
        boolean mudou = !compras.verificarReposicao().isEmpty();
        mudou |= !relacionamento.atualizarAlertasOleo().isEmpty();
        if (mudou) {
            ctx.salvar();
        }
    }

    // ------------------------------------------------------------ sessão

    private Object status() {
        return m("sistema", "AutoService", "hoje", Relogio.hoje(), "diasSimulados", Relogio.getDiasSimulados(),
                "demonstracao", List.of(
                        m("login", "gerente", "senha", "gerente123", "nome", "Marina Duarte", "perfil", "Gerente",
                                "resumo", "Acesso total, estoque e faturamento"),
                        m("login", "atendente", "senha", "atendente123", "nome", "Lucas Ferreira", "perfil", "Atendente",
                                "resumo", "Balcão, orçamento e contatos"),
                        m("login", "joao", "senha", "mecanico123", "nome", "João Batista", "perfil", "Mecânico",
                                "resumo", "Motor, suspensão e freios"),
                        m("login", "rita", "senha", "mecanico123", "nome", "Rita Moura", "perfil", "Mecânico",
                                "resumo", "Elétrica e pesados")));
    }

    private Object login(Requisicao r) {
        Usuario usuario = autenticacao.entrar(r.corpo().texto("login"), r.corpo().texto("senha"));
        autenticacao.sair();
        String token = UUID.randomUUID().toString();
        sessoes.put(token, usuario.getLogin());
        return m("token", token, "usuario", map.usuario(usuario));
    }

    // ------------------------------------------------------------ painel

    private Object painel() {
        Usuario u = usuario();
        LocalDate hoje = Relogio.hoje();
        List<OrdemServico> ativas = ctx.banco().getOrdens().buscar(OrdemServico::isAtiva);
        List<Map<String, Object>> porStatus = new ArrayList<>();
        for (StatusOS status : StatusOS.values()) {
            if (!status.isFinal()) {
                porStatus.add(m("status", status, "nome", status.getDescricao(),
                        "quantidade", ativas.stream().filter(os -> os.getStatus() == status).count()));
            }
        }
        List<ServicoRelacionamento.AlertaVeiculo> oleo = relacionamento.alertasOleo();
        List<ServicoRelacionamento.AlertaVeiculo> oleoVencido = oleo.stream().filter(a -> a.alerta().nivel() == NivelAlerta.VENCIDA).toList();
        List<ServicoRelacionamento.AlertaVeiculo> oleoProximo = oleo.stream().filter(a -> a.alerta().nivel() == NivelAlerta.PROXIMA).toList();
        List<Peca> criticas = ctx.banco().getPecas().buscar(Peca::atingiuEstoqueMinimo);
        List<SolicitacaoCompra> pedidos = compras.listar().stream().filter(SolicitacaoCompra::isEmAndamento).toList();
        long paraEncomendar = pedidos.stream().filter(p -> p.getStatus() == StatusSolicitacao.ABERTA).count();
        List<OrdemServico> aguardando = ativas.stream().filter(os -> os.getStatus() == StatusOS.AGUARDANDO_PECA).toList();
        List<OrdemServico> vencidos = ativas.stream().filter(os -> os.getOrcamento().estaVencido(hoje)).toList();
        List<Cliente> inadimplentes = pagamentos.clientesInadimplentes();
        boolean acompanhaContatos = u.possuiPermissao(Permissao.RELACIONAMENTO_CLIENTE) || u.possuiPermissao(Permissao.VER_RELATORIOS);
        List<LembreteCliente> paraHoje = acompanhaContatos ? relacionamento.paraHoje() : List.of();

        List<Map<String, Object>> alertas = new ArrayList<>();
        if (!aguardando.isEmpty()) {
            alertas.add(alertaPainel("alto", "os", aguardando.size() + (aguardando.size() == 1 ? " OS aguardando peça" : " OS aguardando peça"),
                    aguardando.stream().map(os -> os.getNumero() + " · " + os.getVeiculo().getModelo()).collect(Collectors.joining(", ")), "ordens"));
        }
        if (!oleoVencido.isEmpty()) {
            alertas.add(alertaPainel("alto", "oleo", oleoVencido.size() + " troca(s) de óleo vencida(s)",
                    oleoVencido.stream().map(a -> a.veiculo().getMarca() + " " + a.veiculo().getModelo()).collect(Collectors.joining(", ")),
                    "relacionamento"));
        }
        if (!inadimplentes.isEmpty()) {
            alertas.add(alertaPainel("alto", "pagamento", inadimplentes.size() + " cliente(s) com boleto em atraso",
                    inadimplentes.stream().map(Cliente::getNome).collect(Collectors.joining(", ")), "relatorios"));
        }
        if (!criticas.isEmpty()) {
            alertas.add(alertaPainel("medio", "estoque", criticas.size() + " peça(s) no ponto de reposição",
                    paraEncomendar + " pedido(s) automático(s) para encomendar · "
                            + (pedidos.size() - paraEncomendar) + " a caminho", "estoque"));
        }
        if (!oleoProximo.isEmpty()) {
            alertas.add(alertaPainel("medio", "oleo", oleoProximo.size() + " troca(s) de óleo próxima(s)",
                    oleoProximo.stream().map(a -> a.veiculo().getMarca() + " " + a.veiculo().getModelo()).collect(Collectors.joining(", ")),
                    "relacionamento"));
        }
        if (!vencidos.isEmpty()) {
            alertas.add(alertaPainel("medio", "orcamento", vencidos.size() + " orçamento(s) vencido(s)",
                    vencidos.stream().map(OrdemServico::getNumero).collect(Collectors.joining(", ")) + " · revisar e reemitir", "ordens"));
        }
        if (!paraHoje.isEmpty()) {
            alertas.add(alertaPainel("medio", "contato", paraHoje.size() + " contato(s) com clientes para hoje",
                    "pós-venda, retornos de serviço e trocas de óleo", "relacionamento"));
        }

        Map<String, Object> kpis = m("osAndamento", ativas.size(), "aguardandoPeca", aguardando.size(),
                "contatosHoje", paraHoje.size(), "estoqueCritico", criticas.size(), "pedidosAndamento", pedidos.size(),
                "oleoVencido", oleoVencido.size(), "oleoProximo", oleoProximo.size(),
                "taxaRetorno", relacionamento.taxaDeRetorno());
        Map<String, Object> resposta = m("usuario", map.usuario(u), "hoje", hoje, "diasSimulados", Relogio.getDiasSimulados(),
                "kpis", kpis, "porStatus", porStatus, "alertas", alertas,
                "contatos", paraHoje.stream().limit(5).map(map::lembrete).toList(),
                "combos", recomendacao.combinacoesFrequentes(4).stream().map(map::combinacao).toList(),
                "ativas", ativas.stream().sorted(Comparator.comparing(OrdemServico::getDataAbertura).reversed())
                        .limit(8).map(map::osResumo).toList());
        if (u instanceof Mecanico) {
            resposta.put("minhas", ordens.listarAtribuidasAMim().stream().map(map::osResumo).toList());
        }
        if (u.possuiPermissao(Permissao.VER_RELATORIO_FINANCEIRO)) {
            ServicoRelatorio.Faturamento f = relatorios.faturamento(hoje.minusDays(29), hoje);
            kpis.put("faturamento30", f.total());
            kpis.put("ticketMedio", f.ticketMedio());
            resposta.put("meses", faturamentoMensal(6));
        }
        return resposta;
    }

    private static Map<String, Object> alertaPainel(String nivel, String tipo, String titulo, String texto, String destino) {
        return m("nivel", nivel, "tipo", tipo, "titulo", titulo, "texto", texto, "destino", destino);
    }

    private List<Map<String, Object>> faturamentoMensal(int meses) {
        LocalDate hoje = Relogio.hoje();
        List<Map<String, Object>> lista = new ArrayList<>();
        for (int i = meses - 1; i >= 0; i--) {
            LocalDate inicio = hoje.minusMonths(i).withDayOfMonth(1);
            LocalDate fim = i == 0 ? hoje : inicio.plusMonths(1).minusDays(1);
            ServicoRelatorio.Faturamento f = relatorios.faturamento(inicio, fim);
            lista.add(m("mes", inicio, "total", f.total(), "quantidade", f.quantidade()));
        }
        return lista;
    }

    // ------------------------------------------------------------ relacionamento e relatórios

    private Object relacionamento() {
        LocalDate hoje = Relogio.hoje();
        List<LembreteCliente> todos = relacionamento.listar();
        long paraHoje = todos.stream().filter(l -> l.isVencido(hoje)).count();
        long proximos = todos.stream().filter(l -> l.getStatus() == StatusLembrete.PENDENTE && !l.isVencido(hoje)).count();
        long aguardando = todos.stream().filter(l -> l.getStatus() == StatusLembrete.CONTATADO && l.getTipo() != TipoLembrete.POS_VENDA).count();
        return m("contatos", todos.stream().map(map::lembrete).toList(),
                "oleo", relacionamento.alertasOleo().stream().map(map::alertaVeiculo).toList(),
                "resumo", m("paraHoje", paraHoje, "proximos", proximos, "aguardandoRetorno", aguardando,
                        "taxaRetorno", relacionamento.taxaDeRetorno()));
    }

    private Object relatorios(Requisicao r) {
        Usuario u = usuario();
        ctx.sessao().exigir(Permissao.VER_RELATORIOS);
        LocalDate hoje = Relogio.hoje();
        Map<String, Object> resposta = m(
                "combos", recomendacao.combinacoesFrequentes(10).stream().map(map::combinacao).toList(),
                "atendimentosAnalisados", recomendacao.totalDeAtendimentosAnalisados(),
                "inadimplentes", relatorios.clientesInadimplentes().stream().map(c -> {
                    Map<String, Object> mapa = map.clienteResumo(c);
                    mapa.put("ordens", relatorios.pagamentosEmAtraso(c).stream().map(OrdemServico::getNumero).toList());
                    return mapa;
                }).toList(),
                "revisaoVencida", relatorios.veiculosComRevisaoVencida().stream().map(map::veiculo).toList(),
                "pecasRepor", relatorios.pecasParaRepor().stream().map(map::peca).toList(),
                "porStatus", relatorios.contagemPorStatus().entrySet().stream()
                        .map(e -> m("status", e.getKey(), "nome", e.getKey().getDescricao(), "quantidade", e.getValue())).toList());
        if (u.possuiPermissao(Permissao.VER_RELATORIO_FINANCEIRO)) {
            LocalDate inicio = data(r.consulta("inicio", hoje.minusDays(89).toString()));
            LocalDate fim = data(r.consulta("fim", hoje.toString()));
            ServicoRelatorio.Faturamento f = relatorios.faturamento(inicio, fim);
            resposta.put("faturamento", m("inicio", f.inicio(), "fim", f.fim(), "total", f.total(), "quantidade", f.quantidade(),
                    "ticketMedio", f.ticketMedio(),
                    "porForma", linhas(f.porForma()), "porMecanico", linhas(f.porMecanico())));
            resposta.put("meses", faturamentoMensal(6));
        }
        return resposta;
    }

    private static List<Map<String, Object>> linhas(List<ServicoRelatorio.Linha> linhas) {
        return linhas.stream().map(l -> m("rotulo", l.rotulo(), "quantidade", l.quantidade(), "valor", l.valor())).toList();
    }

    // ------------------------------------------------------------ cadastros com vários campos

    private Object cadastrarVeiculo(Requisicao r) {
        Corpo c = r.corpo();
        long clienteId = c.id("clienteId");
        int km = c.inteiro("km");
        int kmRevisao = c.tem("kmRevisao") ? c.inteiro("kmRevisao") : km;
        Veiculo veiculo = clientes.cadastrarVeiculo(clienteId, tipoVeiculo(c.texto("tipo")), c.texto("placa"),
                c.texto("marca"), c.texto("modelo"), c.inteiro("ano"), km, kmRevisao);
        if (c.tem("kmOleo") && c.tem("dataOleo")) {
            clientes.informarTrocaOleo(veiculo.getId(), c.inteiro("kmOleo"), data(c.texto("dataOleo")));
        }
        return map.veiculo(veiculo);
    }

    private static TipoVeiculo tipoVeiculo(String texto) {
        try {
            return TipoVeiculo.valueOf(texto.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new DadoInvalidoException("Tipo de veículo desconhecido: " + texto);
        }
    }

    private Object cadastrarUsuario(Requisicao r) {
        Corpo c = r.corpo();
        Usuario novo = switch (c.texto("perfil").toUpperCase()) {
            case "GERENTE" -> usuarios.cadastrar(c.texto("nome"), c.texto("login"), c.texto("senha"), Perfil.GERENTE);
            case "ATENDENTE" -> usuarios.cadastrar(c.texto("nome"), c.texto("login"), c.texto("senha"), Perfil.ATENDENTE);
            case "MECANICO" -> {
                Set<Especialidade> especialidades = EnumSet.noneOf(Especialidade.class);
                for (Object e : c.lista("especialidades")) {
                    especialidades.add(Especialidade.valueOf(String.valueOf(e)));
                }
                yield usuarios.cadastrarMecanico(c.texto("nome"), c.texto("login"), c.texto("senha"), especialidades,
                        c.logico("pesados"), c.tem("capacidade") ? c.inteiro("capacidade") : 2);
            }
            default -> throw new DadoInvalidoException("Perfil desconhecido: " + c.texto("perfil"));
        };
        return map.usuario(novo);
    }

    private Map<String, Object> detalhe(long osId) {
        return map.osDetalhe(ordens.obter(osId), usuario());
    }

    private static List<String> numeros(List<OrdemServico> lista) {
        return lista.stream().map(OrdemServico::getNumero).toList();
    }

    private static LocalDate data(String texto) {
        try {
            return LocalDate.parse(texto);
        } catch (DateTimeParseException e) {
            throw new DadoInvalidoException("Data inválida (use aaaa-mm-dd): " + texto);
        }
    }
}
