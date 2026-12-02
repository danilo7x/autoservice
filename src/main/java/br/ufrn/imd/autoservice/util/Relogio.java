package br.ufrn.imd.autoservice.util;

import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Fonte única de data e hora do sistema.
 * Permite simular a passagem de dias durante a apresentação (orçamento vencido,
 * boleto em atraso, garantia expirada) sem alterar o relógio do computador.
 * O deslocamento fica só em memória: ao reiniciar o sistema, volta à data real.
 */
public final class Relogio {

    private static long diasSimulados;

    private Relogio() {
    }

    public static LocalDate hoje() {
        return LocalDate.now().plusDays(diasSimulados);
    }

    public static LocalDateTime agora() {
        return LocalDateTime.now().plusDays(diasSimulados);
    }

    public static void avancarDias(long dias) {
        if (dias <= 0) {
            throw new DadoInvalidoException("Informe uma quantidade de dias maior que zero.");
        }
        diasSimulados += dias;
    }

    public static void voltarParaDataReal() {
        diasSimulados = 0;
    }

    public static long getDiasSimulados() {
        return diasSimulados;
    }
}
