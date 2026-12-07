import { Injectable, computed, inject, signal } from '@angular/core';
import { KEYCLOAK } from './keycloak';

export type Rol = 'autor' | 'moderador';

export interface Usuario {
  /** El `sub` del token: el mismo id que usan los servicios como autor. */
  readonly id: string;
  readonly nombre: string;
  readonly roles: readonly Rol[];
}

const ROLES_DE_LA_APLICACION: readonly Rol[] = ['autor', 'moderador'];

/** Margen para renovar: un token que vence en menos de esto se cambia antes de usarlo. */
const SEGUNDOS_DE_MARGEN = 30;

export class SesionExpiradaError extends Error {
  constructor() {
    super('La sesión expiró');
    this.name = 'SesionExpiradaError';
  }
}

/**
 * Sesión del usuario (HU-08) con Keycloak: Authorization Code + PKCE contra el cliente público
 * `cartelera-app`.
 *
 * Toda la aplicación exige sesión (los servicios responden 401 sin token), así que se inicia con
 * `login-required` antes de mostrar nada. Los roles aquí solo deciden qué se ve: quien autoriza
 * de verdad es cada servicio (CACM-40).
 */
@Injectable({ providedIn: 'root' })
export class AuthStore {
  private readonly keycloak = inject(KEYCLOAK);

  private readonly usuarioActual = signal<Usuario | null>(null);
  private readonly sinConexion = signal(false);
  private readonly rechazada = signal(false);

  readonly usuario = this.usuarioActual.asReadonly();
  readonly autenticado = computed(() => this.usuarioActual() !== null);
  readonly esAutor = computed(() => this.tieneRol('autor'));
  readonly esModerador = computed(() => this.tieneRol('moderador'));
  /** Keycloak no respondió al iniciar: la app muestra un aviso en vez de quedarse en blanco. */
  readonly errorDeConexion = this.sinConexion.asReadonly();
  /** Un servicio rechazó el token (401) aunque el navegador lo creía válido. */
  readonly sesionRechazada = this.rechazada.asReadonly();

  /** Página de llegada según el rol: el moderador a su escritorio, el autor a la cartelera. */
  readonly inicio = computed(() => (this.esModerador() ? '/moderacion' : '/cartelera'));

  /** Se corre una vez antes de mostrar la app (provideAppInitializer). */
  async iniciar(): Promise<void> {
    this.keycloak.onTokenExpired = () => {
      this.token().catch(() => undefined);
    };
    this.keycloak.onAuthLogout = () => this.usuarioActual.set(null);
    try {
      const autenticado = await this.keycloak.init({
        onLoad: 'login-required',
        pkceMethod: 'S256',
        checkLoginIframe: false,
      });
      if (autenticado) {
        this.leerUsuario();
      }
    } catch {
      this.sinConexion.set(true);
    }
  }

  /**
   * Token vigente para una petición. Si vence en menos de 30 s lo renueva con el refresh token;
   * si ya no se puede (la sesión de Keycloak terminó), manda a iniciar sesión de nuevo.
   */
  async token(): Promise<string> {
    try {
      if (await this.keycloak.updateToken(SEGUNDOS_DE_MARGEN)) {
        this.leerUsuario();
      }
    } catch {
      await this.sesionExpirada();
      throw new SesionExpiradaError();
    }
    const token = this.keycloak.token;
    if (!token) {
      await this.sesionExpirada();
      throw new SesionExpiradaError();
    }
    return token;
  }

  marcarSesionRechazada(): void {
    this.rechazada.set(true);
  }

  async sesionExpirada(): Promise<void> {
    this.usuarioActual.set(null);
    await this.keycloak.login({ redirectUri: window.location.href });
  }

  async cerrarSesion(): Promise<void> {
    this.usuarioActual.set(null);
    await this.keycloak.logout({ redirectUri: window.location.origin });
  }

  private tieneRol(rol: Rol): boolean {
    return this.usuarioActual()?.roles.includes(rol) ?? false;
  }

  private leerUsuario(): void {
    const datos = this.keycloak.tokenParsed;
    if (!datos?.sub) {
      this.usuarioActual.set(null);
      return;
    }
    const roles = (datos.realm_access?.roles ?? []).filter((rol): rol is Rol =>
      (ROLES_DE_LA_APLICACION as readonly string[]).includes(rol),
    );
    const nombre =
      [datos['name'], datos['preferred_username']].find(
        (valor): valor is string => typeof valor === 'string' && valor.trim() !== '',
      ) ?? datos.sub;
    this.usuarioActual.set({ id: datos.sub, nombre, roles });
    this.rechazada.set(false);
  }
}
