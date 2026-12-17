import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';

export const AGILE_VIEW_AS_KEY = 'oneview.agile.viewAs';
export const VIEW_AS_HEADER = 'X-OneView-View-As';
const AGILE_API = '/api/agile/';

function stored(): string | null {
  try {
    return sessionStorage.getItem(AGILE_VIEW_AS_KEY)?.trim() || null;
  } catch {
    return null;
  }
}

function store(email: string | null): void {
  try {
    if (email === null) {
      sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    } else {
      sessionStorage.setItem(AGILE_VIEW_AS_KEY, email);
    }
  } catch {
    return;
  }
}

@Injectable({ providedIn: 'root' })
export class AgileViewer {
  private readonly chosen = signal<string | null>(stored());

  readonly viewAs = this.chosen.asReadonly();

  view(email: string | null): void {
    const next = email?.trim() || null;
    if (next === this.chosen()) {
      return;
    }
    this.chosen.set(next);
    store(next);
  }

  backToAdministrator(): void {
    this.view(null);
  }
}

export const agileViewAsInterceptor: HttpInterceptorFn = (request, next) => {
  const email = inject(AgileViewer).viewAs();
  return next(
    email && request.url.startsWith(AGILE_API)
      ? request.clone({ setHeaders: { [VIEW_AS_HEADER]: email } })
      : request,
  );
};
