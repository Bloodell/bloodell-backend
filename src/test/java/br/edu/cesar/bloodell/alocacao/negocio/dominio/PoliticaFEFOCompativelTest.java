package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.edu.cesar.bloodell.doacaoebolsa.negocio.dominio.EstadoBolsa;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PoliticaFEFOCompativelTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 2);
    private final PoliticaFEFOCompativel politica = new PoliticaFEFOCompativel();
    private final CriterioElegibilidade criterioApositivo = new CriterioElegibilidade(
            new TipoSanguineo("A", "+"), new TipoComponente("CONCENTRADO_HEMACIAS"), 1);

    @Test
    void priorizaBolsaCompativelComVencimentoMaisProximo() {
        BolsaParaAlocacao venceDepois = bolsa(3, "A", "+", "CONCENTRADO_HEMACIAS", EstadoBolsa.DISPONIVEL);
        BolsaParaAlocacao vencePrimeiro = bolsa(1, "O", "+", "CONCENTRADO_HEMACIAS", EstadoBolsa.DISPONIVEL);

        assertThat(politica.selecionar(List.of(venceDepois, vencePrimeiro), criterioApositivo, HOJE))
                .contains(vencePrimeiro);
    }

    @Test
    void descartaIncompativeisIndisponiveisEVencidasAntesDeAplicarFefo() {
        BolsaParaAlocacao incompativel = bolsa(1, "B", "+", "CONCENTRADO_HEMACIAS", EstadoBolsa.DISPONIVEL);
        BolsaParaAlocacao indisponivel = bolsa(1, "O", "+", "CONCENTRADO_HEMACIAS", EstadoBolsa.RESERVADA);
        BolsaParaAlocacao vencida = bolsa(0, "O", "+", "CONCENTRADO_HEMACIAS", EstadoBolsa.DISPONIVEL);
        BolsaParaAlocacao elegivel = bolsa(2, "A", "-", "CONCENTRADO_HEMACIAS", EstadoBolsa.DISPONIVEL);

        assertThat(politica.selecionar(List.of(incompativel, indisponivel, vencida, elegivel), criterioApositivo, HOJE))
                .contains(elegivel);
    }

    private BolsaParaAlocacao bolsa(int diasParaVencer, String abo, String rh, String componente, EstadoBolsa status) {
        return new BolsaParaAlocacao(UUID.randomUUID(), status, HOJE.plusDays(diasParaVencer),
                new TipoSanguineo(abo, rh), new TipoComponente(componente));
    }
}
