package br.ufrn.imd.autoservice.excecao;

import br.ufrn.imd.autoservice.util.Moeda;

import java.math.BigDecimal;

/** Desconto acima do limite que o perfil do usuário pode conceder. */
public class DescontoNaoAutorizadoException extends RegraNegocioException {

    public DescontoNaoAutorizadoException(String perfil, BigDecimal limite, BigDecimal solicitado) {
        super("O perfil " + perfil + " pode conceder até " + Moeda.formatarPercentual(limite)
                + " de desconto; solicitado: " + Moeda.formatarPercentual(solicitado) + ".");
    }
}
