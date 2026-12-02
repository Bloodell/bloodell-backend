package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import java.time.LocalDate;
import java.util.UUID;

/** Entidade interna da alocação: identifica uma reserva por ID da bolsa. */
public record ItemAlocado(UUID bolsaId, LocalDate validade, TipoSanguineo tipoSanguineo, TipoComponente componente) {

    public ItemAlocado(BolsaParaAlocacao bolsa) {
        this(bolsa.bolsaId(), bolsa.validade(), bolsa.tipoSanguineo(), bolsa.componente());
    }
}
