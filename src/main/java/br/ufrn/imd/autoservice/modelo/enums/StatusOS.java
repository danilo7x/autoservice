package br.ufrn.imd.autoservice.modelo.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * Estados da Ordem de Serviço e as transições permitidas (máquina de estados).
 *
 * ABERTA → ORCADA → APROVADA → EM_EXECUCAO → CONCLUIDA → ENTREGUE
 *                       ↘ AGUARDANDO_PECA ↗
 * Cancelamento só é possível antes de a execução começar.
 */
public enum StatusOS {

    ABERTA("Aberta"),
    ORCADA("Orçada"),
    APROVADA("Aprovada"),
    AGUARDANDO_PECA("Aguardando peça"),
    EM_EXECUCAO("Em execução"),
    CONCLUIDA("Concluída"),
    ENTREGUE("Entregue"),
    CANCELADA("Cancelada");

    private final String descricao;

    StatusOS(String descricao) {
        this.descricao = descricao;
    }

    public Set<StatusOS> getProximos() {
        return switch (this) {
            case ABERTA -> EnumSet.of(ORCADA, CANCELADA);
            case ORCADA -> EnumSet.of(APROVADA, ABERTA, CANCELADA);
            case APROVADA -> EnumSet.of(EM_EXECUCAO, AGUARDANDO_PECA, CANCELADA);
            case AGUARDANDO_PECA -> EnumSet.of(EM_EXECUCAO, CANCELADA);
            case EM_EXECUCAO -> EnumSet.of(CONCLUIDA);
            case CONCLUIDA -> EnumSet.of(ENTREGUE);
            case ENTREGUE, CANCELADA -> EnumSet.noneOf(StatusOS.class);
        };
    }

    public boolean podeIrPara(StatusOS destino) {
        return getProximos().contains(destino);
    }

    public boolean isFinal() {
        return getProximos().isEmpty();
    }

    public String getDescricao() {
        return descricao;
    }
}
