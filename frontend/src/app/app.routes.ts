import { Routes } from '@angular/router';

/** Cada página se carga bajo demanda: el paquete inicial solo trae el shell. */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'cartelera' },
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
    loadComponent: () =>
      import('./features/moderacion/moderacion.page').then((m) => m.ModeracionPage),
  },
  { path: '**', redirectTo: 'cartelera' },
];
