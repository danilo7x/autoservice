package br.ufrn.imd.autoservice.modelo.enums;

public enum StatusPagamento {

    PENDENTE("Pendente"),
    CONFIRMADO("Confirmado");

    private final String descricao;

    StatusPagamento(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
