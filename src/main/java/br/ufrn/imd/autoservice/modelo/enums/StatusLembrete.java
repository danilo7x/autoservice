package br.ufrn.imd.autoservice.modelo.enums;

import java.util.EnumSet;
import java.util.Set;

/** Ciclo do contato com o cliente: PENDENTE → CONTATADO → RETORNOU (ou DESCARTADO). */
public enum StatusLembrete {

    PENDENTE("Pendente"),
    CONTATADO("Contatado"),
    RETORNOU("Cliente retornou"),
    DESCARTADO("Descartado");

    private final String descricao;

    StatusLembrete(String descricao) {
        this.descricao = descricao;
    }

    public Set<StatusLembrete> getProximos() {
        return switch (this) {
            case PENDENTE -> EnumSet.of(CONTATADO, RETORNOU, DESCARTADO);
            case CONTATADO -> EnumSet.of(RETORNOU, DESCARTADO);
            case RETORNOU, DESCARTADO -> EnumSet.noneOf(StatusLembrete.class);
        };
    }

    public boolean podeIrPara(StatusLembrete destino) {
        return getProximos().contains(destino);
    }

    public boolean isAberto() {
        return this == PENDENTE || this == CONTATADO;
    }

    public String getDescricao() {
        return descricao;
    }
}
