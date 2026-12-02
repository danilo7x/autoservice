package br.ufrn.imd.autoservice.servico;

import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.modelo.ItemOrcamento;
import br.ufrn.imd.autoservice.modelo.ItemPeca;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Peca;
import br.ufrn.imd.autoservice.modelo.SolicitacaoCompra;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.modelo.enums.StatusOS;
import br.ufrn.imd.autoservice.modelo.enums.StatusSolicitacao;
import br.ufrn.imd.autoservice.repositorio.Repositorio;
import br.ufrn.imd.autoservice.util.Relogio;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reposição de estoque. Sugestão do professor: quando um item chega a um nível
 * (ex.: parafuso de roda com menos de 10 unidades), ele precisa ser encomendado.
 * O ponto de reposição é o estoque mínimo de cada peça; o pedido é gerado sozinho.
 */
public class ServicoCompras {

    private final Contexto ctx;

    public ServicoCompras(Contexto ctx) {
        this.ctx = ctx;
    }

    private Repositorio<SolicitacaoCompra> compras() {
        return ctx.banco().getCompras();
    }

    /**
     * RN: gera um pedido automático para cada peça que chegou ao estoque mínimo, ou que está faltando
     * para uma OS parada, desde que não exista pedido em andamento. Um pedido cancelado só é recriado
     * se o estoque cair de novo. Não grava: quem chama decide quando salvar.
     */
    public List<SolicitacaoCompra> verificarReposicao() {
        Map<Peca, Integer> demanda = demandaDasOrdensParadas();
        List<SolicitacaoCompra> novas = new ArrayList<>();
        for (Peca peca : ctx.banco().getPecas().listarTodos()) {
            int esperado = demanda.getOrDefault(peca, 0);
            boolean faltaParaOS = esperado > peca.getQuantidadeEstoque();
            if (!peca.atingiuEstoqueMinimo() && !faltaParaOS) {
                continue;
            }
            if (pedidoEmAndamento(peca).isPresent() || canceladoSemNovoConsumo(peca)) {
                continue;
            }
            SolicitacaoCompra pedido = SolicitacaoCompra.automatica(peca, esperado, Relogio.agora());
            compras().salvar(pedido);
            novas.add(pedido);
        }
        return novas;
    }

    private boolean canceladoSemNovoConsumo(Peca peca) {
        return compras().buscar(s -> s.getPeca() == peca).stream()
                .max(Comparator.comparing(SolicitacaoCompra::getDataCriacao))
                .filter(ultimo -> ultimo.getStatus() == StatusSolicitacao.CANCELADA)
                .map(ultimo -> peca.getQuantidadeEstoque() >= ultimo.getEstoqueNaCriacao())
                .orElse(false);
    }

    /** Quantas unidades de cada peça as OS em Aguardando peça estão esperando. */
    private Map<Peca, Integer> demandaDasOrdensParadas() {
        Map<Peca, Integer> demanda = new HashMap<>();
        for (OrdemServico os : ctx.banco().getOrdens().buscar(o -> o.getStatus() == StatusOS.AGUARDANDO_PECA)) {
            for (ItemOrcamento item : os.getOrcamento().getItens()) {
                if (item instanceof ItemPeca itemPeca) {
                    demanda.merge(itemPeca.getPeca(), item.getQuantidade(), Integer::sum);
                }
            }
        }
        return demanda;
    }

    public Optional<SolicitacaoCompra> pedidoEmAndamento(Peca peca) {
        return compras().buscar(s -> s.getPeca() == peca && s.isEmAndamento()).stream().findFirst();
    }

    /** Lista os pedidos (em andamento primeiro), conferindo antes se surgiu nova necessidade. */
    public List<SolicitacaoCompra> listar() {
        ctx.sessao().getUsuario();
        if (!verificarReposicao().isEmpty()) {
            ctx.salvar();
        }
        return compras().listarTodos().stream()
                .sorted(Comparator.comparing((SolicitacaoCompra s) -> !s.isEmAndamento())
                        .thenComparing(SolicitacaoCompra::getDataCriacao, Comparator.reverseOrder()))
                .toList();
    }

    public SolicitacaoCompra obter(Long id) {
        return compras().obter(id, "Pedido de reposição");
    }

    public SolicitacaoCompra criarManual(Long pecaId, int quantidade) {
        ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        Peca peca = ctx.banco().getPecas().obter(pecaId, "Peça");
        pedidoEmAndamento(peca).ifPresent(existente -> {
            throw new RegraNegocioException("Já existe o pedido " + existente.getNumero() + " em andamento para "
                    + peca.getDescricao() + ". Ajuste a quantidade dele.");
        });
        SolicitacaoCompra pedido = new SolicitacaoCompra(peca, quantidade, false, "Pedido manual", Relogio.agora());
        compras().salvar(pedido);
        ctx.salvar();
        return pedido;
    }

    public void ajustarQuantidade(Long id, int quantidade) {
        ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        obter(id).ajustarQuantidade(quantidade);
        ctx.salvar();
    }

    public void encomendar(Long id) {
        Usuario usuario = ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        obter(id).encomendar(usuario, Relogio.agora());
        ctx.salvar();
    }

    /** Recebe a mercadoria, repõe o estoque e devolve as OS paradas que já podem ser retomadas. */
    public List<OrdemServico> receber(Long id) {
        Usuario usuario = ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        obter(id).receber(usuario, Relogio.agora());
        verificarReposicao();
        ctx.salvar();
        return ordensQuePodemSerRetomadas();
    }

    public void cancelar(Long id, String motivo) {
        Usuario usuario = ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        obter(id).cancelar(usuario, motivo);
        ctx.salvar();
    }

    public List<OrdemServico> ordensQuePodemSerRetomadas() {
        return ctx.banco().getOrdens().buscar(os -> os.getStatus() == StatusOS.AGUARDANDO_PECA
                && os.getOrcamento().getItens().stream().allMatch(ItemOrcamento::recursoDisponivel));
    }
}
