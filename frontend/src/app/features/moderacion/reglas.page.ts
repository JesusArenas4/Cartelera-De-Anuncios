import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  LARGO_MAXIMO_CATEGORIA,
  LARGO_MAXIMO_TERMINO,
  ModeracionApi,
  ReglaMarcado,
} from '../../core/api/moderacion.api';
import { ErrorApi, ProblemDetail } from '../../core/api/problema-api';

/** Categorías que se ofrecen al escribir; el moderador puede usar otra. */
const CATEGORIAS_SUGERIDAS = ['fraude', 'insulto', 'spam'];

/**
 * Reglas de marcado (HU-23): el moderador las consulta, agrega y desactiva para ajustar qué se
 * marca. Desactivar no cambia los casos ya creados: su evidencia es una copia (HU-14).
 *
 * Quién puede hacerlo lo decide el backend: si responde 403, aquí solo se muestra su detalle.
 */
@Component({
  selector: 'app-reglas-page',
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p><a routerLink="/moderacion">← Volver a la cola</a></p>
    <h1>Reglas de marcado</h1>
    <p>
      Una publicación nueva que contenga el término de una regla activa entra a la cola para que la
      revise un moderador. Desactivar una regla no cambia los casos ya creados.
    </p>

    <section aria-labelledby="titulo-nueva-regla">
      <h2 id="titulo-nueva-regla">Agregar regla</h2>
      <form [formGroup]="formulario" (ngSubmit)="agregar()" novalidate>
        <label for="regla-termino">Término</label>
        <input
          id="regla-termino"
          type="text"
          formControlName="termino"
          [attr.maxlength]="largoTermino"
          required
        />
        @if (formulario.controls.termino.touched && vacio('termino')) {
          <small>Escriba el término.</small>
        }

        <label for="regla-categoria">Categoría</label>
        <input
          id="regla-categoria"
          type="text"
          formControlName="categoriaSenal"
          list="categorias-regla"
          [attr.maxlength]="largoCategoria"
          required
        />
        <datalist id="categorias-regla">
          @for (categoria of categorias(); track categoria) {
            <option [value]="categoria"></option>
          }
        </datalist>
        @if (formulario.controls.categoriaSenal.touched && vacio('categoriaSenal')) {
          <small>Escriba la categoría.</small>
        }

        <button type="submit" [disabled]="enviando()">
          {{ enviando() ? 'Agregando…' : 'Agregar regla' }}
        </button>
      </form>
    </section>

    @if (error(); as problema) {
      <p role="alert">
        {{ problema.detail ?? problema.title ?? 'No se pudo completar la acción.' }}
      </p>
    }
    @if (aviso(); as mensaje) {
      <p role="status">{{ mensaje }}</p>
    }

    @if (cargando()) {
      <p>Cargando reglas…</p>
    } @else if (reglas().length === 0 && !error()) {
      <p>No hay reglas de marcado.</p>
    } @else if (reglas().length > 0) {
      <table>
        <caption>
          {{
            activas()
          }}
          de
          {{
            reglas().length
          }}
          reglas activas
        </caption>
        <thead>
          <tr>
            <th scope="col">Término</th>
            <th scope="col">Categoría</th>
            <th scope="col">Estado</th>
            <th scope="col"><span class="oculto">Acción</span></th>
          </tr>
        </thead>
        <tbody>
          @for (regla of reglas(); track regla.id) {
            <tr [class.inactiva]="!regla.activa">
              <td>{{ regla.termino }}</td>
              <td>{{ regla.categoriaSenal }}</td>
              <td>{{ regla.activa ? 'Activa' : 'Desactivada' }}</td>
              <td>
                @if (regla.activa) {
                  <button
                    type="button"
                    (click)="desactivar(regla)"
                    [disabled]="desactivando() === regla.id"
                    [attr.aria-label]="'Desactivar la regla ' + regla.termino"
                  >
                    {{ desactivando() === regla.id ? 'Desactivando…' : 'Desactivar' }}
                  </button>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    }
  `,
  styles: `
    form {
      display: grid;
      grid-template-columns: max-content minmax(12rem, 24rem);
      gap: 0.5rem 0.75rem;
      align-items: center;
    }
    form small,
    form button {
      grid-column: 2;
      justify-self: start;
    }
    table {
      border-collapse: collapse;
      margin-top: 1rem;
    }
    caption {
      text-align: left;
      font-weight: 600;
      padding-bottom: 0.5rem;
    }
    th,
    td {
      border-bottom: 1px solid #d0d0d0;
      padding: 0.4rem 0.75rem;
      text-align: left;
    }
    .inactiva {
      color: #6b6b6b;
    }
    .oculto {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip: rect(0 0 0 0);
    }
  `,
})
export class ReglasPage implements OnInit {
  private readonly api = inject(ModeracionApi);

  protected readonly largoTermino = LARGO_MAXIMO_TERMINO;
  protected readonly largoCategoria = LARGO_MAXIMO_CATEGORIA;

  protected readonly reglas = signal<readonly ReglaMarcado[]>([]);
  protected readonly cargando = signal(true);
  protected readonly enviando = signal(false);
  protected readonly desactivando = signal<string | null>(null);
  protected readonly error = signal<ProblemDetail | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly activas = computed(() => this.reglas().filter((r) => r.activa).length);
  /** Las sugeridas más las que ya usan las reglas, sin repetir. */
  protected readonly categorias = computed(() =>
    [...new Set([...CATEGORIAS_SUGERIDAS, ...this.reglas().map((r) => r.categoriaSenal)])].sort(),
  );

  protected readonly formulario = inject(FormBuilder).nonNullable.group({
    termino: ['', [Validators.required, Validators.maxLength(LARGO_MAXIMO_TERMINO)]],
    categoriaSenal: ['', [Validators.required, Validators.maxLength(LARGO_MAXIMO_CATEGORIA)]],
  });

  ngOnInit(): void {
    this.api.reglas().subscribe({
      next: (reglas) => {
        this.reglas.set(reglas);
        this.cargando.set(false);
      },
      error: (err: unknown) => {
        this.error.set(problemaDe(err));
        this.cargando.set(false);
      },
    });
  }

  protected vacio(campo: 'termino' | 'categoriaSenal'): boolean {
    return this.formulario.controls[campo].value.trim().length === 0;
  }

  protected agregar(): void {
    this.formulario.markAllAsTouched();
    this.error.set(null);
    this.aviso.set(null);
    if (this.vacio('termino') || this.vacio('categoriaSenal') || this.formulario.invalid) return;

    const { termino, categoriaSenal } = this.formulario.getRawValue();
    this.enviando.set(true);
    this.api.agregarRegla(termino.trim(), categoriaSenal.trim()).subscribe({
      next: (creada) => {
        this.reglas.update((reglas) => porId([...reglas, creada]));
        this.formulario.reset({ termino: '', categoriaSenal: '' });
        this.enviando.set(false);
        this.aviso.set(`Regla «${creada.termino}» agregada.`);
      },
      error: (err: unknown) => {
        this.error.set(problemaDe(err));
        this.enviando.set(false);
      },
    });
  }

  protected desactivar(regla: ReglaMarcado): void {
    this.error.set(null);
    this.aviso.set(null);
    this.desactivando.set(regla.id);
    this.api.desactivarRegla(regla.id).subscribe({
      next: (desactivada) => {
        this.reglas.update((reglas) =>
          reglas.map((r) => (r.id === desactivada.id ? desactivada : r)),
        );
        this.desactivando.set(null);
        this.aviso.set(`Regla «${desactivada.termino}» desactivada.`);
      },
      error: (err: unknown) => {
        this.error.set(problemaDe(err));
        this.desactivando.set(null);
      },
    });
  }
}

function porId(reglas: ReglaMarcado[]): ReglaMarcado[] {
  return reglas.sort((a, b) => a.id.localeCompare(b.id));
}

function problemaDe(err: unknown): ProblemDetail {
  return err instanceof ErrorApi ? err.problema : { title: 'Error inesperado', status: 0 };
}
