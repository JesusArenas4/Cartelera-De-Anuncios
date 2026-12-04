import { InjectionToken } from '@angular/core';
import Keycloak from 'keycloak-js';

/**
 * Realm y cliente que configura CACM-10 (keycloak/import/cartelera-realm.json).
 *
 * La URL es la que ve el navegador, tanto con `ng serve` (puerto 4200) como con el compose
 * (nginx en el 4200): Keycloak escucha en el 8180 del equipo. Los servicios validan que el token
 * venga de este mismo emisor (`http://localhost:8180/realms/cartelera`).
 */
export const CONFIGURACION_KEYCLOAK = {
  url: 'http://localhost:8180',
  realm: 'cartelera',
  clientId: 'cartelera-app',
} as const;

/**
 * La instancia de keycloak-js va detrás de un token de inyección para que las pruebas la cambien
 * por una falsa sin red (ver sesion-de-prueba.ts).
 */
export const KEYCLOAK = new InjectionToken<Keycloak>('KEYCLOAK', {
  providedIn: 'root',
  factory: () => new Keycloak(CONFIGURACION_KEYCLOAK),
});
