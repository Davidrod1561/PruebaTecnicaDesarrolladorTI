import { Component, OnInit, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { FormsModule, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { ToastService } from '../core/toast.service';
import { ApiError, Poliza, Riesgo, TipoPoliza } from '../core/models';

@Component({
  selector: 'app-polizas',
  imports: [CurrencyPipe, DatePipe, FormsModule, ReactiveFormsModule],
  templateUrl: './polizas.component.html',
})
export class PolizasComponent implements OnInit {

  private api = inject(ApiService);
  private toast = inject(ToastService);
  private fb = inject(NonNullableFormBuilder);
  readonly auth = inject(AuthService);

  readonly polizas = signal<Poliza[]>([]);
  readonly cargando = signal(false);

  filtroTipo = '';
  filtroEstado = '';

  /** Póliza con el panel de riesgos desplegado. */
  readonly polizaExpandida = signal<Poliza | null>(null);
  readonly riesgos = signal<Riesgo[]>([]);

  /** Modal de renovación. */
  readonly polizaARenovar = signal<Poliza | null>(null);
  ipcInput = '';

  /** Modal genérico de confirmación. */
  readonly confirmacion = signal<{ mensaje: string; accion: () => void } | null>(null);

  mostrarFormRiesgo = false;
  readonly formRiesgo = this.fb.group({
    direccionInmueble: ['', Validators.required],
    arrendatario: ['', Validators.required],
  });

  /** Modal de creación de póliza. */
  readonly modalCrear = signal(false);
  readonly formPoliza = this.fb.group({
    tipo: ['INDIVIDUAL' as TipoPoliza, Validators.required],
    tomador: ['', Validators.required],
    fechaInicio: [hoy(), Validators.required],
    vigenciaMeses: [12, [Validators.required, Validators.min(1), Validators.max(120)]],
    canonMensual: [null as number | null, [Validators.required, Validators.min(1)]],
    direccionInmueble: [''],
  });

  get esIndividual(): boolean {
    return this.formPoliza.getRawValue().tipo === 'INDIVIDUAL';
  }

  /** La prima no se digita: es canon mensual x meses de vigencia. */
  get primaEstimada(): number {
    const valores = this.formPoliza.getRawValue();
    return (valores.canonMensual ?? 0) * (valores.vigenciaMeses ?? 0);
  }

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.api.listarPolizas(this.filtroTipo, this.filtroEstado).subscribe({
      next: polizas => {
        this.polizas.set(polizas);
        this.cargando.set(false);
      },
      error: error => {
        this.toast.error(this.mensajeDe(error));
        this.cargando.set(false);
      },
    });
  }

  toggleRiesgos(poliza: Poliza): void {
    if (this.polizaExpandida()?.id === poliza.id) {
      this.polizaExpandida.set(null);
      return;
    }
    this.polizaExpandida.set(poliza);
    this.mostrarFormRiesgo = false;
    this.cargarRiesgos(poliza.id);
  }

  abrirCrear(): void {
    this.formPoliza.reset({
      tipo: 'INDIVIDUAL',
      tomador: '',
      fechaInicio: hoy(),
      vigenciaMeses: 12,
      canonMensual: null,
      direccionInmueble: '',
    });
    this.modalCrear.set(true);
  }

  crearPoliza(): void {
    const valores = this.formPoliza.getRawValue();
    if (this.formPoliza.invalid || valores.canonMensual == null) {
      return;
    }
    if (valores.tipo === 'INDIVIDUAL' && !valores.direccionInmueble.trim()) {
      this.toast.error('Una póliza individual requiere la dirección del inmueble de su único riesgo');
      return;
    }
    this.api.crearPoliza({
      tipo: valores.tipo,
      tomador: valores.tomador.trim(),
      fechaInicio: valores.fechaInicio,
      vigenciaMeses: valores.vigenciaMeses,
      canonMensual: valores.canonMensual,
      direccionInmueble: valores.direccionInmueble.trim() || undefined,
    }).subscribe({
      next: creada => {
        this.toast.exito(`Póliza ${creada.numeroPoliza} creada`);
        this.modalCrear.set(false);
        this.cargar();
      },
      error: error => this.toast.error(this.mensajeDe(error)),
    });
  }

  abrirRenovar(poliza: Poliza): void {
    this.ipcInput = '';
    this.polizaARenovar.set(poliza);
  }

  confirmarRenovar(): void {
    const poliza = this.polizaARenovar();
    if (!poliza) {
      return;
    }
    let ipc: number | undefined;
    if (this.ipcInput.trim() !== '') {
      ipc = Number(this.ipcInput.replace(',', '.'));
      if (isNaN(ipc) || ipc <= 0) {
        this.toast.error('El IPC debe ser un número mayor que 0');
        return;
      }
    }
    this.api.renovarPoliza(poliza.id, ipc).subscribe({
      next: renovada => {
        this.toast.exito(`Póliza ${renovada.numeroPoliza} renovada`);
        this.polizaARenovar.set(null);
        this.cargar();
      },
      error: error => this.toast.error(this.mensajeDe(error)),
    });
  }

  pedirCancelarPoliza(poliza: Poliza): void {
    this.confirmacion.set({
      mensaje: `¿Cancelar la póliza ${poliza.numeroPoliza}? Se cancelarán también todos sus riesgos.`,
      accion: () => this.cancelarPoliza(poliza),
    });
  }

  pedirCancelarRiesgo(riesgo: Riesgo): void {
    this.confirmacion.set({
      mensaje: `¿Cancelar el riesgo del inmueble "${riesgo.direccionInmueble}"?`,
      accion: () => this.cancelarRiesgo(riesgo),
    });
  }

  cerrarConfirmacion(): void {
    this.confirmacion.set(null);
  }

  agregarRiesgo(): void {
    const poliza = this.polizaExpandida();
    if (!poliza || this.formRiesgo.invalid) {
      return;
    }
    this.api.agregarRiesgo(poliza.id, this.formRiesgo.getRawValue()).subscribe({
      next: () => {
        this.toast.exito('Riesgo agregado a la póliza');
        this.formRiesgo.reset();
        this.mostrarFormRiesgo = false;
        this.cargarRiesgos(poliza.id);
        this.cargar();
      },
      error: error => this.toast.error(this.mensajeDe(error)),
    });
  }

  private cancelarPoliza(poliza: Poliza): void {
    this.api.cancelarPoliza(poliza.id).subscribe({
      next: cancelada => {
        this.toast.exito(`Póliza ${cancelada.numeroPoliza} cancelada junto con sus riesgos`);
        this.cerrarConfirmacion();
        this.cargar();
        if (this.polizaExpandida()?.id === poliza.id) {
          this.cargarRiesgos(poliza.id);
        }
      },
      error: error => {
        this.toast.error(this.mensajeDe(error));
        this.cerrarConfirmacion();
      },
    });
  }

  private cancelarRiesgo(riesgo: Riesgo): void {
    this.api.cancelarRiesgo(riesgo.id).subscribe({
      next: () => {
        this.toast.exito('Riesgo cancelado');
        this.cerrarConfirmacion();
        this.cargarRiesgos(riesgo.polizaId);
      },
      error: error => {
        this.toast.error(this.mensajeDe(error));
        this.cerrarConfirmacion();
      },
    });
  }

  private cargarRiesgos(polizaId: number): void {
    this.api.listarRiesgos(polizaId).subscribe({
      next: riesgos => this.riesgos.set(riesgos),
      error: error => this.toast.error(this.mensajeDe(error)),
    });
  }

  private mensajeDe(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      const api = error.error as Partial<ApiError> | null;
      return api?.message ?? 'No fue posible conectar con el servidor';
    }
    return 'Error inesperado';
  }
}

function hoy(): string {
  return new Date().toISOString().slice(0, 10);
}
