package io.github.juanjose1809.blackjack.motor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Pruebas de aceptación: sección 4 de la especificación. */
class CalculadorTests {

	private static final double TOLERANCIA = 0.001;
	private static final Map<Character, Accion> LETRAS = Map.of('P', Accion.PEDIR, 'Q', Accion.PLANTARSE, 'D', Accion.DOBLAR,
			'S', Accion.DIVIDIR);

	private static Map<Accion, Double> analizar(boolean revisa, int a, int b, int visible, List<Integer> yaSalieron) {
		Zapato zapato = new Zapato(8);
		yaSalieron.forEach(zapato::descontar);
		List.of(a, b, visible).forEach(zapato::descontar);
		return new Calculador(revisa).analizar(zapato, List.of(a, b), visible, false);
	}

	private static void comprobar(int a, int b, int visible, double plantarse, double pedir, double doblar, Accion mejor) {
		Map<Accion, Double> ve = analizar(false, a, b, visible, List.of());
		assertEquals(plantarse, ve.get(Accion.PLANTARSE), TOLERANCIA);
		assertEquals(pedir, ve.get(Accion.PEDIR), TOLERANCIA);
		assertEquals(doblar, ve.get(Accion.DOBLAR), TOLERANCIA);
		assertEquals(mejor, Calculador.mejor(ve));
	}

	@Test
	void valorEsperadoPorPesoApostado() {
		comprobar(10, 6, 10, -0.576, -0.572, -1.144, Accion.PEDIR);
		comprobar(6, 5, 6, -0.152, 0.339, 0.679, Accion.DOBLAR);
		comprobar(6, 5, 10, -0.577, 0.032, 0.010, Accion.PEDIR);
		comprobar(10, 2, 3, -0.254, -0.232, -0.464, Accion.PEDIR);
	}

	@Test
	void laTablaCambiaConLasReglas() {
		Map<Accion, Double> revisa = analizar(true, 8, 8, 10, List.of());
		assertEquals(-0.537, revisa.get(Accion.PEDIR), TOLERANCIA);
		assertEquals(-0.494, revisa.get(Accion.DIVIDIR), TOLERANCIA);
		assertEquals(Accion.DIVIDIR, Calculador.mejor(revisa));

		Map<Accion, Double> noRevisa = analizar(false, 8, 8, 10, List.of());
		assertEquals(-0.572, noRevisa.get(Accion.PEDIR), TOLERANCIA);
		assertEquals(-0.611, noRevisa.get(Accion.DIVIDIR), TOLERANCIA);
		assertEquals(Accion.PEDIR, Calculador.mejor(noRevisa));
	}

	@Test
	void elConteoCambiaLaJugada() {
		Map<Accion, Double> sinDieces = analizar(false, 10, 6, 10, Collections.nCopies(20, 10));
		assertEquals(-0.576, sinDieces.get(Accion.PLANTARSE), TOLERANCIA);
		assertEquals(-0.544, sinDieces.get(Accion.PEDIR), TOLERANCIA);
		assertEquals(Accion.PEDIR, Calculador.mejor(sinDieces));

		List<Integer> bajas = new ArrayList<>(Collections.nCopies(10, 5));
		bajas.addAll(Collections.nCopies(10, 4));
		Map<Accion, Double> sinBajas = analizar(false, 10, 6, 10, bajas);
		assertEquals(-0.592, sinBajas.get(Accion.PLANTARSE), TOLERANCIA);
		assertEquals(-0.638, sinBajas.get(Accion.PEDIR), TOLERANCIA);
		assertEquals(Accion.PLANTARSE, Calculador.mejor(sinBajas));
	}

	/** Calcula cada mano de dos cartas y la compara con la tabla del documento. */
	@Test
	void todaLaTablaBasica() throws IOException {
		List<String> filas = Files.readAllLines(Path.of("docs/especificacion-blackjack.md")).stream()
				.dropWhile(l -> !l.startsWith("| Tu mano |")).skip(2).takeWhile(l -> l.startsWith("|")).toList();
		int comprobadas = 0;
		for (String fila : filas) {
			List<String> celdas = Arrays.stream(fila.substring(1).split("\\|")).map(String::trim).toList();
			for (int[] mano : manosDe(celdas.getFirst())) {
				for (int columna = 1; columna <= 10; columna++) {
					int visible = columna == 10 ? 1 : columna + 1;
					assertEquals(LETRAS.get(celdas.get(columna).charAt(0)),
							Calculador.mejor(analizar(false, mano[0], mano[1], visible, List.of())),
							mano[0] + "+" + mano[1] + " contra " + visible);
					comprobadas++;
				}
			}
		}
		// Las 55 parejas de valores posibles menos el blackjack, contra 10 cartas.
		assertEquals(540, comprobadas);
	}

	private static List<int[]> manosDe(String nombre) {
		List<int[]> manos = new ArrayList<>();
		if (nombre.contains("+")) {
			for (String parte : nombre.split(", ")) {
				manos.add(Arrays.stream(parte.split("\\+")).mapToInt(c -> c.equals("A") ? 1 : Integer.parseInt(c)).toArray());
			}
			return manos;
		}
		String[] n = nombre.split(" ");
		int desde = nombre.endsWith("menos") ? 0 : Integer.parseInt(n[0]);
		int hasta = nombre.endsWith("más") ? 21 : Integer.parseInt(nombre.endsWith("menos") ? n[0] : n[n.length - 1]);
		for (int a = 2; a <= 10; a++) {
			for (int b = a + 1; b <= 10; b++) {
				if (a + b >= desde && a + b <= hasta) {
					manos.add(new int[] { a, b });
				}
			}
		}
		return manos;
	}

	@Test
	void retornoTotalConElZapatoCompleto() {
		assertEquals(0.99285, 1 + Retorno.ventaja(8, List.of()), 0.0001);
	}

	@Test
	void despuesDeDividirNoSeDoblaNiSeVuelveADividir() {
		Zapato zapato = new Zapato(8);
		List.of(8, 8, 8, 6).forEach(zapato::descontar);
		assertEquals(Set.of(Accion.PLANTARSE, Accion.PEDIR),
				new Calculador(false).analizar(zapato, List.of(8, 8), 6, true).keySet());
		assertEquals(Set.of(Accion.PLANTARSE),
				new Calculador(false).analizar(new Zapato(8), List.of(1, 5), 6, true).keySet());
	}

	@Test
	void cobrarLaMitadPierdeMedioPeso() {
		assertEquals(-0.5, Calculador.cobrar(5_000, 10_000), 1e-9);
	}
}
