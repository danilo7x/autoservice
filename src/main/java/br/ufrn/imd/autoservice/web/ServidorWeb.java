package br.ufrn.imd.autoservice.web;

import br.ufrn.imd.autoservice.excecao.AcessoNegadoException;
import br.ufrn.imd.autoservice.excecao.AutenticacaoException;
import br.ufrn.imd.autoservice.excecao.AutoServiceException;
import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;
import br.ufrn.imd.autoservice.excecao.PersistenciaException;
import br.ufrn.imd.autoservice.excecao.RegistroNaoEncontradoException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Servidor HTTP embutido (com.sun.net.httpserver, já incluso no JDK).
 * Serve a interface (arquivos de src/main/resources/web) e a API JSON em /api.
 * Atende uma requisição por vez: as regras rodam sem concorrência, como no terminal.
 */
public class ServidorWeb {

    @FunctionalInterface
    public interface Acao {
        Object executar(Requisicao requisicao);
    }

    public record Requisicao(String metodo, String caminho, List<String> parametros, Map<String, String> consulta,
                             Corpo corpo, String token) {

        public long id(int indice) {
            try {
                return Long.parseLong(parametros.get(indice));
            } catch (NumberFormatException e) {
                throw new DadoInvalidoException("Identificador inválido: " + parametros.get(indice));
            }
        }

        public String consulta(String nome, String padrao) {
            String valor = consulta.get(nome);
            return valor == null || valor.isBlank() ? padrao : valor;
        }
    }

    private record Rota(String metodo, Pattern padrao, Acao acao) {
    }

    private static final Map<String, String> TIPOS = Map.of(
            "html", "text/html; charset=utf-8", "css", "text/css; charset=utf-8",
            "js", "text/javascript; charset=utf-8", "svg", "image/svg+xml", "png", "image/png",
            "ico", "image/x-icon", "woff2", "font/woff2", "json", "application/json; charset=utf-8");

    private final List<Rota> rotas = new ArrayList<>();
    private HttpServer servidor;
    private int porta;

    public void rota(String metodo, String caminho, Acao acao) {
        String regex = "^" + caminho.replaceAll("\\{[^/]+}", "([^/]+)") + "$";
        rotas.add(new Rota(metodo, Pattern.compile(regex), acao));
    }

    /** Sobe o servidor na porta pedida; se estiver ocupada, tenta as 10 seguintes. */
    public int iniciar(int portaDesejada) throws IOException {
        for (int tentativa = portaDesejada; tentativa < portaDesejada + 10; tentativa++) {
            try {
                servidor = HttpServer.create(new InetSocketAddress(tentativa), 0);
                porta = tentativa;
                break;
            } catch (BindException ocupada) {
                // tenta a próxima porta
            }
        }
        if (servidor == null) {
            throw new IOException("Portas " + portaDesejada + " a " + (portaDesejada + 9) + " ocupadas.");
        }
        servidor.createContext("/", this::atender);
        servidor.setExecutor(Executors.newSingleThreadExecutor());
        servidor.start();
        return porta;
    }

    public void parar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    private void atender(HttpExchange troca) throws IOException {
        try {
            String caminho = troca.getRequestURI().getPath();
            if (caminho.startsWith("/api/")) {
                atenderApi(troca, caminho);
            } else {
                atenderArquivo(troca, caminho);
            }
        } catch (RuntimeException | IOException e) {
            e.printStackTrace();
            responder(troca, 500, "application/json; charset=utf-8",
                    Json.escrever(Map.of("erro", "Erro interno: " + e.getMessage(), "tipo", e.getClass().getSimpleName())));
        } finally {
            troca.close();
        }
    }

    private void atenderApi(HttpExchange troca, String caminho) throws IOException {
        String metodo = troca.getRequestMethod();
        for (Rota rota : rotas) {
            Matcher m = rota.padrao().matcher(caminho);
            if (rota.metodo().equals(metodo) && m.matches()) {
                List<String> parametros = new ArrayList<>();
                for (int i = 1; i <= m.groupCount(); i++) {
                    parametros.add(URLDecoder.decode(m.group(i), StandardCharsets.UTF_8));
                }
                String token = troca.getRequestHeaders().getFirst("Authorization");
                if (token != null && token.startsWith("Bearer ")) {
                    token = token.substring(7);
                }
                int status = 200;
                Object resposta;
                try {
                    String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                    resposta = rota.acao().executar(new Requisicao(metodo, caminho, parametros,
                            consulta(troca.getRequestURI().getRawQuery()), Corpo.de(corpo), token));
                    if (resposta == null) {
                        resposta = Map.of("ok", true);
                    }
                } catch (AutoServiceException e) {
                    status = codigoHttp(e);
                    resposta = Map.of("erro", e.getMessage(), "tipo", e.getClass().getSimpleName());
                }
                responder(troca, status, "application/json; charset=utf-8", Json.escrever(resposta));
                return;
            }
        }
        responder(troca, 404, "application/json; charset=utf-8",
                Json.escrever(Map.of("erro", "Rota não encontrada: " + metodo + " " + caminho, "tipo", "RotaInexistente")));
    }

    private static int codigoHttp(AutoServiceException e) {
        if (e instanceof AutenticacaoException) {
            return 401;
        }
        if (e instanceof AcessoNegadoException) {
            return 403;
        }
        if (e instanceof RegistroNaoEncontradoException) {
            return 404;
        }
        if (e instanceof DadoInvalidoException) {
            return 400;
        }
        if (e instanceof PersistenciaException) {
            return 500;
        }
        return 422;
    }

    private static Map<String, String> consulta(String bruta) {
        Map<String, String> mapa = new LinkedHashMap<>();
        if (bruta == null || bruta.isBlank()) {
            return mapa;
        }
        for (String par : bruta.split("&")) {
            int igual = par.indexOf('=');
            String chave = igual < 0 ? par : par.substring(0, igual);
            String valor = igual < 0 ? "" : par.substring(igual + 1);
            mapa.put(URLDecoder.decode(chave, StandardCharsets.UTF_8), URLDecoder.decode(valor, StandardCharsets.UTF_8));
        }
        return mapa;
    }

    /** Arquivos da interface: primeiro no classpath (/web), depois em src/main/resources/web. */
    private void atenderArquivo(HttpExchange troca, String caminho) throws IOException {
        if (caminho.equals("/") || caminho.isBlank()) {
            caminho = "/index.html";
        }
        if (caminho.contains("..")) {
            responder(troca, 400, "text/plain; charset=utf-8", "Caminho inválido");
            return;
        }
        byte[] conteudo = null;
        try (InputStream recurso = ServidorWeb.class.getResourceAsStream("/web" + caminho)) {
            if (recurso != null) {
                conteudo = recurso.readAllBytes();
            }
        }
        if (conteudo == null) {
            Path arquivo = Path.of("src", "main", "resources", "web").resolve(caminho.substring(1));
            if (Files.isRegularFile(arquivo)) {
                conteudo = Files.readAllBytes(arquivo);
            }
        }
        if (conteudo == null) {
            responder(troca, 404, "text/plain; charset=utf-8", "Arquivo não encontrado: " + caminho);
            return;
        }
        String extensao = caminho.substring(caminho.lastIndexOf('.') + 1);
        troca.getResponseHeaders().set("Cache-Control", "no-cache");
        responder(troca, 200, TIPOS.getOrDefault(extensao, "application/octet-stream"), conteudo);
    }

    private static void responder(HttpExchange troca, int status, String tipo, String corpo) throws IOException {
        responder(troca, status, tipo, corpo.getBytes(StandardCharsets.UTF_8));
    }

    private static void responder(HttpExchange troca, int status, String tipo, byte[] corpo) throws IOException {
        troca.getResponseHeaders().set("Content-Type", tipo);
        troca.sendResponseHeaders(status, corpo.length);
        try (OutputStream saida = troca.getResponseBody()) {
            saida.write(corpo);
        }
    }

    public int getPorta() {
        return porta;
    }
}
