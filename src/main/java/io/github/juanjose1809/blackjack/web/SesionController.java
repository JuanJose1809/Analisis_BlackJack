package io.github.juanjose1809.blackjack.web;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import io.github.juanjose1809.blackjack.sesion.Desenlace;
import io.github.juanjose1809.blackjack.sesion.Destino;
import io.github.juanjose1809.blackjack.sesion.EjemploService;
import io.github.juanjose1809.blackjack.sesion.Kelly;
import io.github.juanjose1809.blackjack.sesion.Modo;
import io.github.juanjose1809.blackjack.sesion.Palo;
import io.github.juanjose1809.blackjack.sesion.ReglaIncumplidaException;
import io.github.juanjose1809.blackjack.sesion.Resumen;
import io.github.juanjose1809.blackjack.sesion.ResumenService;
import io.github.juanjose1809.blackjack.sesion.SesionService;
import io.github.juanjose1809.blackjack.sesion.Vistas.AccionesVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.CobrarVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.JugadorVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.MesaVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.SesionVista;
import io.github.juanjose1809.blackjack.sesion.Vistas.VentajaVista;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class SesionController {

	record JugadorNuevo(@NotBlank(message = "Escribe un apodo.") @Size(max = 40, message = "El apodo es muy largo.") String apodo,
			boolean aceptaDinero) {
	}

	record ParticipanteNuevo(@NotNull Long jugadorId,
			@PositiveOrZero(message = "El saldo no puede ser negativo.") @Digits(integer = 12, fraction = 2, message = "Saldo no válido.") BigDecimal saldoInicial,
			@Positive(message = "El límite debe ser mayor que cero.") @Digits(integer = 12, fraction = 2, message = "Límite no válido.") BigDecimal limitePerdida) {
	}

	record SesionNueva(@NotNull(message = "Elige el modo.") Modo modo,
			@NotNull(message = "Falta la apuesta mínima.") @Positive(message = "La apuesta mínima debe ser mayor que cero.") @Digits(integer = 12, fraction = 2, message = "Apuesta mínima no válida.") BigDecimal apuestaMinima,
			boolean zapatoEmpezado,
			@NotEmpty(message = "Agrega al menos un jugador.") List<@Valid ParticipanteNuevo> participantes) {
	}

	record Apuesta(@NotNull Long participanteId,
			@Positive(message = "La apuesta debe ser mayor que cero.") @Digits(integer = 12, fraction = 2, message = "Apuesta no válida.") BigDecimal apuesta) {
	}

	/** Puede ir vacía: mirando una mesa, a veces solo se anotan cartas. */
	record RondaNueva(@NotNull List<@Valid Apuesta> apuestas) {
	}

	record CartaNueva(@NotNull Destino destino, Long manoId,
			@NotNull @Pattern(regexp = "A|[2-9]|10|J|Q|K", message = "Esa carta no existe.") String figura, Palo palo) {
	}

	record AccionNueva(@NotNull SesionService.Accion.Tipo tipo, Destino destino, Long manoId,
			@Pattern(regexp = "A|[2-9]|10|J|Q|K", message = "Esa carta no existe.") String figura, Palo palo, Jugada jugada) {
	}

	record Acciones(@NotEmpty @Size(max = 50) List<@Valid AccionNueva> acciones) {
	}

	record DecisionNueva(@NotNull Jugada jugada) {
	}

	record FinDeRonda(@NotNull Map<Long, Desenlace> desenlaces) {
	}

	private final Semaphore calculando = new Semaphore(1);
	private final boolean calcularVentaja;
	private final SesionService servicio;
	private final ResumenService resumenes;
	private final EjemploService ejemplos;

	SesionController(SesionService servicio, ResumenService resumenes, EjemploService ejemplos,
			@Value("${app.calcular-ventaja}") boolean calcularVentaja) {
		this.calcularVentaja = calcularVentaja;
		this.servicio = servicio;
		this.resumenes = resumenes;
		this.ejemplos = ejemplos;
	}

	@GetMapping("/jugadores")
	List<JugadorVista> jugadores() {
		return servicio.listarJugadores();
	}

	@PostMapping("/jugadores")
	JugadorVista crearJugador(@Valid @RequestBody JugadorNuevo nuevo) {
		return servicio.crearJugador(nuevo.apodo(), nuevo.aceptaDinero());
	}

	@GetMapping("/sesiones")
	List<SesionVista> sesiones() {
		return servicio.listarSesiones();
	}

	@PostMapping("/sesiones")
	MesaVista crearSesion(@Valid @RequestBody SesionNueva nueva) {
		return servicio.crearSesion(nueva.modo(), nueva.apuestaMinima(), nueva.zapatoEmpezado(), nueva.participantes().stream()
				.map(p -> new SesionService.NuevoParticipante(p.jugadorId(), p.saldoInicial(), p.limitePerdida()))
				.toList());
	}

	@Publico
	@PostMapping("/demo")
	MesaVista crearDemo() {
		return servicio.crearDemo();
	}

	@Publico(soloDemo = true)
	@GetMapping("/sesiones/{id}")
	MesaVista mesa(@PathVariable long id) {
		return servicio.verMesa(id);
	}

	@Publico(soloDemo = true)
	@GetMapping("/sesiones/{id}/resumen")
	List<Resumen> resumen(@PathVariable long id) {
		return resumenes.resumir(id);
	}

	/** Id de la partida de ejemplo, ya jugada. */
	@Publico
	@PostMapping("/ejemplo")
	Map<String, Long> ejemplo() {
		return Map.of("sesion", ejemplos.abrir());
	}

	@Publico(soloDemo = true)
	@GetMapping("/sesiones/{id}/ventaja")
	VentajaVista ventaja(@PathVariable long id) {
		if (!calcularVentaja) {
			throw new ReglaIncumplidaException("Este cálculo pide más procesador del que tiene la versión publicada. Úsalo en la app de tu computador.");
		}
		// Ocupa el procesador varios segundos: de a uno, para que la app siga respondiendo.
		if (!calculando.tryAcquire()) {
			throw new ReglaIncumplidaException("Hay otro cálculo en curso. Intenta en unos segundos.");
		}
		try {
			return servicio.ventaja(id);
		}
		finally {
			calculando.release();
		}
	}

	@Publico(soloDemo = true)
	@GetMapping("/sesiones/{id}/manos/{manoId}/cobrar")
	CobrarVista cobrar(@PathVariable long id, @PathVariable long manoId, @RequestParam BigDecimal ofrecido) {
		return servicio.evaluarCobrar(id, manoId, ofrecido);
	}

	@Publico
	@GetMapping("/apuesta")
	Kelly.Sugerencia apuesta(@RequestParam BigDecimal ventaja, @RequestParam BigDecimal saldo, @RequestParam BigDecimal minima) {
		return Kelly.sugerir(ventaja.movePointLeft(2), saldo, minima);
	}

	@Publico(soloDemo = true)
	@PostMapping("/sesiones/{id}/terminar")
	MesaVista terminarSesion(@PathVariable long id) {
		return servicio.terminarSesion(id);
	}

	@Publico(soloDemo = true)
	@PostMapping("/sesiones/{id}/zapatos")
	MesaVista cambiarZapato(@PathVariable long id) {
		return servicio.cambiarZapato(id);
	}

	@Publico(soloDemo = true)
	@PostMapping("/sesiones/{id}/rondas")
	MesaVista abrirRonda(@PathVariable long id, @Valid @RequestBody RondaNueva nueva) {
		Map<Long, BigDecimal> apuestas = new HashMap<>();
		nueva.apuestas().forEach(a -> apuestas.put(a.participanteId(), a.apuesta()));
		return servicio.abrirRonda(id, apuestas);
	}

	@Publico(soloDemo = true)
	@PostMapping("/sesiones/{id}/rondas/terminar")
	MesaVista terminarRonda(@PathVariable long id, @Valid @RequestBody FinDeRonda fin) {
		return servicio.terminarRonda(id, fin.desenlaces());
	}

	/** Lo usa la mesa: junta lo que se tocó mientras llegaba la respuesta anterior. */
	@Publico(soloDemo = true)
	@PostMapping("/sesiones/{id}/acciones")
	AccionesVista hacer(@PathVariable long id, @Valid @RequestBody Acciones pedido) {
		return servicio.hacer(id, pedido.acciones().stream()
				.map(a -> new SesionService.Accion(a.tipo(), a.destino(), a.manoId(), a.figura(), a.palo(), a.jugada())).toList());
	}

	@Publico(soloDemo = true)
	@PostMapping("/sesiones/{id}/cartas")
	MesaVista agregarCarta(@PathVariable long id, @Valid @RequestBody CartaNueva carta) {
		return servicio.agregarCarta(id, carta.destino(), carta.manoId(), carta.figura(), carta.palo());
	}

	@Publico(soloDemo = true)
	@DeleteMapping("/sesiones/{id}/cartas/ultima")
	MesaVista deshacerCarta(@PathVariable long id) {
		return servicio.deshacerCarta(id);
	}

	@Publico(soloDemo = true)
	@PostMapping("/sesiones/{id}/manos/{manoId}/decisiones")
	MesaVista decidir(@PathVariable long id, @PathVariable long manoId, @Valid @RequestBody DecisionNueva decision) {
		return servicio.decidir(id, manoId, decision.jugada());
	}

	@Publico(soloDemo = true)
	@DeleteMapping("/sesiones/{id}/manos/{manoId}/decisiones/ultima")
	MesaVista deshacerDecision(@PathVariable long id, @PathVariable long manoId) {
		return servicio.deshacerDecision(id, manoId);
	}
}
