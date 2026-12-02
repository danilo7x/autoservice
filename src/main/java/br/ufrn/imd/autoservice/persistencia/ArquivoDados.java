package br.ufrn.imd.autoservice.persistencia;

import br.ufrn.imd.autoservice.excecao.PersistenciaException;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Grava e carrega o BancoDeDados em arquivo (serialização Java).
 * Gravação segura: escreve em um arquivo temporário e só então substitui o principal,
 * mantendo uma cópia .bak da versão anterior. Uma queda no meio da gravação não corrompe os dados.
 */
public class ArquivoDados {

    private final Path arquivo;
    private final Path temporario;
    private final Path backup;
    private boolean recuperadoDoBackup;

    public ArquivoDados(Path pasta) {
        this.arquivo = pasta.resolve("autoservice.dat");
        this.temporario = pasta.resolve("autoservice.dat.tmp");
        this.backup = pasta.resolve("autoservice.dat.bak");
    }

    public BancoDeDados carregar() {
        if (!Files.exists(arquivo)) {
            return new BancoDeDados();
        }
        try {
            return ler(arquivo);
        } catch (IOException | ClassNotFoundException | ClassCastException erroPrincipal) {
            if (Files.exists(backup)) {
                try {
                    BancoDeDados banco = ler(backup);
                    recuperadoDoBackup = true;
                    return banco;
                } catch (IOException | ClassNotFoundException | ClassCastException ignorada) {
                    // backup também ilegível: segue para o erro abaixo
                }
            }
            throw new PersistenciaException("Não foi possível ler " + arquivo.toAbsolutePath() + ": "
                    + erroPrincipal.getMessage(), erroPrincipal);
        }
    }

    private BancoDeDados ler(Path origem) throws IOException, ClassNotFoundException {
        try (ObjectInputStream entrada = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(origem)))) {
            return (BancoDeDados) entrada.readObject();
        }
    }

    public void salvar(BancoDeDados banco) {
        try {
            Files.createDirectories(arquivo.toAbsolutePath().getParent());
            try (ObjectOutputStream saida = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(temporario)))) {
                saida.writeObject(banco);
            }
            if (Files.exists(arquivo)) {
                Files.copy(arquivo, backup, StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new PersistenciaException("Falha ao salvar os dados em " + arquivo.toAbsolutePath() + ": " + e.getMessage(), e);
        }
    }

    /** Renomeia o arquivo ilegível (para análise) e permite começar uma base nova. */
    public void descartarArquivoDanificado() {
        try {
            Files.move(arquivo, arquivo.resolveSibling("autoservice.dat.danificado"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new PersistenciaException("Não foi possível mover o arquivo danificado: " + e.getMessage(), e);
        }
    }

    public boolean isRecuperadoDoBackup() {
        return recuperadoDoBackup;
    }

    public Path getArquivo() {
        return arquivo;
    }
}
