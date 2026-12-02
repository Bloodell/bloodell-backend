package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import br.edu.cesar.bloodell.doacaoebolsa.negocio.dominio.EstadoBolsa;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Instantâneo mínimo de uma Bolsa externa; o agregado guarda somente seu ID. */
public record BolsaParaAlocacao(
        UUID bolsaId,
        EstadoBolsa status,
        LocalDate validade,
        TipoSanguineo tipoSanguineo,
        TipoComponente componente) {

    public BolsaParaAlocacao {
        Objects.requireNonNull(bolsaId, "ID da bolsa é obrigatório.");
        Objects.requireNonNull(status, "Status da bolsa é obrigatório.");
        Objects.requireNonNull(validade, "Validade da bolsa é obrigatória.");
        Objects.requireNonNull(tipoSanguineo, "Tipo sanguíneo da bolsa é obrigatório.");
        Objects.requireNonNull(componente, "Componente da bolsa é obrigatório.");
    }

    public boolean elegivelPara(CriterioElegibilidade criterio, LocalDate dataAtual) {
        return status == EstadoBolsa.DISPONIVEL
                && validade.isAfter(dataAtual)
                && componente.equals(criterio.componente())
                && tipoSanguineo.compativelComReceptor(criterio.tipoSanguineo());
    }
}
