package br.ufrn.imd.autoservice.web;

import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Corpo JSON de uma requisição, com leitura tipada dos campos e mensagens de erro claras. */
public class Corpo {

    private final Map<String, Object> dados;

    private Corpo(Map<String, Object> dados) {
        this.dados = dados;
    }

    @SuppressWarnings("unchecked")
    public static Corpo de(String json) {
        if (json == null || json.isBlank()) {
            return new Corpo(Map.of());
        }
        Object lido = Json.ler(json);
        if (!(lido instanceof Map<?, ?>)) {
            throw new DadoInvalidoException("O corpo da requisição deve ser um objeto JSON.");
        }
        return new Corpo((Map<String, Object>) lido);
    }

    public boolean tem(String campo) {
        Object v = dados.get(campo);
        return v != null && !(v instanceof String s && s.isBlank());
    }

    public String texto(String campo) {
        if (!tem(campo)) {
            throw new DadoInvalidoException("Campo obrigatório: " + campo + ".");
        }
        return String.valueOf(dados.get(campo)).trim();
    }

    public String textoOpcional(String campo) {
        return tem(campo) ? String.valueOf(dados.get(campo)).trim() : "";
    }

    public int inteiro(String campo) {
        return decimal(campo).intValue();
    }

    public Integer inteiroOpcional(String campo) {
        return tem(campo) ? inteiro(campo) : null;
    }

    public long id(String campo) {
        return decimal(campo).longValue();
    }

    public BigDecimal decimal(String campo) {
        if (!tem(campo)) {
            throw new DadoInvalidoException("Campo obrigatório: " + campo + ".");
        }
        Object v = dados.get(campo);
        if (v instanceof BigDecimal numero) {
            return numero;
        }
        String texto = String.valueOf(v).replace("R$", "").replace("%", "").trim();
        if (texto.contains(",")) {
            texto = texto.replace(".", "").replace(",", ".");
        }
        try {
            return new BigDecimal(texto);
        } catch (NumberFormatException e) {
            throw new DadoInvalidoException("O campo " + campo + " deve ser um número.");
        }
    }

    public BigDecimal decimalOpcional(String campo) {
        return tem(campo) ? decimal(campo) : null;
    }

    public boolean logico(String campo) {
        Object v = dados.get(campo);
        return v instanceof Boolean b ? b : v != null && "true".equalsIgnoreCase(String.valueOf(v));
    }

    @SuppressWarnings("unchecked")
    public List<Object> lista(String campo) {
        Object v = dados.get(campo);
        return v instanceof List<?> lista ? (List<Object>) lista : List.of();
    }
}
