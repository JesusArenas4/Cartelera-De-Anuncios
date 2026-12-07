// CACM-57 · Medición RQ-03 Desempeño: GET /api/publicaciones con 20 clientes durante 60 s.
//
// Dos corridas, una por página:
//   PAGINA=1    primera página de la cartelera
//   PAGINA=100  página 100: el setup recorre el cursor 99 veces y todos piden esa página
//
// Meta: p95 < 400 ms, ≥ 80 req/s sostenidas y sin errores. Si no se cumple, k6 termina con
// código distinto de 0 (los thresholds de abajo).
//
// Requisitos: el sistema levantado con `docker compose up` (con la siembra de CACM-22) y una
// contraseña para autor1 (ver docs/mediciones.md). Se corre con la imagen oficial de k6:
//
//   docker run --rm --network host -v "$PWD/perf:/perf" \
//     -e PAGINA=1 -e CLAVE_AUTOR=... grafana/k6 run /perf/cartelera.js
//
// Variables: PAGINA (1 por defecto), CLAVE_AUTOR (obligatoria), USUARIO (autor1),
// SERVICIO (http://localhost:8080), KEYCLOAK (http://localhost:8180).
import http from 'k6/http';
import { check, fail } from 'k6';

const PAGINA = Number(__ENV.PAGINA || 1);
const SERVICIO = __ENV.SERVICIO || 'http://localhost:8080';
const KEYCLOAK = __ENV.KEYCLOAK || 'http://localhost:8180';
const USUARIO = __ENV.USUARIO || 'autor1';
const TAMANO = 20;

export const options = {
  scenarios: {
    cartelera: {
      executor: 'constant-vus',
      vus: 20,
      duration: '60s',
    },
  },
  thresholds: {
    'http_req_duration{pagina:cartelera}': ['p(95)<400'],
    'http_reqs{pagina:cartelera}': ['rate>=80'],
    'http_req_failed{pagina:cartelera}': ['rate<0.01'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

/** Token de autor1 por direct grant (el cliente cartelera-app lo permite). Dura 5 minutos. */
function token() {
  if (!__ENV.CLAVE_AUTOR) {
    fail('Falta CLAVE_AUTOR: la contraseña de autor1 (ver docs/mediciones.md)');
  }
  const respuesta = http.post(`${KEYCLOAK}/realms/cartelera/protocol/openid-connect/token`, {
    grant_type: 'password',
    client_id: 'cartelera-app',
    username: USUARIO,
    password: __ENV.CLAVE_AUTOR,
  });
  if (respuesta.status !== 200) {
    fail(`Keycloak no entregó el token (${respuesta.status}): revise usuario y contraseña`);
  }
  return respuesta.json('access_token');
}

/** Recorre el cursor hasta la página pedida; devuelve el cursor de esa página (null para la 1). */
function cursorDeLaPagina(cabeceras, pagina) {
  let cursor = null;
  for (let actual = 1; actual < pagina; actual++) {
    const url = `${SERVICIO}/api/publicaciones?tamano=${TAMANO}` +
      (cursor ? `&cursor=${encodeURIComponent(cursor)}` : '');
    const respuesta = http.get(url, { headers: cabeceras, tags: { pagina: 'preparacion' } });
    if (respuesta.status !== 200) {
      fail(`No se pudo recorrer la cartelera en la página ${actual} (${respuesta.status})`);
    }
    cursor = respuesta.json('siguienteCursor');
    if (!cursor) {
      fail(`La cartelera solo tiene ${actual} páginas: ¿se cargó la siembra (CACM-22)?`);
    }
  }
  return cursor;
}

export function setup() {
  const cabeceras = { Authorization: `Bearer ${token()}` };
  const cursor = cursorDeLaPagina(cabeceras, PAGINA);
  const url = `${SERVICIO}/api/publicaciones?tamano=${TAMANO}` +
    (cursor ? `&cursor=${encodeURIComponent(cursor)}` : '');
  return { url, cabeceras };
}

export default function (datos) {
  const respuesta = http.get(datos.url, { headers: datos.cabeceras, tags: { pagina: 'cartelera' } });
  check(respuesta, {
    'responde 200': (r) => r.status === 200,
    'trae 20 publicaciones': (r) => r.status === 200 && r.json('elementos').length === TAMANO,
  });
}

export function handleSummary(resumen) {
  const m = resumen.metrics;
  const duracion = m['http_req_duration{pagina:cartelera}'].values;
  const peticiones = m['http_reqs{pagina:cartelera}'].values;
  const fallidas = m['http_req_failed{pagina:cartelera}'].values;
  const fila = {
    pagina: PAGINA,
    p95_ms: Number(duracion['p(95)'].toFixed(1)),
    mediana_ms: Number(duracion.med.toFixed(1)),
    max_ms: Number(duracion.max.toFixed(1)),
    req_por_s: Number(peticiones.rate.toFixed(1)),
    peticiones: peticiones.count,
    tasa_errores: fallidas.rate,
  };
  return {
    stdout: `\nRQ-03 · página ${PAGINA}: p95 ${fila.p95_ms} ms, ${fila.req_por_s} req/s, ` +
      `errores ${(fila.tasa_errores * 100).toFixed(2)} %\n` + JSON.stringify(fila) + '\n',
    [`/perf/resultados/pagina-${PAGINA}.json`]: JSON.stringify(resumen, null, 2),
  };
}
