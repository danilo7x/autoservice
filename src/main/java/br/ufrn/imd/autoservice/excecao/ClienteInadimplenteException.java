package br.ufrn.imd.autoservice.excecao;

/** Cliente com boleto vencido e não compensado não pode abrir nova OS. */
public class ClienteInadimplenteException extends RegraNegocioException {

    public ClienteInadimplenteException(String cliente, String ordensEmAtraso) {
        super(cliente + " possui boleto vencido e não compensado (" + ordensEmAtraso
                + "). Regularize o pagamento antes de abrir nova OS.");
    }
}
