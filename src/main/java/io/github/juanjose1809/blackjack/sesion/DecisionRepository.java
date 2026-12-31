package io.github.juanjose1809.blackjack.sesion;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface DecisionRepository extends JpaRepository<Decision, Long> {

	List<Decision> findByManoOrderByOrden(Mano mano);

	List<Decision> findByManoIn(Collection<Mano> manos);

	List<Decision> findByManoInAndJugada(Collection<Mano> manos, Jugada jugada);
}
