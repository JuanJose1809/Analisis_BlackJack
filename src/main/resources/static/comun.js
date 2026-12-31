export const NOMBRES = { PEDIR: "Pedir", PLANTARSE: "Quedarse", DOBLAR: "Doblar", DIVIDIR: "Dividir" };
export const MODOS = { REAL: "Dinero real", OBSERVACION: "Observación", DEMO: "Demo" };

const pesos = new Intl.NumberFormat("es-CO", { style: "currency", currency: "COP", maximumFractionDigits: 2, minimumFractionDigits: 0 });
export const dinero = (valor) => (valor == null ? "No se registra" : pesos.format(valor));

/** Crea un elemento. Los textos entran como texto, nunca como HTML. */
export function el(etiqueta, atributos = {}, ...hijos) {
  const nodo = document.createElement(etiqueta);
  for (const [clave, valor] of Object.entries(atributos)) {
    if (clave.startsWith("on")) nodo.addEventListener(clave.slice(2), valor);
    else if (typeof valor === "boolean") nodo.toggleAttribute(clave, valor);
    else if (valor != null) nodo.setAttribute(clave, valor);
  }
  nodo.append(...hijos.flat().filter((hijo) => hijo != null && hijo !== false));
  return nodo;
}

const clave = () => localStorage.getItem("clave");

/** Muestra dónde escribir la clave y vuelve a cargar la página con ella. */
function pedirClave(aviso, mensaje) {
  document.querySelector("#form-clave")?.remove();
  aviso.after(el("form", { id: "form-clave", class: "panel", onsubmit: (evento) => {
    evento.preventDefault();
    localStorage.setItem("clave", new FormData(evento.target).get("clave").trim());
    location.reload();
  } },
  el("p", { role: "alert" }, mensaje),
  el("label", {}, "Clave ", el("input", { name: "clave", type: "password", required: true, autocomplete: "current-password" })),
  el("button", {}, "Entrar"),
  el("p", {}, "¿No tienes clave? ", el("a", { href: "demo.html" }, "Prueba la demo"), ".")));
}

export async function api(ruta, metodo = "GET", cuerpo) {
  let respuesta;
  try {
    respuesta = await fetch(`api/${ruta}`, {
      method: metodo,
      headers: { ...(cuerpo && { "Content-Type": "application/json" }), ...(clave() && { "X-Clave": encodeURIComponent(clave()) }) },
      body: cuerpo ? JSON.stringify(cuerpo) : undefined,
    });
  } catch {
    throw new Error("No hay conexión con el servidor.");
  }
  const datos = await respuesta.json().catch(() => null);
  if (!respuesta.ok) throw Object.assign(new Error(datos?.mensaje ?? "Algo falló en el servidor."), { pideClave: respuesta.status === 401 });
  return datos;
}

/** Corre una acción y muestra el error en la página si falla. */
export async function intentar(accion) {
  const aviso = document.querySelector("#error");
  aviso.hidden = true;
  try {
    return await accion();
  } catch (error) {
    if (error.pideClave) return pedirClave(aviso, error.message);
    aviso.textContent = error.message;
    aviso.hidden = false;
    aviso.scrollIntoView({ block: "nearest" });
  }
}

export function resumenJugador(p) {
  if (!p.aceptaDinero) {
    return el("div", { class: "jugador" }, el("strong", {}, p.apodo), el("p", { class: "suave" }, `${p.manos} manos. No registra dinero.`));
  }
  return el("div", { class: "jugador" },
    el("strong", {}, p.apodo),
    el("dl", {}, [
      ["Saldo inicial", p.saldoInicial], ["Saldo actual", p.saldoActual], ["Total apostado", p.apostado],
      [p.neto < 0 ? "Pérdida" : "Ganancia", Math.abs(p.neto)],
    ].flatMap(([nombre, valor]) => [el("dt", {}, nombre), el("dd", {}, dinero(valor))])),
    p.avisoLimite && el("p", { class: "error" }, p.avisoLimite === 100
      ? `Llegó a su límite de pérdida de ${dinero(p.limitePerdida)}.`
      : `Ya perdió el 80% o más de su límite de ${dinero(p.limitePerdida)}.`));
}

if (clave()) {
  document.querySelector("nav").append(el("button", { class: "enlace", onclick: () => {
    localStorage.removeItem("clave");
    location.href = "index.html";
  } }, "Salir"));
}

const actual = location.pathname.split("/").pop() || "index.html";
document.querySelectorAll("nav a:not(.marca)").forEach((a) => {
  if (a.getAttribute("href") === actual) a.setAttribute("aria-current", "page");
});
