package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.modelo.enums.StatusSolicitacao;
import br.ufrn.imd.autoservice.util.Validacao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Pedido de reposição de uma peça. É gerado automaticamente quando o estoque chega ao mínimo
 * (ou quando uma OS fica esperando a peça) e também pode ser aberto manualmente.
 * Ao ser recebido, repõe o estoque da peça.
 */
public class SolicitacaoCompra extends Entidade {

    private static final long serialVersionUID = 1L;
    public static final int PRAZO_ENTREGA_DIAS = 3;

    private final Peca peca;
    private int quantidade;
    private final boolean automatica;
    private final String motivo;
    private final LocalDateTime dataCriacao;
    private final int estoqueNaCriacao;
    private StatusSolicitacao status = StatusSolicitacao.ABERTA;
    private LocalDateTime dataEncomenda;
    private LocalDateTime dataRecebimento;
    private String encomendadaPor;
    private String recebidaPor;
    private String motivoCancelamento;

    public SolicitacaoCompra(Peca peca, int quantidade, boolean automatica, String motivo, LocalDateTime agora) {
        this.peca = Objects.requireNonNull(peca, "Peça é obrigatória.");
        this.quantidade = Validacao.positivo(quantidade, "Quantidade");
        this.automatica = automatica;
        this.motivo = Validacao.textoObrigatorio(motivo, "Motivo");
        this.dataCriacao = agora;
        this.estoqueNaCriacao = peca.getQuantidadeEstoque();
    }

    /** RN: pedido automático quando a peça chega ao ponto de reposição ou há OS esperando por ela. */
    public static SolicitacaoCompra automatica(Peca peca, int demandaPendente, LocalDateTime agora) {
        String motivo;
        if (peca.getQuantidadeEstoque() == 0) {
            motivo = "Sem estoque (mínimo " + peca.getEstoqueMinimo() + ")";
        } else {
            motivo = "Estoque " + peca.getQuantidadeEstoque() + " chegou ao mínimo de " + peca.getEstoqueMinimo();
        }
        if (demandaPendente > 0) {
            motivo += "; " + demandaPendente + " un. aguardadas por OS paradas";
        }
        return new SolicitacaoCompra(peca, peca.calcularQuantidadeAEncomendar(demandaPendente), true, motivo, agora);
    }

    public void ajustarQuantidade(int novaQuantidade) {
        if (status != StatusSolicitacao.ABERTA) {
            throw new RegraNegocioException("Só é possível alterar a quantidade de um pedido Aberto.");
        }
        this.quantidade = Validacao.positivo(novaQuantidade, "Quantidade");
    }

    public void encomendar(Usuario usuario, LocalDateTime agora) {
        mudarStatus(StatusSolicitacao.ENCOMENDADA);
        dataEncomenda = agora;
        encomendadaPor = usuario.getLogin();
    }

    /** Recebe a mercadoria e repõe o estoque da peça. */
    public void receber(Usuario usuario, LocalDateTime agora) {
        mudarStatus(StatusSolicitacao.RECEBIDA);
        peca.reporEstoque(quantidade);
        dataRecebimento = agora;
        recebidaPor = usuario.getLogin();
    }

    public void cancelar(Usuario usuario, String motivoInformado) {
        String justificativa = Validacao.textoObrigatorio(motivoInformado, "Motivo do cancelamento");
        mudarStatus(StatusSolicitacao.CANCELADA);
        motivoCancelamento = justificativa + " (" + usuario.getLogin() + ")";
    }

    private void mudarStatus(StatusSolicitacao destino) {
        if (!status.podeIrPara(destino)) {
            throw new RegraNegocioException("O pedido " + getNumero() + " está " + status.getDescricao()
                    + " e não pode passar para " + destino.getDescricao() + ".");
        }
        status = destino;
    }

    public boolean isEmAndamento() {
        return status.isEmAndamento();
    }

    public LocalDate getPrevisaoEntrega() {
        return dataEncomenda == null ? null : dataEncomenda.toLocalDate().plusDays(PRAZO_ENTREGA_DIAS);
    }

    public boolean isAtrasada(LocalDate hoje) {
        return status == StatusSolicitacao.ENCOMENDADA && hoje.isAfter(getPrevisaoEntrega());
    }

    public BigDecimal getCustoEstimado() {
        return peca.getPrecoUnitario().multiply(BigDecimal.valueOf(quantidade));
    }

    public String getNumero() {
        return getId() == null ? "PC (novo)" : String.format("PC-%04d", getId());
    }

    public Peca getPeca() {
        return peca;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public boolean isAutomatica() {
        return automatica;
    }

    public String getMotivo() {
        return motivo;
    }

    /** Estoque da peça quando o pedido foi aberto (evita recriar um pedido cancelado sem novo consumo). */
    public int getEstoqueNaCriacao() {
        return estoqueNaCriacao;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }

    public StatusSolicitacao getStatus() {
        return status;
    }

    public LocalDateTime getDataEncomenda() {
        return dataEncomenda;
    }

    public LocalDateTime getDataRecebimento() {
        return dataRecebimento;
    }

    public String getEncomendadaPor() {
        return encomendadaPor;
    }

    public String getRecebidaPor() {
        return recebidaPor;
    }

    public String getMotivoCancelamento() {
        return motivoCancelamento;
    }
}
