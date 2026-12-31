package io.github.juanjose1809.blackjack.sesion;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import io.github.juanjose1809.blackjack.motor.Calculador;
import io.github.juanjose1809.blackjack.motor.Retorno;
import io.github.juanjose1809.blackjack.motor.Zapato;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Traduce las cartas guardadas a lo que entiende el paquete motor. */
final class Analista {

	/** En la mesa de Rushbet el crupier no mira su carta tapada antes de que juegues. */
	private static final boolean CRUPIER_REVISA = false;

	private Analista() {
	}

	static int valor(Carta carta) {
		return CartasVistas.valor(carta.figura);
	}

	/** VE de cada jugada permitida. {@code vistas} son todas las cartas que ya salieron de este zapato. */
	static Map<Jugada, Double> analizar(int mazos, CartasVistas vistas, List<Carta> mano, Carta crupier, boolean dividida) {
		Zapato zapato = new Zapato(vistas.mazosMinimos(mazos));
		vistas.valores().forEach(zapato::descontar);
		Map<Jugada, Double> opciones = new EnumMap<>(Jugada.class);
		new Calculador(CRUPIER_REVISA).analizar(zapato, mano.stream().map(Analista::valor).toList(), valor(crupier), dividida)
				.forEach((accion, ve) -> opciones.put(Jugada.valueOf(accion.name()), ve));
		return opciones;
	}

	static Jugada mejor(Map<Jugada, Double> opciones) {
		return opciones.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
	}

	/** Ventaja del jugador en la próxima ronda, como fracción. Lo normal es que sea negativa. */
	static double ventaja(int mazos, CartasVistas vistas) {
		return Retorno.ventaja(vistas.mazosMinimos(mazos), vistas.valores());
	}
}
