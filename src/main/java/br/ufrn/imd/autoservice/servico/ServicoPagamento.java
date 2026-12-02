package br.ufrn.imd.autoservice.servico;

import br.ufrn.imd.autoservice.excecao.ClienteInadimplenteException;
import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.modelo.Cliente;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Pagamento;
import br.ufrn.imd.autoservice.modelo.PagamentoBoleto;
import br.ufrn.imd.autoservice.modelo.PagamentoCartao;
import br.ufrn.imd.autoservice.modelo.PagamentoPix;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.util.Relogio;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Pagamentos das OS e controle de inadimplência. */
public class ServicoPagamento {

    private static final int[] PARCELAS_SIMULADAS = {1, 3, 6, 10, 12};

    private final Contexto ctx;

    public ServicoPagamento(Contexto ctx) {
        this.ctx = ctx;
    }

    private OrdemServico obterOS(Long id) {
        return ctx.banco().getOrdens().obter(id, "Ordem de serviço");
    }

    /** Monta (sem registrar) as opções de pagamento da OS para o cliente escolher. */
    public List<Pagamento> simular(Long osId) {
        ctx.sessao().exigir(Permissao.REGISTRAR_PAGAMENTO);
        OrdemServico os = obterOS(osId);
        os.verificarPodeReceberPagamento();
        List<Pagamento> opcoes = new ArrayList<>();
        opcoes.add(new PagamentoPix(os.getValorTotal()));
        for (int parcelas : PARCELAS_SIMULADAS) {
            try {
                opcoes.add(new PagamentoCartao(os.getValorTotal(), parcelas, "-"));
            } catch (RegraNegocioException parcelaAbaixoDoMinimo) {
                // opção inválida para este valor: não entra na simulação
            }
        }
        opcoes.add(new PagamentoBoleto(os.getValorTotal(), Relogio.hoje()));
        return opcoes;
    }

    public Pagamento pagarComPix(Long osId) {
        return registrar(osId, os -> new PagamentoPix(os.getValorTotal()));
    }

    public Pagamento pagarComCartao(Long osId, int parcelas, String bandeira) {
        return registrar(osId, os -> new PagamentoCartao(os.getValorTotal(), parcelas, bandeira));
    }

    public Pagamento pagarComBoleto(Long osId) {
        return registrar(osId, os -> new PagamentoBoleto(os.getValorTotal(), Relogio.hoje()));
    }

    private Pagamento registrar(Long osId, Function<OrdemServico, Pagamento> fabrica) {
        Usuario usuario = ctx.sessao().exigir(Permissao.REGISTRAR_PAGAMENTO);
        OrdemServico os = obterOS(osId);
        os.verificarPodeReceberPagamento();
        Pagamento pagamento = fabrica.apply(os);
        os.registrarPagamento(pagamento, usuario, Relogio.agora());
        ctx.salvar();
        return pagamento;
    }

    public void confirmarCompensacao(Long osId) {
        Usuario usuario = ctx.sessao().exigir(Permissao.REGISTRAR_PAGAMENTO);
        obterOS(osId).confirmarCompensacao(usuario, Relogio.agora());
        ctx.salvar();
    }

    public List<OrdemServico> pagamentosEmAtraso(Cliente cliente) {
        LocalDate hoje = Relogio.hoje();
        return ctx.banco().getOrdens().buscar(os -> os.getCliente() == cliente
                && os.getPagamento() != null && os.getPagamento().estaEmAtraso(hoje));
    }

    public boolean estaInadimplente(Cliente cliente) {
        return !pagamentosEmAtraso(cliente).isEmpty();
    }

    /** RN: cliente com boleto vencido e não compensado não abre nova OS. */
    public void verificarAdimplencia(Cliente cliente) {
        List<OrdemServico> emAtraso = pagamentosEmAtraso(cliente);
        if (!emAtraso.isEmpty()) {
            String numeros = emAtraso.stream().map(OrdemServico::getNumero).collect(Collectors.joining(", "));
            throw new ClienteInadimplenteException(cliente.getNome(), numeros);
        }
    }

    public List<Cliente> clientesInadimplentes() {
        return ctx.banco().getClientes().buscar(this::estaInadimplente);
    }
}
