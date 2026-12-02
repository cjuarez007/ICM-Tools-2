import { HttpClient } from '@angular/common/http';
import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';

@Component({
  selector: 'app-login',
  standalone: true,
  templateUrl: './login.html',
})
export class Login implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly sesionCreada = signal(false);
  readonly error = signal('');

  ngOnInit(): void {
    this.http.post<void>('/api/login', {})
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => this.sesionCreada.set(true),
        error: () => this.error.set(
          'No se pudo crear la sesion temporal. Verifique que el backend use el perfil dev o qa.',
        ),
      });
  }

  irAInicio(): void {
    if (this.sesionCreada()) {
      void this.router.navigateByUrl('/home');
    }
  }
}
