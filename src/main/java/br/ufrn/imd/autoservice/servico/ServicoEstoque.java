package br.ufrn.imd.autoservice.servico;

import br.ufrn.imd.autoservice.excecao.RegistroVinculadoException;
import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.modelo.ItemOrcamento;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Peca;
import br.ufrn.imd.autoservice.modelo.Servico;
import br.ufrn.imd.autoservice.modelo.enums.Especialidade;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.modelo.enums.StatusOS;
import br.ufrn.imd.autoservice.repositorio.Repositorio;

import java.math.BigDecimal;
import java.util.List;

/** Estoque de peças e catálogo de serviços. */
public class ServicoEstoque {

    private final Contexto ctx;

    public ServicoEstoque(Contexto ctx) {
        this.ctx = ctx;
    }

    private Repositorio<Peca> pecas() {
        return ctx.banco().getPecas();
    }

    private Repositorio<Servico> servicos() {
        return ctx.banco().getServicos();
    }

    // ------------------------------------------------------------ peças

    public Peca cadastrarPeca(String codigo, String descricao, BigDecimal preco, int quantidade, int estoqueMinimo) {
        return cadastrarPeca(codigo, descricao, preco, quantidade, estoqueMinimo, "", "");
    }

    public Peca cadastrarPeca(String codigo, String descricao, BigDecimal preco, int quantidade, int estoqueMinimo,
                              String categoria, String fornecedor) {
        ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        Peca nova = new Peca(codigo, descricao, preco, quantidade, estoqueMinimo, categoria, fornecedor);
        if (pecas().existe(p -> p.getCodigo().equals(nova.getCodigo()))) {
            throw new RegraNegocioException("Já existe peça com o código " + nova.getCodigo() + ".");
        }
        pecas().salvar(nova);
        new ServicoCompras(ctx).verificarReposicao();
        ctx.salvar();
        return nova;
    }

    /** Altera categoria e fornecedor (campos em branco mantêm o valor atual). */
    public void atualizarClassificacao(Long id, String categoria, String fornecedor) {
        ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        Peca peca = obterPeca(id);
        if (categoria != null && !categoria.isBlank()) {
            peca.setCategoria(categoria);
        }
        if (fornecedor != null && !fornecedor.isBlank()) {
            peca.setFornecedor(fornecedor);
        }
        ctx.salvar();
    }

    /** Ajuste de inventário (contagem física). Pode disparar pedido automático. */
    public void ajustarInventario(Long id, int quantidadeContada) {
        ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        obterPeca(id).ajustarInventario(quantidadeContada);
        new ServicoCompras(ctx).verificarReposicao();
        ctx.salvar();
    }

    public List<Peca> listarPecas() {
        ctx.sessao().getUsuario();
        return pecas().listarTodos();
    }

    public Peca obterPeca(Long id) {
        return pecas().obter(id, "Peça");
    }

    /** Preço novo vale para orçamentos futuros; os já lançados mantêm o preço congelado. */
    public void atualizarPeca(Long id, String descricao, BigDecimal preco, Integer estoqueMinimo) {
        ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        Peca peca = obterPeca(id);
        if (!descricao.isBlank()) {
            peca.setDescricao(descricao);
        }
        if (preco != null) {
            peca.setPrecoUnitario(preco);
        }
        if (estoqueMinimo != null) {
            peca.setEstoqueMinimo(estoqueMinimo);
        }
        new ServicoCompras(ctx).verificarReposicao();
        ctx.salvar();
    }

    /**
     * Repõe o estoque e devolve as OS em AGUARDANDO_PECA que agora têm todas as peças
     * (interação Peca ↔ OrdemServico).
     */
    public List<OrdemServico> reporEstoque(Long id, int quantidade) {
        ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        Peca peca = obterPeca(id);
        peca.reporEstoque(quantidade);
        ctx.salvar();
        return ctx.banco().getOrdens().buscar(os -> os.getStatus() == StatusOS.AGUARDANDO_PECA
                && os.getOrcamento().getItens().stream().allMatch(ItemOrcamento::recursoDisponivel));
    }

    /** RN: peça presente em orçamento de OS ativa não pode ser removida. */
    public void removerPeca(Long id) {
        ctx.sessao().exigir(Permissao.GERENCIAR_ESTOQUE);
        Peca peca = obterPeca(id);
        String chave = "Peça:" + peca.getCodigo();
        List<OrdemServico> usando = ctx.banco().getOrdens()
                .buscar(os -> os.isAtiva() && os.getOrcamento().contemItem(chave));
        if (!usando.isEmpty()) {
            throw new RegistroVinculadoException("A peça " + peca.getCodigo() + " está no orçamento de "
                    + usando.size() + " OS ativa(s), por exemplo a " + usando.get(0).getNumero() + ".");
        }
        pecas().remover(id);
        ctx.salvar();
    }

    // ------------------------------------------------------------ serviços

    public Servico cadastrarServico(String codigo, String descricao, BigDecimal precoBase,
                                    Especialidade especialidade, boolean revisao) {
        return cadastrarServico(codigo, descricao, precoBase, especialidade, revisao, false, 0, "");
    }

    public Servico cadastrarServico(String codigo, String descricao, BigDecimal precoBase, Especialidade especialidade,
                                    boolean revisao, boolean trocaOleo, int diasRetorno, String motivoRetorno) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CATALOGO);
        Servico novo = new Servico(codigo, descricao, precoBase, especialidade, revisao, trocaOleo, diasRetorno, motivoRetorno);
        if (servicos().existe(s -> s.getCodigo().equals(novo.getCodigo()))) {
            throw new RegraNegocioException("Já existe serviço com o código " + novo.getCodigo() + ".");
        }
        servicos().salvar(novo);
        ctx.salvar();
        return novo;
    }

    public List<Servico> listarServicos() {
        ctx.sessao().getUsuario();
        return servicos().listarTodos();
    }

    public Servico obterServico(Long id) {
        return servicos().obter(id, "Serviço");
    }

    public void atualizarServico(Long id, String descricao, BigDecimal precoBase) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CATALOGO);
        Servico servico = obterServico(id);
        if (!descricao.isBlank()) {
            servico.setDescricao(descricao);
        }
        if (precoBase != null) {
            servico.setPrecoBase(precoBase);
        }
        ctx.salvar();
    }

    /** Prazo de retorno ao cliente após este serviço (0 = sem retorno). */
    public void definirRetorno(Long id, int dias, String motivo) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CATALOGO);
        obterServico(id).definirRetorno(dias, motivo);
        ctx.salvar();
    }

    public void removerServico(Long id) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CATALOGO);
        Servico servico = obterServico(id);
        String chave = "Serviço:" + servico.getCodigo();
        if (ctx.banco().getOrdens().existe(os -> os.isAtiva() && os.getOrcamento().contemItem(chave))) {
            throw new RegistroVinculadoException("O serviço " + servico.getCodigo() + " está em orçamento de OS ativa.");
        }
        servicos().remover(id);
        ctx.salvar();
    }
}
