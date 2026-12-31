package io.github.juanjose1809.blackjack.mesa;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Tabla básica de la mesa de referencia, tomada de la sección 4 de la especificación. */
public final class TablaBasica {

	/** Cartas visibles del crupier, en el orden de las columnas. */
	public static final List<String> CRUPIER = List.of("2", "3", "4", "5", "6", "7", "8", "9", "10", "A");

	public record Casilla(Jugada jugada, String motivo) {
	}

	public record Fila(String mano, List<Casilla> casillas) {
	}

	private static final String[][] JUGADAS = {
			{ "8 o menos", "PPPPPPPPPP" },
			{ "9", "PDDDDPPPPP" },
			{ "10", "DDDDDDDDPP" },
			{ "11", "DDDDDDDDPP" },
			{ "12", "PPQQQPPPPP" },
			{ "13 a 16", "QQQQQPPPPP" },
			{ "17 o más", "QQQQQQQQQQ" },
			{ "A+2", "PPPDDPPPPP" },
			{ "A+3", "PPPDDPPPPP" },
			{ "A+4", "PPDDDPPPPP" },
			{ "A+5", "PPDDDPPPPP" },
			{ "A+6", "PDDDDPPPPP" },
			{ "A+7", "QDDDDQQPPP" },
			{ "A+8, A+9", "QQQQQQQQQQ" },
			{ "A+A", "SSSSSSSSSP" },
			{ "2+2, 3+3", "PPSSSSPPPP" },
			{ "4+4", "PPPPPPPPPP" },
			{ "5+5", "DDDDDDDDPP" },
			{ "6+6", "PSSSSPPPPP" },
			{ "7+7", "SSSSSSPPPP" },
			{ "8+8", "SSSSSSSSPP" },
			{ "9+9", "SSSSSQSSQQ" },
			{ "10+10", "QQQQQQQQQQ" },
	};

	public static final List<Fila> FILAS = crear();

	private TablaBasica() {
	}

	/** Casilla para una mano inicial de dos cartas; vacío si es blackjack. Acepta J, Q y K como 10. */
	public static Optional<Casilla> buscar(String carta1, String carta2, String crupier) {
		String a = valor(carta1);
		String b = valor(carta2);
		String mano;
		if (a.equals(b)) {
			mano = a + "+" + a;
		}
		else if (a.equals("A") || b.equals("A")) {
			mano = "A+" + (a.equals("A") ? b : a);
		}
		else {
			int suma = Integer.parseInt(a) + Integer.parseInt(b);
			mano = suma <= 8 ? "8 o menos" : suma >= 17 ? "17 o más" : suma >= 13 ? "13 a 16" : String.valueOf(suma);
		}
		return FILAS.stream()
				.filter(fila -> List.of(fila.mano().split(", ")).contains(mano))
				.findFirst()
				.map(fila -> fila.casillas().get(CRUPIER.indexOf(valor(crupier))));
	}

	public static String valor(String figura) {
		return switch (figura) {
			case "J", "Q", "K" -> "10";
			default -> figura;
		};
	}

	private static List<Fila> crear() {
		List<Fila> filas = new ArrayList<>();
		for (String[] datos : JUGADAS) {
			List<Casilla> casillas = new ArrayList<>();
			for (int columna = 0; columna < CRUPIER.size(); columna++) {
				Jugada jugada = Jugada.deLetra(datos[1].charAt(columna));
				casillas.add(new Casilla(jugada, Motivos.de(datos[0], columna, jugada)));
			}
			filas.add(new Fila(datos[0], List.copyOf(casillas)));
		}
		return List.copyOf(filas);
	}
}
