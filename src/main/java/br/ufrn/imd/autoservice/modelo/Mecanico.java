package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.excecao.DadoInvalidoException;
import br.ufrn.imd.autoservice.excecao.MecanicoIndisponivelException;
import br.ufrn.imd.autoservice.modelo.enums.Especialidade;
import br.ufrn.imd.autoservice.modelo.enums.Perfil;
import br.ufrn.imd.autoservice.util.Validacao;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Mecânico: é a única especialização de Usuario porque tem dados e regras que os outros perfis não têm.
 * Diagnostica (lança itens no orçamento) e executa as OS atribuídas a ele.
 * Tem especialidades, habilitação para pesados e limite de OS simultâneas.
 */
public class Mecanico extends Usuario {

    private static final long serialVersionUID = 2L;

    private final EnumSet<Especialidade> especialidades;
    private boolean habilitadoPesados;
    private int capacidadeSimultanea;
    private int osEmExecucao;

    public Mecanico(String nome, String login, String senha, Set<Especialidade> especialidades,
                    boolean habilitadoPesados, int capacidadeSimultanea) {
        super(nome, login, senha, Perfil.MECANICO);
        if (especialidades == null || especialidades.isEmpty()) {
            throw new DadoInvalidoException("Informe ao menos uma especialidade.");
        }
        this.especialidades = EnumSet.copyOf(especialidades);
        this.especialidades.add(Especialidade.GERAL);
        this.habilitadoPesados = habilitadoPesados;
        setCapacidadeSimultanea(capacidadeSimultanea);
    }

    /** Mecânico só opera as OS atribuídas a ele. */
    @Override
    public boolean podeOperar(OrdemServico os) {
        return os.getMecanico() == this;
    }

    /** RN: caminhão exige habilitação para pesados; cada serviço exige a especialidade correspondente. */
    public void verificarQualificacao(OrdemServico os) {
        Veiculo veiculo = os.getVeiculo();
        if (veiculo.exigeMecanicoPesados() && !habilitadoPesados) {
            throw new MecanicoIndisponivelException(getNome() + " não é habilitado(a) para veículos pesados ("
                    + veiculo.getTipo() + " " + veiculo.getPlacaFormatada() + ").");
        }
        Set<Especialidade> faltando = EnumSet.noneOf(Especialidade.class);
        for (Especialidade exigida : os.getEspecialidadesExigidas()) {
            if (!especialidades.contains(exigida)) {
                faltando.add(exigida);
            }
        }
        if (!faltando.isEmpty()) {
            throw new MecanicoIndisponivelException(getNome() + " não tem a(s) especialidade(s) exigida(s) pelos serviços: "
                    + faltando.stream().map(Especialidade::getDescricao).collect(Collectors.joining(", ")) + ".");
        }
    }

    /** RN: limite de OS em execução ao mesmo tempo. Chamado pela OS ao iniciar a execução. */
    void assumirExecucao() {
        if (osEmExecucao >= capacidadeSimultanea) {
            throw new MecanicoIndisponivelException(getNome() + " já tem " + osEmExecucao
                    + " OS em execução (limite: " + capacidadeSimultanea + "). Conclua uma antes de iniciar outra.");
        }
        osEmExecucao++;
    }

    /** Chamado pela OS ao ser concluída. */
    void liberarExecucao() {
        if (osEmExecucao > 0) {
            osEmExecucao--;
        }
    }

    public Set<Especialidade> getEspecialidades() {
        return Collections.unmodifiableSet(especialidades);
    }

    public String getEspecialidadesTexto() {
        return especialidades.stream().map(Especialidade::getDescricao).collect(Collectors.joining(", "));
    }

    public boolean isHabilitadoPesados() {
        return habilitadoPesados;
    }

    public void setHabilitadoPesados(boolean habilitadoPesados) {
        this.habilitadoPesados = habilitadoPesados;
    }

    public int getCapacidadeSimultanea() {
        return capacidadeSimultanea;
    }

    public void setCapacidadeSimultanea(int capacidade) {
        this.capacidadeSimultanea = Validacao.entre(capacidade, 1, 5, "Capacidade de OS simultâneas");
    }

    public int getOsEmExecucao() {
        return osEmExecucao;
    }
}
