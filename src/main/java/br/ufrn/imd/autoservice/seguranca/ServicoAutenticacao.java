package br.ufrn.imd.autoservice.seguranca;

import br.ufrn.imd.autoservice.excecao.AutenticacaoException;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.servico.Contexto;

/** Login, logout e troca da própria senha. */
public class ServicoAutenticacao {

    private final Contexto ctx;

    public ServicoAutenticacao(Contexto ctx) {
        this.ctx = ctx;
    }

    public Usuario entrar(String login, String senha) {
        String loginNormalizado = login == null ? "" : login.trim().toLowerCase();
        Usuario usuario = ctx.banco().getUsuarios()
                .buscar(u -> u.getLogin().equals(loginNormalizado))
                .stream().findFirst()
                .orElseThrow(() -> new AutenticacaoException("Usuário ou senha inválidos."));
        usuario.autenticar(senha);
        ctx.sessao().iniciar(usuario);
        return usuario;
    }

    /**
     * Interface web: cada requisição traz um token já autenticado; o servidor associa o usuário
     * do token à sessão antes de chamar os serviços (as requisições são atendidas uma por vez).
     */
    public void assumir(Usuario usuario) {
        if (!usuario.isAtivo()) {
            throw new AutenticacaoException("Sessão encerrada: usuário desativado.");
        }
        ctx.sessao().iniciar(usuario);
    }

    public void sair() {
        ctx.sessao().encerrar();
    }

    public void alterarMinhaSenha(String senhaAtual, String novaSenha) {
        Usuario usuario = ctx.sessao().getUsuario();
        usuario.autenticar(senhaAtual);
        usuario.setSenha(novaSenha);
        ctx.salvar();
    }
}
