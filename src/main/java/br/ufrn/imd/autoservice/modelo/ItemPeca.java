package br.ufrn.imd.autoservice.modelo;

import java.math.BigDecimal;
import java.util.Objects;

/** Peça no orçamento: o preço é congelado; o estoque só é baixado quando a execução começa. */
public class ItemPeca extends ItemOrcamento {

    private static final long serialVersionUID = 1L;

    private final Peca peca;
    private final String codigo;
    private final String descricao;

    public ItemPeca(Peca peca, int quantidade) {
        this(peca, quantidade, peca.getPrecoUnitario());
    }

    private ItemPeca(Peca peca, int quantidade, BigDecimal precoCongelado) {
        super(quantidade, precoCongelado);
        this.peca = Objects.requireNonNull(peca);
        this.codigo = peca.getCodigo();
        this.descricao = peca.getDescricao();
    }

    @Override
    public String getTipo() {
        return "Peça";
    }

    @Override
    public String getCodigo() {
        return codigo;
    }

    @Override
    public String getDescricao() {
        return descricao;
    }

    @Override
    public boolean recursoDisponivel() {
        return peca.temDisponivel(getQuantidade());
    }

    @Override
    public void consumirRecurso() {
        peca.baixarEstoque(getQuantidade());
    }

    /** Mesma peça adicionada de novo soma a quantidade, mantendo o preço do primeiro lançamento. */
    @Override
    protected ItemOrcamento combinarCom(ItemOrcamento outro) {
        ItemPeca combinado = new ItemPeca(peca, getQuantidade() + outro.getQuantidade(), getValorUnitario());
        copiarCoberturaPara(combinado);
        return combinado;
    }

    public Peca getPeca() {
        return peca;
    }
}
