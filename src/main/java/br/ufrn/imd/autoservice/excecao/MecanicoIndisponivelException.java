package br.ufrn.imd.autoservice.excecao;

/** Mecânico sem qualificação para o veículo/serviço ou sem capacidade para mais uma OS. */
public class MecanicoIndisponivelException extends RegraNegocioException {

    public MecanicoIndisponivelException(String mensagem) {
        super(mensagem);
    }
}
