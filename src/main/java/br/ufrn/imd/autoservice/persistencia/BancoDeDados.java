package br.ufrn.imd.autoservice.persistencia;

import br.ufrn.imd.autoservice.modelo.Cliente;
import br.ufrn.imd.autoservice.modelo.LembreteCliente;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Peca;
import br.ufrn.imd.autoservice.modelo.Servico;
import br.ufrn.imd.autoservice.modelo.SolicitacaoCompra;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.Veiculo;
import br.ufrn.imd.autoservice.repositorio.Repositorio;
import br.ufrn.imd.autoservice.repositorio.RepositorioMemoria;

import java.io.Serializable;

/**
 * Agrupa todos os repositórios em um único objeto serializável.
 * Gravar tudo junto preserva as referências entre objetos (a OS aponta para o MESMO Veiculo do repositório).
 */
public class BancoDeDados implements Serializable {

    private static final long serialVersionUID = 1L;

    private final RepositorioMemoria<Usuario> usuarios = new RepositorioMemoria<>();
    private final RepositorioMemoria<Cliente> clientes = new RepositorioMemoria<>();
    private final RepositorioMemoria<Veiculo> veiculos = new RepositorioMemoria<>();
    private final RepositorioMemoria<Peca> pecas = new RepositorioMemoria<>();
    private final RepositorioMemoria<Servico> servicos = new RepositorioMemoria<>();
    private final RepositorioMemoria<OrdemServico> ordens = new RepositorioMemoria<>();
    // não finais: arquivos gravados por versões anteriores não têm estes campos e chegam como null
    private RepositorioMemoria<SolicitacaoCompra> compras = new RepositorioMemoria<>();
    private RepositorioMemoria<LembreteCliente> lembretes = new RepositorioMemoria<>();

    public boolean estaVazio() {
        return usuarios.listarTodos().isEmpty();
    }

    public Repositorio<Usuario> getUsuarios() {
        return usuarios;
    }

    public Repositorio<Cliente> getClientes() {
        return clientes;
    }

    public Repositorio<Veiculo> getVeiculos() {
        return veiculos;
    }

    public Repositorio<Peca> getPecas() {
        return pecas;
    }

    public Repositorio<Servico> getServicos() {
        return servicos;
    }

    public Repositorio<OrdemServico> getOrdens() {
        return ordens;
    }

    public Repositorio<SolicitacaoCompra> getCompras() {
        if (compras == null) {
            compras = new RepositorioMemoria<>();
        }
        return compras;
    }

    public Repositorio<LembreteCliente> getLembretes() {
        if (lembretes == null) {
            lembretes = new RepositorioMemoria<>();
        }
        return lembretes;
    }
}
