package br.ufrn.imd.autoservice.excecao;

/** Dado informado com formato ou valor inválido (CPF, placa, quantidade negativa...). */
public class DadoInvalidoException extends AutoServiceException {

    public DadoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
