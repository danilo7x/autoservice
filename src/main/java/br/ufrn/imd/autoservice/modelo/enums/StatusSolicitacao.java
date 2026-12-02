package br.ufrn.imd.autoservice.modelo.enums;

import java.util.EnumSet;
import java.util.Set;

/** Ciclo do pedido de reposição: ABERTA → ENCOMENDADA → RECEBIDA (ou CANCELADA antes de receber). */
public enum StatusSolicitacao {

    ABERTA("Aberta"),
    ENCOMENDADA("Encomendada"),
    RECEBIDA("Recebida"),
    CANCELADA("Cancelada");

    private final String descricao;

    StatusSolicitacao(String descricao) {
        this.descricao = descricao;
    }

    public Set<StatusSolicitacao> getProximos() {
        return switch (this) {
            case ABERTA -> EnumSet.of(ENCOMENDADA, CANCELADA);
            case ENCOMENDADA -> EnumSet.of(RECEBIDA, CANCELADA);
            case RECEBIDA, CANCELADA -> EnumSet.noneOf(StatusSolicitacao.class);
        };
    }

    public boolean podeIrPara(StatusSolicitacao destino) {
        return getProximos().contains(destino);
    }

    public boolean isEmAndamento() {
        return this == ABERTA || this == ENCOMENDADA;
    }

    public String getDescricao() {
        return descricao;
    }
}
