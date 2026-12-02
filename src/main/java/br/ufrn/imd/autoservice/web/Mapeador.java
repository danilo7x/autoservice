package br.ufrn.imd.autoservice.web;

import br.ufrn.imd.autoservice.modelo.AlertaOleo;
import br.ufrn.imd.autoservice.modelo.Cliente;
import br.ufrn.imd.autoservice.modelo.EventoOS;
import br.ufrn.imd.autoservice.modelo.ItemOrcamento;
import br.ufrn.imd.autoservice.modelo.LembreteCliente;
import br.ufrn.imd.autoservice.modelo.Mecanico;
import br.ufrn.imd.autoservice.modelo.Orcamento;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Pagamento;
import br.ufrn.imd.autoservice.modelo.PagamentoBoleto;
import br.ufrn.imd.autoservice.modelo.PagamentoCartao;
import br.ufrn.imd.autoservice.modelo.Peca;
import br.ufrn.imd.autoservice.modelo.Servico;
import br.ufrn.imd.autoservice.modelo.SolicitacaoCompra;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.Veiculo;
import br.ufrn.imd.autoservice.modelo.enums.TipoVeiculo;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.modelo.enums.StatusOS;
import br.ufrn.imd.autoservice.servico.Contexto;
import br.ufrn.imd.autoservice.servico.ServicoCompras;
import br.ufrn.imd.autoservice.servico.ServicoPagamento;
import br.ufrn.imd.autoservice.servico.ServicoRecomendacao;
import br.ufrn.imd.autoservice.servico.ServicoRelacionamento;
import br.ufrn.imd.autoservice.util.Relogio;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Converte objetos do domínio em mapas para JSON (a interface nunca vê as classes do modelo). */
public class Mapeador {

    private final Contexto ctx;
    private final ServicoRelacionamento relacionamento;
    private final ServicoRecomendacao recomendacao;
    private final ServicoCompras compras;
    private final ServicoPagamento pagamentos;
    private final Map<String, Veiculo> amostras = new LinkedHashMap<>();

    public Mapeador(Contexto ctx) {
        this.ctx = ctx;
        this.relacionamento = new ServicoRelacionamento(ctx);
        this.recomendacao = new ServicoRecomendacao(ctx);
        this.compras = new ServicoCompras(ctx);
        this.pagamentos = new ServicoPagamento(ctx);
        // veículos de amostra para mostrar o preço polimórfico de cada serviço por tipo
        Cliente amostra = new Cliente("Amostra", "529.982.247-25", "84999999999", "");
        for (TipoVeiculo tipo : TipoVeiculo.values()) {
            amostras.put(tipo.getDescricao(), new Veiculo(tipo, "AAA1A1" + tipo.ordinal(), "-", "-", 2020, 0, 0, amostra));
        }
    }

    static Map<String, Object> m(Object... chavesEValores) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        for (int i = 0; i < chavesEValores.length; i += 2) {
            mapa.put((String) chavesEValores[i], chavesEValores[i + 1]);
        }
        return mapa;
    }

    // ------------------------------------------------------------ usuários

    public Map<String, Object> usuario(Usuario u) {
        Map<String, Object> mapa = m("id", u.getId(), "nome", u.getNome(), "login", u.getLogin(), "perfil", u.getPerfil().getDescricao(),
                "perfilCodigo", u.getPerfil().name(), "situacao", u.isAtivo() ? "Ativo" : "Desativado", "ativo", u.isAtivo(),
                "descontoMaximo", u.getDescontoMaximo(), "iniciais", iniciais(u.getNome()),
                "permissoes", u.getPermissoes().stream().map(Enum::name).sorted().toList());
        if (u instanceof Mecanico mec) {
            mapa.put("especialidades", mec.getEspecialidades().stream().map(Enum::name).toList());
            mapa.put("especialidadesTexto", mec.getEspecialidadesTexto());
            mapa.put("habilitadoPesados", mec.isHabilitadoPesados());
            mapa.put("capacidade", mec.getCapacidadeSimultanea());
            mapa.put("osEmExecucao", mec.getOsEmExecucao());
        }
        return mapa;
    }

    private static String iniciais(String nome) {
        String[] partes = nome.trim().split("\\s+");
        String primeira = partes[0].substring(0, 1);
        String ultima = partes.length > 1 ? partes[partes.length - 1].substring(0, 1) : "";
        return (primeira + ultima).toUpperCase();
    }

    // ------------------------------------------------------------ clientes e veículos

    public Map<String, Object> clienteResumo(Cliente c) {
        return m("id", c.getId(), "nome", c.getNome(), "cpf", c.getCpfFormatado(), "telefone", c.getTelefone(),
                "email", c.getEmail(), "iniciais", iniciais(c.getNome()), "qtdVeiculos", c.getVeiculos().size(),
                "veiculos", c.getVeiculos().stream().map(this::veiculoCurto).toList(),
                "inadimplente", pagamentos.estaInadimplente(c));
    }

    public Map<String, Object> cliente(Cliente c) {
        Map<String, Object> mapa = clienteResumo(c);
        mapa.put("veiculos", c.getVeiculos().stream().map(this::veiculo).toList());
        mapa.put("ordens", ctx.banco().getOrdens().buscar(os -> os.getCliente() == c).stream()
                .sorted((a, b) -> b.getDataAbertura().compareTo(a.getDataAbertura())).map(this::osResumo).toList());
        mapa.put("contatos", ctx.banco().getLembretes().buscar(l -> l.getCliente() == c).stream()
                .sorted((a, b) -> b.getDataPrevista().compareTo(a.getDataPrevista())).map(this::lembrete).toList());
        return mapa;
    }

    public Map<String, Object> veiculoCurto(Veiculo v) {
        return m("id", v.getId(), "tipo", v.getTipo().getDescricao(), "tipoCodigo", v.getTipo().name(), "placa", v.getPlacaFormatada(), "descricao", v.getDescricao(),
                "modelo", v.getMarca() + " " + v.getModelo());
    }

    public Map<String, Object> veiculo(Veiculo v) {
        LocalDate hoje = Relogio.hoje();
        int kmEstimado = relacionamento.estimarKmAtual(v, hoje);
        OrdemServico ativa = ctx.banco().getOrdens().buscar(os -> os.getVeiculo() == v && os.isAtiva()).stream()
                .findFirst().orElse(null);
        Map<String, Object> mapa = veiculoCurto(v);
        mapa.putAll(m("marca", v.getMarca(), "modeloNome", v.getModelo(), "ano", v.getAno(),
                "km", v.getQuilometragem(), "kmEstimado", kmEstimado, "fator", v.getFatorMaoDeObra(),
                "exigePesados", v.exigeMecanicoPesados(),
                "revisao", m("intervalo", v.getIntervaloRevisaoKm(), "kmUltima", v.getKmUltimaRevisao(),
                        "kmDesde", v.getKmDesdeUltimaRevisao(), "kmProxima", v.getKmProximaRevisao(), "vencida", v.isRevisaoVencida()),
                "oleo", alerta(v.avaliarTrocaOleo(hoje, kmEstimado)),
                "cliente", m("id", v.getProprietario().getId(), "nome", v.getProprietario().getNome(),
                        "telefone", v.getProprietario().getTelefone()),
                "osAtiva", ativa == null ? null : m("id", ativa.getId(), "numero", ativa.getNumero(),
                        "status", ativa.getStatus(), "statusNome", ativa.getStatus().getDescricao())));
        return mapa;
    }

    public Map<String, Object> alerta(AlertaOleo a) {
        return m("nivel", a.nivel(), "nivelNome", a.nivel().getDescricao(), "percentual", a.percentual(),
                "percentualKm", a.percentualKm(), "percentualTempo", a.percentualTempo(), "kmDesde", a.kmDesdeTroca(),
                "intervaloKm", a.intervaloKm(), "diasDesde", a.diasDesdeTroca(), "intervaloMeses", a.intervaloMeses(),
                "dataUltima", a.dataUltimaTroca(), "kmUltima", a.kmUltimaTroca(), "vencimentoTempo", a.vencimentoPorTempo(),
                "motivo", a.motivo());
    }

    // ------------------------------------------------------------ estoque e catálogo

    public Map<String, Object> peca(Peca p) {
        SolicitacaoCompra pedido = compras.pedidoEmAndamento(p).orElse(null);
        return m("id", p.getId(), "codigo", p.getCodigo(), "descricao", p.getDescricao(), "categoria", p.getCategoria(),
                "fornecedor", p.getFornecedor(), "preco", p.getPrecoUnitario(), "estoque", p.getQuantidadeEstoque(),
                "minimo", p.getEstoqueMinimo(), "situacao", p.getSituacao(), "sugestao", p.getSugestaoCompra(),
                "pedido", pedido == null ? null : m("id", pedido.getId(), "numero", pedido.getNumero(),
                        "status", pedido.getStatus(), "statusNome", pedido.getStatus().getDescricao(),
                        "quantidade", pedido.getQuantidade()));
    }

    public Map<String, Object> servico(Servico s) {
        List<Map<String, Object>> precos = new ArrayList<>();
        amostras.forEach((rotulo, v) -> precos.add(m("tipo", rotulo, "fator", v.getFatorMaoDeObra(),
                "preco", v.calcularMaoDeObra(s.getPrecoBase()))));
        return m("id", s.getId(), "codigo", s.getCodigo(), "descricao", s.getDescricao(), "precoBase", s.getPrecoBase(),
                "especialidade", s.getEspecialidade(), "especialidadeNome", s.getEspecialidade().getDescricao(),
                "revisao", s.isRevisao(), "trocaOleo", s.isTrocaOleo(), "diasRetorno", s.getDiasRetorno(),
                "motivoRetorno", s.getMotivoRetorno(), "precos", precos);
    }

    public Map<String, Object> solicitacao(SolicitacaoCompra s) {
        Peca p = s.getPeca();
        LocalDate hoje = Relogio.hoje();
        return m("id", s.getId(), "numero", s.getNumero(), "status", s.getStatus(), "statusNome", s.getStatus().getDescricao(),
                "quantidade", s.getQuantidade(), "automatica", s.isAutomatica(), "motivo", s.getMotivo(),
                "criadaEm", s.getDataCriacao(), "encomendadaEm", s.getDataEncomenda(), "recebidaEm", s.getDataRecebimento(),
                "previsao", s.getPrevisaoEntrega(), "atrasada", s.isAtrasada(hoje), "custo", s.getCustoEstimado(),
                "encomendadaPor", s.getEncomendadaPor(), "recebidaPor", s.getRecebidaPor(),
                "motivoCancelamento", s.getMotivoCancelamento(),
                "peca", m("id", p.getId(), "codigo", p.getCodigo(), "descricao", p.getDescricao(), "fornecedor", p.getFornecedor(),
                        "categoria", p.getCategoria(), "estoque", p.getQuantidadeEstoque(), "minimo", p.getEstoqueMinimo(),
                        "preco", p.getPrecoUnitario()));
    }

    // ------------------------------------------------------------ ordens de serviço

    public Map<String, Object> osResumo(OrdemServico os) {
        LocalDate hoje = Relogio.hoje();
        Pagamento p = os.getPagamento();
        return m("id", os.getId(), "numero", os.getNumero(), "status", os.getStatus(), "statusNome", os.getStatus().getDescricao(),
                "veiculo", veiculoCurto(os.getVeiculo()),
                "cliente", m("id", os.getCliente().getId(), "nome", os.getCliente().getNome()),
                "mecanico", os.getMecanico() == null ? null
                        : m("id", os.getMecanico().getId(), "nome", os.getMecanico().getNome(), "iniciais", iniciais(os.getMecanico().getNome())),
                "problema", os.getDescricaoProblema(), "total", os.getValorTotal(), "abertura", os.getDataAbertura(),
                "diasAberta", ChronoUnit.DAYS.between(os.getDataAbertura().toLocalDate(), hoje),
                "garantia", os.isGarantia(), "orcamentoVencido", os.getOrcamento().estaVencido(hoje),
                "aguardandoCompensacao", p != null && !p.isConfirmado(), "itens", os.getOrcamento().getItens().size(),
                "entrega", os.getDataEntrega());
    }

    public Map<String, Object> osDetalhe(OrdemServico os, Usuario usuario) {
        LocalDate hoje = Relogio.hoje();
        Orcamento orc = os.getOrcamento();
        Map<String, Object> mapa = osResumo(os);
        List<Map<String, Object>> itens = new ArrayList<>();
        List<ItemOrcamento> lista = orc.getItens();
        for (int i = 0; i < lista.size(); i++) {
            ItemOrcamento item = lista.get(i);
            itens.add(m("indice", i, "tipo", item.getTipo(), "codigo", item.getCodigo(), "descricao", item.getDescricao(),
                    "quantidade", item.getQuantidade(), "unitario", item.getValorUnitario(), "subtotal", item.calcularSubtotal(),
                    "coberto", item.isCobertoPorGarantia(), "disponivel", item.recursoDisponivel()));
        }
        Pagamento p = os.getPagamento();
        Map<String, Object> pagamento = null;
        if (p != null) {
            pagamento = m("forma", p.getForma(), "detalhe", p.detalhar(), "valorFinal", p.calcularValorFinal(),
                    "status", p.getStatus(), "confirmado", p.isConfirmado(), "confirmadoEm", p.getDataConfirmacao());
            if (p instanceof PagamentoBoleto b) {
                pagamento.put("vencimento", b.getVencimento());
                pagamento.put("linhaDigitavel", b.getLinhaDigitavel());
                pagamento.put("emAtraso", b.estaEmAtraso(hoje));
            }
            if (p instanceof PagamentoCartao c) {
                pagamento.put("bandeira", c.getBandeira());
            }
        }
        List<Map<String, Object>> historico = new ArrayList<>();
        for (EventoOS e : os.getHistorico()) {
            historico.add(m("data", e.getDataHora(), "usuario", e.getUsuario(), "mudanca", e.isMudancaDeStatus(),
                    "de", e.getStatusAnterior() == null ? null : e.getStatusAnterior().getDescricao(),
                    "para", e.getStatusNovo().getDescricao(), "descricao", e.getDescricao()));
        }
        mapa.putAll(m("veiculo", veiculo(os.getVeiculo()), "kmEntrada", os.getKmEntrada(), "itens", itens,
                "subtotal", orc.getSubtotal(), "percentualDesconto", orc.getPercentualDesconto(), "desconto", orc.getValorDesconto(),
                "descontoPor", orc.getDescontoAutorizadoPor(), "emitido", orc.isEmitido(), "dataEmissao", orc.getDataEmissao(),
                "validade", orc.getDataValidade(), "dataAprovacao", orc.getDataAprovacao(),
                "especialidades", os.getEspecialidadesExigidas().stream().map(e -> e.getDescricao()).toList(),
                "pagamento", pagamento, "conclusao", os.getDataConclusao(), "motivoCancelamento", os.getMotivoCancelamento(),
                "garantiaInfo", os.getGarantia() == null ? null : m("ate", os.getGarantia().getDataFim(),
                        "kmLimite", os.getGarantia().getKmLimite(), "acionamentos", os.getGarantia().getAcionamentos(),
                        "vigente", os.getGarantia().estaVigente(hoje, os.getVeiculo().getQuilometragem())),
                "origemGarantia", os.getOrigemGarantia() == null ? null
                        : m("id", os.getOrigemGarantia().getId(), "numero", os.getOrigemGarantia().getNumero()),
                "proximos", os.getStatus().getProximos().stream().map(StatusOS::getDescricao).toList(),
                "historico", historico, "acoes", acoes(os, usuario),
                "recomendacoes", recomendacao.recomendarPara(os).stream().map(this::recomendacao).toList()));
        return mapa;
    }

    /** Ações que a interface oferece para a OS, conforme o status e as permissões de quem está logado. */
    private List<String> acoes(OrdemServico os, Usuario u) {
        boolean orcar = u.possuiPermissao(Permissao.ELABORAR_ORCAMENTO);
        boolean aprovar = u.possuiPermissao(Permissao.APROVAR_ORCAMENTO);
        boolean atribuir = u.possuiPermissao(Permissao.ATRIBUIR_MECANICO);
        boolean executar = u.possuiPermissao(Permissao.EXECUTAR_OS) && u.podeOperar(os);
        boolean receber = u.possuiPermissao(Permissao.REGISTRAR_PAGAMENTO);
        boolean entregar = u.possuiPermissao(Permissao.ENTREGAR_VEICULO);
        boolean cancelar = u.possuiPermissao(Permissao.CANCELAR_OS);
        List<String> acoes = new ArrayList<>();
        switch (os.getStatus()) {
            case ABERTA -> {
                adicionarSe(acoes, orcar, "EDITAR_ORCAMENTO", "EMITIR");
                adicionarSe(acoes, atribuir, "ATRIBUIR");
                adicionarSe(acoes, cancelar, "CANCELAR");
            }
            case ORCADA -> {
                adicionarSe(acoes, aprovar, "APROVAR", "RECUSAR");
                adicionarSe(acoes, orcar, "REVISAR");
                adicionarSe(acoes, atribuir, "ATRIBUIR");
                adicionarSe(acoes, cancelar, "CANCELAR");
            }
            case APROVADA -> {
                adicionarSe(acoes, executar, "INICIAR");
                adicionarSe(acoes, atribuir, "ATRIBUIR");
                adicionarSe(acoes, cancelar, "CANCELAR");
            }
            case AGUARDANDO_PECA -> {
                adicionarSe(acoes, executar, "RETOMAR");
                adicionarSe(acoes, atribuir, "ATRIBUIR");
                adicionarSe(acoes, cancelar, "CANCELAR");
            }
            case EM_EXECUCAO -> adicionarSe(acoes, executar, "CONCLUIR");
            case CONCLUIDA -> {
                Pagamento p = os.getPagamento();
                adicionarSe(acoes, receber && p == null && os.getValorTotal().signum() > 0, "PAGAR");
                adicionarSe(acoes, receber && p != null && !p.isConfirmado(), "COMPENSAR");
                adicionarSe(acoes, entregar, "ENTREGAR");
            }
            case ENTREGUE -> adicionarSe(acoes, u.possuiPermissao(Permissao.ACIONAR_GARANTIA) && os.getGarantia() != null
                    && !Relogio.hoje().isAfter(os.getGarantia().getDataFim()), "GARANTIA");
            case CANCELADA -> {
                // estado final: nenhuma ação
            }
        }
        return acoes;
    }

    private static void adicionarSe(List<String> acoes, boolean condicao, String... codigos) {
        if (condicao) {
            acoes.addAll(List.of(codigos));
        }
    }

    public Map<String, Object> recomendacao(ServicoRecomendacao.Recomendacao r) {
        return m("servicoId", r.servico().getId(), "codigo", r.servico().getCodigo(), "descricao", r.servico().getDescricao(),
                "tipo", r.tipo(), "forca", r.forca(), "motivo", r.motivo(), "preco", r.preco());
    }

    public Map<String, Object> combinacao(ServicoRecomendacao.Combinacao c) {
        return m("origem", m("codigo", c.origem().getCodigo(), "descricao", c.origem().getDescricao()),
                "sugerido", m("codigo", c.sugerido().getCodigo(), "descricao", c.sugerido().getDescricao()),
                "juntos", c.juntos(), "totalOrigem", c.totalOrigem(), "percentual", c.percentual(),
                "percentualInverso", c.percentualInverso());
    }

    public Map<String, Object> pagamentoOpcao(Pagamento p) {
        String codigo = p.getForma().equals("Cartão") ? "CARTAO_" + ((PagamentoCartao) p).getParcelas() : p.getForma().toUpperCase();
        Map<String, Object> mapa = m("codigo", codigo, "forma", p.getForma(), "detalhe", p.detalhar(),
                "valorFinal", p.calcularValorFinal(), "confirmaNaHora", !(p instanceof PagamentoBoleto));
        if (p instanceof PagamentoCartao c) {
            mapa.put("parcelas", c.getParcelas());
            mapa.put("valorParcela", c.getValorParcela());
        }
        return mapa;
    }

    // ------------------------------------------------------------ relacionamento

    public Map<String, Object> lembrete(LembreteCliente l) {
        LocalDate hoje = Relogio.hoje();
        String mensagem = l.montarMensagem(hoje);
        String whatsapp = "https://wa.me/55" + l.getCliente().getTelefoneDigitos() + "?text="
                + URLEncoder.encode(mensagem, StandardCharsets.UTF_8).replace("+", "%20");
        return m("id", l.getId(), "tipo", l.getTipo(), "tipoNome", l.getTipo().getDescricao(), "titulo", l.getTitulo(),
                "recomendacao", l.getRecomendacao(), "status", l.getStatus(), "statusNome", l.getStatus().getDescricao(),
                "dataReferencia", l.getDataReferencia(), "dataPrevista", l.getDataPrevista(), "vencido", l.isVencido(hoje),
                "diasAtraso", l.diasDeAtraso(hoje), "mensagem", mensagem, "whatsapp", whatsapp,
                "cliente", m("id", l.getCliente().getId(), "nome", l.getCliente().getNome(), "telefone", l.getCliente().getTelefone(),
                        "iniciais", iniciais(l.getCliente().getNome())),
                "veiculo", veiculoCurto(l.getVeiculo()),
                "osOrigem", l.getOsOrigem() == null ? null : m("id", l.getOsOrigem().getId(), "numero", l.getOsOrigem().getNumero()),
                "osRetorno", l.getOsRetorno() == null ? null : m("id", l.getOsRetorno().getId(), "numero", l.getOsRetorno().getNumero()),
                "dataContato", l.getDataContato(), "contatadoPor", l.getContatadoPor(), "observacao", l.getObservacao());
    }

    public Map<String, Object> alertaVeiculo(ServicoRelacionamento.AlertaVeiculo a) {
        Map<String, Object> mapa = alerta(a.alerta());
        mapa.put("veiculo", veiculoCurto(a.veiculo()));
        mapa.put("cliente", m("id", a.veiculo().getProprietario().getId(), "nome", a.veiculo().getProprietario().getNome(),
                "telefone", a.veiculo().getProprietario().getTelefone()));
        mapa.put("kmEstimado", a.kmEstimado());
        return mapa;
    }
}
