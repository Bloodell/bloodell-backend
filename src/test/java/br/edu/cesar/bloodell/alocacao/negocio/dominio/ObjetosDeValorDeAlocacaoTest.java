package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ObjetosDeValorDeAlocacaoTest {

    @Test
    void tipoSanguineoRejeitaGrupoAboOuRhInvalidos() {
        assertThatThrownBy(() -> new TipoSanguineo("X", "+"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TipoSanguineo("A", "positivo"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tipoComponenteRejeitaValorAusenteOuDesconhecido() {
        assertThatThrownBy(() -> new TipoComponente(""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TipoComponente("SANGUE_INTEIRO"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void statusAlocacaoRejeitaEstadoDesconhecido() {
        assertThatThrownBy(() -> StatusAlocacao.de("EM_PROCESSAMENTO"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void criterioElegibilidadeExigeTipoComponenteEQuantidadePositiva() {
        TipoSanguineo tipo = new TipoSanguineo("A", "+");
        TipoComponente componente = new TipoComponente("CONCENTRADO_HEMACIAS");

        assertThatThrownBy(() -> new CriterioElegibilidade(null, componente, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CriterioElegibilidade(tipo, null, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CriterioElegibilidade(tipo, componente, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void objetosDeValorComMesmosDadosSaoIguais() {
        assertThat(new TipoSanguineo("o", "+"))
                .isEqualTo(new TipoSanguineo("O", "+"));
        assertThat(new TipoComponente("plasma"))
                .isEqualTo(new TipoComponente("PLASMA"));
    }
}
