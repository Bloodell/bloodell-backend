package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import java.util.Locale;
import java.util.Set;

/** Hemocomponente elegível à alocação. */
public record TipoComponente(String valor) {

    private static final Set<String> VALIDOS = Set.of("CONCENTRADO_HEMACIAS", "PLASMA", "PLAQUETAS");

    public TipoComponente {
        if (valor == null || !VALIDOS.contains(valor.trim().toUpperCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Tipo de componente inválido.");
        }
        valor = valor.trim().toUpperCase(Locale.ROOT);
    }
}
