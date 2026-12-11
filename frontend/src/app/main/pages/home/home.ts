
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { AuthService } from '../../core/auth/auth.service';
import { AuthenticatedUser } from '../../core/auth/auth.models';

@Component({
  selector: 'app-home',
  standalone: false,
  styleUrl: './home.css',
  templateUrl: './home.html',
})
export class Home implements OnInit {

  readonly etiquetaSociedad = 'Sociedad';
  readonly etiquetaDivision = 'División de Personal';
  readonly etiquetaArchivo = 'Archivo de Home';

  user: AuthenticatedUser | null = null;

  constructor(
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    private readonly authService: AuthService,
  ) {}

  ngOnInit(): void {
    void this.initialize();
  }

 
private async initialize(): Promise<void> {
  try {
    const params = this.route.snapshot.queryParamMap;

    const model = params.get('m');
    const encodedUser = params.get('u');
    const key = params.get('k');

    if (model && encodedUser && key) {

      // Retirar los parámetros sensibles de la URL.
      await this.router.navigate([], {
        relativeTo: this.route,
        queryParams: {
          m: null,
          u: null,
          k: null,
        },
        queryParamsHandling: 'merge',
        replaceUrl: true,
      });

      // Obtener token CSRF.
      await firstValueFrom(this.authService.getCsrf());

      // Iniciar sesión.
      await firstValueFrom(
        this.authService.startSession({
          model,
          user: encodedUser,
          key,
        }),
      );

    } else if (model || encodedUser || key) {
      throw new Error('Faltan parámetros para iniciar sesión.');
    }

    // Recuperar el usuario autenticado.
    const authenticatedUser = await firstValueFrom(
      this.authService.getCurrentUser()
    );

    // Actualizar estado local y estado compartido.
    this.user = authenticatedUser;
    this.authService.setUser(authenticatedUser);

  } catch (error) {
    console.error('Error inicializando Home:', error);
  }
}

}
