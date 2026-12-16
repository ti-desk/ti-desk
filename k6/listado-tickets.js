// Prueba de carga del listado de tickets (RF-05). Sprint 5, S5-14, issue #122.
//
// Meta del plan de pruebas: p95 < 500 ms con 10 000 tickets y 20 usuarios concurrentes.
// Los datos salen del perfil "carga" (db/seed-carga, TID-56): usuarios carga.usuario01 a 20
// y 10 000 tickets. La contraseña NO está en el repositorio: se pasa con CARGA_CONTRASENA.
//
// Variables de entorno:
//   CARGA_CONTRASENA  (obligatoria) contraseña de los usuarios de carga
//   BASE_URL          dirección de la API (por defecto http://localhost:8080)
//   ESCENARIO         listado (por defecto), creacion o ambos
//   DURACION          duración de la prueba (por defecto 2m; los tokens duran 30 min)
//   PAUSA             segundos de pausa entre consultas de cada usuario (por defecto 1)
//
// Ejemplo: k6 run -e CARGA_CONTRASENA=... --summary-export=resumen.json k6/listado-tickets.js

import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const CONTRASENA = __ENV.CARGA_CONTRASENA;
const ESCENARIO = __ENV.ESCENARIO || 'listado';
const DURACION = __ENV.DURACION || '2m';
const PAUSA = Number(__ENV.PAUSA === undefined ? 1 : __ENV.PAUSA);
const USUARIOS = 20;
const USUARIOS_QUE_CREAN = 5;

const escenarios = {};
const umbrales = {};

if (ESCENARIO === 'listado' || ESCENARIO === 'ambos') {
  escenarios.listado = {
    executor: 'constant-vus', vus: USUARIOS, duration: DURACION,
    exec: 'listado', tags: { operacion: 'listado' },
  };
  umbrales['http_req_duration{operacion:listado}'] = ['p(95)<500'];
  umbrales['http_req_failed{operacion:listado}'] = ['rate<0.01'];
}
if (ESCENARIO === 'creacion' || ESCENARIO === 'ambos') {
  escenarios.creacion = {
    executor: 'constant-vus', vus: USUARIOS_QUE_CREAN, duration: DURACION,
    exec: 'creacion', tags: { operacion: 'creacion' },
  };
  umbrales['http_req_duration{operacion:creacion}'] = ['p(95)<500'];
  umbrales['http_req_failed{operacion:creacion}'] = ['rate<0.01'];
}
if (Object.keys(escenarios).length === 0) {
  throw new Error('ESCENARIO debe ser listado, creacion o ambos');
}
umbrales.checks = ['rate>0.99'];

export const options = { scenarios: escenarios, thresholds: umbrales };

const JSON_HEADERS = { 'Content-Type': 'application/json' };

// Consultas que hace un usuario real: la primera página, filtros y orden, y páginas más lejanas.
const CONSULTAS = [
  '',
  '?estado=ABIERTO',
  '?estado=EN_PROCESO',
  '?prioridad=ALTA',
  '?vencido=true',
  '?sort=fechaLimiteSla,asc',
  '?page=5&size=20',
  '?page=20&size=20',
];

export function setup() {
  if (!CONTRASENA) {
    throw new Error('Falta CARGA_CONTRASENA (la contraseña de los usuarios de carga)');
  }
  const tokens = [];
  for (let i = 1; i <= USUARIOS; i++) {
    const correo = `carga.usuario${String(i).padStart(2, '0')}@unistmo.edu.mx`;
    const respuesta = http.post(
      `${BASE_URL}/api/v1/auth/login`,
      JSON.stringify({ correo, contrasena: CONTRASENA }),
      { headers: JSON_HEADERS, tags: { operacion: 'login' } },
    );
    if (respuesta.status !== 200) {
      throw new Error(`Login de ${correo}: HTTP ${respuesta.status}. ¿Se levantó con el perfil carga?`);
    }
    tokens.push(respuesta.json('token'));
  }
  return { tokens };
}

function cabeceras(datos) {
  // Cada usuario virtual usa siempre la sesión del mismo usuario de carga.
  const token = datos.tokens[(__VU - 1) % datos.tokens.length];
  return { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' };
}

export function listado(datos) {
  const consulta = CONSULTAS[Math.floor(Math.random() * CONSULTAS.length)];
  const respuesta = http.get(`${BASE_URL}/api/v1/tickets${consulta}`, {
    headers: cabeceras(datos), tags: { operacion: 'listado' },
  });
  check(respuesta, {
    'listado: 200': (r) => r.status === 200,
    'listado: trae la página': (r) => Array.isArray(r.json('contenido')),
  });
  sleep(PAUSA);
}

export function creacion(datos) {
  const cuerpo = JSON.stringify({
    titulo: `Prueba de carga k6 ${__VU}-${__ITER}`,
    descripcion: 'Ticket creado por la prueba de carga del Sprint 5 (k6).',
    categoria: 'EQUIPO',
    prioridad: 'MEDIA',
  });
  const respuesta = http.post(`${BASE_URL}/api/v1/tickets`, cuerpo, {
    headers: cabeceras(datos), tags: { operacion: 'creacion' },
  });
  check(respuesta, {
    'creación: 201': (r) => r.status === 201,
    'creación: trae folio': (r) => typeof r.json('folio') === 'string',
  });
  sleep(PAUSA);
}
