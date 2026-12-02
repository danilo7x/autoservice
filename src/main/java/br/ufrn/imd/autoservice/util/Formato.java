package br.ufrn.imd.autoservice.util;

import java.math.BigDecimal;
import java.util.Locale;

/** Números no padrão brasileiro para exibição (48.200 km, fator 1,65). */
public final class Formato {

    private static final Locale BRASIL = Locale.forLanguageTag("pt-BR");

    private Formato() {
    }

    public static String km(int quilometros) {
        return String.format(BRASIL, "%,d km", quilometros);
    }

    public static String decimal(BigDecimal valor) {
        return valor.toPlainString().replace('.', ',');
    }
}
