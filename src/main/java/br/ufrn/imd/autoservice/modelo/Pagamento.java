package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.modelo.enums.StatusPagamento;
import br.ufrn.imd.autoservice.util.Datas;
import br.ufrn.imd.autoservice.util.Validacao;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Pagamento de uma OS. Cada forma define de forma polimórfica:
 * o valor final (desconto, juros ou taxa), se é confirmada no ato e quando fica em atraso.
 */
public abstract class Pagamento implements Serializable {

    private static final long serialVersionUID = 1L;

    private final BigDecimal valorBase;
    private StatusPagamento status = StatusPagamento.PENDENTE;
    private LocalDateTime dataRegistro;
    private LocalDateTime dataConfirmacao;

    protected Pagamento(BigDecimal valorBase) {
        this.valorBase = Validacao.valorPositivo(valorBase, "Valor do pagamento");
    }

    public abstract String getForma();

    public abstract BigDecimal calcularValorFinal();

    public abstract String detalhar();

    /** Pix e cartão são confirmados na hora; boleto depende de compensação bancária. */
    protected abstract boolean confirmaNoAto();

    /** Registra o pagamento na OS. Chamado apenas por OrdemServico. */
    void processar(LocalDateTime agora) {
        if (dataRegistro != null) {
            throw new RegraNegocioException("Este pagamento já foi registrado.");
        }
        dataRegistro = agora;
        if (confirmaNoAto()) {
            confirmar(agora);
        }
    }

    /** Por padrão não há compensação a registrar. PagamentoBoleto sobrescreve. */
    public void registrarCompensacao(LocalDateTime agora) {
        throw new RegraNegocioException("Pagamento via " + getForma() + " é confirmado no ato; não há compensação a registrar.");
    }

    /** Por padrão nenhum pagamento fica em atraso. PagamentoBoleto sobrescreve. */
    public boolean estaEmAtraso(LocalDate hoje) {
        return false;
    }

    protected void confirmar(LocalDateTime agora) {
        if (status == StatusPagamento.CONFIRMADO) {
            throw new RegraNegocioException("Pagamento já confirmado em " + Datas.formatar(dataConfirmacao) + ".");
        }
        status = StatusPagamento.CONFIRMADO;
        dataConfirmacao = agora;
    }

    public boolean isConfirmado() {
        return status == StatusPagamento.CONFIRMADO;
    }

    public BigDecimal getValorBase() {
        return valorBase;
    }

    public StatusPagamento getStatus() {
        return status;
    }

    public LocalDateTime getDataRegistro() {
        return dataRegistro;
    }

    public LocalDateTime getDataConfirmacao() {
        return dataConfirmacao;
    }
}
