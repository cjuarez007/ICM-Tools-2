import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { ConfigService } from '../../../shared/config/config.service';
import { LoginService } from './login.service';

@Component({
  selector: 'app-login',
  standalone: true,
  templateUrl: './login.html',
  providers: [LoginService],
})
export class Login implements OnInit {
  private readonly loginService = inject(LoginService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly config = inject(ConfigService);

  readonly sesionCreada = signal(false);
  readonly error = signal('');

  get apiUrl(): string {
    return this.config.apiUrl;
  }

  ngOnInit(): void {
    this.loginService.createSession()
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
