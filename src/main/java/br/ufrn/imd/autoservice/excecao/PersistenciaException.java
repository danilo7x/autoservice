package br.ufrn.imd.autoservice.excecao;

/** Falha ao ler ou gravar o arquivo de dados. */
public class PersistenciaException extends AutoServiceException {

    public PersistenciaException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
