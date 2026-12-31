package io.github.juanjose1809.blackjack.sesion;

import static io.github.juanjose1809.blackjack.mesa.Jugada.DIVIDIR;
import static io.github.juanjose1809.blackjack.mesa.Jugada.DOBLAR;
import static io.github.juanjose1809.blackjack.mesa.Jugada.PEDIR;
import static io.github.juanjose1809.blackjack.mesa.Jugada.PLANTARSE;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import io.github.juanjose1809.blackjack.sesion.SesionService.NuevoParticipante;
import io.github.juanjose1809.blackjack.sesion.Vistas.JugadorVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.ManoVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.MesaVista;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Partida de ejemplo: 12 rondas inventadas, con algunos errores a propósito. El análisis sí es calculado. */
@Service
@Transactional
public class EjemploService {

	private final SesionService servicio;
	private final ParticipanteRepository participantes;

	private long sesion;
	private long participante;

	EjemploService(SesionService servicio, ParticipanteRepository participantes) {
		this.servicio = servicio;
		this.participantes = participantes;
	}

	/** Devuelve la sesión de ejemplo. La crea solo la primera vez. */
	public synchronized long abrir() {
		return participantes.findFirstByJugadorApodo(SesionService.APODO_EJEMPLO).map(p -> p.sesion.id).orElseGet(this::crear);
	}

	private long crear() {
		JugadorVista jugador = servicio.guardarJugador(SesionService.APODO_EJEMPLO, true);
		MesaVista mesa = servicio.crearSesion(Modo.DEMO, BigDecimal.valueOf(10_000), false,
				List.of(new NuevoParticipante(jugador.id(), BigDecimal.valueOf(200_000), null)));
		sesion = mesa.sesion().id();
		participante = mesa.sesion().participantes().getFirst().id();

		simple(10_000, "6", "10", "6", List.of("K", "9"), Desenlace.GANA, jugada(PLANTARSE));
		// Error: con 16 contra 10 convenía pedir.
		simple(10_000, "10", "J", "6", List.of("8"), Desenlace.PIERDE, jugada(PLANTARSE));
		simple(10_000, "6", "5", "6", List.of("10", "4"), Desenlace.GANA, jugada(DOBLAR, "Q"));
		simple(10_000, "7", "K", "9", List.of("10"), Desenlace.GANA, jugada(PLANTARSE));
		simple(10_000, "9", "10", "2", List.of("Q"), Desenlace.GANA, jugada(PEDIR, "9"));
		// Error: con 13 contra 5 convenía quedarse.
		simple(10_000, "5", "10", "3", List.of("10", "2"), Desenlace.PIERDE, jugada(PEDIR, "K"));
		// Error: con 8+8 contra as convenía pedir. Además subió la apuesta después de perder.
		dividida(20_000, "A", "8", List.of("9"), List.of("10"), List.of("3", "9"), Desenlace.PIERDE, Desenlace.EMPATA);
		simple(20_000, "4", "A", "K", List.of("10", "8"), Desenlace.BLACKJACK);
		dividida(10_000, "8", "9", List.of("J"), List.of("10"), List.of("2", "10"), Desenlace.GANA, Desenlace.GANA);
		simple(10_000, "10", "7", "5", List.of("7"), Desenlace.PIERDE, jugada(PEDIR, "4"), jugada(PEDIR, "8"));
		// Error: con A+7 contra 3 convenía doblar.
		simple(10_000, "3", "A", "7", List.of("10", "7"), Desenlace.PIERDE, jugada(PLANTARSE));
		simple(10_000, "2", "9", "2", List.of("10", "6"), Desenlace.PIERDE, jugada(DOBLAR, "3"));
		servicio.terminarSesion(sesion);
		return sesion;
	}

	private record Paso(Jugada jugada, String carta) {
	}

	private static Paso jugada(Jugada jugada) {
		return new Paso(jugada, null);
	}

	private static Paso jugada(Jugada jugada, String carta) {
		return new Paso(jugada, carta);
	}

	private long empezar(long apuesta, String visible, String carta1, String carta2) {
		long mano = servicio.abrirRonda(sesion, Map.of(participante, BigDecimal.valueOf(apuesta))).ronda().manos().getFirst().id();
		crupier(visible);
		carta(mano, carta1);
		carta(mano, carta2);
		return mano;
	}

	private void simple(long apuesta, String visible, String carta1, String carta2, List<String> restoCrupier, Desenlace desenlace,
			Paso... pasos) {
		long mano = empezar(apuesta, visible, carta1, carta2);
		for (Paso paso : pasos) {
			servicio.decidir(sesion, mano, paso.jugada());
			if (paso.carta() != null) {
				carta(mano, paso.carta());
			}
		}
		restoCrupier.forEach(this::crupier);
		servicio.terminarRonda(sesion, Map.of(mano, desenlace));
	}

	/** Divide una pareja. En cada mano la primera carta llega sola y las demás se piden; al final se queda. */
	private void dividida(long apuesta, String visible, String pareja, List<String> restoCrupier, List<String> cartas1,
			List<String> cartas2, Desenlace desenlace1, Desenlace desenlace2) {
		long primera = empezar(apuesta, visible, pareja, pareja);
		List<ManoVista> manos = servicio.decidir(sesion, primera, DIVIDIR).ronda().manos();
		long segunda = manos.getLast().id();
		jugar(primera, cartas1);
		jugar(segunda, cartas2);
		restoCrupier.forEach(this::crupier);
		Map<Long, Desenlace> desenlaces = new HashMap<>();
		desenlaces.put(primera, desenlace1);
		desenlaces.put(segunda, desenlace2);
		servicio.terminarRonda(sesion, desenlaces);
	}

	private void jugar(long mano, List<String> cartas) {
		carta(mano, cartas.getFirst());
		for (String figura : cartas.subList(1, cartas.size())) {
			servicio.decidir(sesion, mano, PEDIR);
			carta(mano, figura);
		}
		servicio.decidir(sesion, mano, PLANTARSE);
	}

	private void crupier(String figura) {
		servicio.agregarCarta(sesion, Destino.CRUPIER, null, figura, null);
	}

	private void carta(long mano, String figura) {
		servicio.agregarCarta(sesion, Destino.MANO, mano, figura, null);
	}
}
