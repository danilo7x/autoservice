package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.util.Moeda;
import br.ufrn.imd.autoservice.util.Validacao;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Cartão: até 3x sem juros; de 4x a 12x com juros simples de 2,49% a.m.; parcela mínima de R$ 50,00. */
public class PagamentoCartao extends Pagamento {

    private static final long serialVersionUID = 1L;
    public static final int MAX_PARCELAS = 12;
    public static final int PARCELAS_SEM_JUROS = 3;
    public static final BigDecimal JUROS_MENSAL = new BigDecimal("2.49");
    public static final BigDecimal PARCELA_MINIMA = new BigDecimal("50.00");

    private final int parcelas;
    private final String bandeira;

    public PagamentoCartao(BigDecimal valorBase, int parcelas, String bandeira) {
        super(valorBase);
        this.parcelas = Validacao.entre(parcelas, 1, MAX_PARCELAS, "Número de parcelas");
        this.bandeira = Validacao.textoObrigatorio(bandeira, "Bandeira");
        if (parcelas > 1 && getValorParcela().compareTo(PARCELA_MINIMA) < 0) {
            throw new RegraNegocioException("A parcela mínima é " + Moeda.formatar(PARCELA_MINIMA) + "; em " + parcelas
                    + "x a parcela seria " + Moeda.formatar(getValorParcela()) + ".");
        }
    }

    @Override
    public String getForma() {
        return "Cartão";
    }

    @Override
    public BigDecimal calcularValorFinal() {
        if (parcelas <= PARCELAS_SEM_JUROS) {
            return getValorBase();
        }
        BigDecimal jurosTotais = JUROS_MENSAL.multiply(BigDecimal.valueOf(parcelas));
        return getValorBase().add(Moeda.percentual(getValorBase(), jurosTotais));
    }

    public BigDecimal getValorParcela() {
        return calcularValorFinal().divide(BigDecimal.valueOf(parcelas), 2, RoundingMode.HALF_UP);
    }

    @Override
    protected boolean confirmaNoAto() {
        return true;
    }

    @Override
    public String detalhar() {
        String juros = parcelas <= PARCELAS_SEM_JUROS
                ? "sem juros"
                : "juros de " + Moeda.formatarPercentual(JUROS_MENSAL) + " a.m.";
        return parcelas + "x de " + Moeda.formatar(getValorParcela()) + " (" + juros + ")";
    }

    public int getParcelas() {
        return parcelas;
    }

    public String getBandeira() {
        return bandeira;
    }
}
