package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import java.util.Objects;

/** Necessidade de um item da requisição, expressa como valor imutável. */
public record CriterioElegibilidade(TipoSanguineo tipoSanguineo, TipoComponente componente, int quantidadeSolicitada) {

    public CriterioElegibilidade {
        if (tipoSanguineo == null || componente == null || quantidadeSolicitada <= 0) {
            throw new IllegalArgumentException("Critério exige tipo sanguíneo, componente e quantidade positiva.");
        }
        Objects.requireNonNull(tipoSanguineo);
        Objects.requireNonNull(componente);
    }
}
