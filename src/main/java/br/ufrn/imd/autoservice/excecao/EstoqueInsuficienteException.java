package br.ufrn.imd.autoservice.excecao;

/** Não há unidades suficientes de uma peça para atender a OS. */
public class EstoqueInsuficienteException extends RegraNegocioException {

    public EstoqueInsuficienteException(String peca, int disponivel, int solicitado) {
        super("Estoque insuficiente de " + peca + ": disponível " + disponivel + ", necessário " + solicitado + ".");
    }

    public EstoqueInsuficienteException(String mensagem) {
        super(mensagem);
    }
}
