package io.github.juanjose1809.blackjack.mesa;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class TablaBasicaTests {

	/** Lee la tabla de la especificación, para que el documento sea la única fuente. */
	private static List<List<String>> tablaDelDocumento() throws IOException {
		return Files.readAllLines(Path.of("docs/especificacion-blackjack.md")).stream()
				.dropWhile(linea -> !linea.startsWith("| Tu mano |"))
				.takeWhile(linea -> linea.startsWith("|"))
				.filter(linea -> !linea.startsWith("|---"))
				.map(linea -> Arrays.stream(linea.substring(1).split("\\|")).map(String::trim).toList())
				.toList();
	}

	@Test
	void cadaCasillaCoincideConLaEspecificacion() throws IOException {
		List<List<String>> documento = tablaDelDocumento();
		assertThat(documento).hasSize(TablaBasica.FILAS.size() + 1);
		assertThat(documento.getFirst().subList(1, 11)).isEqualTo(TablaBasica.CRUPIER);

		for (int i = 0; i < TablaBasica.FILAS.size(); i++) {
			TablaBasica.Fila fila = TablaBasica.FILAS.get(i);
			List<String> esperada = documento.get(i + 1);
			assertThat(fila.mano()).isEqualTo(esperada.getFirst());
			assertThat(fila.casillas().stream().map(c -> String.valueOf(c.jugada().letra())).toList())
					.as("Fila %s", fila.mano())
					.isEqualTo(esperada.subList(1, 11));
		}
	}

	@Test
	void todasLasCasillasTienenMotivo() {
		assertThat(TablaBasica.FILAS).allSatisfy(fila -> assertThat(fila.casillas())
				.hasSize(10)
				.allSatisfy(casilla -> assertThat(casilla.motivo()).isNotBlank()));
	}

	@Test
	void buscaLaFilaDeUnaManoInicial() {
		assertThat(TablaBasica.buscar("J", "6", "4").orElseThrow().jugada()).isEqualTo(Jugada.PLANTARSE);
		assertThat(TablaBasica.buscar("2", "3", "K").orElseThrow().jugada()).isEqualTo(Jugada.PEDIR);
		assertThat(TablaBasica.buscar("9", "A", "6").orElseThrow().jugada()).isEqualTo(Jugada.PLANTARSE);
		assertThat(TablaBasica.buscar("3", "3", "7").orElseThrow().jugada()).isEqualTo(Jugada.DIVIDIR);
		assertThat(TablaBasica.buscar("Q", "10", "5").orElseThrow().jugada()).isEqualTo(Jugada.PLANTARSE);
		assertThat(TablaBasica.buscar("A", "Q", "5")).isEmpty();
	}
}
