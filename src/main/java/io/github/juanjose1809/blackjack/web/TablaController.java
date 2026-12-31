package io.github.juanjose1809.blackjack.web;

import io.github.juanjose1809.blackjack.mesa.ReglasMesa;
import io.github.juanjose1809.blackjack.mesa.TablaBasica;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TablaController {

	record TablaDto(ReglasMesa reglas, List<String> crupier, List<TablaBasica.Fila> filas) {
	}

	@Publico
	@GetMapping("/api/tabla")
	TablaDto tabla() {
		return new TablaDto(ReglasMesa.RUSHBET, TablaBasica.CRUPIER, TablaBasica.FILAS);
	}
}
