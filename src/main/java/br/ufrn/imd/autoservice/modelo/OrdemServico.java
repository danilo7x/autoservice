package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.EstoqueInsuficienteException;
import br.ufrn.imd.autoservice.excecao.MecanicoIndisponivelException;
import br.ufrn.imd.autoservice.excecao.PagamentoPendenteException;
import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.excecao.TransicaoInvalidaException;
import br.ufrn.imd.autoservice.modelo.enums.Especialidade;
import br.ufrn.imd.autoservice.modelo.enums.StatusOS;
import br.ufrn.imd.autoservice.util.Datas;
import br.ufrn.imd.autoservice.util.Moeda;
import br.ufrn.imd.autoservice.util.Validacao;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ordem de Serviço: classe com estado dinâmico e ponto central do domínio.
 * Toda mudança de status passa por validarTransicao(), que consulta a máquina de estados de StatusOS,
 * e fica registrada no histórico com usuário e data.
 */
public class OrdemServico extends Entidade {

    private static final long serialVersionUID = 1L;

    private final Veiculo veiculo;
    private final Cliente cliente;
    private final String descricaoProblema;
    private final int kmEntrada;
    private final LocalDateTime dataAbertura;
    private final OrdemServico origemGarantia;
    private final Orcamento orcamento = new Orcamento();
    private final List<EventoOS> historico = new ArrayList<>();
    private StatusOS status;
    private Mecanico mecanico;
    private Pagamento pagamento;
    private Garantia garantia;
    private LocalDateTime dataConclusao;
    private LocalDateTime dataEntrega;
    private String motivoCancelamento;

    public OrdemServico(Veiculo veiculo, int kmAtual, String descricaoProblema, Usuario responsavel, LocalDateTime agora) {
        this(veiculo, kmAtual, descricaoProblema, responsavel, agora, null);
    }

    private OrdemServico(Veiculo veiculo, int kmAtual, String descricaoProblema, Usuario responsavel,
                         LocalDateTime agora, OrdemServico origemGarantia) {
        this.veiculo = Objects.requireNonNull(veiculo, "Veículo é obrigatório.");
        this.descricaoProblema = Validacao.textoObrigatorio(descricaoProblema, "Descrição do problema");
        veiculo.atualizarQuilometragem(kmAtual);
        this.kmEntrada = kmAtual;
        this.cliente = veiculo.getProprietario();
        this.dataAbertura = agora;
        this.origemGarantia = origemGarantia;
        this.status = StatusOS.ABERTA;
        String descricao = origemGarantia == null
                ? "OS aberta"
                : "OS de garantia aberta (origem: " + origemGarantia.getNumero() + ")";
        historico.add(new EventoOS(agora, responsavel.getLogin(), null, StatusOS.ABERTA, descricao));
    }

    // ------------------------------------------------------------ orçamento

    public void adicionarServico(Servico servico) {
        exigirOrcamentoEditavel();
        ItemServico item = new ItemServico(servico, veiculo.calcularMaoDeObra(servico.getPrecoBase()));
        aplicarCoberturaDeGarantia(item);
        orcamento.adicionarItem(item);
    }

    public void adicionarPeca(Peca peca, int quantidade) {
        exigirOrcamentoEditavel();
        ItemPeca item = new ItemPeca(peca, quantidade);
        aplicarCoberturaDeGarantia(item);
        orcamento.adicionarItem(item);
    }

    public void removerItem(int indice) {
        exigirOrcamentoEditavel();
        orcamento.removerItem(indice);
    }

    public void aplicarDesconto(BigDecimal percentual, Usuario autorizador) {
        exigirOrcamentoEditavel();
        orcamento.aplicarDesconto(percentual, autorizador);
    }

    /** RN: na OS de garantia, itens que constavam na OS original não são cobrados. */
    private void aplicarCoberturaDeGarantia(ItemOrcamento item) {
        if (origemGarantia != null && origemGarantia.getOrcamento().contemItem(item.getChave())) {
            item.marcarCoberturaGarantia();
        }
    }

    private void exigirOrcamentoEditavel() {
        if (status != StatusOS.ABERTA) {
            throw new RegraNegocioException("Itens e descontos só podem ser alterados com a OS Aberta (atual: "
                    + status.getDescricao() + ").");
        }
    }

    // ------------------------------------------------------------ ciclo de vida

    public void emitirOrcamento(Usuario usuario, LocalDateTime agora) {
        validarTransicao(StatusOS.ORCADA);
        orcamento.emitir(agora.toLocalDate());
        mudarStatus(StatusOS.ORCADA, usuario, agora, "Orçamento emitido: " + Moeda.formatar(orcamento.getTotal())
                + ", válido até " + Datas.formatar(orcamento.getDataValidade()));
    }

    public void revisarOrcamento(Usuario usuario, LocalDateTime agora, String motivo) {
        validarTransicao(StatusOS.ABERTA);
        String justificativa = Validacao.textoObrigatorio(motivo, "Motivo da revisão");
        orcamento.reabrir();
        mudarStatus(StatusOS.ABERTA, usuario, agora, "Orçamento reaberto para revisão: " + justificativa);
    }

    public void aprovarOrcamento(Usuario usuario, LocalDateTime agora) {
        validarTransicao(StatusOS.APROVADA);
        orcamento.aprovar(agora.toLocalDate());
        mudarStatus(StatusOS.APROVADA, usuario, agora, "Orçamento aprovado pelo cliente");
    }

    public void atribuirMecanico(Mecanico novoMecanico, Usuario usuario, LocalDateTime agora) {
        if (status.isFinal() || status == StatusOS.EM_EXECUCAO || status == StatusOS.CONCLUIDA) {
            throw new RegraNegocioException("Não é possível atribuir mecânico com a OS " + status.getDescricao() + ".");
        }
        if (!novoMecanico.isAtivo()) {
            throw new MecanicoIndisponivelException(novoMecanico.getNome() + " está desativado(a).");
        }
        novoMecanico.verificarQualificacao(this);
        this.mecanico = novoMecanico;
        registrarEvento(usuario, agora, "Mecânico atribuído: " + novoMecanico.getNome());
    }

    /**
     * Inicia (ou retoma) a execução. Tudo ou nada: se faltar alguma peça, nada é baixado
     * e a OS vai para AGUARDANDO_PECA.
     *
     * @return true se a execução começou; false se a OS passou a aguardar peça
     */
    public boolean iniciarExecucao(Usuario usuario, LocalDateTime agora) {
        validarTransicao(StatusOS.EM_EXECUCAO);
        if (mecanico == null) {
            throw new RegraNegocioException("Atribua um mecânico antes de iniciar a execução.");
        }
        mecanico.verificarQualificacao(this);

        List<ItemOrcamento> semEstoque = orcamento.getItens().stream()
                .filter(item -> !item.recursoDisponivel())
                .toList();
        if (!semEstoque.isEmpty()) {
            String pecas = semEstoque.stream().map(ItemOrcamento::getDescricao).collect(Collectors.joining(", "));
            if (status == StatusOS.AGUARDANDO_PECA) {
                throw new EstoqueInsuficienteException("Peça(s) ainda sem estoque: " + pecas + ".");
            }
            mudarStatus(StatusOS.AGUARDANDO_PECA, usuario, agora, "Sem estoque: " + pecas);
            return false;
        }

        mecanico.assumirExecucao();
        orcamento.getItens().forEach(ItemOrcamento::consumirRecurso);
        mudarStatus(StatusOS.EM_EXECUCAO, usuario, agora, "Execução iniciada por " + mecanico.getNome());
        return true;
    }

    public void concluir(Usuario usuario, LocalDateTime agora, String laudo) {
        validarTransicao(StatusOS.CONCLUIDA);
        String textoLaudo = Validacao.textoObrigatorio(laudo, "Laudo técnico");
        mecanico.liberarExecucao();
        if (orcamento.contemRevisao()) {
            veiculo.registrarRevisao();
        }
        if (orcamento.contemTrocaOleo()) {
            veiculo.registrarTrocaOleo(agora.toLocalDate());
        }
        dataConclusao = agora;
        mudarStatus(StatusOS.CONCLUIDA, usuario, agora, "Serviço concluído. Laudo: " + textoLaudo);
    }

    public void verificarPodeReceberPagamento() {
        if (status != StatusOS.CONCLUIDA) {
            throw new RegraNegocioException("O pagamento é registrado com a OS Concluída (atual: " + status.getDescricao() + ").");
        }
        if (getValorTotal().signum() == 0) {
            throw new RegraNegocioException("Esta OS não tem valor a pagar (coberta pela garantia). Entregue o veículo diretamente.");
        }
        if (pagamento != null) {
            throw new RegraNegocioException("A OS já tem pagamento registrado (" + pagamento.getForma() + ", "
                    + pagamento.getStatus().getDescricao() + ").");
        }
    }

    public void registrarPagamento(Pagamento novoPagamento, Usuario usuario, LocalDateTime agora) {
        verificarPodeReceberPagamento();
        if (novoPagamento.getValorBase().compareTo(getValorTotal()) != 0) {
            throw new RegraNegocioException("O valor do pagamento difere do total da OS.");
        }
        novoPagamento.processar(agora);
        this.pagamento = novoPagamento;
        registrarEvento(usuario, agora, "Pagamento " + novoPagamento.getForma() + " de "
                + Moeda.formatar(novoPagamento.calcularValorFinal()) + " (" + novoPagamento.getStatus().getDescricao() + ")");
    }

    public void confirmarCompensacao(Usuario usuario, LocalDateTime agora) {
        if (pagamento == null) {
            throw new RegraNegocioException("A " + getNumero() + " não tem pagamento registrado.");
        }
        pagamento.registrarCompensacao(agora);
        registrarEvento(usuario, agora, "Compensação do " + pagamento.getForma().toLowerCase() + " confirmada");
    }

    /** RN: só entrega com pagamento confirmado (exceto OS sem valor). Gera a garantia. */
    public void entregar(Usuario usuario, LocalDateTime agora) {
        validarTransicao(StatusOS.ENTREGUE);
        if (getValorTotal().signum() > 0) {
            if (pagamento == null) {
                throw new PagamentoPendenteException("Registre o pagamento antes de entregar o veículo.");
            }
            if (!pagamento.isConfirmado()) {
                throw new PagamentoPendenteException("Pagamento via " + pagamento.getForma()
                        + " aguardando compensação. O veículo só é liberado após a confirmação.");
            }
        }
        dataEntrega = agora;
        String descricao;
        if (origemGarantia == null) {
            garantia = new Garantia(agora.toLocalDate(), veiculo.getQuilometragem(), veiculo.getKmCoberturaGarantia());
            descricao = "Veículo entregue. Garantia " + garantia;
        } else {
            descricao = "Veículo entregue (atendimento em garantia da " + origemGarantia.getNumero() + ")";
        }
        mudarStatus(StatusOS.ENTREGUE, usuario, agora, descricao);
    }

    public void cancelar(Usuario usuario, LocalDateTime agora, String motivo) {
        validarTransicao(StatusOS.CANCELADA);
        motivoCancelamento = Validacao.textoObrigatorio(motivo, "Motivo do cancelamento");
        mudarStatus(StatusOS.CANCELADA, usuario, agora, "Cancelada: " + motivoCancelamento);
    }

    /** Abre uma nova OS de garantia a partir desta, se a garantia estiver vigente. */
    public OrdemServico abrirGarantia(int kmAtual, String problema, Usuario usuario, LocalDateTime agora) {
        if (garantia == null) {
            throw new RegraNegocioException("A " + getNumero()
                    + " não tem garantia: ela é gerada na entrega de uma OS comum.");
        }
        garantia.verificarVigencia(agora.toLocalDate(), kmAtual);
        OrdemServico nova = new OrdemServico(veiculo, kmAtual, problema, usuario, agora, this);
        garantia.registrarAcionamento();
        return nova;
    }

    // ------------------------------------------------------------ estado

    private void validarTransicao(StatusOS destino) {
        if (!status.podeIrPara(destino)) {
            throw new TransicaoInvalidaException(status, destino);
        }
    }

    private void mudarStatus(StatusOS destino, Usuario usuario, LocalDateTime agora, String descricao) {
        validarTransicao(destino);
        StatusOS anterior = status;
        status = destino;
        historico.add(new EventoOS(agora, usuario.getLogin(), anterior, destino, descricao));
    }

    private void registrarEvento(Usuario usuario, LocalDateTime agora, String descricao) {
        historico.add(new EventoOS(agora, usuario.getLogin(), status, status, descricao));
    }

    // ------------------------------------------------------------ consultas

    public String getNumero() {
        return getId() == null ? "OS (nova)" : String.format("OS-%04d", getId());
    }

    public BigDecimal getValorTotal() {
        return orcamento.getTotal();
    }

    public Set<Especialidade> getEspecialidadesExigidas() {
        return orcamento.getEspecialidadesExigidas();
    }

    public boolean isAtiva() {
        return !status.isFinal();
    }

    public boolean isGarantia() {
        return origemGarantia != null;
    }

    public Veiculo getVeiculo() {
        return veiculo;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public String getDescricaoProblema() {
        return descricaoProblema;
    }

    public int getKmEntrada() {
        return kmEntrada;
    }

    public LocalDateTime getDataAbertura() {
        return dataAbertura;
    }

    public OrdemServico getOrigemGarantia() {
        return origemGarantia;
    }

    public Orcamento getOrcamento() {
        return orcamento;
    }

    public List<EventoOS> getHistorico() {
        return Collections.unmodifiableList(historico);
    }

    public StatusOS getStatus() {
        return status;
    }

    public Mecanico getMecanico() {
        return mecanico;
    }

    public Pagamento getPagamento() {
        return pagamento;
    }

    public Garantia getGarantia() {
        return garantia;
    }

    public LocalDateTime getDataConclusao() {
        return dataConclusao;
    }

    public LocalDateTime getDataEntrega() {
        return dataEntrega;
    }

    public String getMotivoCancelamento() {
        return motivoCancelamento;
    }
}
