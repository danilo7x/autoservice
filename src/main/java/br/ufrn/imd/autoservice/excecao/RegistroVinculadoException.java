package br.ufrn.imd.autoservice.excecao;

/** Remoção bloqueada porque o registro é usado por outros (ex.: cliente com veículos, peça em OS ativa). */
public class RegistroVinculadoException extends RegraNegocioException {

    public RegistroVinculadoException(String mensagem) {
        super(mensagem);
    }
}
