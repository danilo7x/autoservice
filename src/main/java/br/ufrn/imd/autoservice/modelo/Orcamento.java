package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;
import br.ufrn.imd.autoservice.excecao.DescontoNaoAutorizadoException;
import br.ufrn.imd.autoservice.excecao.OrcamentoExpiradoException;
import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.modelo.enums.Especialidade;
import br.ufrn.imd.autoservice.util.Moeda;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Orçamento de uma OS (composição: só existe dentro da OrdemServico).
 * Os métodos que alteram o orçamento são de pacote: só a OS, que controla o status, pode chamá-los.
 */
public class Orcamento implements Serializable {

    private static final long serialVersionUID = 1L;
    /** CDC, art. 40, §1º: salvo estipulação em contrário, o orçamento vale por 10 dias. */
    public static final int VALIDADE_DIAS = 10;

    private final List<ItemOrcamento> itens = new ArrayList<>();
    private BigDecimal percentualDesconto = BigDecimal.ZERO;
    private String descontoAutorizadoPor;
    private LocalDate dataEmissao;
    private LocalDate dataAprovacao;

    void adicionarItem(ItemOrcamento novo) {
        verificarEditavel();
        for (int i = 0; i < itens.size(); i++) {
            if (itens.get(i).getChave().equals(novo.getChave())) {
                itens.set(i, itens.get(i).combinarCom(novo));
                return;
            }
        }
        itens.add(novo);
    }

    void removerItem(int indice) {
        verificarEditavel();
        if (indice < 0 || indice >= itens.size()) {
            throw new DadoInvalidoException("Item inexistente: " + (indice + 1));
        }
        itens.remove(indice);
    }

    /** RN: o desconto é limitado pelo perfil de quem concede (polimorfismo em Usuario). */
    void aplicarDesconto(BigDecimal percentual, Usuario autorizador) {
        verificarEditavel();
        if (percentual.signum() < 0 || percentual.compareTo(Moeda.CEM) > 0) {
            throw new DadoInvalidoException("O percentual deve estar entre 0 e 100.");
        }
        if (percentual.compareTo(autorizador.getDescontoMaximo()) > 0) {
            throw new DescontoNaoAutorizadoException(autorizador.getPerfil().getDescricao(), autorizador.getDescontoMaximo(), percentual);
        }
        this.percentualDesconto = percentual;
        this.descontoAutorizadoPor = percentual.signum() == 0 ? null : autorizador.getLogin();
    }

    void emitir(LocalDate hoje) {
        verificarEditavel();
        if (itens.isEmpty()) {
            throw new RegraNegocioException("Não é possível emitir um orçamento sem itens.");
        }
        dataEmissao = hoje;
    }

    void reabrir() {
        dataEmissao = null;
        dataAprovacao = null;
    }

    /** RN: orçamento só pode ser aprovado dentro da validade. */
    void aprovar(LocalDate hoje) {
        if (!isEmitido()) {
            throw new RegraNegocioException("O orçamento ainda não foi emitido.");
        }
        if (estaVencido(hoje)) {
            throw new OrcamentoExpiradoException(dataEmissao, getDataValidade());
        }
        dataAprovacao = hoje;
    }

    private void verificarEditavel() {
        if (isEmitido()) {
            throw new RegraNegocioException("Orçamento já emitido não pode ser alterado. Use \"Revisar orçamento\" para reabri-lo.");
        }
    }

    public boolean isEmitido() {
        return dataEmissao != null;
    }

    public LocalDate getDataValidade() {
        return dataEmissao == null ? null : dataEmissao.plusDays(VALIDADE_DIAS);
    }

    public boolean estaVencido(LocalDate hoje) {
        return isEmitido() && dataAprovacao == null && hoje.isAfter(getDataValidade());
    }

    public BigDecimal getSubtotal() {
        return itens.stream().map(ItemOrcamento::calcularSubtotal).reduce(Moeda.ZERO, BigDecimal::add);
    }

    public BigDecimal getValorDesconto() {
        return Moeda.percentual(getSubtotal(), percentualDesconto);
    }

    public BigDecimal getTotal() {
        return getSubtotal().subtract(getValorDesconto());
    }

    public Set<Especialidade> getEspecialidadesExigidas() {
        Set<Especialidade> exigidas = EnumSet.noneOf(Especialidade.class);
        itens.forEach(item -> exigidas.add(item.getEspecialidadeExigida()));
        return exigidas;
    }

    public boolean contemRevisao() {
        return itens.stream().anyMatch(ItemOrcamento::isRevisao);
    }

    public boolean contemTrocaOleo() {
        return itens.stream().anyMatch(ItemOrcamento::isTrocaOleo);
    }

    public Set<String> getCodigosServicos() {
        Set<String> codigos = new java.util.LinkedHashSet<>();
        itens.stream().filter(i -> i instanceof ItemServico).forEach(i -> codigos.add(i.getCodigo()));
        return codigos;
    }

    public boolean contemItem(String chave) {
        return itens.stream().anyMatch(item -> item.getChave().equals(chave));
    }

    public List<ItemOrcamento> getItens() {
        return Collections.unmodifiableList(itens);
    }

    public BigDecimal getPercentualDesconto() {
        return percentualDesconto;
    }

    public String getDescontoAutorizadoPor() {
        return descontoAutorizadoPor;
    }

    public LocalDate getDataEmissao() {
        return dataEmissao;
    }

    public LocalDate getDataAprovacao() {
        return dataAprovacao;
    }
}
