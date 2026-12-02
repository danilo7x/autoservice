package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.modelo.enums.Especialidade;
import br.ufrn.imd.autoservice.util.Validacao;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Serviço do catálogo, com preço base de mão de obra (para fator 1,0).
 * Também define se conta como revisão ou troca de óleo e em quantos dias
 * a oficina deve voltar a falar com o cliente sobre ele.
 */
public class Servico extends Entidade {

    private static final long serialVersionUID = 1L;
    private static final int MAX_DIAS_RETORNO = 1095;

    private final String codigo;
    private String descricao;
    private BigDecimal precoBase;
    private Especialidade especialidade;
    private final boolean revisao;
    private boolean trocaOleo;
    private int diasRetorno;
    private String motivoRetorno;

    public Servico(String codigo, String descricao, BigDecimal precoBase, Especialidade especialidade, boolean revisao) {
        this(codigo, descricao, precoBase, especialidade, revisao, false, 0, "");
    }

    public Servico(String codigo, String descricao, BigDecimal precoBase, Especialidade especialidade, boolean revisao,
                   boolean trocaOleo, int diasRetorno, String motivoRetorno) {
        this.codigo = Peca.validarCodigo(codigo);
        setDescricao(descricao);
        setPrecoBase(precoBase);
        setEspecialidade(especialidade);
        this.revisao = revisao;
        this.trocaOleo = trocaOleo;
        definirRetorno(diasRetorno, motivoRetorno);
    }

    public String getCodigo() {
        return codigo;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = Validacao.textoObrigatorio(descricao, "Descrição");
    }

    public BigDecimal getPrecoBase() {
        return precoBase;
    }

    public void setPrecoBase(BigDecimal precoBase) {
        this.precoBase = Validacao.valorPositivo(precoBase, "Preço base");
    }

    public Especialidade getEspecialidade() {
        return especialidade;
    }

    public void setEspecialidade(Especialidade especialidade) {
        this.especialidade = Objects.requireNonNull(especialidade, "Especialidade é obrigatória.");
    }

    /** Indica que concluir este serviço registra uma revisão no veículo. */
    public boolean isRevisao() {
        return revisao;
    }

    /** Indica que concluir este serviço registra uma troca de óleo no veículo. */
    public boolean isTrocaOleo() {
        return trocaOleo;
    }

    public void setTrocaOleo(boolean trocaOleo) {
        this.trocaOleo = trocaOleo;
    }

    public int getDiasRetorno() {
        return diasRetorno;
    }

    public String getMotivoRetorno() {
        return motivoRetorno == null ? "" : motivoRetorno;
    }

    /** Prazo (em dias após a entrega) para a oficina voltar a falar com o cliente. 0 = sem retorno. */
    public void definirRetorno(int dias, String motivo) {
        this.diasRetorno = Validacao.entre(dias, 0, MAX_DIAS_RETORNO, "Dias para retorno");
        this.motivoRetorno = dias == 0 ? "" : Validacao.textoObrigatorio(motivo, "Motivo do retorno");
    }

    @Override
    public String toString() {
        return codigo + " - " + descricao;
    }
}
