package br.ufrn.imd.autoservice.util;

import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Formatação e leitura de datas no padrão brasileiro. */
public final class Datas {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Datas() {
    }

    public static String formatar(LocalDate data) {
        return data == null ? "-" : DATA.format(data);
    }

    public static String formatar(LocalDateTime dataHora) {
        return dataHora == null ? "-" : DATA_HORA.format(dataHora);
    }

    public static LocalDate ler(String texto) {
        try {
            return LocalDate.parse(texto.trim(), DATA);
        } catch (DateTimeParseException e) {
            throw new DadoInvalidoException("Data inválida (use dd/mm/aaaa): " + texto);
        }
    }
}
