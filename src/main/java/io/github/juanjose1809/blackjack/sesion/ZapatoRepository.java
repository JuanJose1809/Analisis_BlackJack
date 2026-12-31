package io.github.juanjose1809.blackjack.sesion;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface ZapatoRepository extends JpaRepository<Zapato, Long> {

	List<Zapato> findBySesionOrderByNumero(Sesion sesion);
}
