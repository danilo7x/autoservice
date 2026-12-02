package br.ufrn.imd.autoservice.modelo.enums;

/** Permissões verificadas pela Sessao antes de cada operação dos serviços. */
public enum Permissao {

    GERENCIAR_USUARIOS("gerenciar usuários"),
    GERENCIAR_CLIENTES("cadastrar e alterar clientes e veículos"),
    GERENCIAR_ESTOQUE("gerenciar o estoque de peças"),
    GERENCIAR_CATALOGO("gerenciar o catálogo de serviços"),
    ABRIR_OS("abrir ordens de serviço"),
    ELABORAR_ORCAMENTO("elaborar orçamentos"),
    APROVAR_ORCAMENTO("registrar aprovação ou recusa de orçamentos"),
    ATRIBUIR_MECANICO("atribuir mecânicos às OS"),
    EXECUTAR_OS("iniciar e concluir a execução de OS"),
    REGISTRAR_PAGAMENTO("registrar pagamentos"),
    ENTREGAR_VEICULO("entregar veículos"),
    CANCELAR_OS("cancelar ordens de serviço"),
    ACIONAR_GARANTIA("acionar garantias"),
    VER_RELATORIOS("consultar relatórios operacionais"),
    VER_RELATORIO_FINANCEIRO("consultar o faturamento"),
    RELACIONAMENTO_CLIENTE("registrar contatos com clientes"),
    SIMULAR_DATA("simular a passagem de dias");

    private final String descricao;

    Permissao(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
