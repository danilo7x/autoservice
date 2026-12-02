package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.modelo.enums.NivelAlerta;

import java.time.LocalDate;

/**
 * Situação da troca de óleo de um veículo em uma data (objeto de valor, imutável).
 * Calculada por Veiculo.avaliarTrocaOleo: vence por km ou por tempo, o que vier primeiro.
 */
public record AlertaOleo(NivelAlerta nivel, int kmDesdeTroca, int intervaloKm, long diasDesdeTroca, int intervaloMeses,
                         int percentualKm, int percentualTempo, LocalDate dataUltimaTroca, Integer kmUltimaTroca,
                         LocalDate vencimentoPorTempo, String motivo) {

    public int percentual() {
        return Math.max(percentualKm, percentualTempo);
    }
}
