package io.github.juanjose1809.blackjack.motor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Calcula cómo puede terminar el crupier. Pide hasta llegar a 17 y ahí se queda, también con 17 suave.
 *
 * <p>Tiene dos pasos. Primero arma la lista de todas las manos con las que puede terminar: eso depende solo de su carta
 * visible, así que se hace una vez y sirve siempre. Después, para cada zapato, suma la probabilidad de cada una.
 */
public class Crupier {

	/**
	 * Un grupo de cartas con el que el crupier puede terminar, sin contar la visible.
	 *
	 * @param valores las cartas distintas del grupo
	 * @param veces cuántas hay de cada una
	 * @param resultado 17 a 21, 22 si se pasa o 23 si es blackjack
	 * @param ordenes en cuántos órdenes pueden llegar. Con un 6 visible, un 3 y un 8 llegan de dos formas: 3 y 8, u 8 y 3.
	 */
	private record Final(int[] valores, int[] veces, int resultado, int ordenes) {
	}

	private record Grupo(List<Integer> veces, int resultado) {
	}

	/** Lo que identifica un cálculo: las mismas cartas en el zapato y la misma visible dan el mismo resultado. */
	private record Situacion(long zapato, int visible) {
	}

	private static final int SE_PASA = 22;
	private static final int BLACKJACK = 23;
	private static final Final[][] FINALES = new Final[11][];

	private final boolean revisa;

	// Memoización: resultados ya calculados, para no repetirlos.
	private final Map<Situacion, ResultadosCrupier> guardados = new HashMap<>();

	/**
	 * @param revisa si mira su carta tapada antes de que juegues. En la mesa de Rushbet es false. Si es true, cuando
	 * te toca jugar ya se sabe que no tiene blackjack.
	 */
	public Crupier(boolean revisa) {
		this.revisa = revisa;
	}

	/**
	 * @param zapato las cartas que quedan, ya sin la visible
	 * @param visible la carta que muestra el crupier, de 1 a 10
	 */
	public ResultadosCrupier resultados(Zapato zapato, int visible) {
		return guardados.computeIfAbsent(new Situacion(zapato.clave(), visible), clave -> calcular(zapato, visible));
	}

	private ResultadosCrupier calcular(Zapato zapato, int visible) {
		int[] quedan = new int[11];
		for (int valor = 1; valor <= 10; valor++) {
			quedan[valor] = zapato.cuantasQuedan(valor);
		}
		double[] suma = new double[BLACKJACK + 1];
		for (Final f : finales(visible)) {
			// Probabilidad de un orden: por cada carta, las que quedan de ese valor / las que quedan en total.
			double p = f.ordenes;
			int total = zapato.total();
			for (int i = 0; i < f.valores.length; i++) {
				for (int usada = 0; usada < f.veces[i]; usada++) {
					p *= (double) Math.max(0, quedan[f.valores[i]] - usada) / Math.max(1, total--);
				}
			}
			suma[f.resultado] += p;
		}
		// Si revisó, el blackjack es imposible y los demás resultados se reparten el 100%.
		double posibles = 1;
		if (revisa) {
			posibles -= suma[BLACKJACK];
			suma[BLACKJACK] = 0;
		}
		return new ResultadosCrupier(suma[17] / posibles, suma[18] / posibles, suma[19] / posibles, suma[20] / posibles,
				suma[21] / posibles, suma[SE_PASA] / posibles, suma[BLACKJACK]);
	}

	private static synchronized Final[] finales(int visible) {
		if (FINALES[visible] == null) {
			Map<Grupo, Integer> ordenes = new HashMap<>();
			seguir(Puntaje.de(visible), new Integer[] { 0, 0, 0, 0, 0, 0, 0, 0, 0, 0 }, 0, ordenes);
			FINALES[visible] = ordenes.entrySet().stream().map(e -> armar(e.getKey(), e.getValue())).toArray(Final[]::new);
		}
		return FINALES[visible];
	}

	/** La parte recursiva: prueba cada carta posible, sigue desde ahí y al volver la quita. */
	private static void seguir(Puntaje puntaje, Integer[] veces, int cartas, Map<Grupo, Integer> ordenes) {
		// Caso base: con 17 o más se queda, y si pasó de 21 perdió.
		if (puntaje.total() >= 17) {
			int resultado = cartas == 1 && puntaje.total() == 21 ? BLACKJACK : Math.min(puntaje.total(), SE_PASA);
			// El mismo grupo puede llegar en otro orden: se cuenta en vez de repetirlo.
			ordenes.merge(new Grupo(List.of(veces), resultado), 1, Integer::sum);
			return;
		}
		for (int valor = 1; valor <= 10; valor++) {
			veces[valor - 1]++;
			seguir(puntaje.mas(valor), veces, cartas + 1, ordenes);
			veces[valor - 1]--;
		}
	}

	private static Final armar(Grupo grupo, int ordenes) {
		List<Integer> valores = new ArrayList<>();
		for (int valor = 1; valor <= 10; valor++) {
			if (grupo.veces.get(valor - 1) > 0) {
				valores.add(valor);
			}
		}
		int[] distintos = valores.stream().mapToInt(Integer::intValue).toArray();
		int[] veces = Arrays.stream(distintos).map(v -> grupo.veces.get(v - 1)).toArray();
		return new Final(distintos, veces, grupo.resultado, ordenes);
	}
}
