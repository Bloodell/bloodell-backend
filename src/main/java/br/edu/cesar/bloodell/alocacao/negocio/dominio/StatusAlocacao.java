package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import java.util.Locale;

public enum StatusAlocacao {
    PENDENTE,
    RESERVADA,
    CONFIRMADA,
    CANCELADA;

    public static StatusAlocacao de(String valor) {
        try {
            return valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (NullPointerException | IllegalArgumentException excecao) {
            throw new IllegalArgumentException("Status de alocação inválido: " + valor, excecao);
        }
    }
}
