package br.ufrn.imd.autoservice.modelo.enums;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Perfil de acesso. Os perfis diferem só no conjunto de permissões e no desconto máximo,
 * então cada um é uma constante com esses dados (controle de acesso baseado em papéis).
 */
public enum Perfil {

    GERENTE("Gerente", "15", EnumSet.allOf(Permissao.class)),
    ATENDENTE("Atendente", "5", EnumSet.of(
            Permissao.GERENCIAR_CLIENTES,
            Permissao.ABRIR_OS,
            Permissao.ELABORAR_ORCAMENTO,
            Permissao.APROVAR_ORCAMENTO,
            Permissao.ATRIBUIR_MECANICO,
            Permissao.REGISTRAR_PAGAMENTO,
            Permissao.ENTREGAR_VEICULO,
            Permissao.CANCELAR_OS,
            Permissao.ACIONAR_GARANTIA,
            Permissao.VER_RELATORIOS,
            Permissao.RELACIONAMENTO_CLIENTE)),
    MECANICO("Mecânico", "0", EnumSet.of(Permissao.ELABORAR_ORCAMENTO, Permissao.EXECUTAR_OS));

    private final String descricao;
    private final BigDecimal descontoMaximo;
    private final Set<Permissao> permissoes;

    Perfil(String descricao, String descontoMaximo, Set<Permissao> permissoes) {
        this.descricao = descricao;
        this.descontoMaximo = new BigDecimal(descontoMaximo);
        this.permissoes = Collections.unmodifiableSet(permissoes);
    }

    public String getDescricao() {
        return descricao;
    }

    /** Percentual máximo de desconto que o perfil pode conceder num orçamento. */
    public BigDecimal getDescontoMaximo() {
        return descontoMaximo;
    }

    public Set<Permissao> getPermissoes() {
        return permissoes;
    }

    @Override
    public String toString() {
        return descricao;
    }
}
