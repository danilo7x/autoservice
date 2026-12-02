package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.util.Datas;
import br.ufrn.imd.autoservice.util.Moeda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Random;

/**
 * Boleto: taxa de emissão de R$ 3,50, vencimento em 3 dias e confirmação só após compensação.
 * Boleto vencido e não compensado deixa o cliente inadimplente.
 */
public class PagamentoBoleto extends Pagamento {

    private static final long serialVersionUID = 1L;
    public static final int DIAS_PARA_VENCIMENTO = 3;
    public static final BigDecimal TAXA_EMISSAO = new BigDecimal("3.50");

    private final LocalDate vencimento;
    private final String linhaDigitavel;

    public PagamentoBoleto(BigDecimal valorBase, LocalDate dataEmissao) {
        super(valorBase);
        this.vencimento = dataEmissao.plusDays(DIAS_PARA_VENCIMENTO);
        this.linhaDigitavel = gerarLinhaDigitavel();
    }

    private static String gerarLinhaDigitavel() {
        Random aleatorio = new Random();
        StringBuilder linha = new StringBuilder("00190.");
        for (int i = 0; i < 5; i++) {
            linha.append(aleatorio.nextInt(10));
        }
        linha.append(' ');
        for (int i = 0; i < 10; i++) {
            linha.append(aleatorio.nextInt(10));
        }
        return linha.toString();
    }

    @Override
    public String getForma() {
        return "Boleto";
    }

    @Override
    public BigDecimal calcularValorFinal() {
        return getValorBase().add(TAXA_EMISSAO);
    }

    @Override
    protected boolean confirmaNoAto() {
        return false;
    }

    @Override
    public void registrarCompensacao(LocalDateTime agora) {
        confirmar(agora);
    }

    @Override
    public boolean estaEmAtraso(LocalDate hoje) {
        return !isConfirmado() && hoje.isAfter(vencimento);
    }

    @Override
    public String detalhar() {
        return "taxa de emissão " + Moeda.formatar(TAXA_EMISSAO) + ", vencimento " + Datas.formatar(vencimento);
    }

    public LocalDate getVencimento() {
        return vencimento;
    }

    public String getLinhaDigitavel() {
        return linhaDigitavel;
    }
}
