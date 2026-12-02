package br.edu.cesar.bloodell.alocacao.negocio.dominio;

import br.edu.cesar.bloodell.aed.contratos.BolsaAed;
import br.edu.cesar.bloodell.aed.u1.ListaEstoque;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Política FEFO: dentre as bolsas ABO/Rh compatíveis, vence primeiro quem sai primeiro. */
public final class PoliticaFEFOCompativel implements PoliticaDeAlocacao {

    public Optional<BolsaParaAlocacao> selecionar(
            List<BolsaParaAlocacao> candidatas, CriterioElegibilidade criterio, LocalDate dataAtual) {
        return candidatas.stream()
                .filter(bolsa -> bolsa.elegivelPara(criterio, dataAtual))
                .min(Comparator.comparing(BolsaParaAlocacao::validade));
    }

    @Override
    public String nome() {
        return "FEFO_COMPATIVEL";
    }

    @Override
    public String aviso() {
        return "Seleção FEFO com compatibilidade ABO/Rh e validade estritamente posterior à data atual.";
    }

    @Override
    public BolsaAed escolher(ListaEstoque estoque, String tipoSolicitado, String componente, DiarioDaDecisao diario) {
        return escolher(estoque, tipoSolicitado, componente, diario, LocalDate.now());
    }

    @Override
    public BolsaAed escolher(ListaEstoque estoque, String tipoSolicitado, String componente,
                             DiarioDaDecisao diario, LocalDate dataAtual) {
        CriterioElegibilidade criterio = new CriterioElegibilidade(
                parseTipo(tipoSolicitado), new TipoComponente(componente), 1);
        List<BolsaParaAlocacao> candidatas = Arrays.stream(estoque.paraVetor())
                .map(this::paraCandidata)
                .toList();
        Optional<BolsaParaAlocacao> escolhida = selecionar(candidatas, criterio, dataAtual);
        if (escolhida.isEmpty()) {
            diario.anotar("fefo", "Nenhuma bolsa disponível e compatível encontrada.", "sem bolsa elegível");
            return null;
        }
        BolsaParaAlocacao bolsa = escolhida.get();
        diario.anotar("fefo", "Bolsa compatível com vencimento mais próximo: " + bolsa.bolsaId(), "bolsa selecionada");
        return Arrays.stream(estoque.paraVetor())
                .filter(item -> java.util.UUID.nameUUIDFromBytes(item.getCodigo().getBytes()).equals(bolsa.bolsaId()))
                .findFirst()
                .orElseThrow();
    }

    private BolsaParaAlocacao paraCandidata(BolsaAed bolsa) {
        return new BolsaParaAlocacao(java.util.UUID.nameUUIDFromBytes(bolsa.getCodigo().getBytes()),
                br.edu.cesar.bloodell.doacaoebolsa.negocio.dominio.EstadoBolsa.valueOf(bolsa.getStatus()),
                LocalDate.parse(bolsa.getDataValidade()), parseTipo(bolsa.getTipoSanguineo()),
                new TipoComponente(bolsa.getComponente()));
    }

    private TipoSanguineo parseTipo(String compacto) {
        String valor = compacto.trim();
        return new TipoSanguineo(valor.substring(0, valor.length() - 1), valor.substring(valor.length() - 1));
    }
}
