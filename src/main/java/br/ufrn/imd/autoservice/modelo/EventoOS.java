package br.ufrn.imd.autoservice.modelo;

import br.ufrn.imd.autoservice.modelo.enums.StatusOS;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Registro imutável do histórico da OS: quem fez o quê, quando, e de qual status para qual. */
public class EventoOS implements Serializable {

    private static final long serialVersionUID = 1L;

    private final LocalDateTime dataHora;
    private final String usuario;
    private final StatusOS statusAnterior;
    private final StatusOS statusNovo;
    private final String descricao;

    public EventoOS(LocalDateTime dataHora, String usuario, StatusOS statusAnterior, StatusOS statusNovo, String descricao) {
        this.dataHora = dataHora;
        this.usuario = usuario;
        this.statusAnterior = statusAnterior;
        this.statusNovo = statusNovo;
        this.descricao = descricao;
    }

    public boolean isMudancaDeStatus() {
        return statusAnterior != statusNovo;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public String getUsuario() {
        return usuario;
    }

    public StatusOS getStatusAnterior() {
        return statusAnterior;
    }

    public StatusOS getStatusNovo() {
        return statusNovo;
    }

    public String getDescricao() {
        return descricao;
    }
}
