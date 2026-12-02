package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.modelo.enums.Especialidade;
import br.ufrn.imd.autoservice.util.Moeda;
import br.ufrn.imd.autoservice.util.Validacao;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Linha do orçamento. O valor unitário é congelado no momento em que o item entra no orçamento,
 * para que mudanças de preço depois da emissão não alterem o que o cliente aprovou.
 */
public abstract class ItemOrcamento implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int quantidade;
    private final BigDecimal valorUnitario;
    private boolean cobertoPorGarantia;

    protected ItemOrcamento(int quantidade, BigDecimal valorUnitario) {
        this.quantidade = Validacao.positivo(quantidade, "Quantidade");
        this.valorUnitario = Moeda.arredondar(valorUnitario);
    }

    public abstract String getTipo();

    public abstract String getCodigo();

    public abstract String getDescricao();

    /** O recurso necessário para executar o item está disponível? (peça em estoque, por exemplo) */
    public abstract boolean recursoDisponivel();

    /** Consome o recurso quando a execução começa. */
    public abstract void consumirRecurso();

    /** Junta este item com outro de mesma chave (mesma peça soma quantidades; mesmo serviço é recusado). */
    protected abstract ItemOrcamento combinarCom(ItemOrcamento outro);

    public Especialidade getEspecialidadeExigida() {
        return Especialidade.GERAL;
    }

    public boolean isRevisao() {
        return false;
    }

    public boolean isTrocaOleo() {
        return false;
    }

    /** Dias após a entrega para a oficina voltar a falar com o cliente sobre este item. 0 = sem retorno. */
    public int getDiasRetorno() {
        return 0;
    }

    public String getMotivoRetorno() {
        return "";
    }

    public String getChave() {
        return getTipo() + ":" + getCodigo();
    }

    /** RN: item coberto pela garantia sai com valor zero. */
    public BigDecimal calcularSubtotal() {
        if (cobertoPorGarantia) {
            return Moeda.ZERO;
        }
        return Moeda.arredondar(valorUnitario.multiply(BigDecimal.valueOf(quantidade)));
    }

    void marcarCoberturaGarantia() {
        cobertoPorGarantia = true;
    }

    protected void copiarCoberturaPara(ItemOrcamento outro) {
        if (cobertoPorGarantia) {
            outro.cobertoPorGarantia = true;
        }
    }

    public int getQuantidade() {
        return quantidade;
    }

    public BigDecimal getValorUnitario() {
        return valorUnitario;
    }

    public boolean isCobertoPorGarantia() {
        return cobertoPorGarantia;
    }
}
