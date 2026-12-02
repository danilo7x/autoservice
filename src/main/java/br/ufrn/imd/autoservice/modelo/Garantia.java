package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.GarantiaExpiradaException;
import br.ufrn.imd.autoservice.util.Datas;
import br.ufrn.imd.autoservice.util.Formato;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * Garantia gerada na entrega de uma OS comum: 90 dias (CDC, art. 26, II)
 * ou a quilometragem de cobertura do tipo de veículo, o que ocorrer primeiro.
 */
public class Garantia implements Serializable {

    private static final long serialVersionUID = 1L;
    public static final int PRAZO_DIAS = 90;

    private final LocalDate dataInicio;
    private final LocalDate dataFim;
    private final int kmInicial;
    private final int kmLimite;
    private int acionamentos;

    public Garantia(LocalDate dataInicio, int kmAtual, int kmCobertura) {
        this.dataInicio = dataInicio;
        this.dataFim = dataInicio.plusDays(PRAZO_DIAS);
        this.kmInicial = kmAtual;
        this.kmLimite = kmAtual + kmCobertura;
    }

    public boolean estaVigente(LocalDate hoje, int kmAtual) {
        return !hoje.isAfter(dataFim) && kmAtual <= kmLimite;
    }

    public void verificarVigencia(LocalDate hoje, int kmAtual) {
        if (hoje.isAfter(dataFim)) {
            throw new GarantiaExpiradaException("o prazo terminou em " + Datas.formatar(dataFim) + ".");
        }
        if (kmAtual > kmLimite) {
            throw new GarantiaExpiradaException("o limite de " + Formato.km(kmLimite) + " foi ultrapassado (atual: "
                    + Formato.km(kmAtual) + ").");
        }
    }

    void registrarAcionamento() {
        acionamentos++;
    }

    public LocalDate getDataInicio() {
        return dataInicio;
    }

    public LocalDate getDataFim() {
        return dataFim;
    }

    public int getKmInicial() {
        return kmInicial;
    }

    public int getKmLimite() {
        return kmLimite;
    }

    public int getAcionamentos() {
        return acionamentos;
    }

    @Override
    public String toString() {
        return "até " + Datas.formatar(dataFim) + " ou " + Formato.km(kmLimite);
    }
}
