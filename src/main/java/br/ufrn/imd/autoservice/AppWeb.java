package br.ufrn.imd.autoservice;

import br.ufrn.imd.autoservice.excecao.PersistenciaException;
import br.ufrn.imd.autoservice.persistencia.DadosIniciais;
import br.ufrn.imd.autoservice.persistencia.ArquivoDados;
import br.ufrn.imd.autoservice.persistencia.BancoDeDados;
import br.ufrn.imd.autoservice.seguranca.Sessao;
import br.ufrn.imd.autoservice.servico.Contexto;
import br.ufrn.imd.autoservice.web.ApiAutoService;
import br.ufrn.imd.autoservice.web.ServidorWeb;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.net.URI;
import java.nio.file.Path;

/**
 * Ponto de entrada do sistema: carrega os dados da pasta dados/ e sobe a interface web.
 * Uso: java -cp out br.ufrn.imd.autoservice.AppWeb [--porta=8080] [--dados=dados] [--sem-navegador]
 */
public class AppWeb {

    public static void main(String[] args) throws Exception {
        int porta = 8080;
        String pasta = "dados";
        boolean abrirNavegador = true;
        for (String arg : args) {
            if (arg.startsWith("--porta=")) {
                porta = Integer.parseInt(arg.substring(8));
            } else if (arg.startsWith("--dados=")) {
                pasta = arg.substring(8);
            } else if (arg.equals("--sem-navegador")) {
                abrirNavegador = false;
            }
        }
        ArquivoDados arquivo = new ArquivoDados(Path.of(pasta));
        BancoDeDados banco = carregarBase(arquivo);
        Contexto ctx = new Contexto(banco, arquivo, new Sessao());
        ApiAutoService api = new ApiAutoService(ctx);
        api.aplicarRegrasAutomaticas();
        ServidorWeb servidor = new ServidorWeb();
        api.registrar(servidor);
        int portaUsada = servidor.iniciar(porta);
        String url = "http://localhost:" + portaUsada;

        System.out.println();
        System.out.println("  AutoService no ar:  " + url);
        System.out.println("  Logins: gerente/gerente123 | atendente/atendente123 | joao ou rita/mecanico123");
        System.out.println("  Para encerrar: Ctrl+C");
        System.out.println();

        if (abrirNavegador && !GraphicsEnvironment.isHeadless() && Desktop.isDesktopSupported()) {
            try {
                Desktop.getDesktop().browse(new URI(url));
            } catch (Exception e) {
                System.out.println("  Abra o endereço acima no navegador.");
            }
        }
    }

    /** Lê a base salva; se ela for ilegível (corrompida ou de uma versão antiga), guarda o arquivo e começa de novo. */
    static BancoDeDados carregarBase(ArquivoDados arquivo) {
        BancoDeDados banco;
        try {
            banco = arquivo.carregar();
            if (arquivo.isRecuperadoDoBackup()) {
                System.out.println("  Aviso: o arquivo principal estava danificado; dados recuperados do backup.");
            }
        } catch (PersistenciaException e) {
            System.out.println("  Aviso: " + e.getMessage());
            arquivo.descartarArquivoDanificado();
            System.out.println("  O arquivo antigo foi guardado na pasta de dados e uma base nova foi criada.");
            banco = new BancoDeDados();
        }
        if (banco.estaVazio()) {
            DadosIniciais.popular(banco);
            arquivo.salvar(banco);
        }
        return banco;
    }
}
