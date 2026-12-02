package br.ufrn.imd.autoservice.excecao;

/**
 * Raiz de todas as exceções da aplicação.
 * São não verificadas (RuntimeException) para não poluir as assinaturas do domínio;
 * a interface de terminal as captura em um único ponto (Menu.executar) e exibe a mensagem.
 */
public class AutoServiceException extends RuntimeException {

    public AutoServiceException(String mensagem) {
        super(mensagem);
    }

    public AutoServiceException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
