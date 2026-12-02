package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;
import br.ufrn.imd.autoservice.excecao.EstoqueInsuficienteException;
import br.ufrn.imd.autoservice.util.Validacao;

import java.math.BigDecimal;

/**
 * Peça em estoque. A quantidade muda por baixa (consumo em OS), reposição (pedido recebido)
 * ou ajuste de inventário. O estoque mínimo é o ponto de reposição: ao chegar nele,
 * o sistema gera um pedido de compra automaticamente (ServicoCompras).
 */
public class Peca extends Entidade {

    private static final long serialVersionUID = 1L;
    private static final String CATEGORIA_PADRAO = "Geral";
    private static final String FORNECEDOR_PADRAO = "Fornecedor não informado";

    private final String codigo;
    private String descricao;
    private BigDecimal precoUnitario;
    private int quantidadeEstoque;
    private int estoqueMinimo;
    private String categoria;
    private String fornecedor;

    public Peca(String codigo, String descricao, BigDecimal precoUnitario, int quantidadeInicial, int estoqueMinimo) {
        this(codigo, descricao, precoUnitario, quantidadeInicial, estoqueMinimo, CATEGORIA_PADRAO, FORNECEDOR_PADRAO);
    }

    public Peca(String codigo, String descricao, BigDecimal precoUnitario, int quantidadeInicial, int estoqueMinimo,
                String categoria, String fornecedor) {
        this.codigo = validarCodigo(codigo);
        setDescricao(descricao);
        setPrecoUnitario(precoUnitario);
        this.quantidadeEstoque = Validacao.naoNegativo(quantidadeInicial, "Quantidade em estoque");
        setEstoqueMinimo(estoqueMinimo);
        setCategoria(categoria);
        setFornecedor(fornecedor);
    }

    static String validarCodigo(String codigo) {
        String c = Validacao.textoObrigatorio(codigo, "Código").toUpperCase();
        if (!c.matches("[A-Z0-9-]{3,15}")) {
            throw new DadoInvalidoException("Código deve ter de 3 a 15 caracteres (letras, números ou hífen).");
        }
        return c;
    }

    public boolean temDisponivel(int quantidade) {
        return quantidadeEstoque >= quantidade;
    }

    public void baixarEstoque(int quantidade) {
        Validacao.positivo(quantidade, "Quantidade");
        if (!temDisponivel(quantidade)) {
            throw new EstoqueInsuficienteException(descricao, quantidadeEstoque, quantidade);
        }
        quantidadeEstoque -= quantidade;
    }

    public void reporEstoque(int quantidade) {
        quantidadeEstoque += Validacao.positivo(quantidade, "Quantidade reposta");
    }

    /** Contagem física do estoque (inventário): substitui a quantidade registrada. */
    public void ajustarInventario(int quantidadeContada) {
        quantidadeEstoque = Validacao.naoNegativo(quantidadeContada, "Quantidade contada");
    }

    /** RN: peça no estoque mínimo ou abaixo precisa ser reposta. */
    public boolean atingiuEstoqueMinimo() {
        return quantidadeEstoque <= estoqueMinimo;
    }

    /** Sugestão de compra: repor até o dobro do estoque mínimo. */
    public int getSugestaoCompra() {
        return Math.max(0, estoqueMinimo * 2 - quantidadeEstoque);
    }

    /** Quantidade a encomendar considerando também o que as OS paradas estão esperando. */
    public int calcularQuantidadeAEncomendar(int demandaPendente) {
        int necessario = estoqueMinimo * 2 - quantidadeEstoque + Math.max(0, demandaPendente);
        return Math.max(Math.max(1, estoqueMinimo), necessario);
    }

    public String getSituacao() {
        if (quantidadeEstoque == 0) {
            return "SEM_ESTOQUE";
        }
        return atingiuEstoqueMinimo() ? "REPOR" : "OK";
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

    public BigDecimal getPrecoUnitario() {
        return precoUnitario;
    }

    public void setPrecoUnitario(BigDecimal precoUnitario) {
        this.precoUnitario = Validacao.valorPositivo(precoUnitario, "Preço unitário");
    }

    public int getQuantidadeEstoque() {
        return quantidadeEstoque;
    }

    public int getEstoqueMinimo() {
        return estoqueMinimo;
    }

    public void setEstoqueMinimo(int estoqueMinimo) {
        this.estoqueMinimo = Validacao.naoNegativo(estoqueMinimo, "Estoque mínimo");
    }

    public String getCategoria() {
        return categoria == null ? CATEGORIA_PADRAO : categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria == null || categoria.isBlank() ? CATEGORIA_PADRAO : categoria.trim();
    }

    public String getFornecedor() {
        return fornecedor == null ? FORNECEDOR_PADRAO : fornecedor;
    }

    public void setFornecedor(String fornecedor) {
        this.fornecedor = fornecedor == null || fornecedor.isBlank() ? FORNECEDOR_PADRAO : fornecedor.trim();
    }

    @Override
    public String toString() {
        return codigo + " - " + descricao;
    }
}
