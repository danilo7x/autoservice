package br.ufrn.imd.autoservice.modelo;

import java.io.Serializable;
import java.util.Objects;

/** Base das entidades guardadas em repositório: recebem um ID sequencial ao serem salvas. */
public abstract class Entidade implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    public Long getId() {
        return id;
    }

    /** Chamado somente pelo repositório no primeiro salvamento. */
    public void atribuirId(Long id) {
        if (this.id != null) {
            throw new IllegalStateException("A entidade já possui ID " + this.id);
        }
        this.id = Objects.requireNonNull(id);
    }
}
