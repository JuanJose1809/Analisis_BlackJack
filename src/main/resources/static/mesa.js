import { MODOS, NOMBRES, api, dinero, el, intentar, resumenJugador } from "./comun.js";

const FIGURAS = ["A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"];
const PALOS = { TREBOL: "♣", DIAMANTE: "♦", CORAZON: "♥", PICA: "♠" };
const DESENLACES = { GANA: "Ganó", PIERDE: "Perdió", EMPATA: "Empató", BLACKJACK: "Ganó con blackjack" };

const caja = document.querySelector("#mesa");
const id = new URLSearchParams(location.search).get("sesion");
let estado;
let destino = "CRUPIER";
let palo = null;

// Cada toque se pinta enseguida y se guarda por detrás. Mientras queden cosas en la fila manda lo que se ve en
// pantalla; cuando se vacía, manda lo que respondió el servidor.
const LOTE = 40;
let fila = [];
let enviando = false;
const reales = new Map(); // id provisional de una mano -> id de la base
let provisional = 0;
const real = (mano) => reales.get(mano) ?? mano;
const guardando = () => enviando || fila.length > 0;

function encolar(pedido) {
  document.querySelector("#error").hidden = true;
  fila.push(pedido);
  pintar();
  if (!enviando) vaciarFila();
}

async function vaciarFila() {
  enviando = true;
  try {
    let ultimo;
    while (fila.length) {
      ultimo = fila[0].accion ? await enviarAcciones() : await enviarSuelto(fila.shift());
    }
    enviando = false;
    recibir(ultimo);
  } catch (error) {
    fila = [];
    enviando = false;
    await recuperar(error);
  }
}

async function enviarSuelto({ ruta, cuerpo, alLlegar }) {
  const mesa = await api(`sesiones/${id}/${ruta}`, "POST", cuerpo?.());
  alLlegar?.(mesa);
  return mesa;
}

/** Junta las acciones seguidas en un solo envío. Corta después de dividir: falta saber el id de la mano nueva. */
async function enviarAcciones() {
  const lote = [];
  while (fila[0]?.accion && lote.length < LOTE && !lote.at(-1)?.alLlegar) lote.push(fila.shift());
  const { mesa, error } = await api(`sesiones/${id}/acciones`, "POST", { acciones: lote.map(({ accion }) => ({
    ...accion, ...(accion.manoId != null && { manoId: real(accion.manoId) }) })) });
  if (error) throw Object.assign(new Error(error), { mesa });
  lote.at(-1).alLlegar?.(mesa);
  return mesa;
}

function recibir(mesa) {
  estado = mesa;
  destino = real(destino);
  pintar();
}

/** Algo no se guardó: se descarta lo pintado y se muestra lo que hay en el servidor. */
async function recuperar(error) {
  try {
    recibir(error.mesa ?? await api(`sesiones/${id}`));
  } catch {
    estado = null;
    huecos = null;
    caja.replaceChildren(boton("Reintentar", () => intentar(async () => recibir(await api(`sesiones/${id}`)))));
  }
  await intentar(() => { throw error; });
}

addEventListener("beforeunload", (evento) => { if (guardando()) evento.preventDefault(); });

const avisar = (mensaje) => intentar(() => { throw new Error(mensaje); });

// Lo que cambia en pantalla con cada toque

const pedidas = (mano) => mano.decisiones.filter((d) => ["PEDIR", "DOBLAR"].includes(d.jugada)).length;
const termino = (mano) => mano.decisiones.some((d) => ["PLANTARSE", "DOBLAR"].includes(d.jugada));
const leFaltanCartas = (mano) => mano.cartas.length < 2 + pedidas(mano);
const listas = () => [estado.ronda.crupier, estado.ronda.otros, ...estado.ronda.manos.map((m) => m.cartas)];

const valor = (figura) => (["J", "Q", "K"].includes(figura) ? "10" : figura);

function sumar(cartas) {
  const suma = cartas.reduce((total, c) => total + (c.figura === "A" ? 1 : Number(valor(c.figura))), 0);
  return cartas.some((c) => c.figura === "A") && suma <= 11 ? suma + 10 : suma;
}

/** El resultado que muestran las cartas, o null si falta saber algo. El servidor lo revisa con la misma regla. */
function deducir(mano) {
  const { crupier } = estado.ronda;
  if (mano.cartas.length < 2) return null;
  const [suya, casa] = [sumar(mano.cartas), sumar(crupier)];
  const blackjack = !mano.dividida && mano.cartas.length === 2 && suya === 21;
  if (suya > 21) return "PIERDE";
  if (crupier.length < 2 || casa < 17) {
    return blackjack && crupier.length && !["A", "10"].includes(valor(crupier[0].figura)) ? "BLACKJACK" : null;
  }
  const blackjackCasa = crupier.length === 2 && casa === 21;
  if (blackjack || blackjackCasa) return blackjack && blackjackCasa ? "EMPATA" : blackjack ? "BLACKJACK" : "PIERDE";
  return casa > 21 || suya > casa ? "GANA" : suya === casa ? "EMPATA" : "PIERDE";
}

/** Lo calculado ya no vale: llega de nuevo con la respuesta. */
function olvidarCalculo() {
  estado.ronda.manos.forEach((m) => { m.calculo = null; m.deducido = deducir(m); });
}

function ponerCarta(figura) {
  const { ronda, zapato } = estado;
  const mano = ronda.manos.find((m) => m.id === destino);
  if (mano && !leFaltanCartas(mano)) return avisar("Registra primero la jugada (pedir o doblar).");
  const accion = { tipo: "CARTA", destino: mano ? "MANO" : destino, manoId: mano?.id, figura, palo };
  const lista = mano ? mano.cartas : destino === "CRUPIER" ? ronda.crupier : ronda.otros;
  lista.push({ figura, palo, orden: ++zapato.cartasVistas });
  olvidarCalculo();
  // Pasa solo a quien le falta carta: después de la visible del crupier, y cuando una mano ya tiene las suyas.
  if (mano ? !leFaltanCartas(mano) : destino === "CRUPIER" && ronda.crupier.length === 1) {
    destino = (ronda.manos.find(leFaltanCartas) ?? { id: ronda.manos.length && ronda.manos.every(termino) ? "CRUPIER" : destino }).id;
  }
  encolar({ accion });
}

function quitarCarta() {
  const ultima = listas().filter((l) => l.length).sort((a, b) => b.at(-1).orden - a.at(-1).orden)[0];
  if (!ultima) return avisar("No hay cartas para deshacer en esta ronda.");
  ultima.pop();
  estado.zapato.cartasVistas--;
  const mano = estado.ronda.manos.find((m) => m.cartas === ultima);
  destino = mano ? mano.id : ultima === estado.ronda.crupier ? "CRUPIER" : "OTRO";
  olvidarCalculo();
  encolar({ accion: { tipo: "DESHACER_CARTA" } });
}

/** La mano como está ahora. Un botón puede seguir en pantalla desde antes de la última respuesta del servidor. */
const manoActual = (id) => estado.ronda.manos.find((m) => m.id === id);

function jugar(idMano, jugada) {
  const mano = manoActual(idMano);
  if (!estado.ronda.crupier.length) return avisar("Ingresa primero la carta visible del crupier.");
  if (termino(mano)) return avisar("Esa mano ya terminó.");
  if (leFaltanCartas(mano)) return avisar("Ingresa primero las cartas de esa mano.");
  const accion = { tipo: "JUGADA", manoId: mano.id, jugada };
  let alLlegar;
  if (jugada === "DIVIDIR") {
    if (mano.dividida) return avisar("En esta mesa solo se divide una vez.");
    if (mano.decisiones.length || valor(mano.cartas[0].figura) !== valor(mano.cartas[1].figura)) return avisar("Solo se dividen dos cartas iniciales del mismo valor.");
    const { ronda } = estado;
    const nueva = { ...mano, id: `nueva-${++provisional}`, dividida: true, cartas: [mano.cartas.pop()], decisiones: [], tabla: null };
    mano.dividida = true;
    ronda.manos.push(nueva);
    // La mano nueva siempre es la última que creó el servidor.
    alLlegar = (mesa) => reales.set(nueva.id, mesa.ronda.manos.at(-1).id);
  }
  mano.decisiones.push({ jugada });
  olvidarCalculo();
  destino = jugada !== "PLANTARSE" ? mano.id
    : (estado.ronda.manos.find((m) => leFaltanCartas(m)) ?? estado.ronda.manos.find((m) => !termino(m)) ?? { id: "CRUPIER" }).id;
  encolar({ accion, alLlegar });
}

function deshacerJugada(idMano) {
  const mano = manoActual(idMano);
  const { ronda } = estado;
  if (mano.decisiones.at(-1).jugada === "DIVIDIR") {
    const otra = ronda.manos.find((m) => m !== mano && m.participanteId === mano.participanteId);
    if (mano.cartas.length > 1 || otra.cartas.length > 1) return avisar("Deshaz primero las cartas que salieron después de dividir.");
    mano.cartas.push(...otra.cartas);
    mano.dividida = false;
    ronda.manos.splice(ronda.manos.indexOf(otra), 1);
  }
  mano.decisiones.pop();
  destino = mano.id;
  olvidarCalculo();
  encolar({ accion: { tipo: "DESHACER_JUGADA", manoId: mano.id } });
}

function empezarRonda(apuestas) {
  const { sesion, zapato } = estado;
  const manos = apuestas.map(({ participanteId, apuesta }) => ({
    id: `nueva-${++provisional}`, participanteId, apodo: sesion.participantes.find((p) => p.id === participanteId).apodo,
    apuesta, resultado: null, dividida: false, cartas: [], decisiones: [] }));
  estado.ronda = { numero: zapato.cartasVistas ? (estado.ronda?.numero ?? 0) + 1 : 1, terminada: false, analisisOculto: sesion.modo === "REAL",
    crupier: [], otros: [], manos };
  destino = "CRUPIER";
  encolar({ ruta: "rondas", cuerpo: () => ({ apuestas }),
    alLlegar: (mesa) => manos.forEach((m) => reales.set(m.id, mesa.ronda.manos.find((r) => r.participanteId === m.participanteId).id)) });
}

const PAGOS = { GANA: 1, PIERDE: -1, EMPATA: 0, BLACKJACK: 1.5 };

function terminarRonda(resultados) {
  const { ronda } = estado;
  if (ronda.manos.some(leFaltanCartas)) return avisar("Faltan cartas en una mano.");
  ronda.terminada = true;
  ronda.manos.forEach((m) => {
    if (m.apuesta != null) m.resultado = m.apuesta * PAGOS[resultados.get(m.id)] * (m.decisiones.some((d) => d.jugada === "DOBLAR") ? 2 : 1);
  });
  encolar({ ruta: "rondas/terminar", cuerpo: () => ({ desenlaces: Object.fromEntries([...resultados].map(([m, r]) => [real(m), r])) }) });
}

const boton = (texto, onclick, extra = {}) => el("button", { type: "button", onclick, ...extra }, texto);
const abierta = () => estado.ronda && !estado.ronda.terminada;

function cartasDe(cartas) {
  if (!cartas.length) return el("span", { class: "suave" }, "Sin cartas");
  return el("span", { class: "cartas" }, cartas.map((c) => el("span", {
    class: `carta ${["DIAMANTE", "CORAZON"].includes(c.palo) ? "roja" : ""}`,
  }, c.figura + (PALOS[c.palo] ?? ""))));
}

function titulo(mano) {
  const hermanas = estado.ronda.manos.filter((m) => m.participanteId === mano.participanteId);
  return hermanas.length > 1 ? `${mano.apodo}, mano ${hermanas.indexOf(mano) + 1}` : mano.apodo;
}

function pintarMano(mano) {
  const activa = abierta();
  return el("article", { class: "mano" },
    el("h3", {}, titulo(mano), mano.apuesta != null && el("span", { class: "suave" }, ` ${dinero(mano.apuesta)}`)),
    cartasDe(mano.cartas),
    mano.decisiones.length > 0 && el("p", {}, `Jugadas: ${mano.decisiones.map((d) => minuscula(d.jugada)).join(", ")}`),
    mano.resultado != null && el("p", {}, `Resultado: ${mano.resultado === 0 ? "ni gana ni pierde" : `${mano.resultado < 0 ? "pierde" : "gana"} ${dinero(Math.abs(mano.resultado))}`}`),
    activa && el("div", { class: "acciones" },
      Object.entries(NOMBRES).map(([jugada, nombre]) => boton(nombre, () => jugar(mano.id, jugada), { class: "secundario" })),
      mano.decisiones.length > 0 && boton("Deshacer jugada", () => deshacerJugada(mano.id), { class: "enlace" })));
}

const ve = (valor) => `${valor > 0 ? "+" : ""}${valor.toLocaleString("es-CO", { minimumFractionDigits: 3, maximumFractionDigits: 3 })}`;
const minuscula = (jugada) => NOMBRES[jugada].toLowerCase();

/** Evalúa el botón "Cobrar" de la mesa. No registra nada. */
function formCobrar(mano) {
  const salida = el("p", { "aria-live": "polite" });
  return el("details", {}, el("summary", {}, "¿Te ofrecen cobrar?"),
    el("form", { onsubmit: (evento) => {
      evento.preventDefault();
      const ofrecido = new FormData(evento.target).get("ofrecido");
      intentar(async () => {
        const r = await api(`sesiones/${id}/manos/${real(mano.id)}/cobrar?ofrecido=${encodeURIComponent(ofrecido)}`);
        salida.textContent = `${r.conviene ? "Conviene cobrar" : "No conviene cobrar"}: vale ${ve(r.veCobrar)} y la mejor jugada vale ${ve(r.veMejor)}.`;
      });
    } },
    el("label", {}, "Valor ofrecido ", el("input", { name: "ofrecido", type: "number", min: "0", step: "any", required: true })),
    el("button", { class: "secundario" }, "Evaluar"), salida,
    el("p", { class: "suave" }, "Solo si tu mesa lo ofrece. Supone que el valor es el total que recibes.")));
}

function calculoPendiente(mano) {
  const { mejor, opciones } = mano.calculo;
  const deTabla = mano.decisiones.length === 0 && !mano.dividida && mano.tabla;
  const veTabla = deTabla && opciones.find((o) => o.jugada === deTabla.jugada)?.ve;
  return [
    el("p", { class: "mejor" }, "Lo que más conviene: ", el("strong", {}, minuscula(mejor)), "."),
    el("table", { class: "opciones-ve" },
      el("thead", {}, el("tr", {}, el("th", { scope: "col" }, "Jugada"), el("th", { scope: "col" }, "Por peso apostado"))),
      el("tbody", {}, opciones.map((o) => el("tr", {}, el("th", { scope: "row" }, NOMBRES[o.jugada]), el("td", {}, ve(o.ve)))))),
    deTabla && deTabla.jugada !== mejor && el("p", { class: "aviso" },
      `La tabla dice ${minuscula(deTabla.jugada)}, pero con las cartas que ya salieron conviene ${minuscula(mejor)}. La diferencia es ${ve(opciones[0].ve - veTabla)} por peso.`),
    deTabla && deTabla.jugada === mejor && el("p", { class: "suave" }, `Coincide con la tabla. ${deTabla.motivo}`),
    mano.apuesta != null && formCobrar(mano),
  ];
}

function decisionHecha(d) {
  if (d.optima == null) return el("li", {}, `${NOMBRES[d.jugada]}: sin cálculo.`);
  if (d.jugada === d.optima) return el("li", {}, `${NOMBRES[d.jugada]}: era lo mejor (${ve(d.veJugada)}).`);
  return el("li", {}, `${NOMBRES[d.jugada]} (${ve(d.veJugada)}): convenía ${minuscula(d.optima)} (${ve(d.veOptimo)}).`,
    d.costo != null && el("strong", {}, ` El error cuesta ${dinero(d.costo)} en promedio.`));
}

function analisis(mano) {
  let espera = null;
  const completa = estado.ronda.crupier.length > 0 && mano.cartas.length >= 2;
  if (guardando() && completa) espera = "Calculando.";
  else if (!mano.calculo && !mano.decisiones.length) {
    const valores = mano.cartas.map((c) => valor(c.figura));
    espera = !completa ? "Faltan la carta del crupier y las dos cartas de la mano."
      : valores.length === 2 && valores.includes("A") && valores.includes("10") ? "Blackjack: no hubo nada que decidir." : "No se registró ninguna jugada.";
  }
  return el("article", {}, el("h3", {}, titulo(mano)),
    mano.calculo && calculoPendiente(mano),
    mano.decisiones.some((d) => "optima" in d) && el("ul", {}, mano.decisiones.filter((d) => "optima" in d).map(decisionHecha)),
    espera && el("p", { class: "suave" }, espera));
}

function panelAnalisis() {
  const { ronda } = estado;
  let contenido = el("p", { class: "suave" }, "Aparece cuando empiece una ronda.");
  if (ronda?.analisisOculto && ronda.terminada) contenido = el("p", {}, "Calculando.");
  else if (ronda?.analisisOculto) contenido = el("p", {}, "Oculto: esta sesión es con dinero real. Lo verás cuando termine la ronda.");
  else if (ronda?.manos.length) contenido = ronda.manos.map(analisis);
  else if (ronda) contenido = el("p", { class: "suave" }, "En esta ronda no hay manos para analizar.");
  return el("section", { class: "panel" }, el("h2", {}, "Análisis"), contenido,
    ronda && estado.zapato.incompleto && el("p", { class: "aviso" }, "El conteo está incompleto: el cálculo no conoce las cartas que salieron antes."));
}

function panelCartas() {
  const { ronda } = estado;
  const elegir = (valor, texto) => boton(texto, () => { destino = valor; pintar(); }, { "aria-pressed": String(destino === valor) });
  return el("section", { class: "panel" },
    el("h2", {}, "¿Para quién es la carta?"),
    el("div", { class: "opciones" }, elegir("CRUPIER", "Crupier"), ronda.manos.map((m) => elegir(m.id, titulo(m))), elegir("OTRO", "Otros jugadores")),
    el("div", { class: "opciones", role: "group", "aria-label": "Palo, opcional" },
      boton("Sin palo", () => { palo = null; pintar(); }, { "aria-pressed": String(!palo) }),
      Object.entries(PALOS).map(([clave, simbolo]) => boton(simbolo, () => { palo = clave; pintar(); },
        { "aria-pressed": String(palo === clave), "aria-label": clave.toLowerCase() }))),
    el("div", { class: "teclado" }, FIGURAS.map((figura) => boton(figura, () => ponerCarta(figura)))),
    boton("Deshacer última carta", quitarCarta, { class: "enlace" }));
}

function formTerminar() {
  const { manos } = estado.ronda;
  return el("form", { class: "panel", onsubmit: (evento) => {
    evento.preventDefault();
    const datos = new FormData(evento.target);
    terminarRonda(new Map(manos.map((m) => [m.id, datos.get(String(m.id))])));
  } },
  el("h2", {}, "Terminar ronda"),
  manos.length > 0 && el("p", { class: "suave" }, "Si ingresas todas las cartas del crupier, el resultado se elige solo."),
  manos.map((m) => el("label", {}, `${titulo(m)} `, el("select", { name: m.id, required: true },
    el("option", { value: "" }, "Elige el resultado"),
    Object.entries(DESENLACES).map(([valor, texto]) => el("option", { value: valor, selected: m.deducido === valor }, texto))))),
  el("button", {}, "Terminar ronda"));
}

/** Lo que se propone para la próxima ronda: lo mismo de la anterior. */
function propuesta() {
  const { sesion, ronda } = estado;
  return sesion.participantes.map((p) => {
    const anterior = ronda?.manos.find((m) => m.participanteId === p.id);
    if (anterior) apuestas.set(p.id, anterior.apuesta);
    return { id: p.id, apodo: p.apodo, aceptaDinero: p.aceptaDinero, juega: !ronda || !!anterior, apuesta: apuestas.get(p.id) ?? sesion.apuestaMinima };
  });
}

const apuestas = new Map(); // la última de cada jugador, también si se saltó una ronda

function formRonda(jugadores) {
  const { sesion, ronda } = estado;
  const campos = jugadores.map((p) => el("div", { class: "elegible" },
    el("label", { class: "opcion" }, el("input", { type: "checkbox", name: `juega-${p.id}`, checked: p.juega }), ` Juega ${p.apodo}`),
    p.aceptaDinero && el("label", {}, "Apuesta ", el("input", {
      type: "number", name: `apuesta-${p.id}`, min: sesion.apuestaMinima, step: "any", value: p.apuesta, required: true }))));
  const van = jugadores.filter((p) => p.juega).map((p) => (p.aceptaDinero ? `${p.apodo}, ${dinero(p.apuesta)}` : p.apodo));
  return el("form", { class: "panel", onsubmit: (evento) => {
    evento.preventDefault();
    const datos = new FormData(evento.target);
    empezarRonda(jugadores.filter((p) => datos.has(`juega-${p.id}`))
      .map((p) => ({ participanteId: p.id, apuesta: p.aceptaDinero ? Number(datos.get(`apuesta-${p.id}`)) : null })));
  } },
  el("h2", {}, "Nueva ronda"),
  // Con una ronda anterior se repite igual. Se abre solo si alguien quiere cambiar algo.
  ronda ? [el("p", {}, van.length ? `Igual que la anterior: ${van.join("; ")}.` : "Igual que la anterior: nadie del grupo juega."),
    el("details", {}, el("summary", {}, "Cambiar jugadores o apuesta"), campos)] : campos,
  el("button", {}, "Empezar ronda"));
}

/** Ventaja de la próxima ronda según las cartas que quedan. Se pide aparte porque tarda. */
function ventaja() {
  const salida = el("p", { "aria-live": "polite" });
  const pedir = boton("Calcular la ventaja de la próxima ronda", () => intentar(async () => {
    pedir.disabled = true;
    salida.textContent = "Calculando. Puede tardar unos segundos.";
    try {
      const { porcentaje } = await api(`sesiones/${id}/ventaja`);
      const texto = `${porcentaje.toLocaleString("es-CO", { maximumFractionDigits: 2 })}%`;
      const p = estado.sesion.participantes.find((q) => q.aceptaDinero);
      const datos = new URLSearchParams({ ventaja: porcentaje.toFixed(3), minima: estado.sesion.apuestaMinima, ...(p && { saldo: Math.max(0, p.saldoActual) }) });
      salida.replaceChildren(porcentaje > 0 ? `${texto}: tienes ventaja. ` : `${texto}: la casa tiene la ventaja. `,
        el("a", { href: `apuesta.html?${datos}` }, "Ver cuánto apostar"));
    } catch (error) {
      salida.textContent = "";
      throw error;
    } finally {
      pedir.disabled = false;
    }
  }), { class: "secundario" });
  return el("div", {}, pedir, salida);
}

function panelZapato() {
  const { zapato, sesion } = estado;
  return el("section", { class: "panel" },
    el("h2", {}, `Zapato ${zapato.numero}`),
    el("p", {}, `${zapato.cartasVistas} cartas vistas.`),
    zapato.incompleto && el("p", { class: "aviso" }, "Conteo incompleto: el zapato ya estaba empezado."),
    zapato.mazosMinimos > zapato.mazosConfigurados && el("p", { class: "aviso" },
      `Una misma carta salió más de ${zapato.mazosConfigurados} veces: hay al menos ${zapato.mazosMinimos} mazos.`),
    el("p", { class: "suave" }, zapato.corteEstimado == null
      ? "Para estimar la carta de corte faltan al menos dos zapatos vistos completos."
      : `Carta de corte estimada: tras ${zapato.corteEstimado} cartas vistas (${zapato.zapatosMedidos} zapatos).`),
    !sesion.terminadaEn && !abierta() && (zapato.cartasVistas > 0 || zapato.incompleto) && boton("Barajaron o cambiaron de zapato", () => {
      estado.zapato = { ...estado.zapato, numero: estado.zapato.numero + 1, cartasVistas: 0, incompleto: false };
      encolar({ ruta: "zapatos" });
    }, { class: "secundario" }),
    !sesion.terminadaEn && !abierta() && estado.calcularVentaja && ventaja());
}

const NOMBRES_HUECOS = ["titulo", "juego", "cartas", "terminar", "nueva", "analisis", "dinero", "zapato"];
let huecos = null;

/** Cada parte de la pantalla se rehace solo si cambió lo que muestra: así no se pierden toques ni lo que alguien escribe. */
function poner(nombre, datos, crear) {
  const hueco = huecos[nombre];
  const clave = JSON.stringify(datos);
  if (hueco.clave === clave) return;
  hueco.clave = clave;
  hueco.nodo.replaceChildren(...[crear()].filter(Boolean));
}

function pintar() {
  const { sesion, ronda, zapato } = estado;
  const enCurso = Boolean(abierta());
  if (!huecos) {
    huecos = Object.fromEntries(NOMBRES_HUECOS.map((n) => [n, { nodo: el("div", { class: "hueco" }) }]));
    const nodos = (...nombres) => el("div", { class: "columna" }, nombres.map((n) => huecos[n].nodo));
    caja.replaceChildren(huecos.titulo.nodo, el("div", { class: "contenido" },
      nodos("juego", "cartas", "terminar", "nueva"), nodos("analisis", "dinero", "zapato")));
  }
  if (enCurso && !["CRUPIER", "OTRO"].includes(destino) && !ronda.manos.some((m) => m.id === destino)) destino = "CRUPIER";
  const nombres = ronda?.manos.map((m) => [m.id, titulo(m)]);
  const jugadores = !enCurso && !sesion.terminadaEn ? propuesta() : null;

  poner("titulo", [ronda?.numero, enCurso, sesion.terminadaEn], () => el("header", { class: "encabezado" },
    el("div", {}, el("h1", {}, ronda ? `Ronda ${ronda.numero}` : "Mesa"),
      el("p", {}, `${MODOS[sesion.modo]}. ${sesion.terminadaEn ? "Sesión terminada." : enCurso ? "Ronda en curso." : ronda ? "Ronda terminada." : "Sin rondas todavía."}`)),
    !sesion.terminadaEn && !enCurso && boton("Terminar sesión", () => {
      estado.sesion.terminadaEn = new Date().toISOString();
      encolar({ ruta: "terminar" });
    }, { class: "enlace" })));
  poner("juego", ronda && [enCurso, ronda.crupier, ronda.otros,
    ronda.manos.map((m) => [m.id, titulo(m), m.apuesta, m.resultado, m.cartas, m.decisiones.map((d) => d.jugada)])],
  () => ronda && el("section", { class: "panel" },
    el("h2", {}, "Crupier"), cartasDe(ronda.crupier),
    ronda.manos.map(pintarMano),
    ronda.otros.length > 0 && el("article", { class: "mano" }, el("h3", {}, "Otros jugadores"), cartasDe(ronda.otros))));
  poner("cartas", enCurso && [destino, palo, nombres], () => enCurso && panelCartas());
  poner("terminar", enCurso && [nombres, ronda.manos.map((m) => m.deducido)], () => enCurso && formTerminar());
  poner("nueva", [jugadores, Boolean(ronda)], () => jugadores && formRonda(jugadores));
  poner("analisis", [ronda, guardando(), zapato.incompleto], panelAnalisis);
  poner("dinero", sesion.participantes, () => el("section", { class: "panel" }, el("h2", {}, "Dinero"), sesion.participantes.map(resumenJugador),
    el("a", { href: `resumen.html?sesion=${sesion.id}` }, "Ver resumen y gráfica")));
  poner("zapato", [zapato, enCurso, sesion.terminadaEn], panelZapato);
}

async function elegirSesion() {
  const abiertas = (await api("sesiones")).filter((s) => !s.terminadaEn);
  caja.replaceChildren(el("header", {}, el("h1", {}, "Mesa"),
    el("p", {}, abiertas.length ? "Elige una sesión en curso o crea otra." : "No hay sesiones en curso. Crea una para ingresar cartas.")),
  el("ul", { class: "menu" }, abiertas.map((s) => el("li", {}, el("a", { href: `mesa.html?sesion=${s.id}` },
    el("strong", {}, new Date(s.iniciadaEn).toLocaleString("es-CO", { dateStyle: "medium", timeStyle: "short" })),
    el("span", {}, `${MODOS[s.modo]}: ${s.participantes.map((p) => p.apodo).join(", ")}`)))),
  el("li", {}, el("a", { href: "sesiones.html" }, el("strong", {}, "Nueva sesión"), el("span", {}, "Elige modo, jugadores y apuesta mínima."))),
  el("li", {}, el("a", { href: "demo.html" }, el("strong", {}, "Mesa de práctica"), el("span", {}, "Con dinero ficticio.")))));
}

intentar(async () => {
  if (!id) return elegirSesion();
  recibir(await api(`sesiones/${encodeURIComponent(id)}`));
}).then(() => { 
  if (id && !estado) caja.replaceChildren(el("a", { href: "mesa.html" }, "Ver las sesiones en curso"));
  else if (caja.textContent.startsWith("Cargando")) caja.replaceChildren();
 });
