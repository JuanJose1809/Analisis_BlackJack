package io.github.juanjose1809.blackjack.motor;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Calcula el valor esperado (VE) de cada jugada: cuánto se gana o se pierde en promedio por cada peso apostado.
 * Un VE de -0.57 quiere decir que, en promedio, pierdes 57 centavos por peso.
 *
 * <p>En todos los métodos, {@code zapato} son las cartas que quedan sin ninguna de las que ya se ven (las tuyas, la
 * del crupier y las de otros), y {@code visible} es la carta que muestra el crupier.
 */
public class Calculador {

	private record Situacion(long zapato, Puntaje puntaje, int visible) {
	}

	private final Crupier crupier;
	private final Map<Situacion, Double> guardados = new HashMap<>();

	public Calculador(boolean crupierRevisa) {
		this.crupier = new Crupier(crupierRevisa);
	}

	/** Quedarse: lo que ganas cuando le ganas al crupier, menos lo que pierdes cuando te gana. El empate vale 0. */
	public double plantarse(Zapato zapato, Puntaje puntaje, int visible) {
		if (puntaje.sePaso()) {
			return -1;
		}
		ResultadosCrupier r = crupier.resultados(zapato, visible);
		double ganar = r.sePasa();
		double perder = r.blackjack();
		for (int total = 17; total <= 21; total++) {
			if (puntaje.total() > total) {
				ganar += r.con(total);
			}
			else if (puntaje.total() < total) {
				perder += r.con(total);
			}
		}
		return ganar - perder;
	}

	/**
	 * Pedir es recursivo: por cada carta posible mira la mano nueva y toma su mejor opción (quedarse o volver a
	 * pedir). Luego promedia todas según su probabilidad.
	 */
	public double pedir(Zapato zapato, Puntaje puntaje, int visible) {
		Situacion situacion = new Situacion(zapato.clave(), puntaje, visible);
		Double guardado = guardados.get(situacion);
		if (guardado != null) {
			return guardado;
		}
		double ve = 0;
		for (int valor = 1; valor <= 10; valor++) {
			if (zapato.cuantasQuedan(valor) == 0) {
				continue;
			}
			double p = zapato.probabilidad(valor);
			zapato.descontar(valor);
			ve += p * mejorEntrePedirYPlantarse(zapato, puntaje.mas(valor), visible);
			zapato.devolver(valor);
		}
		guardados.put(situacion, ve);
		return ve;
	}

	private double mejorEntrePedirYPlantarse(Zapato zapato, Puntaje puntaje, int visible) {
		double plantarse = plantarse(zapato, puntaje, visible);
		// Casos base: con 21 no se pide más, y si te pasaste ya perdiste.
		if (puntaje.total() >= 21) {
			return plantarse;
		}
		return Math.max(plantarse, pedir(zapato, puntaje, visible));
	}

	/** Doblar: una sola carta, te quedas, y ganas o pierdes el doble. */
	public double doblar(Zapato zapato, Puntaje puntaje, int visible) {
		return 2 * unaCartaYPlantarse(zapato, puntaje, visible);
	}

	/**
	 * Dividir, aproximado: dos veces el VE de una mano que empieza con una sola de las cartas. Después de dividir no
	 * se dobla ni se vuelve a dividir, y cada as recibe una sola carta.
	 */
	public double dividir(Zapato zapato, int carta, int visible) {
		Puntaje inicio = Puntaje.de(carta);
		return 2 * (carta == 1 ? unaCartaYPlantarse(zapato, inicio, visible) : pedir(zapato, inicio, visible));
	}

	private double unaCartaYPlantarse(Zapato zapato, Puntaje puntaje, int visible) {
		double ve = 0;
		for (int valor = 1; valor <= 10; valor++) {
			if (zapato.cuantasQuedan(valor) == 0) {
				continue;
			}
			double p = zapato.probabilidad(valor);
			zapato.descontar(valor);
			ve += p * plantarse(zapato, puntaje.mas(valor), visible);
			zapato.devolver(valor);
		}
		return ve;
	}

	/** "Cobrar": te devuelven un valor y se acaba la mano. Si te ofrecen la mitad de lo apostado, el VE es -0.5. */
	public static double cobrar(double ofrecido, double apuesta) {
		if (ofrecido < 0 || apuesta <= 0) {
			throw new IllegalArgumentException("El valor ofrecido no puede ser negativo y la apuesta debe ser mayor que 0");
		}
		return ofrecido / apuesta - 1;
	}

	/**
	 * El VE de cada jugada permitida para una mano.
	 *
	 * @param cartas las cartas de la mano, dos o más, de 1 a 10
	 * @param dividida si la mano viene de dividir una pareja
	 */
	public Map<Accion, Double> analizar(Zapato zapato, List<Integer> cartas, int visible, boolean dividida) {
		Puntaje puntaje = Puntaje.de(cartas.stream().mapToInt(Integer::intValue).toArray());
		Map<Accion, Double> opciones = new EnumMap<>(Accion.class);
		opciones.put(Accion.PLANTARSE, plantarse(zapato, puntaje, visible));
		boolean asDividido = dividida && cartas.getFirst() == 1;
		if (puntaje.total() < 21 && !asDividido) {
			opciones.put(Accion.PEDIR, pedir(zapato, puntaje, visible));
		}
		if (cartas.size() == 2 && !dividida) {
			if (puntaje.total() != 21) {
				opciones.put(Accion.DOBLAR, doblar(zapato, puntaje, visible));
			}
			if (cartas.get(0).equals(cartas.get(1))) {
				opciones.put(Accion.DIVIDIR, dividir(zapato, cartas.getFirst(), visible));
			}
		}
		return opciones;
	}

	/** La jugada con el VE más alto. */
	public static Accion mejor(Map<Accion, Double> opciones) {
		return opciones.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
	}
}
