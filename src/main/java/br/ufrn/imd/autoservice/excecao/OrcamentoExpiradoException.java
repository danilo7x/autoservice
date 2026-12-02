package br.ufrn.imd.autoservice.excecao;

import br.ufrn.imd.autoservice.util.Datas;

import java.time.LocalDate;

/** O cliente tentou aprovar um orçamento fora do prazo de validade. */
public class OrcamentoExpiradoException extends RegraNegocioException {

    public OrcamentoExpiradoException(LocalDate emissao, LocalDate validade) {
        super("Orçamento emitido em " + Datas.formatar(emissao) + " venceu em " + Datas.formatar(validade)
                + ". Revise o orçamento (preços podem ter mudado) e emita novamente.");
    }
}
