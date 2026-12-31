import { MODOS, NOMBRES, api, dinero, el, intentar, resumenJugador } from "./comun.js";

const FIGURAS = ["A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"];
const PALOS = { TREBOL: "♣", DIAMANTE: "♦", CORAZON: "♥", PICA: "♠" };
const DESENLACES = { GANA: "Ganó", PIERDE: "Perdió", EMPATA: "Empató", BLACKJACK: "Ganó con blackjack" };

const caja = document.querySelector("#mesa");
const id = new URLSearchParams(location.search).get("sesion");
let estado;
let destino = "CRUPIER";
let palo = null;
let ocupado = false;

/** Llama a la API, guarda el estado nuevo y vuelve a pintar. Ignora toques mientras espera. */
function enviar(ruta, metodo = "POST", cuerpo) {
  if (ocupado) return;
  ocupado = true;
  return intentar(async () => {
    estado = await api(`sesiones/${id}/${ruta}`, metodo, cuerpo);
    pintar();
  }).finally(() => { ocupado = false; });
}

const boton = (texto, onclick, extra = {}) => el("button", { type: "button", onclick, ...extra }, texto);
const abierta = () => estado.ronda && !estado.ronda.terminada;

function fila(cartas) {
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
    fila(mano.cartas),
    mano.decisiones.length > 0 && el("p", {}, `Jugadas: ${mano.decisiones.map((d) => minuscula(d.jugada)).join(", ")}`),
    mano.resultado != null && el("p", {}, `Resultado: ${mano.resultado === 0 ? "ni gana ni pierde" : `${mano.resultado < 0 ? "pierde" : "gana"} ${dinero(Math.abs(mano.resultado))}`}`),
    activa && el("div", { class: "acciones" },
      Object.entries(NOMBRES).map(([jugada, nombre]) => boton(nombre, () => {
        destino = mano.id;
        enviar(`manos/${mano.id}/decisiones`, "POST", { jugada });
      }, { class: "secundario" })),
      mano.decisiones.length > 0 && boton("Deshacer jugada", () => enviar(`manos/${mano.id}/decisiones/ultima`, "DELETE"), { class: "enlace" })));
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
        const r = await api(`sesiones/${id}/manos/${mano.id}/cobrar?ofrecido=${encodeURIComponent(ofrecido)}`);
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
  if (!mano.calculo && !mano.decisiones.length) {
    espera = estado.ronda.crupier.length && mano.cartas.length >= 2 ? (mano.cartas.length === 2 && mano.cartas.some((c) => c.figura === "A") && mano.cartas.some((c) => ["10", "J", "Q", "K"].includes(c.figura))
      ? "Blackjack: no hubo nada que decidir." : "No se registró ninguna jugada.") : "Faltan la carta del crupier y las dos cartas de la mano.";
  }
  return el("article", {}, el("h3", {}, titulo(mano)),
    mano.calculo && calculoPendiente(mano),
    mano.decisiones.length > 0 && el("ul", {}, mano.decisiones.map(decisionHecha)),
    espera && el("p", { class: "suave" }, espera));
}

function panelAnalisis() {
  const { ronda } = estado;
  let contenido = el("p", { class: "suave" }, "Aparece cuando empiece una ronda.");
  if (ronda?.analisisOculto) contenido = el("p", {}, "Oculto: esta sesión es con dinero real. Lo verás cuando termine la ronda.");
  else if (ronda?.manos.length) contenido = ronda.manos.map(analisis);
  else if (ronda) contenido = el("p", { class: "suave" }, "En esta ronda no hay manos para analizar.");
  return el("section", { class: "panel" }, el("h2", {}, "Análisis"), contenido,
    ronda && estado.zapato.incompleto && el("p", { class: "aviso" }, "El conteo está incompleto: el cálculo no conoce las cartas que salieron antes."));
}

function panelCartas() {
  const { ronda } = estado;
  if (destino !== "CRUPIER" && destino !== "OTRO" && !ronda.manos.some((m) => m.id === destino)) destino = "CRUPIER";
  const elegir = (valor, texto) => boton(texto, () => { destino = valor; pintar(); }, { "aria-pressed": String(destino === valor) });
  return el("section", { class: "panel" },
    el("h2", {}, "¿Para quién es la carta?"),
    el("div", { class: "opciones" }, elegir("CRUPIER", "Crupier"), ronda.manos.map((m) => elegir(m.id, titulo(m))), elegir("OTRO", "Otros jugadores")),
    el("div", { class: "opciones", role: "group", "aria-label": "Palo, opcional" },
      boton("Sin palo", () => { palo = null; pintar(); }, { "aria-pressed": String(!palo) }),
      Object.entries(PALOS).map(([clave, simbolo]) => boton(simbolo, () => { palo = clave; pintar(); },
        { "aria-pressed": String(palo === clave), "aria-label": clave.toLowerCase() }))),
    el("div", { class: "teclado" }, FIGURAS.map((figura) => boton(figura, () => {
      const esMano = typeof destino === "number";
      enviar("cartas", "POST", { destino: esMano ? "MANO" : destino, manoId: esMano ? destino : null, figura, palo });
    }))),
    boton("Deshacer última carta", () => enviar("cartas/ultima", "DELETE"), { class: "enlace" }));
}

function formTerminar() {
  const { manos } = estado.ronda;
  return el("form", { class: "panel", onsubmit: (evento) => {
    evento.preventDefault();
    const datos = new FormData(evento.target);
    enviar("rondas/terminar", "POST", { desenlaces: Object.fromEntries(manos.map((m) => [m.id, datos.get(String(m.id))])) });
  } },
  el("h2", {}, "Terminar ronda"),
  manos.length > 0 && el("p", { class: "suave" }, "Si ingresas todas las cartas del crupier, el resultado se elige solo."),
  manos.map((m) => el("label", {}, `${titulo(m)} `, el("select", { name: m.id, required: true },
    el("option", { value: "" }, "Elige el resultado"),
    Object.entries(DESENLACES).map(([valor, texto]) => el("option", { value: valor, selected: m.deducido === valor }, texto))))),
  el("button", {}, "Terminar ronda"));
}

function formRonda() {
  const { sesion } = estado;
  return el("form", { class: "panel", onsubmit: (evento) => {
    evento.preventDefault();
    const datos = new FormData(evento.target);
    destino = "CRUPIER";
    enviar("rondas", "POST", { apuestas: sesion.participantes.filter((p) => datos.has(`juega-${p.id}`))
      .map((p) => ({ participanteId: p.id, apuesta: p.aceptaDinero ? Number(datos.get(`apuesta-${p.id}`)) : null })) });
  } },
  el("h2", {}, "Nueva ronda"),
  sesion.participantes.map((p) => el("div", { class: "elegible" },
    el("label", { class: "opcion" }, el("input", { type: "checkbox", name: `juega-${p.id}`, checked: true }), ` Juega ${p.apodo}`),
    p.aceptaDinero && el("label", {}, "Apuesta ", el("input", {
      type: "number", name: `apuesta-${p.id}`, min: sesion.apuestaMinima, step: "any", value: sesion.apuestaMinima })))),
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
    !sesion.terminadaEn && !abierta() && boton("Barajaron o cambiaron de zapato", () => enviar("zapatos"), { class: "secundario" }),
    !sesion.terminadaEn && !abierta() && sesion.modo !== "REAL" && ventaja());
}

function pintar() {
  const { sesion, ronda } = estado;
  const enCurso = abierta();
  caja.replaceChildren(
    el("header", { class: "encabezado" },
      el("div", {}, el("h1", {}, ronda ? `Ronda ${ronda.numero}` : "Mesa"),
        el("p", {}, `${MODOS[sesion.modo]}. ${sesion.terminadaEn ? "Sesión terminada." : enCurso ? "Ronda en curso." : ronda ? "Ronda terminada." : "Sin rondas todavía."}`)),
      !sesion.terminadaEn && !enCurso && boton("Terminar sesión", () => enviar("terminar"), { class: "enlace" })),
    el("div", { class: "contenido" },
      el("div", { class: "columna" },
        ronda && el("section", { class: "panel" },
          el("h2", {}, "Crupier"), fila(ronda.crupier),
          ronda.manos.map(pintarMano),
          ronda.otros.length > 0 && el("article", { class: "mano" }, el("h3", {}, "Otros jugadores"), fila(ronda.otros))),
        enCurso && panelCartas(),
        enCurso && formTerminar(),
        !enCurso && !sesion.terminadaEn && formRonda()),
      el("div", { class: "columna" }, panelAnalisis(),
        el("section", { class: "panel" }, el("h2", {}, "Dinero"), sesion.participantes.map(resumenJugador),
          el("a", { href: `resumen.html?sesion=${sesion.id}` }, "Ver resumen y gráfica")),
        panelZapato())));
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
  estado = await api(`sesiones/${encodeURIComponent(id)}`);
  pintar();
}).then(() => { 
  if (id && !estado) caja.replaceChildren(el("a", { href: "mesa.html" }, "Ver las sesiones en curso"));
  else if (caja.textContent.startsWith("Cargando")) caja.replaceChildren();
 });
