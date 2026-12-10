import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { DialogoJustificacion, LARGO_MAXIMO_JUSTIFICACION } from './dialogo-justificacion';

@Component({
  selector: 'app-host-justificacion-test',
  imports: [DialogoJustificacion],
  template: `
    <app-dialogo-justificacion
      accion="eliminar"
      (confirmado)="confirmadas.push($event)"
      (cancelado)="cancelaciones = cancelaciones + 1"
    />
  `,
})
class HostJustificacionTest {
  confirmadas: string[] = [];
  cancelaciones = 0;
}

describe('DialogoJustificacion (HU-22)', () => {
  function crear() {
    const fixture = TestBed.createComponent(HostJustificacionTest);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const campo = el.querySelector<HTMLTextAreaElement>('#justificacion')!;
    const boton = (texto: string) =>
      Array.from(el.querySelectorAll('button')).find((b) => b.textContent?.includes(texto))!;
    return { fixture, el, campo, boton };
  }

  function escribir(campo: HTMLTextAreaElement, texto: string): void {
    campo.value = texto;
    campo.dispatchEvent(new Event('input'));
  }

  it('dice qué acción se va a hacer y que quedará registrada', () => {
    const { el } = crear();

    expect(el.querySelector('[role="dialog"]')?.textContent).toContain(
      'Vas a eliminar contenido de otra persona',
    );
    expect(el.textContent).toContain('quedará registrado');
  });

  it('emite la justificación sin espacios sobrantes', () => {
    const { fixture, campo, boton } = crear();

    escribir(campo, '  Datos personales expuestos  ');
    boton('Confirmar y eliminar').click();

    expect(fixture.componentInstance.confirmadas).toEqual(['Datos personales expuestos']);
  });

  it('vacía o solo con espacios no emite y avisa', () => {
    const { fixture, el, campo, boton } = crear();

    escribir(campo, '   ');
    boton('Confirmar y eliminar').click();
    fixture.detectChanges();

    expect(fixture.componentInstance.confirmadas).toEqual([]);
    expect(el.querySelector('[role="alert"]')?.textContent).toContain('obligatoria');
  });

  it('limita el largo al mismo tope del servicio', () => {
    const { campo } = crear();

    expect(campo.getAttribute('maxlength')).toBe(String(LARGO_MAXIMO_JUSTIFICACION));
  });

  it('cancelar emite cancelado', () => {
    const { fixture, boton } = crear();

    boton('Cancelar').click();

    expect(fixture.componentInstance.cancelaciones).toBe(1);
  });
});
