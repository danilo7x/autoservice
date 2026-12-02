package br.ufrn.imd.autoservice.servico;

import br.ufrn.imd.autoservice.persistencia.ArquivoDados;
import br.ufrn.imd.autoservice.persistencia.BancoDeDados;
import br.ufrn.imd.autoservice.seguranca.Sessao;

/** Dependências compartilhadas pelos serviços: dados, arquivo e sessão do usuário. */
public class Contexto {

    private BancoDeDados banco;
    private final ArquivoDados arquivo;
    private final Sessao sessao;

    public Contexto(BancoDeDados banco, ArquivoDados arquivo, Sessao sessao) {
        this.banco = banco;
        this.arquivo = arquivo;
        this.sessao = sessao;
    }

    public BancoDeDados banco() {
        return banco;
    }

    public Sessao sessao() {
        return sessao;
    }

    public ArquivoDados arquivo() {
        return arquivo;
    }

    /** Troca toda a base (usado para restaurar a base de demonstração). */
    public void substituirBanco(BancoDeDados novo) {
        this.banco = novo;
    }

    /** Grava o estado atual em arquivo. Chamado ao fim de toda operação que altera dados. */
    public void salvar() {
        arquivo.salvar(banco);
    }
}
