import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ReglaMarcado } from '../../core/api/moderacion.api';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { ReglasPage } from './reglas.page';

const URL = '/api/moderacion/reglas';

const REGLAS: ReglaMarcado[] = [
  { id: 'R-001', termino: 'estafa', categoriaSenal: 'fraude', activa: true },
  { id: 'R-004', termino: 'idiota', categoriaSenal: 'insulto', activa: false },
];

describe('ReglasPage', () => {
  let backend: HttpTestingController;
  let fixture: ComponentFixture<ReglasPage>;
  let host: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ReglasPage],
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ReglasPage);
    host = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => backend.verify());

  async function cargar(reglas: ReglaMarcado[] = REGLAS): Promise<void> {
    backend.expectOne({ method: 'GET', url: URL }).flush(reglas);
    await fixture.whenStable();
  }

  function filas(): string[][] {
    return [...host.querySelectorAll('tbody tr')].map((tr) =>
      [...tr.querySelectorAll('td')].slice(0, 3).map((td) => td.textContent!.trim()),
    );
  }

  function escribir(selector: string, valor: string): void {
    const campo = host.querySelector<HTMLInputElement>(selector)!;
    campo.value = valor;
    campo.dispatchEvent(new Event('input'));
  }

  function enviar(): void {
    host.querySelector('form')!.dispatchEvent(new Event('submit'));
  }

  it('lista las reglas con su estado y solo ofrece desactivar las activas', async () => {
    await cargar();

    expect(filas()).toEqual([
      ['estafa', 'fraude', 'Activa'],
      ['idiota', 'insulto', 'Desactivada'],
    ]);
    expect(host.querySelector('caption')?.textContent).toContain('1 de 2 reglas activas');
    const botones = [...host.querySelectorAll('tbody button')];
    expect(botones.map((b) => b.getAttribute('aria-label'))).toEqual([
      'Desactivar la regla estafa',
    ]);
  });

  it('sugiere las categorías conocidas y las que ya usan las reglas', async () => {
    await cargar([{ id: 'R-9', termino: 'ganga', categoriaSenal: 'engaño', activa: true }]);

    const opciones = [...host.querySelectorAll('#categorias-regla option')].map((o) =>
      o.getAttribute('value'),
    );
    expect(opciones).toEqual(['engaño', 'fraude', 'insulto', 'spam']);
  });

  it('no envía una regla sin término o sin categoría', async () => {
    await cargar();

    escribir('#regla-termino', '   ');
    enviar();
    await fixture.whenStable();

    backend.expectNone({ method: 'POST', url: URL });
    expect(host.textContent).toContain('Escriba el término.');
    expect(host.textContent).toContain('Escriba la categoría.');
  });

  it('agrega la regla sin espacios de más, la muestra y limpia el formulario', async () => {
    await cargar();

    escribir('#regla-termino', '  Pago por adelantado ');
    escribir('#regla-categoria', 'fraude');
    enviar();
    const peticion = backend.expectOne({ method: 'POST', url: URL });
    expect(peticion.request.body).toEqual({
      termino: 'Pago por adelantado',
      categoriaSenal: 'fraude',
    });
    peticion.flush({
      id: 'R-3F9A1C07',
      termino: 'pago por adelantado',
      categoriaSenal: 'fraude',
      activa: true,
    });
    await fixture.whenStable();

    expect(filas().map((f) => f[0])).toEqual(['estafa', 'idiota', 'pago por adelantado']);
    expect(host.querySelector('[role="status"]')?.textContent).toContain(
      'Regla «pago por adelantado» agregada.',
    );
    expect(host.querySelector<HTMLInputElement>('#regla-termino')!.value).toBe('');
  });

  it('muestra el detalle del 409 cuando el término ya tiene una regla activa', async () => {
    await cargar();

    escribir('#regla-termino', 'ESTAFA');
    escribir('#regla-categoria', 'fraude');
    enviar();
    backend
      .expectOne({ method: 'POST', url: URL })
      .flush(
        {
          title: 'Conflict',
          status: 409,
          detail: 'Ya existe una regla activa con el término «estafa»',
        },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(host.querySelector('[role="alert"]')?.textContent).toContain(
      'Ya existe una regla activa con el término «estafa»',
    );
    expect(filas()).toHaveLength(2);
  });

  it('desactiva una regla y la deja en la lista como desactivada', async () => {
    await cargar();

    host.querySelector<HTMLButtonElement>('tbody button')!.click();
    backend
      .expectOne({ method: 'POST', url: `${URL}/R-001/desactivacion` })
      .flush({ ...REGLAS[0], activa: false });
    await fixture.whenStable();

    expect(filas()[0]).toEqual(['estafa', 'fraude', 'Desactivada']);
    expect(host.querySelectorAll('tbody button')).toHaveLength(0);
    expect(host.querySelector('[role="status"]')?.textContent).toContain(
      'Regla «estafa» desactivada.',
    );
  });

  it('muestra el 403 del backend si quien entra no es moderador', async () => {
    backend
      .expectOne({ method: 'GET', url: URL })
      .flush(
        {
          title: 'Forbidden',
          status: 403,
          detail: 'No tiene permiso para realizar esta operación.',
        },
        { status: 403, statusText: 'Forbidden' },
      );
    await fixture.whenStable();

    expect(host.querySelector('[role="alert"]')?.textContent).toContain(
      'No tiene permiso para realizar esta operación.',
    );
    expect(host.querySelector('table')).toBeNull();
  });
});
