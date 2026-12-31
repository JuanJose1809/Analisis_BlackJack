package io.github.juanjose1809.blackjack.mesa;

/** Explica en palabras cada casilla de la tabla básica. */
final class Motivos {

	/** Probabilidad de que el crupier se pase, por carta visible (sección 4). */
	private static final String[] SE_PASA = {
			"35.4%", "37.4%", "39.6%", "41.8%", "42.3%", "26.2%", "24.4%", "22.9%", "21.2%", "11.5%" };

	private static final int SIETE = 5;
	private static final int DIEZ = 8;

	private static final String SIN_REVISAR =
			"El crupier no mira su carta antes de que juegues: si tiene blackjack pierdes las dos apuestas.";

	private Motivos() {
	}

	static String de(String mano, int columna, Jugada jugada) {
		String base = switch (mano) {
			case "8 o menos" -> "Ninguna carta te hace pasar y tu total es muy bajo para quedarte. Doblar te limitaría a una sola carta.";
			case "9" -> jugada == Jugada.DOBLAR
					? "Una carta alta te deja en 18 o 19 y el crupier está débil: conviene poner más dinero."
					: "No te puedes pasar con una carta, pero la ventaja no alcanza para apostar el doble.";
			case "10", "5+5" -> par5(mano) + diezUOnce("20", jugada);
			case "11" -> diezUOnce("21", jugada);
			case "12" -> doce(columna, jugada);
			case "13 a 16" -> jugada == Jugada.PLANTARSE
					? "Si te quedas, solo ganas si el crupier se pasa, y aquí pasa seguido. Pedir te arriesga a pasarte tú primero."
					: "Si te quedas, solo ganas si el crupier se pasa, y con esta carta casi siempre llega a 17 o más. Pedir pierde menos.";
			case "17 o más" -> "La mayoría de las cartas te hacen pasar. Quedarte pierde menos o gana más que pedir.";
			case "A+2", "A+3", "A+4", "A+5" -> jugada == Jugada.DOBLAR
					? "El as evita que te pases con una carta y el crupier está débil: conviene poner más dinero."
					: "El as evita que te pases con una carta, así que mejorar es gratis. La ventaja no alcanza para doblar.";
			case "A+6" -> jugada == Jugada.DOBLAR
					? "Un 17 es flojo y el as evita que te pases con una carta. Con el crupier débil conviene poner más dinero."
					: "Un 17 no le gana a ningún total final del crupier. El as evita que te pases con una carta, así que pides.";
			case "A+7" -> switch (jugada) {
				case DOBLAR -> "No te puedes pasar con una carta y el crupier está débil: ganas más poniendo el doble.";
				case PLANTARSE -> "Tu 18 ya es bueno contra esta carta, y pedir lo empeora más veces de las que lo mejora.";
				default -> "El crupier llega seguido a 19 o más y tu 18 se queda corto. El as te deja intentar mejorar sin pasarte con una carta.";
			};
			case "A+8, A+9" -> "Con 19 o 20 ya ganas la mayoría de las veces. Otra carta casi nunca mejora la mano.";
			case "A+A" -> jugada == Jugada.DIVIDIR
					? "Juntos valen 12, una mano mala. Separados, cada as empieza en 11, aunque reciba una sola carta."
					: SIN_REVISAR + " Pedir pierde 0.325 por peso; dividir, 0.535.";
			case "2+2, 3+3" -> jugada == Jugada.DIVIDIR
					? "Dos manos que empiezan bajo rinden más que un total de 4 o 6 contra esta carta."
					: columna < SIETE
							? "En esta mesa no puedes doblar después de dividir, y sin eso dividir no compensa."
							: "Dividir pondría el doble de dinero contra una carta fuerte del crupier.";
			case "4+4" -> "Un 8 es mejor comienzo que dos manos que empiezan en 4, y en esta mesa no puedes doblar después de dividir.";
			case "6+6" -> jugada == Jugada.DIVIDIR
					? "12 es una mano mala. Con el crupier débil, dos manos que empiezan en 6 rinden más."
					: columna < SIETE
							? "En esta mesa no puedes doblar después de dividir, y sin eso dividir no compensa contra un 2."
							: "Dividir pondría el doble de dinero, con dos manos débiles, contra una carta fuerte.";
			case "7+7" -> jugada == Jugada.DIVIDIR
					? "14 es una mano mala. Dos manos que empiezan en 7 rinden más contra esta carta."
					: "Dos manos que empiezan en 7 quedan cortas contra esta carta. Pierdes menos con una sola apuesta.";
			case "8+8" -> jugada == Jugada.DIVIDIR
					? "16 es de los peores totales. Un 8 es mucho mejor comienzo."
					: SIN_REVISAR + (columna == DIEZ
							? " Pedir pierde 0.572 por peso; dividir, 0.611."
							: " Pedir pierde 0.665 por peso; dividir, 0.887.");
			case "9+9" -> jugada == Jugada.DIVIDIR
					? "18 está bien, pero dos manos que empiezan en 9 rinden más contra esta carta."
					: columna == SIETE
							? "El crupier termina muchas veces en 17 y tu 18 le gana. No hace falta dividir."
							: "Dividir pondría el doble de dinero contra la carta más fuerte. Con 18 pierdes menos.";
			case "10+10" -> "Con 20 ya ganas la mayoría de las veces. Dividir cambia una mano excelente por dos inciertas.";
			default -> throw new IllegalArgumentException("Fila sin explicación: " + mano);
		};
		return base + " El crupier se pasa el " + SE_PASA[columna] + " de las veces con esta carta." + tresCartas(mano, jugada);
	}

	private static String par5(String mano) {
		return mano.equals("5+5") ? "Se juega como un 10; separarlo daría dos manos malas. " : "";
	}

	private static String diezUOnce(String conDiez, Jugada jugada) {
		if (jugada == Jugada.DOBLAR) {
			return "Casi una de cada tres cartas vale 10 y te deja en " + conDiez + ". Tienes ventaja: conviene poner más dinero.";
		}
		return "El crupier no mira su carta antes de que juegues: si tiene blackjack pierdes también lo doblado. Pedir arriesga una sola apuesta.";
	}

	private static String doce(int columna, Jugada jugada) {
		if (jugada == Jugada.PLANTARSE) {
			return "Casi una de cada tres cartas te hace pasar. Es mejor dejar que el crupier se arriesgue.";
		}
		return columna < SIETE
				? "Está muy parejo, pero el crupier no se pasa lo suficiente. Solo una carta de valor 10 te hace pasar."
				: "Si te quedas, solo ganas si el crupier se pasa, y con esta carta casi siempre llega a 17 o más. Pedir pierde menos.";
	}

	private static String tresCartas(String mano, Jugada jugada) {
		if (jugada != Jugada.DOBLAR) {
			return "";
		}
		return mano.equals("A+7") ? " Si ya tienes tres cartas o más, te quedas." : " Si ya tienes tres cartas o más, pides.";
	}
}
