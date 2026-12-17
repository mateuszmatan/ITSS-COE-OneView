import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import {
  HttpInterceptorFn,
  provideHttpClient,
  withFetch,
  withInterceptors,
} from '@angular/common/http';
import {
  Routes,
  TitleStrategy,
  provideRouter,
  withComponentInputBinding,
  withInMemoryScrolling,
} from '@angular/router';
import { SvgIconRegistryService, provideAngularSvgIcon } from 'angular-svg-icon';
import { registerIcons } from '../ui/design-system';
import { provideDialogs } from '../ui/dialog';
import { APP_NAME } from './app-name';
import { OneViewTitleStrategy } from './title-strategy';

export function appConfig(
  name: string,
  routes: Routes,
  interceptors: HttpInterceptorFn[] = [],
): ApplicationConfig {
  return {
    providers: [
      { provide: APP_NAME, useValue: name },
      provideBrowserGlobalErrorListeners(),
      provideHttpClient(withFetch(), withInterceptors(interceptors)),
      provideRouter(
        routes,
        withComponentInputBinding(),
        withInMemoryScrolling({ scrollPositionRestoration: 'enabled' }),
      ),
      { provide: TitleStrategy, useClass: OneViewTitleStrategy },
      provideAngularSvgIcon(),
      provideDialogs(),
      provideAppInitializer(() => registerIcons(inject(SvgIconRegistryService))),
    ],
  };
}
