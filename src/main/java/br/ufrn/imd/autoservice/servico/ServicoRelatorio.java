package br.ufrn.imd.autoservice.servico;

import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;
import br.ufrn.imd.autoservice.modelo.Cliente;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Pagamento;
import br.ufrn.imd.autoservice.modelo.Peca;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.Veiculo;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.modelo.enums.StatusOS;
import br.ufrn.imd.autoservice.util.Moeda;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Relatórios gerenciais e operacionais. */
public class ServicoRelatorio {

    public record Linha(String rotulo, int quantidade, BigDecimal valor) {
    }

    public record Faturamento(LocalDate inicio, LocalDate fim, BigDecimal total, int quantidade,
                              List<Linha> porForma, List<Linha> porMecanico) {

        public BigDecimal ticketMedio() {
            return quantidade == 0 ? Moeda.ZERO : total.divide(BigDecimal.valueOf(quantidade), 2, RoundingMode.HALF_UP);
        }
    }

    private final Contexto ctx;
    private final ServicoPagamento pagamentos;

    public ServicoRelatorio(Contexto ctx, ServicoPagamento pagamentos) {
        this.ctx = ctx;
        this.pagamentos = pagamentos;
    }

    public Map<StatusOS, Long> contagemPorStatus() {
        ctx.sessao().exigir(Permissao.VER_RELATORIOS);
        Map<StatusOS, Long> contagem = new EnumMap<>(StatusOS.class);
        for (StatusOS status : StatusOS.values()) {
            contagem.put(status, 0L);
        }
        ctx.banco().getOrdens().listarTodos().forEach(os -> contagem.merge(os.getStatus(), 1L, Long::sum));
        return contagem;
    }

    /** Faturamento = pagamentos CONFIRMADOS no período (regime de caixa). */
    public Faturamento faturamento(LocalDate inicio, LocalDate fim) {
        Usuario usuario = ctx.sessao().exigir(Permissao.VER_RELATORIO_FINANCEIRO);
        if (fim.isBefore(inicio)) {
            throw new DadoInvalidoException("A data final é anterior à inicial.");
        }
        List<OrdemServico> pagas = ctx.banco().getOrdens().buscar(os -> {
            Pagamento p = os.getPagamento();
            if (p == null || !p.isConfirmado()) {
                return false;
            }
            LocalDate dia = p.getDataConfirmacao().toLocalDate();
            return !dia.isBefore(inicio) && !dia.isAfter(fim);
        });
        BigDecimal total = pagas.stream().map(os -> os.getPagamento().calcularValorFinal())
                .reduce(Moeda.ZERO, BigDecimal::add);
        List<Linha> porForma = agrupar(pagas, os -> os.getPagamento().getForma());
        List<Linha> porMecanico = agrupar(pagas, os -> os.getMecanico() == null ? "(sem mecânico)" : os.getMecanico().getNome());
        return new Faturamento(inicio, fim, total, pagas.size(), porForma, porMecanico);
    }

    private List<Linha> agrupar(List<OrdemServico> ordens, Function<OrdemServico, String> chave) {
        Map<String, Linha> grupos = new LinkedHashMap<>();
        for (OrdemServico os : ordens) {
            BigDecimal valor = os.getPagamento().calcularValorFinal();
            grupos.merge(chave.apply(os), new Linha(chave.apply(os), 1, valor),
                    (a, b) -> new Linha(a.rotulo(), a.quantidade() + 1, a.valor().add(b.valor())));
        }
        return grupos.values().stream().sorted(Comparator.comparing(Linha::valor).reversed()).toList();
    }

    public List<Peca> pecasParaRepor() {
        ctx.sessao().exigir(Permissao.VER_RELATORIOS);
        return ctx.banco().getPecas().buscar(Peca::atingiuEstoqueMinimo).stream()
                .sorted(Comparator.comparingInt(Peca::getQuantidadeEstoque))
                .toList();
    }

    public List<Veiculo> veiculosComRevisaoVencida() {
        ctx.sessao().exigir(Permissao.VER_RELATORIOS);
        return ctx.banco().getVeiculos().buscar(Veiculo::isRevisaoVencida);
    }

    public List<Cliente> clientesInadimplentes() {
        ctx.sessao().exigir(Permissao.VER_RELATORIOS);
        return pagamentos.clientesInadimplentes();
    }

    public List<OrdemServico> pagamentosEmAtraso(Cliente cliente) {
        return pagamentos.pagamentosEmAtraso(cliente);
    }

    public List<OrdemServico> historicoDoVeiculo(Long veiculoId) {
        ctx.sessao().exigir(Permissao.VER_RELATORIOS);
        Veiculo veiculo = ctx.banco().getVeiculos().obter(veiculoId, "Veículo");
        return ctx.banco().getOrdens().buscar(os -> os.getVeiculo() == veiculo);
    }
}
