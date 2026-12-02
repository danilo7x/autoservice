package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;
import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.util.Formato;
import br.ufrn.imd.autoservice.util.Moeda;
import br.ufrn.imd.autoservice.util.Relogio;
import br.ufrn.imd.autoservice.util.Validacao;

import br.ufrn.imd.autoservice.modelo.enums.NivelAlerta;
import br.ufrn.imd.autoservice.modelo.enums.TipoVeiculo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Veículo atendido pela oficina. O {@link TipoVeiculo} fornece os parâmetros que mudam
 * entre carro, moto e caminhão (fator de mão de obra, intervalos, garantia, pesado).
 */
public class Veiculo extends Entidade {

    private static final long serialVersionUID = 2L;
    private static final int ANO_MINIMO = 1950;
    /** A partir deste percentual do intervalo (km ou tempo), a troca de óleo é considerada próxima. */
    public static final int PERCENTUAL_AVISO_OLEO = 80;

    private final String placa;
    private final TipoVeiculo tipo;
    private String marca;
    private String modelo;
    private final int ano;
    private int quilometragem;
    private int kmUltimaRevisao;
    private Integer kmUltimaTrocaOleo;
    private LocalDate dataUltimaTrocaOleo;
    private Cliente proprietario;

    public Veiculo(TipoVeiculo tipo, String placa, String marca, String modelo, int ano, int quilometragem,
                   int kmUltimaRevisao, Cliente proprietario) {
        this.tipo = Objects.requireNonNull(tipo, "Tipo do veículo é obrigatório.");
        this.placa = Validacao.placa(placa);
        setMarca(marca);
        setModelo(modelo);
        this.ano = Validacao.entre(ano, ANO_MINIMO, Relogio.hoje().getYear() + 1, "Ano");
        this.quilometragem = Validacao.naoNegativo(quilometragem, "Quilometragem");
        if (kmUltimaRevisao < 0 || kmUltimaRevisao > quilometragem) {
            throw new DadoInvalidoException("A km da última revisão deve estar entre 0 e a quilometragem atual.");
        }
        this.kmUltimaRevisao = kmUltimaRevisao;
        this.proprietario = Objects.requireNonNull(proprietario, "Proprietário é obrigatório.");
    }

    public TipoVeiculo getTipo() {
        return tipo;
    }

    public BigDecimal getFatorMaoDeObra() {
        return tipo.getFatorMaoDeObra();
    }

    public int getIntervaloRevisaoKm() {
        return tipo.getIntervaloRevisaoKm();
    }

    public int getKmCoberturaGarantia() {
        return tipo.getKmCoberturaGarantia();
    }

    public boolean exigeMecanicoPesados() {
        return tipo.exigeMecanicoPesados();
    }

    /** RN: valor da mão de obra = preço base do serviço × fator do tipo de veículo. */
    public BigDecimal calcularMaoDeObra(BigDecimal precoBase) {
        return Moeda.arredondar(precoBase.multiply(getFatorMaoDeObra()));
    }

    public int getKmDesdeUltimaRevisao() {
        return quilometragem - kmUltimaRevisao;
    }

    public boolean isRevisaoVencida() {
        return getKmDesdeUltimaRevisao() >= getIntervaloRevisaoKm();
    }

    public int getKmProximaRevisao() {
        return kmUltimaRevisao + getIntervaloRevisaoKm();
    }

    /** RN: o hodômetro nunca regride. */
    public void atualizarQuilometragem(int km) {
        if (km < quilometragem) {
            throw new DadoInvalidoException("A quilometragem não pode diminuir: atual " + Formato.km(quilometragem)
                    + ", informada " + Formato.km(km) + ".");
        }
        quilometragem = km;
    }

    void registrarRevisao() {
        kmUltimaRevisao = quilometragem;
    }

    void registrarTrocaOleo(LocalDate data) {
        kmUltimaTrocaOleo = quilometragem;
        dataUltimaTrocaOleo = data;
    }

    /** Registra uma troca feita fora da oficina (informada pelo cliente no cadastro). */
    public void informarUltimaTrocaOleo(int km, LocalDate data) {
        if (km < 0 || km > quilometragem) {
            throw new DadoInvalidoException("A km da última troca de óleo deve estar entre 0 e a quilometragem atual.");
        }
        if (data == null || data.isAfter(Relogio.hoje())) {
            throw new DadoInvalidoException("A data da última troca de óleo não pode estar no futuro.");
        }
        kmUltimaTrocaOleo = km;
        dataUltimaTrocaOleo = data;
    }

    /**
     * RN: a troca de óleo vence por km OU por tempo, o que ocorrer primeiro; a partir de 80% do intervalo, avisa.
     *
     * @param kmEstimado quilometragem estimada para hoje (pela média de uso do veículo)
     */
    public AlertaOleo avaliarTrocaOleo(LocalDate hoje, int kmEstimado) {
        int intervaloKm = tipo.getIntervaloTrocaOleoKm();
        int meses = tipo.getIntervaloTrocaOleoMeses();
        if (dataUltimaTrocaOleo == null || kmUltimaTrocaOleo == null) {
            return new AlertaOleo(NivelAlerta.SEM_REGISTRO, 0, intervaloKm, 0, meses, 0, 0, null, null, null,
                    "nenhuma troca de óleo registrada");
        }
        int km = Math.max(0, Math.max(kmEstimado, quilometragem) - kmUltimaTrocaOleo);
        long dias = Math.max(0, ChronoUnit.DAYS.between(dataUltimaTrocaOleo, hoje));
        LocalDate vencimento = dataUltimaTrocaOleo.plusMonths(meses);
        long diasDoIntervalo = ChronoUnit.DAYS.between(dataUltimaTrocaOleo, vencimento);
        int percentualKm = (int) (km * 100L / intervaloKm);
        int percentualTempo = (int) (dias * 100L / diasDoIntervalo);
        int percentual = Math.max(percentualKm, percentualTempo);
        NivelAlerta nivel = percentual >= 100 ? NivelAlerta.VENCIDA
                : percentual >= PERCENTUAL_AVISO_OLEO ? NivelAlerta.PROXIMA : NivelAlerta.EM_DIA;
        String motivo = percentualKm >= percentualTempo
                ? Formato.km(km) + " rodados de " + Formato.km(intervaloKm)
                : (dias < 60 ? dias + " dias" : (dias / 30) + " meses") + " desde a última troca, limite de " + meses + " meses";
        return new AlertaOleo(nivel, km, intervaloKm, dias, meses, percentualKm, percentualTempo,
                dataUltimaTrocaOleo, kmUltimaTrocaOleo, vencimento, motivo);
    }

    public void transferirPara(Cliente novoProprietario) {
        Objects.requireNonNull(novoProprietario);
        if (novoProprietario == proprietario) {
            throw new RegraNegocioException("O veículo já pertence a " + novoProprietario.getNome() + ".");
        }
        proprietario.removerVeiculo(this);
        proprietario = novoProprietario;
        novoProprietario.adicionarVeiculo(this);
    }

    public void desvincularDoProprietario() {
        proprietario.removerVeiculo(this);
    }

    public String getPlaca() {
        return placa;
    }

    public String getPlacaFormatada() {
        return placa.substring(0, 3) + "-" + placa.substring(3);
    }

    public String getMarca() {
        return marca;
    }

    public void setMarca(String marca) {
        this.marca = Validacao.textoObrigatorio(marca, "Marca");
    }

    public String getModelo() {
        return modelo;
    }

    public void setModelo(String modelo) {
        this.modelo = Validacao.textoObrigatorio(modelo, "Modelo");
    }

    public int getAno() {
        return ano;
    }

    public int getQuilometragem() {
        return quilometragem;
    }

    public int getKmUltimaRevisao() {
        return kmUltimaRevisao;
    }

    public Integer getKmUltimaTrocaOleo() {
        return kmUltimaTrocaOleo;
    }

    public LocalDate getDataUltimaTrocaOleo() {
        return dataUltimaTrocaOleo;
    }

    public Cliente getProprietario() {
        return proprietario;
    }

    public String getDescricao() {
        return marca + " " + modelo + " " + ano;
    }

    @Override
    public String toString() {
        return getTipo() + " " + getDescricao() + " (" + getPlacaFormatada() + ")";
    }
}
