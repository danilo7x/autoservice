package br.ufrn.imd.autoservice.seguranca;

import br.ufrn.imd.autoservice.excecao.AcessoNegadoException;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;

/** Guarda o usuário autenticado e centraliza a verificação de autorização. */
public class Sessao {

    private Usuario usuario;

    void iniciar(Usuario usuario) {
        this.usuario = usuario;
    }

    void encerrar() {
        this.usuario = null;
    }

    public boolean isAtiva() {
        return usuario != null;
    }

    public Usuario getUsuario() {
        if (usuario == null) {
            throw new AcessoNegadoException("Nenhum usuário autenticado.");
        }
        return usuario;
    }

    /** Lança AcessoNegadoException se o usuário logado não tiver a permissão. */
    public Usuario exigir(Permissao permissao) {
        Usuario atual = getUsuario();
        if (!atual.possuiPermissao(permissao)) {
            throw new AcessoNegadoException("Acesso negado: o perfil " + atual.getPerfil()
                    + " não tem permissão para " + permissao.getDescricao() + ".");
        }
        return atual;
    }

    public boolean pode(Permissao permissao) {
        return usuario != null && usuario.possuiPermissao(permissao);
    }
}
