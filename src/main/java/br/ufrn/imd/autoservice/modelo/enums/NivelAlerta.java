package br.ufrn.imd.autoservice.modelo.enums;

public enum NivelAlerta {

    EM_DIA("Em dia"),
    PROXIMA("Próxima"),
    VENCIDA("Vencida"),
    SEM_REGISTRO("Sem registro");

    private final String descricao;

    NivelAlerta(String descricao) {
        this.descricao = descricao;
    }

    public boolean exigeContato() {
        return this == PROXIMA || this == VENCIDA;
    }

    public String getDescricao() {
        return descricao;
    }
}
