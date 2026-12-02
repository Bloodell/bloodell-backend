package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** Tipo sanguíneo do contexto de alocação, sem dependência de ORM. */
public record TipoSanguineo(String abo, String rh) {

    private static final Set<String> ABOS = Set.of("A", "B", "AB", "O");
    private static final Set<String> RHS = Set.of("+", "-");

    public TipoSanguineo {
        abo = normalizarAbo(abo);
        rh = normalizarRh(rh);
    }

    public boolean compativelComReceptor(TipoSanguineo receptor) {
        Objects.requireNonNull(receptor, "Tipo sanguíneo do receptor é obrigatório.");
        return aboCompativelCom(receptor.abo) && rhCompativelCom(receptor.rh);
    }

    private boolean aboCompativelCom(String aboReceptor) {
        return switch (aboReceptor) {
            case "O" -> abo.equals("O");
            case "A" -> abo.equals("A") || abo.equals("O");
            case "B" -> abo.equals("B") || abo.equals("O");
            case "AB" -> true;
            default -> false;
        };
    }

    private boolean rhCompativelCom(String rhReceptor) {
        return rhReceptor.equals("+") || rh.equals("-");
    }

    private static String normalizarAbo(String valor) {
        if (valor == null || !ABOS.contains(valor.trim().toUpperCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Grupo ABO inválido.");
        }
        return valor.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizarRh(String valor) {
        if (valor == null || !RHS.contains(valor.trim())) {
            throw new IllegalArgumentException("Fator Rh inválido.");
        }
        return valor.trim();
    }
}
