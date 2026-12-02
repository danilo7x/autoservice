package br.ufrn.imd.autoservice.modelo.enums;

public enum Especialidade {

    GERAL("Geral"),
    MOTOR("Motor"),
    ELETRICA("Elétrica"),
    SUSPENSAO_FREIOS("Suspensão e freios"),
    FUNILARIA_PINTURA("Funilaria e pintura");

    private final String descricao;

    Especialidade(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
