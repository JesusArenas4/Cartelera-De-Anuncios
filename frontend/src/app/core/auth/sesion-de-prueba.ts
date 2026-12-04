import { Provider } from '@angular/core';
import type Keycloak from 'keycloak-js';
import { KEYCLOAK } from './keycloak';

export interface DatosDeSesion {
  readonly sub?: string;
  readonly roles?: readonly string[];
  readonly nombre?: string;
  readonly token?: string;
}

/**
 * Keycloak falso para las pruebas: no hace redirecciones ni llamadas de red y anota lo que se le
 * pidió. Sin `sub` se comporta como un usuario que todavía no inició sesión.
 */
export class KeycloakDePrueba {
  authenticated = false;
  token?: string;
  tokenParsed?: Record<string, unknown>;
  onTokenExpired?: () => void;
  onAuthLogout?: () => void;

  falloAlIniciar = false;
  falloAlRenovar = false;
  renovadoAlPedir = false;

  readonly opcionesDeInicio: unknown[] = [];
  readonly renovaciones: number[] = [];
  readonly inicios: unknown[] = [];
  readonly cierres: unknown[] = [];

  constructor(private readonly datos: DatosDeSesion = {}) {}

  async init(opciones?: unknown): Promise<boolean> {
    this.opcionesDeInicio.push(opciones);
    if (this.falloAlIniciar) {
      throw new Error('Keycloak no responde');
    }
    if (!this.datos.sub) {
      return false;
    }
    this.authenticated = true;
    this.token = this.datos.token ?? 'token-de-prueba';
    this.tokenParsed = {
      sub: this.datos.sub,
      preferred_username: this.datos.nombre,
      realm_access: { roles: [...(this.datos.roles ?? [])] },
    };
    return true;
  }

  async updateToken(margen: number): Promise<boolean> {
    this.renovaciones.push(margen);
    if (this.falloAlRenovar) {
      throw new Error('La sesión de Keycloak terminó');
    }
    return this.renovadoAlPedir;
  }

  async login(opciones?: unknown): Promise<void> {
    this.inicios.push(opciones);
  }

  async logout(opciones?: unknown): Promise<void> {
    this.cierres.push(opciones);
  }
}

/** Provider que reemplaza la instancia real de keycloak-js por la falsa. */
export function proveerKeycloak(falso: KeycloakDePrueba): Provider {
  return { provide: KEYCLOAK, useValue: falso as unknown as Keycloak };
}
