import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FiltrosCartelera } from './filtros-cartelera';

describe('FiltrosCartelera', () => {
  it('filtra al enviar y limpia al quitar los filtros', async () => {
    TestBed.configureTestingModule({
      imports: [FiltrosCartelera],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const backend = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(FiltrosCartelera);
    await fixture.whenStable();
    const html = fixture.nativeElement as HTMLElement;
    const categoria = html.querySelector<HTMLInputElement>('input[name=categoria]')!;

    categoria.value = 'Ventas';
    html.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    backend.expectOne((r) => r.params.get('categoria') === 'Ventas').flush([]);

    html.querySelector<HTMLButtonElement>('button[type=button]')!.click();
    expect(backend.expectOne('/api/publicaciones').request.params.keys()).toEqual([]);
    expect(categoria.value).toBe('');
    backend.verify();
  });
});
