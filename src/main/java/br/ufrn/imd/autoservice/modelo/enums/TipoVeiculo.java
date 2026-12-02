package br.ufrn.imd.autoservice.modelo.enums;

import java.math.BigDecimal;

/**
 * Tipo do veículo. Carro, moto e caminhão só diferem em parâmetros (fator de mão de obra,
 * intervalos de revisão e de óleo, garantia), então cada tipo é uma constante com esses valores,
 * e não uma subclasse de Veiculo.
 */
public enum TipoVeiculo {

    //       descrição   fator   revisão  garantia  óleo km  óleo meses  pesado
    CARRO("Carro", "1.00", 10_000, 5_000, 10_000, 12, false),
    MOTO("Moto", "0.80", 6_000, 3_000, 3_000, 6, false),
    CAMINHAO("Caminhão", "1.50", 20_000, 10_000, 20_000, 6, true);

    private final String descricao;
    private final BigDecimal fatorMaoDeObra;
    private final int intervaloRevisaoKm;
    private final int kmCoberturaGarantia;
    private final int intervaloTrocaOleoKm;
    private final int intervaloTrocaOleoMeses;
    private final boolean exigeMecanicoPesados;

    TipoVeiculo(String descricao, String fator, int revisaoKm, int garantiaKm, int oleoKm, int oleoMeses,
                boolean pesado) {
        this.descricao = descricao;
        this.fatorMaoDeObra = new BigDecimal(fator);
        this.intervaloRevisaoKm = revisaoKm;
        this.kmCoberturaGarantia = garantiaKm;
        this.intervaloTrocaOleoKm = oleoKm;
        this.intervaloTrocaOleoMeses = oleoMeses;
        this.exigeMecanicoPesados = pesado;
    }

    public String getDescricao() {
        return descricao;
    }

    /** Multiplicador aplicado ao preço base de cada serviço. */
    public BigDecimal getFatorMaoDeObra() {
        return fatorMaoDeObra;
    }

    public int getIntervaloRevisaoKm() {
        return intervaloRevisaoKm;
    }

    /** Quilômetros cobertos pela garantia a partir da entrega. */
    public int getKmCoberturaGarantia() {
        return kmCoberturaGarantia;
    }

    public int getIntervaloTrocaOleoKm() {
        return intervaloTrocaOleoKm;
    }

    /** O óleo envelhece mesmo com o veículo parado, por isso também vence por tempo. */
    public int getIntervaloTrocaOleoMeses() {
        return intervaloTrocaOleoMeses;
    }

    public boolean exigeMecanicoPesados() {
        return exigeMecanicoPesados;
    }

    @Override
    public String toString() {
        return descricao;
    }
}
