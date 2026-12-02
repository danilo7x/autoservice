package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.modelo.enums.StatusLembrete;
import br.ufrn.imd.autoservice.modelo.enums.TipoLembrete;
import br.ufrn.imd.autoservice.util.Datas;
import br.ufrn.imd.autoservice.util.Validacao;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Contato agendado com o cliente para reconectar depois de um serviço:
 * pós-venda (7 dias após a entrega), retorno de serviço (prazo definido em cada serviço do catálogo)
 * e troca de óleo (quando o alerta do veículo fica próximo ou vencido).
 */
public class LembreteCliente extends Entidade {

    private static final long serialVersionUID = 1L;
    public static final int DIAS_POS_VENDA = 7;

    private final TipoLembrete tipo;
    private final Cliente cliente;
    private final Veiculo veiculo;
    private final OrdemServico osOrigem;
    private final LinkedHashSet<String> codigosServico;
    private final String titulo;
    private final String recomendacao;
    private final LocalDate dataReferencia;
    private final LocalDate dataPrevista;
    private StatusLembrete status = StatusLembrete.PENDENTE;
    private LocalDateTime dataContato;
    private String contatadoPor;
    private String observacao;
    private OrdemServico osRetorno;

    private LembreteCliente(TipoLembrete tipo, Veiculo veiculo, OrdemServico osOrigem, Set<String> codigos,
                            String titulo, String recomendacao, LocalDate dataReferencia, LocalDate dataPrevista) {
        this.tipo = tipo;
        this.veiculo = Objects.requireNonNull(veiculo);
        this.cliente = osOrigem != null ? osOrigem.getCliente() : veiculo.getProprietario();
        this.osOrigem = osOrigem;
        this.codigosServico = new LinkedHashSet<>(codigos);
        this.titulo = titulo;
        this.recomendacao = recomendacao;
        this.dataReferencia = dataReferencia;
        this.dataPrevista = dataPrevista;
    }

    /**
     * RN: na entrega são agendados o pós-venda e um retorno para cada prazo de retorno dos serviços feitos.
     * Serviços com o mesmo prazo viram um único contato.
     */
    public static List<LembreteCliente> gerarAposEntrega(OrdemServico os, LocalDate entrega) {
        List<LembreteCliente> lembretes = new ArrayList<>();
        lembretes.add(new LembreteCliente(TipoLembrete.POS_VENDA, os.getVeiculo(), os, Set.of(),
                "Pesquisa de satisfação", "saber se ficou tudo certo com o serviço", entrega,
                entrega.plusDays(DIAS_POS_VENDA)));
        if (os.isGarantia()) {
            return lembretes;
        }
        Map<Integer, List<ItemOrcamento>> porPrazo = new TreeMap<>();
        for (ItemOrcamento item : os.getOrcamento().getItens()) {
            if (item.getDiasRetorno() > 0) {
                porPrazo.computeIfAbsent(item.getDiasRetorno(), d -> new ArrayList<>()).add(item);
            }
        }
        porPrazo.forEach((dias, itens) -> {
            Set<String> codigos = itens.stream().map(ItemOrcamento::getCodigo).collect(Collectors.toCollection(LinkedHashSet::new));
            String titulo = itens.stream().map(ItemOrcamento::getDescricao).collect(Collectors.joining(" + "));
            String recomendacao = itens.stream().map(ItemOrcamento::getMotivoRetorno).distinct().collect(Collectors.joining(" e "));
            lembretes.add(new LembreteCliente(TipoLembrete.RETORNO_SERVICO, os.getVeiculo(), os, codigos,
                    titulo, recomendacao, entrega, entrega.plusDays(dias)));
        });
        return lembretes;
    }

    public static LembreteCliente trocaDeOleo(Veiculo veiculo, AlertaOleo alerta, LocalDate hoje) {
        String situacao = alerta.nivel().getDescricao().toLowerCase();
        return new LembreteCliente(TipoLembrete.TROCA_OLEO, veiculo, null, Set.of(),
                "Troca de óleo " + situacao, alerta.motivo(), alerta.dataUltimaTroca(), hoje);
    }

    /** O retorno do cliente com este serviço encerra o contato. */
    public boolean eAtendidoPor(OrdemServico os) {
        if (os.getVeiculo() != veiculo || !status.isAberto()) {
            return false;
        }
        return switch (tipo) {
            case RETORNO_SERVICO -> os.getOrcamento().getCodigosServicos().stream().anyMatch(codigosServico::contains);
            case TROCA_OLEO -> os.getOrcamento().contemTrocaOleo();
            case POS_VENDA -> false;
        };
    }

    public void registrarContato(Usuario usuario, LocalDateTime agora, String anotacao) {
        mudarStatus(StatusLembrete.CONTATADO);
        dataContato = agora;
        contatadoPor = usuario.getLogin();
        observacao = Validacao.textoObrigatorio(anotacao, "Anotação do contato");
    }

    public void descartar(Usuario usuario, LocalDateTime agora, String motivo) {
        mudarStatus(StatusLembrete.DESCARTADO);
        dataContato = agora;
        contatadoPor = usuario.getLogin();
        observacao = Validacao.textoObrigatorio(motivo, "Motivo");
    }

    public void registrarRetorno(OrdemServico os) {
        mudarStatus(StatusLembrete.RETORNOU);
        osRetorno = os;
    }

    private void mudarStatus(StatusLembrete destino) {
        if (!status.podeIrPara(destino)) {
            throw new RegraNegocioException("O contato está " + status.getDescricao().toLowerCase()
                    + " e não pode passar para " + destino.getDescricao().toLowerCase() + ".");
        }
        status = destino;
    }

    public boolean isVencido(LocalDate hoje) {
        return status == StatusLembrete.PENDENTE && !dataPrevista.isAfter(hoje);
    }

    public long diasDeAtraso(LocalDate hoje) {
        return Math.max(0, ChronoUnit.DAYS.between(dataPrevista, hoje));
    }

    /** Mensagem pronta para WhatsApp, diferente para cada tipo de contato. */
    public String montarMensagem(LocalDate hoje) {
        String nome = cliente.getNome().split(" ")[0];
        String carro = veiculo.getMarca() + " " + veiculo.getModelo() + " (" + veiculo.getPlacaFormatada() + ")";
        return switch (tipo) {
            case POS_VENDA -> "Olá, " + nome + "! Aqui é da AutoService. Passando para saber como está o seu " + carro
                    + " depois do serviço do dia " + Datas.formatar(dataReferencia)
                    + ". Ficou tudo certo? Sua opinião nos ajuda muito.";
            case RETORNO_SERVICO -> {
                long meses = Math.max(1, ChronoUnit.MONTHS.between(dataReferencia, hoje));
                yield "Olá, " + nome + "! Aqui é da AutoService. Já faz " + meses + (meses == 1 ? " mês" : " meses")
                        + " do serviço de " + titulo.toLowerCase() + " no seu " + carro + ". Recomendamos "
                        + recomendacao + ". Quer agendar um horário?";
            }
            case TROCA_OLEO -> "Olá, " + nome + "! Aqui é da AutoService. Pelo nosso controle, a troca de óleo do seu "
                    + carro + " está " + (titulo.endsWith("vencida") ? "vencida" : "próxima") + " (" + recomendacao
                    + "). Óleo em dia protege o motor. Podemos agendar?";
        };
    }

    public TipoLembrete getTipo() {
        return tipo;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public Veiculo getVeiculo() {
        return veiculo;
    }

    public OrdemServico getOsOrigem() {
        return osOrigem;
    }

    public Set<String> getCodigosServico() {
        return Collections.unmodifiableSet(codigosServico);
    }

    public String getTitulo() {
        return titulo;
    }

    public String getRecomendacao() {
        return recomendacao;
    }

    public LocalDate getDataReferencia() {
        return dataReferencia;
    }

    public LocalDate getDataPrevista() {
        return dataPrevista;
    }

    public StatusLembrete getStatus() {
        return status;
    }

    public LocalDateTime getDataContato() {
        return dataContato;
    }

    public String getContatadoPor() {
        return contatadoPor;
    }

    public String getObservacao() {
        return observacao;
    }

    public OrdemServico getOsRetorno() {
        return osRetorno;
    }
}
