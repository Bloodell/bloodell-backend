package br.edu.cesar.bloodell.estoque.negocio.aplicacao;

import br.edu.cesar.bloodell.doacaoebolsa.dados.orm.Bolsa;
import br.edu.cesar.bloodell.estoque.dados.orm.EstoqueItem;
import br.edu.cesar.bloodell.estoque.dados.EstoqueItemRepositoryJpa;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class SincronizadorDeEstoque {

    private final EstoqueItemRepositoryJpa itens;

    public SincronizadorDeEstoque(EstoqueItemRepositoryJpa itens) {
        this.itens = itens;
    }

    public void registrarEntrada(Bolsa bolsa) {
        localizarOuCriar(bolsa).somar(1);
    }

    public void registrarSaida(Bolsa bolsa) {
        localizarOuCriar(bolsa).somar(-1);
    }

    private EstoqueItem localizarOuCriar(Bolsa bolsa) {
        Optional<EstoqueItem> encontrado = itens
                .findByUnidadeIdAndComponenteAndTipoSanguineo_AboAndTipoSanguineo_Rh(
                        bolsa.getUnidadeAtual().getId(),
                        bolsa.getComponente(),
                        bolsa.getTipoSanguineo().getAbo(),
                        bolsa.getTipoSanguineo().getRh());
        return encontrado.orElseGet(() -> itens.save(new EstoqueItem(
                bolsa.getUnidadeAtual(), bolsa.getTipoSanguineo(), bolsa.getComponente())));
    }
}
