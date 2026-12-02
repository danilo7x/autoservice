package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.AutenticacaoException;
import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;
import br.ufrn.imd.autoservice.modelo.enums.Perfil;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.util.Validacao;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Set;

/**
 * Pessoa que usa o sistema. O que ela pode fazer vem do {@link Perfil}.
 * Só o mecânico tem dados e regras próprias, por isso só ele é subclasse.
 */
public class Usuario extends Entidade {

    private static final long serialVersionUID = 2L;
    private static final int TAMANHO_MINIMO_SENHA = 6;

    private String nome;
    private final String login;
    private String senha;
    private final Perfil perfil;
    private boolean ativo = true;

    public Usuario(String nome, String login, String senha, Perfil perfil) {
        setNome(nome);
        this.login = Validacao.textoObrigatorio(login, "Login").toLowerCase();
        if (!this.login.matches("[a-z0-9._]{3,20}")) {
            throw new DadoInvalidoException("Login deve ter de 3 a 20 caracteres (letras, números, ponto ou _).");
        }
        setSenha(senha);
        this.perfil = Objects.requireNonNull(perfil, "Perfil é obrigatório.");
    }

    /** RN: só entra quem está ativo e informa a senha correta. */
    public void autenticar(String senhaInformada) {
        if (!ativo) {
            throw new AutenticacaoException("Usuário desativado. Procure um gerente.");
        }
        if (!senha.equals(senhaInformada)) {
            throw new AutenticacaoException("Usuário ou senha inválidos.");
        }
    }

    public boolean possuiPermissao(Permissao permissao) {
        return ativo && perfil.getPermissoes().contains(permissao);
    }

    /** Autorização por objeto: por padrão, quem tem a permissão opera qualquer OS. O mecânico restringe. */
    public boolean podeOperar(OrdemServico os) {
        return true;
    }

    public BigDecimal getDescontoMaximo() {
        return perfil.getDescontoMaximo();
    }

    public Set<Permissao> getPermissoes() {
        return perfil.getPermissoes();
    }

    public void setSenha(String novaSenha) {
        if (novaSenha == null || novaSenha.length() < TAMANHO_MINIMO_SENHA) {
            throw new DadoInvalidoException("A senha deve ter pelo menos " + TAMANHO_MINIMO_SENHA + " caracteres.");
        }
        this.senha = novaSenha;
    }

    public void desativar() {
        ativo = false;
    }

    public void reativar() {
        ativo = true;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = Validacao.textoObrigatorio(nome, "Nome");
    }

    public String getLogin() {
        return login;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public boolean isAtivo() {
        return ativo;
    }

    @Override
    public String toString() {
        return nome + " (" + login + ", " + perfil + ")";
    }
}
