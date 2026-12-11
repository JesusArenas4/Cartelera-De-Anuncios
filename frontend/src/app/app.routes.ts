import { Routes } from '@angular/router';
import { inicioSegunRol, soloModerador } from './core/auth/auth.guards';

/** Cada página se carga bajo demanda: el paquete inicial solo trae el shell. */
export const routes: Routes = [
  // HU-08: el autor llega a la cartelera y el moderador a su escritorio.
  { path: '', pathMatch: 'full', redirectTo: inicioSegunRol },
  {
    path: 'cartelera',
    title: 'Cartelera',
    loadComponent: () => import('./features/cartelera/cartelera.page').then((m) => m.CarteleraPage),
  },
  {
    path: 'publicaciones/:id',
    title: 'Publicación',
    loadComponent: () =>
      import('./features/publicacion/detalle-publicacion.page').then(
        (m) => m.DetallePublicacionPage,
      ),
  },
  {
    path: 'moderacion',
    title: 'Moderación',
    canActivate: [soloModerador],
    loadComponent: () =>
      import('./features/moderacion/moderacion.page').then((m) => m.ModeracionPage),
  },
  {
    path: 'moderacion/casos/:id',
    title: 'Detalle del caso',
    canActivate: [soloModerador],
    loadComponent: () =>
      import('./features/moderacion/detalle-caso.page').then((m) => m.DetalleCasoPage),
  },
  {
    path: 'moderacion/decisiones',
    title: 'Registro de decisiones',
    canActivate: [soloModerador],
    loadComponent: () =>
      import('./features/moderacion/registro-decisiones.page').then(
        (m) => m.RegistroDecisionesPage,
      ),
  },
  {
    path: 'moderacion/ocultas/:id',
    title: 'Publicación oculta',
    canActivate: [soloModerador],
    loadComponent: () =>
      import('./features/moderacion/publicacion-oculta.page').then((m) => m.PublicacionOcultaPage),
  },
  { path: '**', redirectTo: inicioSegunRol },
];
