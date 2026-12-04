import { inject } from '@angular/core';
import { CanActivateFn, RedirectFunction, Router } from '@angular/router';
import { AuthStore } from './auth.store';

/**
 * Guards por rol (HU-08). Son comodidad de interfaz: evitan que alguien llegue a una pantalla que
 * no puede usar. La autorización real la hace cada servicio (CACM-40), así que saltarse un guard
 * solo lleva a una pantalla que recibe 403.
 */

/** El escritorio de moderación es solo del moderador; a cualquier otro lo lleva a la cartelera. */
export const soloModerador: CanActivateFn = () => {
  const auth = inject(AuthStore);
  return auth.esModerador() ? true : inject(Router).parseUrl('/cartelera');
};

/** La raíz y las rutas desconocidas llevan a la página de inicio del rol. */
export const inicioSegunRol: RedirectFunction = () => inject(AuthStore).inicio();
