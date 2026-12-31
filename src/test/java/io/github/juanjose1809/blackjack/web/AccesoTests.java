package io.github.juanjose1809.blackjack.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Qué se puede hacer sin clave cuando la app está publicada. */
@SpringBootTest(properties = "app.clave=" + AccesoTests.CLAVE)
@AutoConfigureMockMvc
@Transactional
@Tag("base-datos")
class AccesoTests {

	static final String CLAVE = "clave-de-prueba-123";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private EntityManager em;

	@Autowired
	private JdbcTemplate jdbc;

	private String cuerpo(MockHttpServletRequestBuilder peticion) throws Exception {
		return mvc.perform(peticion).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}

	private static MockHttpServletRequestBuilder enviar(String ruta, String json) {
		return post("/api/" + ruta).contentType(MediaType.APPLICATION_JSON).content(json);
	}

	private long sesionReal() throws Exception {
		int jugador = JsonPath.read(cuerpo(enviar("jugadores", "{\"apodo\":\"prueba-acceso\",\"aceptaDinero\":true}").header("X-Clave", CLAVE)), "$.id");
		int sesion = JsonPath.read(cuerpo(enviar("sesiones", """
				{"modo":"REAL","apuestaMinima":10000,"zapatoEmpezado":false,"participantes":[{"jugadorId":%d,"saldoInicial":50000}]}""".formatted(jugador))
				.header("X-Clave", CLAVE)), "$.sesion.id");
		return sesion;
	}

	@Test
	void loPrivadoPideClave() throws Exception {
		long real = sesionReal();
		for (String ruta : new String[] { "jugadores", "sesiones", "sesiones/" + real, "sesiones/" + real + "/resumen",
				"sesiones/" + real + "/ventaja", "sesiones/999999999", "sesiones/abc", "sesiones/" + real + "/manos/1/cobrar?ofrecido=1" }) {
			mvc.perform(get("/api/" + ruta)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.mensaje").exists());
			mvc.perform(get("/api/" + ruta).header("X-Clave", "otra-clave-cualquiera")).andExpect(status().isUnauthorized());
		}
		for (String ruta : new String[] { "terminar", "zapatos", "rondas", "rondas/terminar", "acciones", "cartas", "manos/1/decisiones" }) {
			mvc.perform(enviar("sesiones/" + real + "/" + ruta, "{}")).andExpect(status().isUnauthorized());
		}
		mvc.perform(enviar("sesiones", "{}")).andExpect(status().isUnauthorized());
		mvc.perform(enviar("jugadores", "{}")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/sesiones/" + real).header("X-Clave", CLAVE)).andExpect(status().isOk());
	}

	@Test
	void laTablaYLaDemoSonPublicas() throws Exception {
		mvc.perform(get("/api/tabla")).andExpect(status().isOk());
		mvc.perform(get("/api/apuesta?ventaja=1&saldo=1&minima=1")).andExpect(status().isOk());
		String demo = cuerpo(post("/api/demo"));
		int sesion = JsonPath.read(demo, "$.sesion.id");
		int participante = JsonPath.read(demo, "$.sesion.participantes[0].id");
		cuerpo(enviar("sesiones/" + sesion + "/rondas", "{\"apuestas\":[{\"participanteId\":%d,\"apuesta\":10000}]}".formatted(participante)));
		cuerpo(enviar("sesiones/" + sesion + "/cartas", "{\"destino\":\"CRUPIER\",\"figura\":\"6\"}"));
	}

	@Test
	void desdeUnaDemoNoSeTocaLaManoDeUnaSesionReal() throws Exception {
		long real = sesionReal();
		long participante = jdbc.queryForObject("select id from participante where sesion_id = ?", Long.class, real);
		int mano = JsonPath.read(cuerpo(enviar("sesiones/" + real + "/rondas", "{\"apuestas\":[{\"participanteId\":%d,\"apuesta\":10000}]}"
				.formatted(participante)).header("X-Clave", CLAVE)), "$.ronda.manos[0].id");
		int demo = JsonPath.read(cuerpo(post("/api/demo")), "$.sesion.id");
		mvc.perform(enviar("sesiones/" + demo + "/rondas", "{\"apuestas\":[{\"participanteId\":%d,\"apuesta\":10000}]}".formatted(participante)))
				.andExpect(status().isConflict());
		cuerpo(enviar("sesiones/" + demo + "/rondas", "{\"apuestas\":[]}"));
		mvc.perform(enviar("sesiones/" + demo + "/cartas", "{\"destino\":\"MANO\",\"manoId\":%d,\"figura\":\"6\"}".formatted(mano)))
				.andExpect(status().isConflict());
		mvc.perform(enviar("sesiones/" + demo + "/manos/" + mano + "/decisiones", "{\"jugada\":\"PEDIR\"}")).andExpect(status().isConflict());
	}

	@Test
	void lasDemosNoLlenanLaBaseNiBorranLasReales() throws Exception {
		long real = sesionReal();
		int ejemplo = JsonPath.read(cuerpo(post("/api/ejemplo")), "$.sesion");
		int primera = JsonPath.read(cuerpo(post("/api/demo")), "$.sesion.id");
		em.flush();
		jdbc.update("insert into sesion (modo, apuesta_minima) select 'DEMO', 10000 from generate_series(1, 300)");
		cuerpo(post("/api/demo"));
		em.flush();
		em.clear();
		assertEquals(200, jdbc.queryForObject("select count(*) from sesion where modo = 'DEMO' and id <> ?", Integer.class, ejemplo));
		assertEquals(2, jdbc.queryForObject("select count(*) from sesion where id in (?, ?)", Integer.class, real, ejemplo));
		mvc.perform(get("/api/sesiones/" + primera)).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/sesiones/" + ejemplo + "/resumen")).andExpect(status().isOk());
		mvc.perform(get("/api/sesiones").header("X-Clave", CLAVE)).andExpect(jsonPath("$[?(@.modo == 'DEMO')]").isEmpty());
		mvc.perform(get("/api/jugadores").header("X-Clave", CLAVE)).andExpect(jsonPath("$[?(@.apodo == 'Demo')]").isEmpty());
	}

	@Test
	void unaDemoTieneTopeDeCartas() throws Exception {
		int demo = JsonPath.read(cuerpo(post("/api/demo")), "$.sesion.id");
		cuerpo(enviar("sesiones/" + demo + "/rondas", "{\"apuestas\":[]}"));
		em.flush();
		jdbc.update("""
				insert into carta (zapato_id, ronda_id, orden, destino, figura)
				select r.zapato_id, r.id, n, 'OTRO', (2 + n % 8)::text from ronda r join zapato z on z.id = r.zapato_id, generate_series(1, 600) n
				where z.sesion_id = ?""", demo);
		mvc.perform(enviar("sesiones/" + demo + "/cartas", "{\"destino\":\"OTRO\",\"figura\":\"5\"}")).andExpect(status().isConflict());
	}

	@Test
	void sinClaveConfiguradaSoloRespondeAEsteEquipo() throws Exception {
		Acceso sinClave = new Acceso("", null);
		MockMvc local = MockMvcBuilders.standaloneSetup(new Privado())
				.setControllerAdvice(new Errores()).addInterceptors(sinClave).build();
		local.perform(get("/privado")).andExpect(status().isOk());
		local.perform(get("/privado").with(p -> {
			p.setRemoteAddr("10.0.0.7");
			return p;
		})).andExpect(status().isUnauthorized());
		local.perform(get("/privado").header("X-Forwarded-For", "8.8.8.8")).andExpect(status().isUnauthorized());
		assertThrows(IllegalStateException.class, () -> new Acceso("corta", null));
	}

	@RestController
	static class Privado {

		@GetMapping("/privado")
		String ver() {
			return "ok";
		}
	}
}
