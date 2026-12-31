package io.github.juanjose1809.blackjack.web;

import static org.hamcrest.Matchers.closeTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Recorre la API como lo hace la pantalla. Cada prueba se deshace al terminar. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Tag("base-datos")
class SesionApiTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private EntityManager em;

	private String mesa;

	private ResultActions pedir(String ruta, String cuerpo) throws Exception {
		olvidar();
		return mvc.perform(post("/api/" + ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
	}

	private ResultActions borrar(String ruta) throws Exception {
		olvidar();
		return mvc.perform(delete("/api/" + mesa + ruta));
	}

	/** Cada petición lee de la base, como en la app real, y no los objetos de la petición anterior. */
	private void olvidar() {
		em.flush();
		em.clear();
	}

	private ResultActions enMesa(String ruta, String cuerpo) throws Exception {
		return pedir(mesa + ruta, cuerpo);
	}

	private static long id(ResultActions respuesta, String ruta) throws Exception {
		return ((Number) JsonPath.read(respuesta.andReturn().getResponse().getContentAsString(), ruta)).longValue();
	}

	private long jugador(String apodo, boolean acepta) throws Exception {
		return id(pedir("jugadores", "{\"apodo\":\"%s\",\"aceptaDinero\":%s}".formatted(apodo, acepta)).andExpect(status().isOk()), "$.id");
	}

	/** Abre sesión y ronda con apuesta de 10000. Devuelve la mano. */
	private long empezar(String modo, String limite) throws Exception {
		long jugador = jugador("prueba-api", true);
		ResultActions sesion = pedir("sesiones", """
				{"modo":"%s","apuestaMinima":10000,"zapatoEmpezado":false,
				 "participantes":[{"jugadorId":%d,"saldoInicial":100000,"limitePerdida":%s}]}""".formatted(modo, jugador, limite))
				.andExpect(status().isOk());
		mesa = "sesiones/" + id(sesion, "$.sesion.id") + "/";
		return ronda(id(sesion, "$.sesion.participantes[0].id"));
	}

	private long ronda(long participante) throws Exception {
		return id(enMesa("rondas", "{\"apuestas\":[{\"participanteId\":%d,\"apuesta\":10000}]}".formatted(participante))
				.andExpect(status().isOk()), "$.ronda.manos[0].id");
	}

	private ResultActions carta(Long mano, String figura) throws Exception {
		return enMesa("cartas", "{\"destino\":\"%s\",\"manoId\":%s,\"figura\":\"%s\",\"palo\":\"TREBOL\"}"
				.formatted(mano == null ? "CRUPIER" : "MANO", mano, figura));
	}

	private ResultActions decidir(long mano, String jugada) throws Exception {
		return enMesa("manos/" + mano + "/decisiones", "{\"jugada\":\"" + jugada + "\"}");
	}

	private ResultActions terminar(String desenlaces) throws Exception {
		return enMesa("rondas/terminar", "{\"desenlaces\":{" + desenlaces + "}}");
	}

	@Test
	void conDineroRealElAnalisisSaleSoloAlTerminar() throws Exception {
		long mano = empezar("REAL", "null");
		carta(null, "6");
		carta(mano, "5");
		carta(mano, "6").andExpect(jsonPath("$.ronda.analisisOculto").value(true))
				.andExpect(jsonPath("$.ronda.manos[0].tabla").isEmpty());
		decidir(mano, "PLANTARSE").andExpect(jsonPath("$.ronda.manos[0].tabla").isEmpty())
				.andExpect(jsonPath("$.ronda.manos[0].calculo").isEmpty())
				.andExpect(jsonPath("$.ronda.manos[0].decisiones[0].jugada").value("PLANTARSE"))
				.andExpect(jsonPath("$.ronda.manos[0].decisiones[0].optima").isEmpty());

		mvc.perform(get("/api/" + mesa + "manos/" + mano + "/cobrar?ofrecido=5000")).andExpect(status().isConflict());

		terminar("\"%d\":\"PIERDE\"".formatted(mano)).andExpect(status().isOk())
				.andExpect(jsonPath("$.ronda.manos[0].decisiones[0].optima").value("DOBLAR"))
				.andExpect(jsonPath("$.ronda.manos[0].decisiones[0].costo").value(8304))
				.andExpect(jsonPath("$.ronda.analisisOculto").value(false))
				.andExpect(jsonPath("$.ronda.manos[0].tabla.jugada").value("DOBLAR"));
	}

	@Test
	void doblarDuplicaLoApostadoYElSaldoCuadra() throws Exception {
		long mano = empezar("OBSERVACION", "25000");
		carta(null, "6");
		carta(mano, "5");
		carta(mano, "6").andExpect(jsonPath("$.ronda.manos[0].tabla.jugada").value("DOBLAR"));
		carta(mano, "2").andExpect(status().isConflict());
		decidir(mano, "DOBLAR").andExpect(status().isOk());
		terminar("\"%d\":\"PIERDE\"".formatted(mano)).andExpect(status().isConflict());
		carta(mano, "2").andExpect(status().isOk());

		terminar("\"%d\":\"PIERDE\"".formatted(mano)).andExpect(status().isOk())
				.andExpect(jsonPath("$.sesion.participantes[0].apostado").value(20000))
				.andExpect(jsonPath("$.sesion.participantes[0].neto").value(-20000))
				.andExpect(jsonPath("$.sesion.participantes[0].saldoActual").value(80000))
				.andExpect(jsonPath("$.sesion.participantes[0].avisoLimite").value(80));
		olvidar();
		mvc.perform(get("/api/" + mesa + "resumen")).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].neto").value(-20000))
				.andExpect(jsonPath("$[0].apuestaInicial").value(10000));
	}

	@Test
	void blackjackPagaTresADos() throws Exception {
		long mano = empezar("DEMO", "null");
		carta(null, "9");
		carta(mano, "A");
		carta(mano, "K").andExpect(jsonPath("$.ronda.manos[0].tabla").isEmpty());
		decidir(mano, "DOBLAR").andExpect(status().isConflict());
		terminar("\"%d\":\"BLACKJACK\"".formatted(mano)).andExpect(jsonPath("$.ronda.manos[0].resultado").value(15000));
	}

	@Test
	void dividirCreaDosManosYSePuedeDeshacer() throws Exception {
		long mano = empezar("DEMO", "null");
		carta(null, "6");
		carta(mano, "A");
		carta(mano, "A");
		decidir(mano, "DIVIDIR").andExpect(status().isOk()).andExpect(jsonPath("$.ronda.manos.length()").value(2))
				.andExpect(jsonPath("$.ronda.manos[0].tabla.jugada").value("DIVIDIR"));
		borrar("manos/" + mano + "/decisiones/ultima").andExpect(status().isOk())
				.andExpect(jsonPath("$.ronda.manos.length()").value(1))
				.andExpect(jsonPath("$.ronda.manos[0].cartas.length()").value(2));

		long otra = id(decidir(mano, "DIVIDIR"), "$.ronda.manos[1].id");
		carta(mano, "5").andExpect(status().isOk());
		carta(otra, "K").andExpect(status().isOk());
		decidir(mano, "PEDIR").andExpect(status().isConflict());
		decidir(mano, "DOBLAR").andExpect(status().isConflict());
		terminar("\"%d\":\"GANA\",\"%d\":\"BLACKJACK\"".formatted(mano, otra)).andExpect(status().isConflict());
		terminar("\"%d\":\"GANA\",\"%d\":\"GANA\"".formatted(mano, otra)).andExpect(status().isOk())
				.andExpect(jsonPath("$.sesion.participantes[0].neto").value(20000));
	}

	@Test
	void deshacerCartaQuitaLaUltima() throws Exception {
		long mano = empezar("DEMO", "null");
		carta(null, "6");
		carta(mano, "5");
		borrar("cartas/ultima").andExpect(status().isOk())
				.andExpect(jsonPath("$.ronda.manos[0].cartas.length()").value(0))
				.andExpect(jsonPath("$.zapato.cartasVistas").value(1));
	}

	@Test
	void laNovenaCartaExactaSubeElMinimoDeMazos() throws Exception {
		empezar("OBSERVACION", "null");
		for (int i = 0; i < 8; i++) {
			carta(null, "6").andExpect(jsonPath("$.zapato.mazosMinimos").value(8));
		}
		carta(null, "6").andExpect(jsonPath("$.zapato.mazosMinimos").value(9));
	}

	@Test
	void barajarEmpiezaZapatoYConDosEstimaElCorte() throws Exception {
		long mano = empezar("OBSERVACION", "null");
		enMesa("zapatos", "").andExpect(status().isConflict());
		for (int vuelta = 0; vuelta < 2; vuelta++) {
			carta(null, "6");
			carta(mano, "10");
			carta(mano, "9");
			ResultActions fin = terminar("\"%d\":\"GANA\"".formatted(mano)).andExpect(status().isOk());
			enMesa("zapatos", "").andExpect(status().isOk()).andExpect(jsonPath("$.zapato.cartasVistas").value(0));
			mano = ronda(id(fin, "$.sesion.participantes[0].id"));
		}
		olvidar();
		mvc.perform(get("/api/" + mesa.substring(0, mesa.length() - 1))).andExpect(jsonPath("$.zapato.numero").value(3))
				.andExpect(jsonPath("$.zapato.corteEstimado").value(3));
	}

	@Test
	void sinAceptacionNoSeGuardaDinero() throws Exception {
		long jugador = jugador("prueba-sin-dinero", false);
		pedir("sesiones", """
				{"modo":"REAL","apuestaMinima":10000,"zapatoEmpezado":true,"participantes":[{"jugadorId":%d,"saldoInicial":5000}]}"""
				.formatted(jugador)).andExpect(status().isConflict());
	}

	@Test
	void losDatosMalosExplicanElProblema() throws Exception {
		pedir("jugadores", "{\"apodo\":\" \",\"aceptaDinero\":false}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.mensaje").value("Escribe un apodo."));
		pedir("sesiones", "{\"modo\":\"OTRO\"}").andExpect(status().isBadRequest());
	}

	@Test
	void laApuestaSugeridaRecibeLaVentajaEnPorcentaje() throws Exception {
		mvc.perform(get("/api/apuesta?ventaja=1&saldo=200000&minima=10000")).andExpect(status().isOk())
				.andExpect(jsonPath("$.apostar").value(false)).andExpect(jsonPath("$.apuesta").value(1538));
		mvc.perform(get("/api/apuesta?ventaja=x&saldo=1&minima=1")).andExpect(status().isBadRequest());
	}

	@Test
	void muestraElCalculoYEvaluaCobrar() throws Exception {
		long mano = empezar("DEMO", "null");
		carta(null, "10");
		carta(mano, "10");
		carta(mano, "6").andExpect(jsonPath("$.ronda.manos[0].calculo.mejor").value("PEDIR"))
				.andExpect(jsonPath("$.ronda.manos[0].calculo.opciones[0].ve").value(closeTo(-0.572, 0.001), Double.class))
				.andExpect(jsonPath("$.ronda.manos[0].calculo.opciones[1].ve").value(closeTo(-0.576, 0.001), Double.class));
		mvc.perform(get("/api/" + mesa + "manos/" + mano + "/cobrar?ofrecido=4000")).andExpect(jsonPath("$.conviene").value(false));
		mvc.perform(get("/api/" + mesa + "manos/" + mano + "/cobrar?ofrecido=5000")).andExpect(jsonPath("$.conviene").value(true));
	}

	@Test
	void sinCartaDelCrupierNoSePuedeDecidir() throws Exception {
		long mano = empezar("DEMO", "null");
		carta(mano, "10");
		carta(mano, "6").andExpect(status().isOk());
		decidir(mano, "PEDIR").andExpect(status().isConflict());
	}

	@Test
	void laPartidaDeEjemploSeCreaUnaVezYTieneCuatroErrores() throws Exception {
		long sesion = id(pedir("ejemplo", "").andExpect(status().isOk()), "$.sesion");
		pedir("ejemplo", "").andExpect(jsonPath("$.sesion").value(sesion));
		olvidar();
		mvc.perform(get("/api/sesiones/" + sesion + "/resumen")).andExpect(jsonPath("$[0].rondas").value(12))
				.andExpect(jsonPath("$[0].errores").value(4))
				.andExpect(jsonPath("$[0].neto").value(20000));
	}

	@Test
	void elResultadoDebeCoincidirConLasCartas() throws Exception {
		long mano = empezar("DEMO", "null");
		carta(null, "10");
		carta(mano, "10");
		carta(mano, "6");
		decidir(mano, "PEDIR");
		carta(mano, "K").andExpect(jsonPath("$.ronda.manos[0].deducido").value("PIERDE"));
		terminar("\"%d\":\"GANA\"".formatted(mano)).andExpect(status().isConflict());
		terminar("\"%d\":\"PIERDE\"".formatted(mano)).andExpect(status().isOk());
	}

	@Test
	void elBlackjackDelCrupierLeGanaAUnVeintiuno() throws Exception {
		long mano = empezar("DEMO", "null");
		carta(null, "A");
		carta(mano, "9");
		carta(mano, "2");
		decidir(mano, "PEDIR");
		carta(mano, "10").andExpect(jsonPath("$.ronda.manos[0].deducido").isEmpty());
		carta(null, "K").andExpect(jsonPath("$.ronda.manos[0].deducido").value("PIERDE"));
	}

	@Test
	void unBlackjackPropioGanaOEmpata() throws Exception {
		long mano = empezar("DEMO", "null");
		carta(null, "10");
		carta(mano, "A");
		carta(mano, "K").andExpect(jsonPath("$.ronda.manos[0].deducido").isEmpty());
		terminar("\"%d\":\"GANA\"".formatted(mano)).andExpect(status().isConflict());
		terminar("\"%d\":\"PIERDE\"".formatted(mano)).andExpect(status().isConflict());
		carta(null, "A").andExpect(jsonPath("$.ronda.manos[0].deducido").value("EMPATA"));
		terminar("\"%d\":\"EMPATA\"".formatted(mano)).andExpect(status().isOk());
	}

	@Test
	void laCartaDelCrupierNoSeCambiaDespuesDeDecidir() throws Exception {
		long mano = empezar("DEMO", "null");
		carta(mano, "10");
		carta(mano, "8");
		carta(null, "6");
		decidir(mano, "PLANTARSE").andExpect(status().isOk());
		borrar("cartas/ultima").andExpect(status().isConflict());
	}

	@Test
	void noSeDecideCuandoElCrupierYaDestapo() throws Exception {
		long mano = empezar("DEMO", "null");
		carta(null, "6");
		carta(mano, "10");
		carta(mano, "2");
		carta(null, "K").andExpect(jsonPath("$.ronda.manos[0].calculo").isEmpty());
		decidir(mano, "PLANTARSE").andExpect(status().isConflict());
	}

	@Test
	void losNumerosEnormesSeRechazan() throws Exception {
		for (String datos : new String[] { "ventaja=1&saldo=1e999999999&minima=1", "ventaja=1e-999999999&saldo=1&minima=1",
				"ventaja=1&saldo=1&minima=1e999999999" }) {
			mvc.perform(get("/api/apuesta?" + datos)).andExpect(status().isConflict());
		}
	}

	@Test
	void unaCartaRepetidaDeMasNoTumbaElCalculo() throws Exception {
		empezar("OBSERVACION", "null");
		for (int i = 0; i < 15; i++) {
			carta(null, "6").andExpect(status().isOk());
		}
		carta(null, "6").andExpect(status().isConflict());
	}

	@Test
	void variasAccionesVanEnUnSoloEnvioYSeDetienenEnElPrimerError() throws Exception {
		long mano = empezar("DEMO", "null");
		String carta = "{\"tipo\":\"CARTA\",\"destino\":\"%s\",\"manoId\":%s,\"figura\":\"%s\"}";
		String acciones = String.join(",", carta.formatted("CRUPIER", "null", "6"), carta.formatted("MANO", mano, "8"),
				carta.formatted("MANO", mano, "3"), "{\"tipo\":\"DESHACER_CARTA\"}", carta.formatted("MANO", mano, "8"),
				"{\"tipo\":\"JUGADA\",\"manoId\":%d,\"jugada\":\"PEDIR\"}".formatted(mano),
				"{\"tipo\":\"DESHACER_JUGADA\",\"manoId\":%d}".formatted(mano),
				"{\"tipo\":\"JUGADA\",\"manoId\":%d,\"jugada\":\"DIVIDIR\"}".formatted(mano));
		enMesa("acciones", "{\"acciones\":[" + acciones + "]}").andExpect(status().isOk()).andExpect(jsonPath("$.error").isEmpty())
				.andExpect(jsonPath("$.mesa.ronda.manos.length()").value(2)).andExpect(jsonPath("$.mesa.zapato.cartasVistas").value(3));

		enMesa("acciones", "{\"acciones\":[" + carta.formatted("MANO", mano, "9") + "," + carta.formatted("MANO", mano, "2") + ","
				+ carta.formatted("OTRO", "null", "5") + "]}").andExpect(status().isOk())
				.andExpect(jsonPath("$.error").value("Registra primero la jugada (pedir o doblar)."));
		olvidar();
		mvc.perform(get("/api/" + mesa.substring(0, mesa.length() - 1)))
				.andExpect(jsonPath("$.ronda.manos[0].cartas.length()").value(2)).andExpect(jsonPath("$.ronda.otros.length()").value(0));
	}
}
