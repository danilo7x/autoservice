package br.ufrn.imd.autoservice.excecao;

public class RegistroNaoEncontradoException extends AutoServiceException {

    public RegistroNaoEncontradoException(String entidade, Object identificador) {
        super(entidade + " não encontrado(a): " + identificador);
    }
}
