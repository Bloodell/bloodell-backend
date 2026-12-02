package br.edu.cesar.bloodell.doacaoebolsa.dados;

import br.edu.cesar.bloodell.doacaoebolsa.dados.orm.Doacao;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoacaoRepositoryJpa extends JpaRepository<Doacao, Long> {

    Optional<Doacao> findByCodigo(String codigo);

    boolean existsByCodigo(String codigo);

    List<Doacao> findAllByOrderByDataHoraDesc();
}
