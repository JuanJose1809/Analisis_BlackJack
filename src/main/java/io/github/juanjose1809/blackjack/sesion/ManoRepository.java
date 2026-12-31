package io.github.juanjose1809.blackjack.sesion;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface ManoRepository extends JpaRepository<Mano, Long> {

	List<Mano> findByRondaOrderById(Ronda ronda);

	List<Mano> findByParticipanteAndRondaTerminadaEnIsNotNullOrderById(Participante participante);

	Optional<Mano> findByDivididaDe(Mano mano);
}
