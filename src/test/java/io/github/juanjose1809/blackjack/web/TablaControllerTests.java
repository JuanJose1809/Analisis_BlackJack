package io.github.juanjose1809.blackjack.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.juanjose1809.blackjack.sesion.SesionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TablaController.class)
class TablaControllerTests {

	@Autowired
	private MockMvc mvc;

	/** Lo usa la revisión de la clave. */
	@MockitoBean
	private SesionService servicio;

	@Test
	void entregaReglasYTabla() throws Exception {
		mvc.perform(get("/api/tabla"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reglas.mazos").value(8))
				.andExpect(jsonPath("$.crupier.length()").value(10))
				.andExpect(jsonPath("$.filas[1].mano").value("9"))
				.andExpect(jsonPath("$.filas[1].casillas[1].jugada").value("DOBLAR"));
	}
}
