import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { problemDetailInterceptor } from '../../core/api/problem-detail.interceptor';
import { GaleriaImagenes } from './galeria-imagenes';

describe('GaleriaImagenes (HU-10)', () => {
  let backend: HttpTestingController;
  let creadas: string[];
  let liberadas: string[];
  const createOriginal = URL.createObjectURL;
  const revokeOriginal = URL.revokeObjectURL;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [GaleriaImagenes],
      providers: [
        provideHttpClient(withInterceptors([problemDetailInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    creadas = [];
    liberadas = [];
    URL.createObjectURL = () => {
      const url = `blob:prueba/${creadas.length}`;
      creadas.push(url);
      return url;
    };
    URL.revokeObjectURL = (url: string) => {
      liberadas.push(url);
    };
  });

  afterEach(() => {
    backend.verify();
    URL.createObjectURL = createOriginal;
    URL.revokeObjectURL = revokeOriginal;
  });

  function crear(publicacionId: number, cantidad: number) {
    const fixture = TestBed.createComponent(GaleriaImagenes);
    fixture.componentRef.setInput('publicacionId', publicacionId);
    fixture.componentRef.setInput('cantidad', cantidad);
    fixture.detectChanges();
    return { fixture, host: fixture.nativeElement as HTMLElement };
  }

  it('pide cada imagen por HttpClient como blob y la muestra con una URL local', async () => {
    const { fixture, host } = crear(7, 2);
    expect(host.textContent).toContain('Cargando imagen 1…');

    const primera = backend.expectOne('/api/publicaciones/7/imagenes/0');
    const segunda = backend.expectOne('/api/publicaciones/7/imagenes/1');
    expect(primera.request.responseType).toBe('blob');
    primera.flush(new Blob([new Uint8Array([0xff, 0xd8, 0xff])], { type: 'image/jpeg' }));
    segunda.flush(new Blob([new Uint8Array([0x89, 0x50])], { type: 'image/png' }));
    await fixture.whenStable();

    const imagenes = Array.from(host.querySelectorAll('img'));
    expect(imagenes.map((img) => img.getAttribute('src'))).toEqual([
      'blob:prueba/0',
      'blob:prueba/1',
    ]);
    expect(imagenes.map((img) => img.getAttribute('alt'))).toEqual([
      'Imagen 1 de 2',
      'Imagen 2 de 2',
    ]);
  });

  it('una imagen que responde 404 se muestra como no disponible y no tumba las demás', async () => {
    const { fixture, host } = crear(7, 2);

    backend
      .expectOne('/api/publicaciones/7/imagenes/0')
      .flush(new Blob(['x'], { type: 'image/jpeg' }));
    backend
      .expectOne('/api/publicaciones/7/imagenes/1')
      .flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(host.querySelectorAll('img').length).toBe(1);
    expect(host.textContent).toContain('Imagen 2 no disponible.');
  });

  it('libera las URLs locales al salir de la página', async () => {
    const { fixture } = crear(7, 1);
    backend
      .expectOne('/api/publicaciones/7/imagenes/0')
      .flush(new Blob(['x'], { type: 'image/jpeg' }));
    await fixture.whenStable();

    fixture.destroy();

    expect(liberadas).toEqual(['blob:prueba/0']);
  });
});
