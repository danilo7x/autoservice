package br.ufrn.imd.autoservice.excecao;

/** A garantia do serviço terminou por prazo ou por quilometragem. */
public class GarantiaExpiradaException extends RegraNegocioException {

    public GarantiaExpiradaException(String motivo) {
        super("Garantia expirada: " + motivo);
    }
}
