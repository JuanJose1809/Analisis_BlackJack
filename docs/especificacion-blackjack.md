# Especificación: analizador de blackjack

## Objetivo
Página académica que registra manos de blackjack y compara lo que hizo el jugador con lo que más convenía según las cartas restantes. Responde con datos: ¿se puede ganar?, ¿cuánto cuesta cada error?

**Límite de uso:** las manos con dinero real se analizan cuando ya terminaron. El cálculo en vivo se usa solo en la demo o mirando una mesa donde nadie del grupo está apostando.

## Quién hace qué
| Pieza | Quién |
|---|---|
| Pantallas, formularios, gráficas, base de datos | Claude Code |
| Zapato y calculador (recursión) | JuanJo empezó el zapato; Claude Code escribió el resto |
| Pruebas del calculador | Claude Code, con los valores de este documento |

## Tecnologías
- Java 21, Spring Boot 4, Gradle
- Spring Web, Spring Data JPA, Bean Validation
- PostgreSQL: en Docker para desarrollo, en Neon al publicar
- Flyway para crear y cambiar las tablas (no `ddl-auto=update`)
- HTML, CSS y JavaScript sin framework
- JUnit 5
- Despliegue en Render con Dockerfile

**Paquetes**
| Paquete | Contenido | Quién |
|---|---|---|
| `motor` | Zapato, crupier, cálculo de jugadas. Java puro, sin Spring ni base de datos | JuanJo y Claude Code |
| `mesa` | Reglas de la mesa y tabla básica | Claude Code |
| `sesion` | Jugadores, sesiones, manos y dinero | Claude Code |
| `web` | Controladores y DTO | Claude Code |

`motor` no depende de los demás paquetes, así se prueba solo y rápido.

## 1. Configuración de la mesa
La tabla básica depende de estas reglas, así que se piden al crear la sesión. Se leen en las reglas de la mesa; no se suponen.

- Número de mazos
- Crupier en 17 suave: se planta (S17) o pide (H17)
- Crupier revisa si tiene blackjack antes de que juegues: sí o no
- Pago del blackjack: 3:2 o 6:5
- Retirarse: sí o no
- Doblar: con qué manos, y si se puede después de dividir
- Dividir: cuántas veces, y si los ases divididos reciben una sola carta
- Apuesta mínima y máxima

### Mesa de referencia: blackjack en vivo de Rushbet (capturas del 30/12/2026)
| Regla | Valor |
|---|---|
| Mazos | 8 |
| Crupier con 17 | Siempre se planta |
| Muestra un as | A veces ofrece seguro (la app no lo tiene en cuenta), pero no revisa: juegas primero (confirmado por JuanJo). Si tiene blackjack, se pierde también lo doblado o dividido (*) |
| Muestra 10 o figura | No revisa; si tiene blackjack, se pierde también lo doblado o dividido (*) |
| Blackjack / seguro | 3:2 / 2:1 |
| Doblar | Con cualquier mano inicial de dos cartas que no sea 21; nunca después de dividir |
| Dividir | Una vez, cartas del mismo valor; cada as recibe una sola carta |
| 21 después de dividir | No cuenta como blackjack |
| Retirarse | No existe. En su lugar está "Cobrar", con un valor que cambia |
| Retorno publicado | Blackjack 99.29%, Pares Perfectos 95.90%, 21+3 93.71%, cobrar siempre 95.20% |
| Si se acaba el tiempo | 11 o menos pide; más de 11 se planta |

(*) Confirmado por JuanJo para el as. Las reglas no lo dicen explícitamente; también se dedujo del cálculo: perdiendo todo, con 10 y con as, el retorno da 99.285%, muy cerca del 99.29% publicado; perdiendo solo la apuesta original da 99.394%.

**Mezclado:** no se baraja en cada mano. Se juega hasta que sale la carta de corte, así que el conteo tiene sentido entre barajadas. Las reglas no dicen en qué punto va la carta de corte: se mide con el botón de reinicio. Si la mesa usa dos zapatos, al llegar al corte se cambia de zapato y el otro se mezcla aparte; el conteo también vuelve a cero.

**Apuesta mínima:** $10.000, configurable. Sin máxima (dicho por JuanJo).

## 2. Requisitos funcionales
**Zapato**
1. Guarda cuántas cartas quedan de cada valor: A, 2 a 9, y 10 (junta 10, J, Q, K).
2. Descuenta cada carta visible de crupier, compañero y demás jugadores.
3. Permite deshacer una carta mal ingresada.
4. Botón "Barajaron o cambiaron de zapato": reinicia el zapato y guarda cuántas cartas se jugaron. Con varios registros estima dónde está la carta de corte.
5. Si una carta exacta (6 de trébol) sale más veces que los mazos configurados, sube el mínimo de mazos y avisa. Es un mínimo, nunca un máximo.
6. Si se entró con el zapato empezado, marca el conteo como "incompleto".

**Calculador**
1. Calcula el valor esperado (VE) de pedir, plantarse, doblar y dividir con las cartas restantes. Retirarse solo aparece si la mesa lo permite.
2. Muestra jugada de la tabla, jugada del cálculo y diferencia entre ambas.
3. Avisa cuando no coinciden.
4. **Evaluar "Cobrar":** se ingresa el valor ofrecido. VE de cobrar = (valor ofrecido / apuesta) - 1. Solo conviene si supera el VE de la mejor jugada. Se supone que el botón muestra el total que recibes. JuanJo no está seguro de que la mesa lo permita, así que es opcional.

**Sesiones y dinero**
1. Por mano: apuesta, cartas, jugada hecha, jugada óptima, resultado en pesos.
2. Costo del error = (VE óptimo - VE de lo que hizo) x apuesta.
3. Por jugador: saldo inicial, saldo actual, total apostado, ganancia o pérdida neta.
4. Gráfica: resultado real contra resultado esperado. La distancia entre las dos líneas es suerte.
5. Jugadores con apodo, y solo si aceptan que se registre su dinero.
6. Límite de pérdida por sesión, opcional: avisa al 80% y al 100%.

**Inicio y demo**
1. Tabla básica interactiva: al tocar una casilla explica por qué.
2. Partida de ejemplo cargada, para que un reclutador la vea sin ingresar datos.

## 3. Cómo se calcula
1. **Probabilidad de una carta** = cuántas quedan de ese valor / cartas que quedan.
2. **Crupier (recursivo).** Caso base: tiene 17 o más, o se pasó. Caso recursivo: por cada valor posible, saca la carta, la descuenta del zapato y se llama otra vez. Suma cada resultado multiplicado por su probabilidad.
3. **Plantarse** = P(ganar) - P(perder), usando los resultados del crupier. El empate vale 0.
4. **Pedir (recursivo)** = promedio, por cada carta posible, del mejor VE de la mano nueva. Pasarse vale -1.
5. **Doblar** = una sola carta y plantarse, multiplicado por 2.
6. **Dividir** = aproximación inicial: 2 x VE de una mano que empieza con una de las cartas.
7. **Retirarse** = -0.5 fijo.
8. En esta mesa el crupier no revisa ni con as ni con 10: la carta tapada que completa su blackjack sigue siendo posible y cuenta como derrota. Si una mesa sí revisa, esa carta tapada se excluye.
9. Guardar resultados repetidos (memoización) para que sea rápido.

## 4. Pruebas de aceptación
Calculadas con código exacto para la mesa de referencia, sin otras cartas vistas. Tolerancia 0.001.

**Prueba principal:** jugando siempre lo óptimo con el zapato completo, el retorno total da 99.28% (99.285%). Corregido el 30/12/2026: antes decía 99.29%, calculado con un crupier que revisaba con as.

**Tabla básica de esta mesa** (P pedir, Q quedarse o plantarse, D doblar, S dividir)
| Tu mano | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | A |
|---|---|---|---|---|---|---|---|---|---|---|
| 8 o menos | P | P | P | P | P | P | P | P | P | P |
| 9 | P | D | D | D | D | P | P | P | P | P |
| 10 | D | D | D | D | D | D | D | D | P | P |
| 11 | D | D | D | D | D | D | D | D | P | P |
| 12 | P | P | Q | Q | Q | P | P | P | P | P |
| 13 a 16 | Q | Q | Q | Q | Q | P | P | P | P | P |
| 17 o más | Q | Q | Q | Q | Q | Q | Q | Q | Q | Q |
| A+2 | P | P | P | D | D | P | P | P | P | P |
| A+3 | P | P | P | D | D | P | P | P | P | P |
| A+4 | P | P | D | D | D | P | P | P | P | P |
| A+5 | P | P | D | D | D | P | P | P | P | P |
| A+6 | P | D | D | D | D | P | P | P | P | P |
| A+7 | Q | D | D | D | D | Q | Q | P | P | P |
| A+8, A+9 | Q | Q | Q | Q | Q | Q | Q | Q | Q | Q |
| A+A | S | S | S | S | S | S | S | S | S | P |
| 2+2, 3+3 | P | P | S | S | S | S | P | P | P | P |
| 4+4 | P | P | P | P | P | P | P | P | P | P |
| 5+5 | D | D | D | D | D | D | D | D | P | P |
| 6+6 | P | S | S | S | S | P | P | P | P | P |
| 7+7 | S | S | S | S | S | S | P | P | P | P |
| 8+8 | S | S | S | S | S | S | S | S | P | P |
| 9+9 | S | S | S | S | S | Q | S | S | Q | Q |
| 10+10 | Q | Q | Q | Q | Q | Q | Q | Q | Q | Q |

Si ya tienes tres cartas o más, donde dice D se pide; con A+7 se planta.

**El crupier se pasa, por carta visible** (con 10 y A no revisó: su blackjack se cuenta aparte; con A es el 30.8%)
| 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | A |
|---|---|---|---|---|---|---|---|---|---|
| 35.4% | 37.4% | 39.6% | 41.8% | 42.3% | 26.2% | 24.4% | 22.9% | 21.2% | 11.5% |

**Valor esperado por peso apostado**
| Mano | Crupier | Plantarse | Pedir | Doblar | Mejor |
|---|---|---|---|---|---|
| 10+6 | 10 | -0.576 | -0.572 | -1.144 | Pedir |
| 6+5 | 6 | -0.152 | 0.339 | 0.679 | Doblar |
| 6+5 | 10 | -0.577 | 0.032 | 0.010 | Pedir |
| 10+2 | 3 | -0.254 | -0.232 | -0.464 | Pedir |

**La tabla cambia con las reglas: 8+8 contra 10**
| Regla | Pedir | Dividir (aprox.) | Mejor |
|---|---|---|---|
| El crupier revisa | -0.537 | -0.494 | Dividir |
| El crupier no revisa y pierdes toda la apuesta (esta mesa) | -0.572 | -0.611 | Pedir |

**El conteo cambia la jugada: 10+6 contra 10**
| Ya salieron | Plantarse | Pedir | Mejor |
|---|---|---|---|
| 20 cartas de valor 10 | -0.576 | -0.544 | Pedir |
| Diez 5 y diez 4 | -0.592 | -0.638 | Plantarse |

Otras: la suma de probabilidades siempre da 1, y el zapato nunca queda en negativo.

## 5. Tamaño de apuesta (Kelly)
Fracción del saldo = ventaja / varianza. En blackjack la varianza es cercana a 1.3.

- Ventaja negativa: la apuesta óptima es 0. Es el caso normal.
- Ventaja de 1%: 0.01 / 1.3 = 0.77% del saldo. Con $200.000, unos $1.500.
- Si el mínimo de la mesa supera ese valor, el sistema muestra "no apostar".
- Con ventaja de 1%, un mínimo de $10.000 pide un saldo de $1.300.000, y uno de $25.000 pide $3.250.000.

Kelly maximiza crecimiento cuando hay ventaja; no la crea.

## 6. Variables evaluadas
| Variable | ¿Entra? | Motivo |
|---|---|---|
| Reglas de la mesa | Sí, v1 | Cambian la tabla |
| Conteo completo o incompleto | Sí, v1 | Define cuánto confiar en el cálculo |
| Total apostado y manos por hora | Sí, v1 | Pérdida esperada = total apostado x ventaja de la casa |
| Tamaño de muestra | Sí, v1 | 100 manos sirven para ver errores, no para probar que se gana |
| Apuesta después de perder | Sí, v1 | Detecta si alguien sube para recuperar |
| Penetración (carta de corte) | Sí, v1 | Define si el conteo sirve |
| Riesgo de quedar en cero | v2 | Necesita simulación |
| Apuestas laterales | v2 | Cálculo aparte |
| Bonos | v2 | Dependen de los requisitos de apuesta |
| Rachas, "mesa caliente", puesto en la mesa | No | No cambian el valor esperado |
| Cómo juegan los demás | No | Solo importan las cartas que muestran |
| Palo de la carta | Solo para estimar mazos | No afecta la mano |

## 7. Orden de trabajo
1. Zapato y pruebas
2. Probabilidades del crupier y pruebas
3. Plantarse, pedir, doblar
4. Dividir y evaluar "Cobrar"
5. Tabla de inicio
6. Pantalla de mesa
7. Sesiones y dinero
8. Demo y despliegue

## 8. Primer mensaje para Claude Code
```text
/especificar
Lee docs/especificacion-blackjack.md. Divide el proyecto en tareas pequeñas siguiendo la sección 7.
El paquete motor (zapato y calculador) lo escribo yo: ahí solo dame pistas y revisa. No escribas esa solución.
La interfaz, la base de datos y la configuración sí las implementas tú.
Los valores de la sección 4 son las pruebas de aceptación: no los cambies para que pasen.
Las reglas de la mesa están en la sección 1. Si algo no está ahí, pregúntame; no lo supongas.
```
