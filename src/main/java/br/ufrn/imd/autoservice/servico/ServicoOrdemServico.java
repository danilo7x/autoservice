package br.ufrn.imd.autoservice.servico;

import br.ufrn.imd.autoservice.excecao.AcessoNegadoException;
import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.excecao.VeiculoComOSAtivaException;
import br.ufrn.imd.autoservice.modelo.LembreteCliente;
import br.ufrn.imd.autoservice.modelo.Mecanico;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Peca;
import br.ufrn.imd.autoservice.modelo.Servico;
import br.ufrn.imd.autoservice.modelo.SolicitacaoCompra;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.Veiculo;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.repositorio.Repositorio;
import br.ufrn.imd.autoservice.util.Relogio;

import java.math.BigDecimal;
import java.util.List;

/**
 * Casos de uso da Ordem de Serviço. O serviço verifica permissão, busca os objetos
 * e delega as regras para o domínio (OrdemServico, Orcamento, Mecanico, Peca...).
 */
public class ServicoOrdemServico {

    private final Contexto ctx;
    private final ServicoPagamento pagamentos;
    private final ServicoCompras compras;
    private final ServicoRelacionamento relacionamento;

    /** Resultado de iniciar/retomar: se começou e quais pedidos de reposição foram gerados sozinhos. */
    public record ResultadoExecucao(boolean iniciou, List<SolicitacaoCompra> pedidosGerados) {
    }

    public ServicoOrdemServico(Contexto ctx, ServicoPagamento pagamentos) {
        this.ctx = ctx;
        this.pagamentos = pagamentos;
        this.compras = new ServicoCompras(ctx);
        this.relacionamento = new ServicoRelacionamento(ctx);
    }

    private Repositorio<OrdemServico> ordens() {
        return ctx.banco().getOrdens();
    }

    public OrdemServico abrir(Long veiculoId, int kmAtual, String problema) {
        Usuario usuario = ctx.sessao().exigir(Permissao.ABRIR_OS);
        Veiculo veiculo = ctx.banco().getVeiculos().obter(veiculoId, "Veículo");
        verificarSemOSAtiva(veiculo);
        pagamentos.verificarAdimplencia(veiculo.getProprietario());
        OrdemServico os = new OrdemServico(veiculo, kmAtual, problema, usuario, Relogio.agora());
        ordens().salvar(os);
        ctx.salvar();
        return os;
    }

    /** RN: um veículo só pode ter uma OS ativa por vez. */
    private void verificarSemOSAtiva(Veiculo veiculo) {
        ordens().buscar(os -> os.getVeiculo() == veiculo && os.isAtiva()).stream().findFirst()
                .ifPresent(os -> {
                    throw new VeiculoComOSAtivaException(veiculo.getPlacaFormatada(), os.getNumero(),
                            os.getStatus().getDescricao());
                });
    }

    public OrdemServico obter(Long id) {
        ctx.sessao().getUsuario();
        return ordens().obter(id, "Ordem de serviço");
    }

    public List<OrdemServico> listar(boolean incluirFinalizadas) {
        ctx.sessao().getUsuario();
        return ordens().buscar(os -> incluirFinalizadas || os.isAtiva());
    }

    public List<OrdemServico> listarAtribuidasAMim() {
        Usuario usuario = ctx.sessao().getUsuario();
        return ordens().buscar(os -> os.getMecanico() == usuario && os.isAtiva());
    }

    // ------------------------------------------------------------ orçamento

    public void adicionarServico(Long osId, Long servicoId) {
        ctx.sessao().exigir(Permissao.ELABORAR_ORCAMENTO);
        OrdemServico os = obter(osId);
        Servico servico = ctx.banco().getServicos().obter(servicoId, "Serviço");
        os.adicionarServico(servico);
        ctx.salvar();
    }

    public void adicionarPeca(Long osId, Long pecaId, int quantidade) {
        ctx.sessao().exigir(Permissao.ELABORAR_ORCAMENTO);
        OrdemServico os = obter(osId);
        Peca peca = ctx.banco().getPecas().obter(pecaId, "Peça");
        os.adicionarPeca(peca, quantidade);
        ctx.salvar();
    }

    public void removerItem(Long osId, int indice) {
        ctx.sessao().exigir(Permissao.ELABORAR_ORCAMENTO);
        obter(osId).removerItem(indice);
        ctx.salvar();
    }

    public void aplicarDesconto(Long osId, BigDecimal percentual) {
        Usuario usuario = ctx.sessao().exigir(Permissao.ELABORAR_ORCAMENTO);
        obter(osId).aplicarDesconto(percentual, usuario);
        ctx.salvar();
    }

    public void emitirOrcamento(Long osId) {
        Usuario usuario = ctx.sessao().exigir(Permissao.ELABORAR_ORCAMENTO);
        obter(osId).emitirOrcamento(usuario, Relogio.agora());
        ctx.salvar();
    }

    public void revisarOrcamento(Long osId, String motivo) {
        Usuario usuario = ctx.sessao().exigir(Permissao.ELABORAR_ORCAMENTO);
        obter(osId).revisarOrcamento(usuario, Relogio.agora(), motivo);
        ctx.salvar();
    }

    public void aprovarOrcamento(Long osId) {
        Usuario usuario = ctx.sessao().exigir(Permissao.APROVAR_ORCAMENTO);
        obter(osId).aprovarOrcamento(usuario, Relogio.agora());
        ctx.salvar();
    }

    public void recusarOrcamento(Long osId, String motivo) {
        Usuario usuario = ctx.sessao().exigir(Permissao.APROVAR_ORCAMENTO);
        obter(osId).cancelar(usuario, Relogio.agora(), "orçamento recusado pelo cliente - " + motivo);
        ctx.salvar();
    }

    // ------------------------------------------------------------ execução

    public void atribuirMecanico(Long osId, Long mecanicoId) {
        Usuario usuario = ctx.sessao().exigir(Permissao.ATRIBUIR_MECANICO);
        OrdemServico os = obter(osId);
        Usuario candidato = ctx.banco().getUsuarios().obter(mecanicoId, "Usuário");
        if (!(candidato instanceof Mecanico mecanico)) {
            throw new RegraNegocioException(candidato.getNome() + " não é mecânico(a).");
        }
        os.atribuirMecanico(mecanico, usuario, Relogio.agora());
        ctx.salvar();
    }

    /** @return true se iniciou; false se a OS passou a aguardar peça. */
    public boolean iniciarExecucao(Long osId) {
        return iniciarOuRetomar(osId).iniciou();
    }

    /**
     * Inicia ou retoma a execução. Depois da baixa de estoque (ou de a OS ficar aguardando peça),
     * confere o ponto de reposição e gera os pedidos de compra automáticos.
     */
    public ResultadoExecucao iniciarOuRetomar(Long osId) {
        Usuario usuario = ctx.sessao().exigir(Permissao.EXECUTAR_OS);
        OrdemServico os = obter(osId);
        verificarResponsavel(usuario, os);
        boolean iniciou = os.iniciarExecucao(usuario, Relogio.agora());
        List<SolicitacaoCompra> pedidos = compras.verificarReposicao();
        ctx.salvar();
        return new ResultadoExecucao(iniciou, pedidos);
    }

    public void concluir(Long osId, String laudo) {
        Usuario usuario = ctx.sessao().exigir(Permissao.EXECUTAR_OS);
        OrdemServico os = obter(osId);
        verificarResponsavel(usuario, os);
        os.concluir(usuario, Relogio.agora(), laudo);
        ctx.salvar();
    }

    /** Autorização em nível de objeto (polimórfica): mecânico só opera a própria OS. */
    private void verificarResponsavel(Usuario usuario, OrdemServico os) {
        if (!usuario.podeOperar(os)) {
            String responsavel = os.getMecanico() == null ? "nenhum mecânico" : os.getMecanico().getNome();
            throw new AcessoNegadoException("A " + os.getNumero() + " está atribuída a " + responsavel
                    + ". Mecânicos só operam as próprias OS.");
        }
    }

    // ------------------------------------------------------------ encerramento

    /** Entrega o veículo e agenda os contatos de pós-venda e de retorno com o cliente. */
    public List<LembreteCliente> entregar(Long osId) {
        Usuario usuario = ctx.sessao().exigir(Permissao.ENTREGAR_VEICULO);
        OrdemServico os = obter(osId);
        os.entregar(usuario, Relogio.agora());
        List<LembreteCliente> agendados = relacionamento.registrarEntrega(os, Relogio.hoje());
        ctx.salvar();
        return agendados;
    }

    public void cancelar(Long osId, String motivo) {
        Usuario usuario = ctx.sessao().exigir(Permissao.CANCELAR_OS);
        obter(osId).cancelar(usuario, Relogio.agora(), motivo);
        ctx.salvar();
    }

    public OrdemServico acionarGarantia(Long osOrigemId, int kmAtual, String problema) {
        Usuario usuario = ctx.sessao().exigir(Permissao.ACIONAR_GARANTIA);
        OrdemServico origem = obter(osOrigemId);
        verificarSemOSAtiva(origem.getVeiculo());
        OrdemServico nova = origem.abrirGarantia(kmAtual, problema, usuario, Relogio.agora());
        ordens().salvar(nova);
        ctx.salvar();
        return nova;
    }
}
