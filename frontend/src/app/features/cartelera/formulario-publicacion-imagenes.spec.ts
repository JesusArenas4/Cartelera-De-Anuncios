import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FormularioPublicacion } from './formulario-publicacion';

describe('FormularioPublicacion - selector de imágenes', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FormularioPublicacion],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('muestra vista previa de hasta 3 imágenes y envía FormData al publicar', () => {
    const fixture = TestBed.createComponent(FormularioPublicacion);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;

    const inputTitulo = el.querySelector('#pub-titulo') as HTMLInputElement;
    inputTitulo.value = 'Vendo libro de cálculo';
    inputTitulo.dispatchEvent(new Event('input'));

    const inputCuerpo = el.querySelector('#pub-cuerpo') as HTMLTextAreaElement;
    inputCuerpo.value = 'Con imágenes adjuntas';
    inputCuerpo.dispatchEvent(new Event('input'));

    const inputArchivo = el.querySelector('#pub-imagenes') as HTMLInputElement;
    const f1 = new File([new Uint8Array([0xff, 0xd8, 0xff])], 'foto1.jpg', { type: 'image/jpeg' });
    const f2 = new File([new Uint8Array([0x89, 0x50, 0x4e, 0x47])], 'foto2.png', {
      type: 'image/png',
    });

    Object.defineProperty(inputArchivo, 'files', { value: [f1, f2], configurable: true });
    inputArchivo.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    const previas = el.querySelectorAll('ul[aria-label="Vista previa de imágenes seleccionadas"] img');
    expect(previas.length).toBe(2);

    (el.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    const req = httpMock.expectOne('/api/publicaciones');
    expect(req.request.method).toBe('POST');
    expect(req.request.body instanceof FormData).toBe(true);
    const body = req.request.body as FormData;
    expect(body.get('titulo')).toBe('Vendo libro de cálculo');
    expect(body.getAll('imagenes').length).toBe(2);

    req.flush({
      id: 101,
      titulo: 'Vendo libro de cálculo',
      cuerpo: 'Con imágenes adjuntas',
      categoria: 'GENERAL',
      autorId: 'u-1',
      estado: 'VISIBLE',
      fechaCreacion: '2026-12-08T18:00:00',
      imagenes: ['publicaciones/1.jpg', 'publicaciones/2.png'],
    });
    fixture.detectChanges();

    expect(
      el.querySelectorAll('ul[aria-label="Vista previa de imágenes seleccionadas"] img').length,
    ).toBe(0);
  });

  it('rechaza seleccionar una cuarta imagen', () => {
    const fixture = TestBed.createComponent(FormularioPublicacion);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const inputArchivo = el.querySelector('#pub-imagenes') as HTMLInputElement;

    const archivos = [1, 2, 3, 4].map(
      (n) => new File([new Uint8Array([0xff, 0xd8, 0xff])], `f${n}.jpg`, { type: 'image/jpeg' }),
    );
    Object.defineProperty(inputArchivo, 'files', { value: archivos, configurable: true });
    inputArchivo.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    expect(el.textContent).toContain('Solo puedes adjuntar hasta 3 imágenes');
  });
});