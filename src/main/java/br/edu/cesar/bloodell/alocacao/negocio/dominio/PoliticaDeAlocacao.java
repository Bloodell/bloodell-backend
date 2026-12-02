package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import br.edu.cesar.bloodell.aed.contratos.BolsaAed;
import br.edu.cesar.bloodell.aed.u1.ListaEstoque;
import java.time.LocalDate;

public interface PoliticaDeAlocacao {

    String nome();

    String aviso();

    BolsaAed escolher(ListaEstoque estoque, String tipoSolicitado, String componente, DiarioDaDecisao diario);

    /** Data explícita permite políticas determinísticas sem acoplar o domínio ao relógio do sistema. */
    default BolsaAed escolher(ListaEstoque estoque, String tipoSolicitado, String componente,
                              DiarioDaDecisao diario, LocalDate dataAtual) {
        return escolher(estoque, tipoSolicitado, componente, diario);
    }
}
