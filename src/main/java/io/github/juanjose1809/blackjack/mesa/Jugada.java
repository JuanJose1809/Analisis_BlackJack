package io.github.juanjose1809.blackjack.mesa;

public enum Jugada {
	PLANTARSE('Q'), PEDIR('P'), DOBLAR('D'), DIVIDIR('S');

	private final char letra;

	Jugada(char letra) {
		this.letra = letra;
	}

	public char letra() {
		return letra;
	}

	static Jugada deLetra(char letra) {
		for (Jugada jugada : values()) {
			if (jugada.letra == letra) {
				return jugada;
			}
		}
		throw new IllegalArgumentException("Jugada desconocida: " + letra);
	}
}
