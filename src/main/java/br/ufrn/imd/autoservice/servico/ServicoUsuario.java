package br.ufrn.imd.autoservice.servico;

import br.ufrn.imd.autoservice.excecao.RegistroVinculadoException;
import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.modelo.Mecanico;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.enums.Especialidade;
import br.ufrn.imd.autoservice.modelo.enums.Perfil;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.repositorio.Repositorio;

import java.util.List;
import java.util.Set;

/** Cadastro de usuários (somente gerente). */
public class ServicoUsuario {

    private final Contexto ctx;

    public ServicoUsuario(Contexto ctx) {
        this.ctx = ctx;
    }

    private Repositorio<Usuario> usuarios() {
        return ctx.banco().getUsuarios();
    }

    /** Cadastra gerente ou atendente. Mecânico tem dados próprios e usa {@link #cadastrarMecanico}. */
    public Usuario cadastrar(String nome, String login, String senha, Perfil perfil) {
        ctx.sessao().exigir(Permissao.GERENCIAR_USUARIOS);
        if (perfil == Perfil.MECANICO) {
            throw new RegraNegocioException("Use o cadastro de mecânico para informar especialidades e capacidade.");
        }
        verificarLoginLivre(login);
        return registrar(new Usuario(nome, login, senha, perfil));
    }

    public Mecanico cadastrarMecanico(String nome, String login, String senha, Set<Especialidade> especialidades,
                                      boolean habilitadoPesados, int capacidade) {
        ctx.sessao().exigir(Permissao.GERENCIAR_USUARIOS);
        verificarLoginLivre(login);
        return registrar(new Mecanico(nome, login, senha, especialidades, habilitadoPesados, capacidade));
    }

    private <T extends Usuario> T registrar(T usuario) {
        usuarios().salvar(usuario);
        ctx.salvar();
        return usuario;
    }

    /** RN: login único (sem diferenciar maiúsculas). */
    private void verificarLoginLivre(String login) {
        String normalizado = login == null ? "" : login.trim().toLowerCase();
        if (usuarios().existe(u -> u.getLogin().equals(normalizado))) {
            throw new RegraNegocioException("Já existe um usuário com o login \"" + normalizado + "\".");
        }
    }

    public List<Usuario> listar() {
        ctx.sessao().getUsuario();
        return usuarios().listarTodos();
    }

    public List<Mecanico> listarMecanicosAtivos() {
        return usuarios().buscar(u -> u instanceof Mecanico && u.isAtivo()).stream()
                .map(Mecanico.class::cast)
                .toList();
    }

    public Usuario obter(Long id) {
        return usuarios().obter(id, "Usuário");
    }

    public Mecanico obterMecanico(Long id) {
        Usuario usuario = obter(id);
        if (!(usuario instanceof Mecanico mecanico)) {
            throw new RegraNegocioException(usuario.getNome() + " não é mecânico(a).");
        }
        return mecanico;
    }

    public void alterarNome(Long id, String novoNome) {
        ctx.sessao().exigir(Permissao.GERENCIAR_USUARIOS);
        obter(id).setNome(novoNome);
        ctx.salvar();
    }

    public void redefinirSenha(Long id, String novaSenha) {
        ctx.sessao().exigir(Permissao.GERENCIAR_USUARIOS);
        obter(id).setSenha(novaSenha);
        ctx.salvar();
    }

    public void desativar(Long id) {
        Usuario logado = ctx.sessao().exigir(Permissao.GERENCIAR_USUARIOS);
        Usuario alvo = obter(id);
        verificarPodeAfastar(logado, alvo);
        if (alvo instanceof Mecanico mecanico && possuiOSAtiva(mecanico)) {
            throw new RegistroVinculadoException(mecanico.getNome()
                    + " tem OS ativa(s). Reatribua as OS a outro mecânico antes de desativar.");
        }
        alvo.desativar();
        ctx.salvar();
    }

    public void reativar(Long id) {
        ctx.sessao().exigir(Permissao.GERENCIAR_USUARIOS);
        obter(id).reativar();
        ctx.salvar();
    }

    /** RN: usuário com histórico em OS não é apagado, só desativado (preserva a auditoria). */
    public void remover(Long id) {
        Usuario logado = ctx.sessao().exigir(Permissao.GERENCIAR_USUARIOS);
        Usuario alvo = obter(id);
        verificarPodeAfastar(logado, alvo);
        boolean temHistorico = ctx.banco().getOrdens().existe(os -> os.getMecanico() == alvo
                || os.getHistorico().stream().anyMatch(ev -> ev.getUsuario().equals(alvo.getLogin())));
        if (temHistorico) {
            throw new RegistroVinculadoException(alvo.getNome()
                    + " aparece no histórico de ordens de serviço. Use \"Desativar\" para preservar a auditoria.");
        }
        usuarios().remover(id);
        ctx.salvar();
    }

    /** RN: ninguém remove/desativa a si mesmo e o sistema nunca fica sem gerente ativo. */
    private void verificarPodeAfastar(Usuario logado, Usuario alvo) {
        if (alvo == logado) {
            throw new RegraNegocioException("Você não pode desativar ou remover o próprio usuário.");
        }
        if (alvo.getPerfil() == Perfil.GERENTE && alvo.isAtivo()) {
            long gerentesAtivos = usuarios().buscar(u -> u.getPerfil() == Perfil.GERENTE && u.isAtivo()).size();
            if (gerentesAtivos <= 1) {
                throw new RegraNegocioException("Não é possível afastar o último gerente ativo.");
            }
        }
    }

    private boolean possuiOSAtiva(Mecanico mecanico) {
        return ctx.banco().getOrdens().existe(os -> os.getMecanico() == mecanico && os.isAtiva());
    }
}
