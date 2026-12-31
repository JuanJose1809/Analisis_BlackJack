package io.github.juanjose1809.blackjack.sesion;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface DecisionRepository extends JpaRepository<Decision, Long> {

	List<Decision> findByManoIn(Collection<Mano> manos);

	List<Decision> findByManoInOrderByOrden(Collection<Mano> manos);
}
