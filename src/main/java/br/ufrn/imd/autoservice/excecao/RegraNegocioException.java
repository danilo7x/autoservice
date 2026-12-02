package br.ufrn.imd.autoservice.excecao;

/** Operação válida no formato, mas proibida por uma regra de negócio da oficina. */
public class RegraNegocioException extends AutoServiceException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
