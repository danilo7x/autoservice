package br.ufrn.imd.autoservice.servico;

import br.ufrn.imd.autoservice.excecao.RegistroVinculadoException;
import br.ufrn.imd.autoservice.excecao.RegraNegocioException;
import br.ufrn.imd.autoservice.excecao.VeiculoComOSAtivaException;
import br.ufrn.imd.autoservice.modelo.Cliente;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Veiculo;
import br.ufrn.imd.autoservice.modelo.enums.Permissao;
import br.ufrn.imd.autoservice.modelo.enums.TipoVeiculo;
import br.ufrn.imd.autoservice.repositorio.Repositorio;
import br.ufrn.imd.autoservice.util.Validacao;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** Cadastro de clientes e veículos. */
public class ServicoCliente {

    private final Contexto ctx;

    public ServicoCliente(Contexto ctx) {
        this.ctx = ctx;
    }

    private Repositorio<Cliente> clientes() {
        return ctx.banco().getClientes();
    }

    private Repositorio<Veiculo> veiculos() {
        return ctx.banco().getVeiculos();
    }

    // ------------------------------------------------------------ clientes

    public Cliente cadastrarCliente(String nome, String cpf, String telefone, String email) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CLIENTES);
        Cliente novo = new Cliente(nome, cpf, telefone, email);
        if (clientes().existe(c -> c.getCpf().equals(novo.getCpf()))) {
            throw new RegraNegocioException("Já existe cliente com o CPF " + novo.getCpfFormatado() + ".");
        }
        clientes().salvar(novo);
        ctx.salvar();
        return novo;
    }

    public List<Cliente> listarClientes() {
        ctx.sessao().getUsuario();
        return clientes().listarTodos();
    }

    public List<Cliente> pesquisarClientes(String termo) {
        String busca = termo.trim().toLowerCase();
        String digitos = busca.replaceAll("\\D", "");
        return clientes().buscar(c -> c.getNome().toLowerCase().contains(busca)
                || (!digitos.isEmpty() && c.getCpf().contains(digitos)));
    }

    public Cliente obterCliente(Long id) {
        return clientes().obter(id, "Cliente");
    }

    /** Campos em branco mantêm o valor atual. */
    public void atualizarCliente(Long id, String nome, String telefone, String email) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CLIENTES);
        Cliente cliente = obterCliente(id);
        if (!nome.isBlank()) {
            cliente.setNome(nome);
        }
        if (!telefone.isBlank()) {
            cliente.setTelefone(telefone);
        }
        if (!email.isBlank()) {
            cliente.setEmail(email);
        }
        ctx.salvar();
    }

    /** RN: cliente com veículos ou com histórico de OS não pode ser removido. */
    public void removerCliente(Long id) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CLIENTES);
        Cliente cliente = obterCliente(id);
        if (!cliente.getVeiculos().isEmpty()) {
            throw new RegistroVinculadoException(cliente.getNome() + " possui " + cliente.getVeiculos().size()
                    + " veículo(s). Remova ou transfira os veículos antes.");
        }
        if (ctx.banco().getOrdens().existe(os -> os.getCliente() == cliente)) {
            throw new RegistroVinculadoException(cliente.getNome() + " possui histórico de ordens de serviço.");
        }
        clientes().remover(id);
        ctx.salvar();
    }

    // ------------------------------------------------------------ veículos

    public Veiculo cadastrarVeiculo(Long clienteId, TipoVeiculo tipo, String placa, String marca, String modelo,
                                    int ano, int km, int kmUltimaRevisao) {
        Cliente dono = prepararCadastroVeiculo(clienteId, placa);
        return registrarVeiculo(dono, () -> new Veiculo(tipo, placa, marca, modelo, ano, km, kmUltimaRevisao, dono));
    }

    /** RN: placa única no cadastro. */
    private Cliente prepararCadastroVeiculo(Long clienteId, String placa) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CLIENTES);
        Cliente dono = obterCliente(clienteId);
        String normalizada = Validacao.placa(placa);
        if (veiculos().existe(v -> v.getPlaca().equals(normalizada))) {
            throw new RegraNegocioException("Já existe veículo cadastrado com a placa " + normalizada + ".");
        }
        return dono;
    }

    private <T extends Veiculo> T registrarVeiculo(Cliente dono, Supplier<T> fabrica) {
        T veiculo = fabrica.get();
        dono.adicionarVeiculo(veiculo);
        veiculos().salvar(veiculo);
        ctx.salvar();
        return veiculo;
    }

    public List<Veiculo> listarVeiculos() {
        ctx.sessao().getUsuario();
        return veiculos().listarTodos();
    }

    public Veiculo obterVeiculo(Long id) {
        return veiculos().obter(id, "Veículo");
    }

    public Optional<Veiculo> buscarPorPlaca(String placa) {
        String normalizada = Validacao.placa(placa);
        return veiculos().buscar(v -> v.getPlaca().equals(normalizada)).stream().findFirst();
    }

    public void atualizarVeiculo(Long id, String marca, String modelo) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CLIENTES);
        Veiculo veiculo = obterVeiculo(id);
        if (!marca.isBlank()) {
            veiculo.setMarca(marca);
        }
        if (!modelo.isBlank()) {
            veiculo.setModelo(modelo);
        }
        ctx.salvar();
    }

    /** Registra a última troca de óleo feita fora da oficina (informada pelo cliente). */
    public void informarTrocaOleo(Long veiculoId, int km, java.time.LocalDate data) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CLIENTES);
        obterVeiculo(veiculoId).informarUltimaTrocaOleo(km, data);
        ctx.salvar();
    }

    /** RN: veículo com OS ativa não troca de dono. */
    public void transferirVeiculo(Long veiculoId, Long novoClienteId) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CLIENTES);
        Veiculo veiculo = obterVeiculo(veiculoId);
        Cliente novoDono = obterCliente(novoClienteId);
        Optional<OrdemServico> ativa = ctx.banco().getOrdens()
                .buscar(os -> os.getVeiculo() == veiculo && os.isAtiva()).stream().findFirst();
        if (ativa.isPresent()) {
            throw new VeiculoComOSAtivaException(veiculo.getPlacaFormatada(), ativa.get().getNumero(),
                    ativa.get().getStatus().getDescricao());
        }
        veiculo.transferirPara(novoDono);
        ctx.salvar();
    }

    /** RN: veículo com histórico de OS não é apagado (o histórico da oficina depende dele). */
    public void removerVeiculo(Long id) {
        ctx.sessao().exigir(Permissao.GERENCIAR_CLIENTES);
        Veiculo veiculo = obterVeiculo(id);
        if (ctx.banco().getOrdens().existe(os -> os.getVeiculo() == veiculo)) {
            throw new RegistroVinculadoException("O veículo " + veiculo.getPlacaFormatada()
                    + " possui histórico de ordens de serviço e não pode ser removido.");
        }
        veiculo.desvincularDoProprietario();
        veiculos().remover(id);
        ctx.salvar();
    }
}
