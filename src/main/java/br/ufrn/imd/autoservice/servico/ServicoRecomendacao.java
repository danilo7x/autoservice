package br.ufrn.imd.autoservice.servico;

import br.ufrn.imd.autoservice.modelo.AlertaOleo;
import br.ufrn.imd.autoservice.modelo.LembreteCliente;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Servico;
import br.ufrn.imd.autoservice.modelo.Veiculo;
import br.ufrn.imd.autoservice.modelo.enums.TipoVeiculo;
import br.ufrn.imd.autoservice.modelo.enums.NivelAlerta;
import br.ufrn.imd.autoservice.modelo.enums.TipoVeiculo;
import br.ufrn.imd.autoservice.modelo.enums.StatusOS;
import br.ufrn.imd.autoservice.modelo.enums.TipoVeiculo;
import br.ufrn.imd.autoservice.modelo.enums.TipoLembrete;
import br.ufrn.imd.autoservice.util.Datas;
import br.ufrn.imd.autoservice.util.Formato;
import br.ufrn.imd.autoservice.util.Relogio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Recomendação de serviços. Sugestão do professor: dado o histórico de outros clientes,
 * sugerir os serviços que normalmente são feitos juntos. Também usa o estado do veículo
 * (óleo e revisão vencidos) e os contatos de retorno agendados.
 */
public class ServicoRecomendacao {

    /** Tipos em ordem de prioridade na lista de sugestões. */
    public enum TipoRecomendacao { ALERTA, RETORNO, FEITO_JUNTO, POPULAR }

    public record Recomendacao(Servico servico, TipoRecomendacao tipo, int forca, String motivo, BigDecimal preco) {
    }

    /** Par de serviços feitos juntos: "quem faz a origem também faz o sugerido em percentual% dos casos". */
    public record Combinacao(Servico origem, Servico sugerido, int juntos, int totalOrigem, int percentual, int percentualInverso) {
    }

    private record Atendimento(Set<String> servicos, TipoVeiculo tipoVeiculo) {
    }

    private static final Set<StatusOS> REALIZADAS = EnumSet.of(StatusOS.EM_EXECUCAO, StatusOS.CONCLUIDA, StatusOS.ENTREGUE);
    /** Mínimo de atendimentos em que os dois serviços apareceram juntos. */
    public static final int SUPORTE_MINIMO = 2;
    /** Mínimo de confiança: % dos atendimentos com o serviço A que também tiveram o B. */
    public static final int CONFIANCA_MINIMA = 30;
    private static final int LIMITE = 5;

    private final Contexto ctx;
    private final ServicoRelacionamento relacionamento;

    public ServicoRecomendacao(Contexto ctx) {
        this.ctx = ctx;
        this.relacionamento = new ServicoRelacionamento(ctx);
    }

    public List<Recomendacao> recomendarPara(Long osId) {
        ctx.sessao().getUsuario();
        return recomendarPara(ctx.banco().getOrdens().obter(osId, "Ordem de serviço"));
    }

    public List<Recomendacao> recomendarPara(OrdemServico os) {
        Veiculo veiculo = os.getVeiculo();
        Set<String> atuais = os.getOrcamento().getCodigosServicos();
        Map<String, Recomendacao> sugestoes = new LinkedHashMap<>();
        List<Atendimento> historico = historico(os);

        // 1. Estado do veículo: revisão e troca de óleo
        boolean temRevisao = os.getOrcamento().contemRevisao();
        boolean temOleo = os.getOrcamento().contemTrocaOleo();
        AlertaOleo oleo = relacionamento.avaliarOleo(veiculo);
        if (veiculo.isRevisaoVencida() && !temRevisao) {
            String inclusaoOleo = !temOleo && oleo.nivel().exigeContato()
                    ? "; inclui a troca de óleo, que está " + oleo.nivel().getDescricao().toLowerCase() + " (" + oleo.motivo() + ")"
                    : "";
            servicoDoCatalogo(s -> s.isRevisao()).ifPresent(s -> adicionar(sugestoes, atuais, s, TipoRecomendacao.ALERTA, 100,
                    "Revisão vencida: " + Formato.km(veiculo.getKmDesdeUltimaRevisao()) + " desde a última (intervalo de "
                            + Formato.km(veiculo.getIntervaloRevisaoKm()) + ")" + inclusaoOleo, veiculo));
        }
        boolean revisaoSugerida = sugestoes.values().stream().anyMatch(r -> r.servico().isTrocaOleo());
        if (!temOleo && !revisaoSugerida && oleo.nivel() != NivelAlerta.EM_DIA) {
            int forca = oleo.nivel() == NivelAlerta.SEM_REGISTRO ? 60 : 100;
            String motivo = oleo.nivel() == NivelAlerta.SEM_REGISTRO
                    ? "Sem registro de troca de óleo na oficina"
                    : "Troca de óleo " + oleo.nivel().getDescricao().toLowerCase() + ": " + oleo.motivo();
            servicoDoCatalogo(s -> s.isTrocaOleo() && !s.isRevisao())
                    .ifPresent(s -> adicionar(sugestoes, atuais, s, TipoRecomendacao.ALERTA, forca, motivo, veiculo));
        }

        // 2. Contatos de retorno do veículo que vencem nos próximos 30 dias
        LocalDate limite = Relogio.hoje().plusDays(30);
        for (LembreteCliente lembrete : ctx.banco().getLembretes().buscar(l -> l.getVeiculo() == veiculo
                && l.getTipo() == TipoLembrete.RETORNO_SERVICO && l.getStatus().isAberto()
                && !l.getDataPrevista().isAfter(limite))) {
            for (String codigo : lembrete.getCodigosServico()) {
                servicoDoCatalogo(s -> s.getCodigo().equals(codigo)).ifPresent(s -> adicionar(sugestoes, atuais, s,
                        TipoRecomendacao.RETORNO, 90, "Retorno previsto para " + Datas.formatar(lembrete.getDataPrevista())
                                + ": " + lembrete.getRecomendacao(), veiculo));
            }
        }

        // 3. Feitos juntos no histórico de outros clientes (regras de associação: suporte e confiança)
        for (Servico candidato : ctx.banco().getServicos().listarTodos()) {
            if (atuais.contains(candidato.getCodigo())) {
                continue;
            }
            Recomendacao melhor = null;
            for (String atual : atuais) {
                int comAtual = (int) historico.stream().filter(a -> a.servicos().contains(atual)).count();
                int juntos = (int) historico.stream()
                        .filter(a -> a.servicos().contains(atual) && a.servicos().contains(candidato.getCodigo())).count();
                if (comAtual == 0 || juntos < SUPORTE_MINIMO) {
                    continue;
                }
                int confianca = juntos * 100 / comAtual;
                if (confianca >= CONFIANCA_MINIMA && (melhor == null || confianca > melhor.forca())) {
                    String nomeAtual = servicoDoCatalogo(s -> s.getCodigo().equals(atual)).map(Servico::getDescricao).orElse(atual);
                    melhor = new Recomendacao(candidato, TipoRecomendacao.FEITO_JUNTO, confianca,
                            "Feito junto com " + nomeAtual.toLowerCase() + " em " + juntos + " de " + comAtual
                                    + " atendimentos (" + confianca + "%)",
                            veiculo.calcularMaoDeObra(candidato.getPrecoBase()));
                }
            }
            if (melhor != null) {
                sugestoes.putIfAbsent(candidato.getCodigo(), melhor);
            }
        }

        // 4. OS sem serviços ainda: os mais feitos para este tipo de veículo
        if (atuais.isEmpty()) {
            List<Atendimento> doMesmoTipo = historico.stream().filter(a -> a.tipoVeiculo().equals(veiculo.getTipo())).toList();
            Map<String, Integer> contagem = new HashMap<>();
            doMesmoTipo.forEach(a -> a.servicos().forEach(c -> contagem.merge(c, 1, Integer::sum)));
            contagem.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                    .limit(3)
                    .forEach(e -> servicoDoCatalogo(s -> s.getCodigo().equals(e.getKey())).ifPresent(s ->
                            adicionar(sugestoes, atuais, s, TipoRecomendacao.POPULAR, e.getValue() * 100 / doMesmoTipo.size(),
                                    "Entre os mais feitos em " + veiculo.getTipo().getDescricao().toLowerCase() + ": " + e.getValue()
                                            + " de " + doMesmoTipo.size() + " atendimentos", veiculo)));
        }

        return sugestoes.values().stream()
                .sorted(Comparator.comparing(Recomendacao::tipo).thenComparing(Recomendacao::forca, Comparator.reverseOrder()))
                .limit(LIMITE)
                .toList();
    }

    /**
     * Pares de serviços que mais aparecem juntos no histórico. A origem é o serviço mais frequente do par,
     * para a frase "quem faz A também faz B em X%" ter a maior base possível.
     */
    public List<Combinacao> combinacoesFrequentes(int limite) {
        ctx.sessao().getUsuario();
        List<Atendimento> historico = historico(null);
        List<Servico> catalogo = ctx.banco().getServicos().listarTodos();
        Map<String, Integer> frequencia = new HashMap<>();
        historico.forEach(h -> h.servicos().forEach(c -> frequencia.merge(c, 1, Integer::sum)));
        List<Combinacao> pares = new ArrayList<>();
        for (int i = 0; i < catalogo.size(); i++) {
            for (int j = i + 1; j < catalogo.size(); j++) {
                Servico a = catalogo.get(i);
                Servico b = catalogo.get(j);
                int juntos = (int) historico.stream()
                        .filter(h -> h.servicos().contains(a.getCodigo()) && h.servicos().contains(b.getCodigo())).count();
                if (juntos < SUPORTE_MINIMO) {
                    continue;
                }
                int na = frequencia.getOrDefault(a.getCodigo(), 0);
                int nb = frequencia.getOrDefault(b.getCodigo(), 0);
                Servico origem = na >= nb ? a : b;
                Servico sugerido = origem == a ? b : a;
                int nOrigem = Math.max(na, nb);
                int nSugerido = Math.min(na, nb);
                pares.add(new Combinacao(origem, sugerido, juntos, nOrigem, juntos * 100 / nOrigem, juntos * 100 / nSugerido));
            }
        }
        return pares.stream()
                .sorted(Comparator.comparingInt(Combinacao::juntos).reversed()
                        .thenComparing(Combinacao::percentual, Comparator.reverseOrder()))
                .limit(limite)
                .toList();
    }

    public int totalDeAtendimentosAnalisados() {
        return historico(null).size();
    }

    private List<Atendimento> historico(OrdemServico ignorar) {
        List<Atendimento> atendimentos = new ArrayList<>();
        for (OrdemServico os : ctx.banco().getOrdens().buscar(o -> o != ignorar && REALIZADAS.contains(o.getStatus()))) {
            Set<String> codigos = os.getOrcamento().getCodigosServicos();
            if (!codigos.isEmpty()) {
                atendimentos.add(new Atendimento(codigos, os.getVeiculo().getTipo()));
            }
        }
        return atendimentos;
    }

    private Optional<Servico> servicoDoCatalogo(java.util.function.Predicate<Servico> filtro) {
        return ctx.banco().getServicos().buscar(filtro).stream().findFirst();
    }

    private static void adicionar(Map<String, Recomendacao> sugestoes, Set<String> atuais, Servico servico,
                                  TipoRecomendacao tipo, int forca, String motivo, Veiculo veiculo) {
        if (!atuais.contains(servico.getCodigo())) {
            sugestoes.putIfAbsent(servico.getCodigo(), new Recomendacao(servico, tipo, forca, motivo,
                    veiculo.calcularMaoDeObra(servico.getPrecoBase())));
        }
    }
}
