package br.ufrn.imd.autoservice.excecao;

/** Um veículo só pode ter uma OS ativa por vez. */
public class VeiculoComOSAtivaException extends RegraNegocioException {

    public VeiculoComOSAtivaException(String placa, String numeroOS, String status) {
        super("O veículo " + placa + " já possui a " + numeroOS + " em andamento (" + status
                + "). Finalize ou cancele essa OS primeiro.");
    }
}
