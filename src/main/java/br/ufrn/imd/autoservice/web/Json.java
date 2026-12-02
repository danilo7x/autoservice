package br.ufrn.imd.autoservice.web;

import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;

import java.math.BigDecimal;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Leitura e escrita de JSON sem bibliotecas externas (o projeto não tem dependências). */
public final class Json {

    private Json() {
    }

    // ------------------------------------------------------------ escrita

    public static String escrever(Object valor) {
        StringBuilder saida = new StringBuilder();
        escrever(saida, valor);
        return saida.toString();
    }

    private static void escrever(StringBuilder saida, Object valor) {
        if (valor == null) {
            saida.append("null");
        } else if (valor instanceof String texto) {
            texto(saida, texto);
        } else if (valor instanceof BigDecimal numero) {
            saida.append(numero.toPlainString());
        } else if (valor instanceof Number || valor instanceof Boolean) {
            saida.append(valor);
        } else if (valor instanceof Enum<?> constante) {
            texto(saida, constante.name());
        } else if (valor instanceof TemporalAccessor) {
            texto(saida, valor.toString());
        } else if (valor instanceof Map<?, ?> mapa) {
            saida.append('{');
            boolean primeiro = true;
            for (Map.Entry<?, ?> e : mapa.entrySet()) {
                if (!primeiro) {
                    saida.append(',');
                }
                primeiro = false;
                texto(saida, String.valueOf(e.getKey()));
                saida.append(':');
                escrever(saida, e.getValue());
            }
            saida.append('}');
        } else if (valor instanceof Collection<?> colecao) {
            saida.append('[');
            boolean primeiro = true;
            for (Object item : colecao) {
                if (!primeiro) {
                    saida.append(',');
                }
                primeiro = false;
                escrever(saida, item);
            }
            saida.append(']');
        } else {
            texto(saida, valor.toString());
        }
    }

    private static void texto(StringBuilder saida, String texto) {
        saida.append('"');
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            switch (c) {
                case '"' -> saida.append("\\\"");
                case '\\' -> saida.append("\\\\");
                case '\n' -> saida.append("\\n");
                case '\r' -> saida.append("\\r");
                case '\t' -> saida.append("\\t");
                case '<' -> saida.append("\\u003c");
                default -> {
                    if (c < 0x20) {
                        saida.append(String.format("\\u%04x", (int) c));
                    } else {
                        saida.append(c);
                    }
                }
            }
        }
        saida.append('"');
    }

    // ------------------------------------------------------------ leitura

    /** Converte o texto em Map, List, String, BigDecimal, Boolean ou null. */
    public static Object ler(String json) {
        Leitor leitor = new Leitor(json);
        Object valor = leitor.valor();
        leitor.espacos();
        if (leitor.posicao < json.length()) {
            throw new DadoInvalidoException("JSON inválido: conteúdo após o fim, na posição " + leitor.posicao);
        }
        return valor;
    }

    private static final class Leitor {
        private final String s;
        private int posicao;

        Leitor(String s) {
            this.s = s;
        }

        Object valor() {
            espacos();
            if (posicao >= s.length()) {
                throw erro("fim inesperado");
            }
            char c = s.charAt(posicao);
            return switch (c) {
                case '{' -> objeto();
                case '[' -> lista();
                case '"' -> texto();
                case 't' -> palavra("true", Boolean.TRUE);
                case 'f' -> palavra("false", Boolean.FALSE);
                case 'n' -> palavra("null", null);
                default -> numero();
            };
        }

        private Map<String, Object> objeto() {
            Map<String, Object> mapa = new LinkedHashMap<>();
            posicao++;
            espacos();
            if (proximo('}')) {
                return mapa;
            }
            do {
                espacos();
                String chave = texto();
                espacos();
                esperar(':');
                mapa.put(chave, valor());
                espacos();
            } while (proximo(','));
            esperar('}');
            return mapa;
        }

        private List<Object> lista() {
            List<Object> itens = new ArrayList<>();
            posicao++;
            espacos();
            if (proximo(']')) {
                return itens;
            }
            do {
                itens.add(valor());
                espacos();
            } while (proximo(','));
            esperar(']');
            return itens;
        }

        private String texto() {
            esperar('"');
            StringBuilder sb = new StringBuilder();
            while (posicao < s.length()) {
                char c = s.charAt(posicao++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    char e = s.charAt(posicao++);
                    switch (e) {
                        case 'n' -> sb.append('\n');
                        case 't' -> sb.append('\t');
                        case 'r' -> sb.append('\r');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'u' -> {
                            sb.append((char) Integer.parseInt(s.substring(posicao, posicao + 4), 16));
                            posicao += 4;
                        }
                        default -> sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw erro("texto sem aspas de fechamento");
        }

        private BigDecimal numero() {
            int inicio = posicao;
            while (posicao < s.length() && "+-0123456789.eE".indexOf(s.charAt(posicao)) >= 0) {
                posicao++;
            }
            try {
                return new BigDecimal(s.substring(inicio, posicao));
            } catch (NumberFormatException e) {
                throw erro("número inválido");
            }
        }

        private Object palavra(String esperada, Object valor) {
            if (!s.startsWith(esperada, posicao)) {
                throw erro("valor desconhecido");
            }
            posicao += esperada.length();
            return valor;
        }

        void espacos() {
            while (posicao < s.length() && Character.isWhitespace(s.charAt(posicao))) {
                posicao++;
            }
        }

        private boolean proximo(char c) {
            if (posicao < s.length() && s.charAt(posicao) == c) {
                posicao++;
                return true;
            }
            return false;
        }

        private void esperar(char c) {
            if (!proximo(c)) {
                throw erro("esperado '" + c + "'");
            }
        }

        private DadoInvalidoException erro(String motivo) {
            return new DadoInvalidoException("JSON inválido: " + motivo + " na posição " + posicao);
        }
    }
}
