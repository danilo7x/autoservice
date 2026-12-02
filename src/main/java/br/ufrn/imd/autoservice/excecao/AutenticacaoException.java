package br.ufrn.imd.autoservice.excecao;

/** Falha de login: usuário inexistente, senha incorreta, conta bloqueada ou desativada. */
public class AutenticacaoException extends AutoServiceException {

    public AutenticacaoException(String mensagem) {
        super(mensagem);
    }
}
