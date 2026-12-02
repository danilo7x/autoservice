package br.ufrn.imd.autoservice.util;

import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;

import java.math.BigDecimal;

/**
 * Validações de formato de dados (CPF, placa, telefone...).
 * Não são regras de negócio: apenas garantem que o dado é bem formado.
 */
public final class Validacao {

    private Validacao() {
    }

    public static String textoObrigatorio(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new DadoInvalidoException(campo + " é obrigatório(a).");
        }
        return valor.trim();
    }

    public static String cpf(String valor) {
        String digitos = textoObrigatorio(valor, "CPF").replaceAll("\\D", "");
        boolean repetido = digitos.chars().distinct().count() == 1;
        if (digitos.length() != 11 || repetido || !digitosVerificadoresConferem(digitos)) {
            throw new DadoInvalidoException("CPF inválido: " + valor);
        }
        return digitos;
    }

    private static boolean digitosVerificadoresConferem(String d) {
        for (int posicao = 9; posicao <= 10; posicao++) {
            int soma = 0;
            for (int i = 0; i < posicao; i++) {
                soma += (d.charAt(i) - '0') * (posicao + 1 - i);
            }
            int digito = (soma * 10) % 11 % 10;
            if (digito != d.charAt(posicao) - '0') {
                return false;
            }
        }
        return true;
    }

    public static String formatarCpf(String d) {
        return d.substring(0, 3) + "." + d.substring(3, 6) + "." + d.substring(6, 9) + "-" + d.substring(9);
    }

    /** Aceita placa antiga (ABC1234) e Mercosul (ABC1D23). */
    public static String placa(String valor) {
        String placa = textoObrigatorio(valor, "Placa").toUpperCase().replaceAll("[^A-Z0-9]", "");
        if (!placa.matches("[A-Z]{3}[0-9][A-Z0-9][0-9]{2}")) {
            throw new DadoInvalidoException("Placa inválida (use ABC1234 ou ABC1D23): " + valor);
        }
        return placa;
    }

    public static String telefone(String valor) {
        String digitos = textoObrigatorio(valor, "Telefone").replaceAll("\\D", "");
        if (digitos.length() < 10 || digitos.length() > 11) {
            throw new DadoInvalidoException("Telefone deve ter DDD + número (10 ou 11 dígitos): " + valor);
        }
        return digitos;
    }

    public static String formatarTelefone(String d) {
        int meio = d.length() == 11 ? 7 : 6;
        return "(" + d.substring(0, 2) + ") " + d.substring(2, meio) + "-" + d.substring(meio);
    }

    public static String emailOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return "";
        }
        String email = valor.trim().toLowerCase();
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new DadoInvalidoException("E-mail inválido: " + valor);
        }
        return email;
    }

    public static int positivo(int valor, String campo) {
        if (valor <= 0) {
            throw new DadoInvalidoException(campo + " deve ser maior que zero.");
        }
        return valor;
    }

    public static int naoNegativo(int valor, String campo) {
        if (valor < 0) {
            throw new DadoInvalidoException(campo + " não pode ser negativo(a).");
        }
        return valor;
    }

    public static int entre(int valor, int minimo, int maximo, String campo) {
        if (valor < minimo || valor > maximo) {
            throw new DadoInvalidoException(campo + " deve estar entre " + minimo + " e " + maximo + ".");
        }
        return valor;
    }

    public static BigDecimal valorPositivo(BigDecimal valor, String campo) {
        if (valor == null || valor.signum() <= 0) {
            throw new DadoInvalidoException(campo + " deve ser maior que zero.");
        }
        return Moeda.arredondar(valor);
    }
}
