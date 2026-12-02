package br.ufrn.imd.autoservice.modelo.enums;

public enum TipoLembrete {

    POS_VENDA("Pós-venda"),
    RETORNO_SERVICO("Retorno de serviço"),
    TROCA_OLEO("Troca de óleo");

    private final String descricao;

    TipoLembrete(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
