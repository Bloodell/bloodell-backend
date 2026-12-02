package br.edu.cesar.bloodell.suporte.dados;

import br.edu.cesar.bloodell.suporte.dados.orm.Unidade;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UnidadeRepositoryJpa extends JpaRepository<Unidade, Long> {

    Optional<Unidade> findByNomeIgnoreCase(String nome);

    @Query("select u from Unidade u where type(u) = br.edu.cesar.bloodell.suporte.dados.orm.Hospital order by u.nome")
    List<Unidade> listarHospitais();

    @Query("select u from Unidade u where type(u) = br.edu.cesar.bloodell.suporte.dados.orm.Hemocentro order by u.nome")
    List<Unidade> listarHemocentros();
}
