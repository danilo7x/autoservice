package br.ufrn.imd.autoservice.excecao;

import br.ufrn.imd.autoservice.modelo.enums.StatusOS;

import java.util.stream.Collectors;

/** Tentativa de mover a OS para um status que a máquina de estados não permite. */
public class TransicaoInvalidaException extends RegraNegocioException {

    private final StatusOS atual;
    private final StatusOS destino;

    public TransicaoInvalidaException(StatusOS atual, StatusOS destino) {
        super(montarMensagem(atual, destino));
        this.atual = atual;
        this.destino = destino;
    }

    private static String montarMensagem(StatusOS atual, StatusOS destino) {
        String permitidos = atual.getProximos().isEmpty()
                ? "nenhum (status final)"
                : atual.getProximos().stream().map(StatusOS::getDescricao).collect(Collectors.joining(", "));
        return "Transição inválida: " + atual.getDescricao() + " -> " + destino.getDescricao()
                + ". A partir de " + atual.getDescricao() + " são permitidos: " + permitidos + ".";
    }

    public StatusOS getAtual() {
        return atual;
    }

    public StatusOS getDestino() {
        return destino;
    }
}
