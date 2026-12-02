package br.ufrn.imd.autoservice.repositorio;

import br.ufrn.imd.autoservice.modelo.Entidade;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** Repositório em memória com ID sequencial. É gravado em arquivo junto com o BancoDeDados. */
public class RepositorioMemoria<T extends Entidade> implements Repositorio<T>, Serializable {

    private static final long serialVersionUID = 1L;

    private final Map<Long, T> registros = new LinkedHashMap<>();
    private long sequencia;

    @Override
    public T salvar(T entidade) {
        if (entidade.getId() == null) {
            entidade.atribuirId(++sequencia);
        }
        registros.put(entidade.getId(), entidade);
        return entidade;
    }

    @Override
    public Optional<T> buscarPorId(Long id) {
        return Optional.ofNullable(registros.get(id));
    }

    @Override
    public List<T> listarTodos() {
        return new ArrayList<>(registros.values());
    }

    @Override
    public List<T> buscar(Predicate<T> filtro) {
        return registros.values().stream().filter(filtro).toList();
    }

    @Override
    public boolean remover(Long id) {
        return registros.remove(id) != null;
    }
}
