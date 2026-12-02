package br.ufrn.imd.autoservice.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/** Operações com valores monetários. Todo valor em dinheiro do sistema é BigDecimal com 2 casas. */
public final class Moeda {

    public static final BigDecimal CEM = new BigDecimal("100");
    public static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final Locale BRASIL = Locale.forLanguageTag("pt-BR");

    private Moeda() {
    }

    public static BigDecimal arredondar(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    /** Retorna pct% de valor. Exemplo: percentual(200, 5) = 10,00. */
    public static BigDecimal percentual(BigDecimal valor, BigDecimal pct) {
        return arredondar(valor.multiply(pct).divide(CEM, 6, RoundingMode.HALF_UP));
    }

    public static String formatar(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(BRASIL).format(valor).replace(' ', ' ');
    }

    public static String formatarPercentual(BigDecimal pct) {
        return pct.stripTrailingZeros().toPlainString().replace('.', ',') + "%";
    }
}
