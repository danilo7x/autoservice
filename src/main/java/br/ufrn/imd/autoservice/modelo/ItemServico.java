package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.modelo.enums.Especialidade;

import java.math.BigDecimal;

/** Mão de obra no orçamento. Guarda uma cópia dos dados do serviço no momento do orçamento. */
public class ItemServico extends ItemOrcamento {

    private static final long serialVersionUID = 1L;

    private final String codigo;
    private final String descricao;
    private final Especialidade especialidade;
    private final boolean revisao;
    private final boolean trocaOleo;
    private final int diasRetorno;
    private final String motivoRetorno;

    public ItemServico(Servico servico, BigDecimal valorMaoDeObra) {
        super(1, valorMaoDeObra);
        this.codigo = servico.getCodigo();
        this.descricao = servico.getDescricao();
        this.especialidade = servico.getEspecialidade();
        this.revisao = servico.isRevisao();
        this.trocaOleo = servico.isTrocaOleo();
        this.diasRetorno = servico.getDiasRetorno();
        this.motivoRetorno = servico.getMotivoRetorno();
    }

    @Override
    public String getTipo() {
        return "Serviço";
    }

    @Override
    public String getCodigo() {
        return codigo;
    }

    @Override
    public String getDescricao() {
        return descricao;
    }

    /** Mão de obra não depende de estoque. */
    @Override
    public boolean recursoDisponivel() {
        return true;
    }

    @Override
    public void consumirRecurso() {
        // Nada a consumir: o custo do mecânico já está no valor do item.
    }

    @Override
    protected ItemOrcamento combinarCom(ItemOrcamento outro) {
        throw new RegraNegocioException("O serviço " + codigo + " já está no orçamento.");
    }

    @Override
    public Especialidade getEspecialidadeExigida() {
        return especialidade;
    }

    @Override
    public boolean isRevisao() {
        return revisao;
    }

    @Override
    public boolean isTrocaOleo() {
        return trocaOleo;
    }

    @Override
    public int getDiasRetorno() {
        return diasRetorno;
    }

    @Override
    public String getMotivoRetorno() {
        return motivoRetorno == null ? "" : motivoRetorno;
    }
}
