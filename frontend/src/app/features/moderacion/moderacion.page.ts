import { ChangeDetectionStrategy, Component } from '@angular/core';

/** Página de moderación. Vacía en US-13: la cola de revisión llega con su historia. */
@Component({
  selector: 'app-moderacion-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<h1>Moderación</h1>`,
})
export class ModeracionPage {}
