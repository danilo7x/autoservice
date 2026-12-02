package br.ufrn.imd.autoservice.excecao;

/** Usuário autenticado, mas sem permissão para a operação (autorização). */
public class AcessoNegadoException extends AutoServiceException {

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}
