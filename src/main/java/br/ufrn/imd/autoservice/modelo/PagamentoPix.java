package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.util.Moeda;

import java.math.BigDecimal;
import java.util.UUID;

/** Pix: 5% de desconto e confirmação imediata. */
public class PagamentoPix extends Pagamento {

    private static final long serialVersionUID = 1L;
    public static final BigDecimal DESCONTO_PERCENTUAL = new BigDecimal("5");

    private final String codigoTransacao;

    public PagamentoPix(BigDecimal valorBase) {
        super(valorBase);
        this.codigoTransacao = "E" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase();
    }

    @Override
    public String getForma() {
        return "Pix";
    }

    @Override
    public BigDecimal calcularValorFinal() {
        return getValorBase().subtract(Moeda.percentual(getValorBase(), DESCONTO_PERCENTUAL));
    }

    @Override
    protected boolean confirmaNoAto() {
        return true;
    }

    @Override
    public String detalhar() {
        return "à vista com " + Moeda.formatarPercentual(DESCONTO_PERCENTUAL) + " de desconto";
    }

    public String getCodigoTransacao() {
        return codigoTransacao;
    }
}
