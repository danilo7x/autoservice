package br.ufrn.imd.autoservice.excecao;

/** O veículo não pode ser entregue enquanto o pagamento não estiver confirmado. */
public class PagamentoPendenteException extends RegraNegocioException {

    public PagamentoPendenteException(String mensagem) {
        super(mensagem);
    }
}
