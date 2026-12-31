import { api, dinero, el, intentar } from "./comun.js";

const caja = document.querySelector("#resumen");
const id = new URLSearchParams(location.search).get("sesion");
const ALTO = 260, M = { izq: 76, der: 14, arriba: 12, abajo: 30 };

function svg(etiqueta, atributos = {}, ...hijos) {
  const nodo = document.createElementNS("http://www.w3.org/2000/svg", etiqueta);
  Object.entries(atributos).forEach(([clave, valor]) => nodo.setAttribute(clave, valor));
  nodo.append(...hijos);
  return nodo;
}

/** Marcas redondas (1, 2 o 5 por una potencia de 10) que cubren todos los valores y el cero. */
function marcas(valores) {
  const min = Math.min(0, ...valores), max = Math.max(0, ...valores);
  const bruto = (max - min || 1) / 4;
  const base = 10 ** Math.floor(Math.log10(bruto));
  const paso = [1, 2, 5, 10].map((n) => n * base).find((n) => n >= bruto);
  const lista = [];
  for (let i = Math.floor(min / paso); i <= Math.ceil(max / paso); i++) lista.push(i * paso);
  return lista;
}

function grafica(resumen) {
  // Se dibuja al ancho real, para que el texto se lea igual en celular.
  const ANCHO = Math.min(900, Math.max(280, caja.clientWidth - 34));
  const puntos = [{ ronda: 0, real: 0, esperado: 0 }, ...resumen.puntos];
  const ticks = marcas(puntos.flatMap((p) => [p.real, p.esperado]));
  const [min, max] = [ticks[0], ticks.at(-1)];
  const x = (ronda) => M.izq + (ronda / (puntos.length - 1)) * (ANCHO - M.izq - M.der);
  const y = (valor) => M.arriba + ((max - valor) / (max - min)) * (ALTO - M.arriba - M.abajo);
  const linea = (clave) => puntos.map((p, i) => `${i ? "L" : "M"}${x(p.ronda)},${y(p[clave])}`).join("");
  const ultimo = puntos.at(-1);

  const guia = svg("line", { class: "rejilla", y1: M.arriba, y2: ALTO - M.abajo, visibility: "hidden" });
  const punto = svg("circle", { r: 5, cx: x(ultimo.ronda), cy: y(ultimo.real) });
  const dibujo = svg("svg", { viewBox: `0 0 ${ANCHO} ${ALTO}`, role: "img", tabindex: "0",
    "aria-label": `Resultado de ${resumen.apodo} después de ${ultimo.ronda} rondas: ${dinero(ultimo.real)}. Esperado: ${dinero(ultimo.esperado)}.` },
  ...ticks.flatMap((t) => [
    svg("line", { class: t === 0 ? "cero" : "rejilla", x1: M.izq, x2: ANCHO - M.der, y1: y(t), y2: y(t) }),
    svg("text", { x: M.izq - 8, y: y(t) + 4, "text-anchor": "end" }, dinero(t))]),
  svg("text", { x: M.izq, y: ALTO - 8 }, "Inicio"),
  svg("text", { x: ANCHO - M.der, y: ALTO - 8, "text-anchor": "end" }, `Ronda ${ultimo.ronda}`),
  guia, svg("path", { class: "esperado", d: linea("esperado") }), svg("path", { class: "real", d: linea("real") }), punto);

  const globo = el("div", { class: "globo", hidden: true });
  let actual = puntos.length - 1;
  const marcar = (i) => {
    actual = Math.max(0, Math.min(puntos.length - 1, i));
    const p = puntos[actual];
    guia.setAttribute("x1", x(p.ronda));
    guia.setAttribute("x2", x(p.ronda));
    guia.setAttribute("visibility", "visible");
    punto.setAttribute("cx", x(p.ronda));
    punto.setAttribute("cy", y(p.real));
    globo.replaceChildren(el("strong", {}, p.ronda ? `Ronda ${p.ronda}` : "Inicio"), el("div", {}, `Real: ${dinero(p.real)}`),
      el("div", {}, `Esperado: ${dinero(p.esperado)}`), el("div", {}, `Suerte: ${dinero(p.real - p.esperado)}`));
    globo.hidden = false;
    const fraccion = x(p.ronda) / ANCHO;
    globo.style.left = `${fraccion * 100}%`;
    globo.style.transform = `translateX(${fraccion > 0.5 ? "calc(-100% - 10px)" : "10px"})`;
  };
  const soltar = () => {
    globo.hidden = true;
    guia.setAttribute("visibility", "hidden");
    punto.setAttribute("cx", x(ultimo.ronda));
    punto.setAttribute("cy", y(ultimo.real));
  };
  dibujo.addEventListener("pointermove", (e) => {
    const caja = dibujo.getBoundingClientRect();
    const enDibujo = ((e.clientX - caja.left) / caja.width) * ANCHO;
    marcar(Math.round(((enDibujo - M.izq) / (ANCHO - M.izq - M.der)) * (puntos.length - 1)));
  });
  dibujo.addEventListener("pointerleave", soltar);
  dibujo.addEventListener("focus", () => marcar(puntos.length - 1));
  dibujo.addEventListener("blur", soltar);
  dibujo.addEventListener("keydown", (e) => {
    const paso = { ArrowLeft: -1, ArrowRight: 1 }[e.key];
    if (paso) { e.preventDefault(); marcar(actual + paso); }
  });

  const clave = (clase, texto) => el("li", {}, svg("svg", { class: `muestra ${clase}`, viewBox: "0 0 24 8" }, svg("line", { x1: 0, x2: 24, y1: 4, y2: 4 })), ` ${texto}`);
  return el("div", { class: "grafica" },
    el("ul", { class: "leyenda" }, clave("real", "Resultado real"), clave("esperado", "Resultado esperado")),
    el("div", { style: "position: relative" }, dibujo, globo));
}

function tablaDatos({ puntos }) {
  return el("details", {}, el("summary", {}, "Ver los datos"), el("div", { class: "datos" }, el("table", {},
    el("thead", {}, el("tr", {}, ["Ronda", "Real", "Esperado", "Suerte"].map((t) => el("th", { scope: "col" }, t)))),
    el("tbody", {}, puntos.map((p) => el("tr", {}, [p.ronda, dinero(p.real), dinero(p.esperado), dinero(p.real - p.esperado)].map((t) => el("td", {}, t))))))));
}

function pintar(r) {
  if (!r.rondas) return el("section", { class: "panel" }, el("h2", {}, r.apodo), el("p", { class: "suave" }, "Todavía no tiene rondas terminadas."));
  const suerte = r.neto - r.esperado;
  const dato = (valor, texto) => el("div", {}, el("strong", {}, valor), texto);
  return el("section", { class: "panel" }, el("h2", {}, r.apodo),
    el("div", { class: "numeros" },
      dato(dinero(r.neto), "Resultado real"),
      dato(dinero(r.esperado), "Resultado esperado"),
      dato(dinero(suerte), "Suerte: la diferencia"),
      dato(dinero(r.costoErrores), r.errores === 1 ? "Costo de 1 error" : `Costo de ${r.errores} errores`),
      dato(String(r.rondas), r.manosPorHora == null ? "Rondas" : `Rondas, ${r.manosPorHora} por hora`)),
    grafica(r),
    el("h3", {}, "Cómo leerlo"),
    el("p", {}, `Con ${r.rondas} rondas, la suerte sola puede mover el resultado unos ${dinero(r.margenSuerte)} por encima o por debajo de lo esperado. ${
      Math.abs(suerte) <= r.margenSuerte ? "Este resultado está dentro de ese rango: no prueba que se gane ni que se juegue mal." : "Este resultado se sale de ese rango: es poco común, pero puede pasar."}`),
    el("p", {}, r.trasPerder === 0 ? "Todavía no hay rondas jugadas después de perder."
      : `Después de perder subió la apuesta en ${r.subioTrasPerder} de ${r.trasPerder} rondas.${r.subioTrasPerder * 2 >= r.trasPerder && r.trasPerder >= 4 ? " Es señal de estar apostando más para recuperar." : ""}`),
    el("p", { class: "suave" }, "El esperado es lo que pierde en promedio quien juega siempre lo mejor (0,715% de la apuesta inicial), menos el costo de los errores."),
    tablaDatos(r));
}

intentar(async () => {
  if (!id) throw new Error("Elige primero una sesión.");
  const resumenes = await api(`sesiones/${encodeURIComponent(id)}/resumen`);
  caja.replaceChildren(el("header", {}, el("h1", {}, "Resumen de la sesión"), el("p", {}, el("a", { href: `mesa.html?sesion=${encodeURIComponent(id)}` }, "Volver a la mesa"))),
    el("div", { class: "columna" }, resumenes.length ? resumenes.map(pintar) : el("p", { class: "suave" }, "Ningún jugador de esta sesión registra dinero.")));
}).then(() => { if (caja.textContent.startsWith("Cargando")) caja.replaceChildren(el("a", { href: "sesiones.html" }, "Ver las sesiones")); });
