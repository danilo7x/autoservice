package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.util.Validacao;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Cliente extends Entidade {

    private static final long serialVersionUID = 1L;

    private String nome;
    private final String cpf;
    private String telefone;
    private String email;
    private final List<Veiculo> veiculos = new ArrayList<>();

    public Cliente(String nome, String cpf, String telefone, String email) {
        setNome(nome);
        this.cpf = Validacao.cpf(cpf);
        setTelefone(telefone);
        setEmail(email);
    }

    /** Mantém a associação bidirecional Cliente 1 — 0..* Veiculo. */
    public void adicionarVeiculo(Veiculo veiculo) {
        if (veiculo.getProprietario() != this) {
            throw new IllegalArgumentException("O veículo pertence a outro cliente.");
        }
        if (!veiculos.contains(veiculo)) {
            veiculos.add(veiculo);
        }
    }

    void removerVeiculo(Veiculo veiculo) {
        veiculos.remove(veiculo);
    }

    public List<Veiculo> getVeiculos() {
        return Collections.unmodifiableList(veiculos);
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = Validacao.textoObrigatorio(nome, "Nome");
    }

    public String getCpf() {
        return cpf;
    }

    public String getCpfFormatado() {
        return Validacao.formatarCpf(cpf);
    }

    public String getTelefone() {
        return Validacao.formatarTelefone(telefone);
    }

    public String getTelefoneDigitos() {
        return telefone;
    }

    public void setTelefone(String telefone) {
        this.telefone = Validacao.telefone(telefone);
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = Validacao.emailOpcional(email);
    }

    @Override
    public String toString() {
        return nome + " (CPF " + getCpfFormatado() + ")";
    }
}
