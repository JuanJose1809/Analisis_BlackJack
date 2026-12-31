package io.github.juanjose1809.blackjack.sesion;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Todo lo que hace falta de una sesión para jugar una ronda. Se lee de la base una sola vez por petición y se va
 * actualizando aquí: con la base en otro servidor, cada consulta de más se nota.
 */
class Mesa {

	final Sesion sesion;
	final List<Participante> participantes;
	final List<Zapato> zapatos;
	private final Map<Long, CartasVistas> vistas = new HashMap<>();

	/** La última ronda, terminada o no. Vacía si no se ha jugado ninguna. */
	Ronda ronda;
	List<Mano> manos;
	List<Carta> cartas;
	List<Decision> decisiones;

	Mesa(Sesion sesion, List<Participante> participantes, List<Zapato> zapatos) {
		this.sesion = sesion;
		this.participantes = participantes;
		this.zapatos = zapatos;
	}

	Zapato zapato() {
		return zapatos.getLast();
	}

	CartasVistas vistas(Zapato zapato) {
		return vistas.computeIfAbsent(zapato.id, id -> new CartasVistas());
	}

	void contar(long zapato, String figura, Palo palo, int veces) {
		vistas.computeIfAbsent(zapato, id -> new CartasVistas()).sumar(figura, palo, veces);
	}

	int cartasEnTotal() {
		return vistas.values().stream().mapToInt(CartasVistas::total).sum();
	}

	boolean enCurso() {
		return ronda != null && ronda.terminadaEn == null;
	}

	List<Carta> cartasDe(Mano mano) {
		return cartas.stream().filter(c -> c.mano == mano).toList();
	}

	List<Carta> delCrupier() {
		return cartas.stream().filter(c -> c.destino == Destino.CRUPIER).toList();
	}

	List<Decision> decisionesDe(Mano mano) {
		return decisiones.stream().filter(d -> d.mano == mano).toList();
	}

	/** La mano que salió al dividir esta, o null. */
	Mano hermana(Mano mano) {
		return manos.stream().filter(m -> m.divididaDe == mano).findFirst().orElse(null);
	}

	boolean esDividida(Mano mano) {
		return mano.divididaDe != null || hermana(mano) != null;
	}

	boolean doblo(Mano mano) {
		return decisionesDe(mano).stream().anyMatch(d -> d.jugada == Jugada.DOBLAR);
	}
}
