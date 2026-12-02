package br.ufrn.imd.autoservice.repositorio;

import br.ufrn.imd.autoservice.excecao.RegistroNaoEncontradoException;
import br.ufrn.imd.autoservice.modelo.Entidade;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Contrato genérico de acesso a dados. Os serviços dependem desta interface, não da implementação. */
public interface Repositorio<T extends Entidade> {

    T salvar(T entidade);

    Optional<T> buscarPorId(Long id);

    List<T> listarTodos();

    List<T> buscar(Predicate<T> filtro);

    boolean remover(Long id);

    default T obter(Long id, String nomeEntidade) {
        return buscarPorId(id).orElseThrow(() -> new RegistroNaoEncontradoException(nomeEntidade, id));
    }

    default boolean existe(Predicate<T> filtro) {
        return !buscar(filtro).isEmpty();
    }
}
