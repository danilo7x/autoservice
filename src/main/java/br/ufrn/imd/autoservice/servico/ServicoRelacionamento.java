package br.ufrn.imd.autoservice.servico;

import br.ufrn.imd.autoservice.excecao.AcessoNegadoException;
import br.ufrn.imd.autoservice.modelo.AlertaOleo;
import br.ufrn.imd.autoservice.modelo.LembreteCliente;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.Veiculo;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.modelo.enums.StatusLembrete;
import br.ufrn.imd.autoservice.modelo.enums.StatusOS;
import br.ufrn.imd.autoservice.modelo.enums.TipoLembrete;
import br.ufrn.imd.autoservice.repositorio.Repositorio;
import br.ufrn.imd.autoservice.util.Relogio;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Relacionamento com o cliente. Sugestões do professor: aviso de troca de óleo e
 * reconectar com o cliente, depois de um tempo que depende do serviço feito.
 */
public class ServicoRelacionamento {

    public record AlertaVeiculo(Veiculo veiculo, AlertaOleo alerta, int kmEstimado) {
    }

    private final Contexto ctx;

    public ServicoRelacionamento(Contexto ctx) {
        this.ctx = ctx;
    }

    private Repositorio<LembreteCliente> lembretes() {
        return ctx.banco().getLembretes();
    }

    /**
     * Chamado na entrega de cada OS: encerra os contatos que o retorno do cliente atendeu
     * (o cliente voltou para o mesmo serviço) e agenda os novos. Não grava.
     */
    public List<LembreteCliente> registrarEntrega(OrdemServico os, LocalDate dataEntrega) {
        lembretes().buscar(l -> l.eAtendidoPor(os)).forEach(l -> l.registrarRetorno(os));
        List<LembreteCliente> novos = LembreteCliente.gerarAposEntrega(os, dataEntrega);
        novos.forEach(lembretes()::salvar);
        return novos;
    }

    /**
     * Estima a quilometragem de hoje pela média de uso do veículo entre a primeira e a última visita.
     * Sem histórico suficiente, usa a última quilometragem registrada.
     */
    public int estimarKmAtual(Veiculo veiculo, LocalDate hoje) {
        List<OrdemServico> visitas = ctx.banco().getOrdens()
                .buscar(os -> os.getVeiculo() == veiculo && os.getStatus() != StatusOS.CANCELADA).stream()
                .sorted(Comparator.comparing(OrdemServico::getDataAbertura))
                .toList();
        if (visitas.size() < 2) {
            return veiculo.getQuilometragem();
        }
        OrdemServico primeira = visitas.get(0);
        OrdemServico ultima = visitas.get(visitas.size() - 1);
        long dias = ChronoUnit.DAYS.between(primeira.getDataAbertura().toLocalDate(), ultima.getDataAbertura().toLocalDate());
        int rodados = ultima.getKmEntrada() - primeira.getKmEntrada();
        if (dias <= 0 || rodados <= 0) {
            return veiculo.getQuilometragem();
        }
        long desdeUltima = Math.max(0, ChronoUnit.DAYS.between(ultima.getDataAbertura().toLocalDate(), hoje));
        return veiculo.getQuilometragem() + (int) Math.round(rodados / (double) dias * desdeUltima);
    }

    public AlertaOleo avaliarOleo(Veiculo veiculo) {
        LocalDate hoje = Relogio.hoje();
        return veiculo.avaliarTrocaOleo(hoje, estimarKmAtual(veiculo, hoje));
    }

    public List<AlertaVeiculo> alertasOleo() {
        ctx.sessao().getUsuario();
        LocalDate hoje = Relogio.hoje();
        return ctx.banco().getVeiculos().listarTodos().stream()
                .map(v -> {
                    int km = estimarKmAtual(v, hoje);
                    return new AlertaVeiculo(v, v.avaliarTrocaOleo(hoje, km), km);
                })
                .sorted(Comparator.comparingInt((AlertaVeiculo a) -> a.alerta().percentual()).reversed())
                .toList();
    }

    /**
     * RN: veículo com troca de óleo próxima ou vencida ganha um contato de troca de óleo,
     * se ainda não houver um em aberto. Não grava.
     */
    public List<LembreteCliente> atualizarAlertasOleo() {
        LocalDate hoje = Relogio.hoje();
        List<LembreteCliente> novos = new ArrayList<>();
        for (Veiculo veiculo : ctx.banco().getVeiculos().listarTodos()) {
            AlertaOleo alerta = veiculo.avaliarTrocaOleo(hoje, estimarKmAtual(veiculo, hoje));
            boolean jaExiste = lembretes().existe(l -> l.getVeiculo() == veiculo
                    && l.getTipo() == TipoLembrete.TROCA_OLEO && l.getStatus().isAberto());
            if (alerta.nivel().exigeContato() && !jaExiste) {
                LembreteCliente lembrete = LembreteCliente.trocaDeOleo(veiculo, alerta, hoje);
                lembretes().salvar(lembrete);
                novos.add(lembrete);
            }
        }
        return novos;
    }

    /** Todos os contatos: vencidos primeiro, depois os próximos, depois os encerrados. */
    public List<LembreteCliente> listar() {
        exigirAcesso();
        if (!atualizarAlertasOleo().isEmpty()) {
            ctx.salvar();
        }
        LocalDate hoje = Relogio.hoje();
        return lembretes().listarTodos().stream()
                .sorted(Comparator.comparing((LembreteCliente l) -> !l.isVencido(hoje))
                        .thenComparing(l -> !l.getStatus().isAberto())
                        .thenComparing(LembreteCliente::getDataPrevista))
                .toList();
    }

    public List<LembreteCliente> paraHoje() {
        LocalDate hoje = Relogio.hoje();
        return listar().stream().filter(l -> l.isVencido(hoje)).toList();
    }

    public void registrarContato(Long id, String anotacao) {
        Usuario usuario = ctx.sessao().exigir(Permissao.RELACIONAMENTO_CLIENTE);
        lembretes().obter(id, "Contato").registrarContato(usuario, Relogio.agora(), anotacao);
        ctx.salvar();
    }

    public void descartar(Long id, String motivo) {
        Usuario usuario = ctx.sessao().exigir(Permissao.RELACIONAMENTO_CLIENTE);
        lembretes().obter(id, "Contato").descartar(usuario, Relogio.agora(), motivo);
        ctx.salvar();
    }

    /** Percentual de contatos de retorno que trouxeram o cliente de volta. */
    public int taxaDeRetorno() {
        List<LembreteCliente> encerrados = lembretes().buscar(l -> l.getTipo() != TipoLembrete.POS_VENDA
                && l.getStatus() != StatusLembrete.PENDENTE);
        if (encerrados.isEmpty()) {
            return 0;
        }
        long voltaram = encerrados.stream().filter(l -> l.getStatus() == StatusLembrete.RETORNOU).count();
        return (int) Math.round(voltaram * 100.0 / encerrados.size());
    }

    private void exigirAcesso() {
        Usuario usuario = ctx.sessao().getUsuario();
        if (!usuario.possuiPermissao(Permissao.RELACIONAMENTO_CLIENTE) && !usuario.possuiPermissao(Permissao.VER_RELATORIOS)) {
            throw new AcessoNegadoException("Acesso negado: o perfil " + usuario.getPerfil()
                    + " não acompanha os contatos com clientes.");
        }
    }
}
